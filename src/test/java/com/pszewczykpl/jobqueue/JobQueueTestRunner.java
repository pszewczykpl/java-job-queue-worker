package com.pszewczykpl.jobqueue;

import com.pszewczykpl.jobqueue.adapter.InMemoryPriorityJobStore;
import com.pszewczykpl.jobqueue.domain.Job;
import com.pszewczykpl.jobqueue.domain.JobStatus;
import com.pszewczykpl.jobqueue.domain.RetryPolicy;
import com.pszewczykpl.jobqueue.worker.WorkerPool;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public final class JobQueueTestRunner {
    private static int passed = 0;
    private static int failed = 0;

    @FunctionalInterface
    private interface TestCase {
        void run() throws Exception;
    }

    private static void test(String name, TestCase tc) {
        try {
            tc.run();
            passed++;
            System.out.println("[PASS] " + name);
        } catch (Throwable t) {
            failed++;
            System.out.println("[FAIL] " + name + ": " + t.getMessage());
        }
    }

    private static void assertEquals(Object expected, Object actual, String msg) {
        if ((expected == null && actual != null) || (expected != null && !expected.equals(actual))) {
            throw new AssertionError(msg + " (expected=" + expected + ", actual=" + actual + ")");
        }
    }

    public static void main(String[] args) {
        test("RetryPolicy clamps exponential backoff without overflow", () -> {
            RetryPolicy policy = new RetryPolicy(100, Duration.ofMillis(100), Duration.ofSeconds(10));
            assertEquals(Duration.ofMillis(100), policy.delayForAttempt(1), "attempt 1");
            assertEquals(Duration.ofMillis(200), policy.delayForAttempt(2), "attempt 2");
            assertEquals(Duration.ofSeconds(10), policy.delayForAttempt(80), "clamped high attempt");
        });

        test("Priority store dequeues higher priority jobs first", () -> {
            InMemoryPriorityJobStore store = new InMemoryPriorityJobStore();
            Instant now = Instant.now();
            Job low = Job.createScheduled("mail", "low", 1, now);
            Job high = Job.createScheduled("mail", "high", 10, now);
            Job future = Job.createScheduled("mail", "future", 99, now.plusSeconds(60));

            store.enqueue(low);
            store.enqueue(high);
            store.enqueue(future);

            Job first = store.pollReady(now).orElseThrow();
            Job second = store.pollReady(now).orElseThrow();
            assertEquals("high", first.getPayload(), "high priority first");
            assertEquals("low", second.getPayload(), "low priority second");
            assertEquals(true, store.pollReady(now).isEmpty(), "future job deferred");
        });

        test("WorkerPool retries transient failures and completes job", () -> {
            InMemoryPriorityJobStore store = new InMemoryPriorityJobStore();
            RetryPolicy policy = new RetryPolicy(3, Duration.ofMillis(10), Duration.ofMillis(50));
            WorkerPool pool = new WorkerPool(store, 2, policy, Clock.systemUTC(), 5);
            AtomicInteger attempts = new AtomicInteger(0);

            pool.registerHandler("invoice", job -> {
                if (attempts.incrementAndGet() < 3) {
                    throw new RuntimeException("transient db error");
                }
            });

            Job job = Job.create("invoice", "inv-101", 5);
            pool.submit(job);
            pool.start();
            pool.shutdownAndDrain(Duration.ofSeconds(3));

            Job finalState = store.findById(job.getId()).orElseThrow();
            assertEquals(JobStatus.COMPLETED, finalState.getStatus(), "status");
            assertEquals(3, finalState.getAttempts(), "attempts");
            assertEquals(2L, pool.getMetrics().getRetried(), "retries");
            assertEquals(1L, pool.getMetrics().getCompleted(), "completed");
        });

        test("WorkerPool moves permanently failing jobs to DLQ and allows requeue", () -> {
            InMemoryPriorityJobStore store = new InMemoryPriorityJobStore();
            RetryPolicy policy = new RetryPolicy(2, Duration.ofMillis(5), Duration.ofMillis(20));
            WorkerPool pool = new WorkerPool(store, 2, policy, Clock.systemUTC(), 5);

            pool.registerHandler("webhook", job -> {
                throw new IllegalStateException("remote 500");
            });

            Job job = Job.create("webhook", "https://example.invalid", 1);
            pool.submit(job);
            pool.start();
            pool.shutdownAndDrain(Duration.ofSeconds(3));

            assertEquals(1, store.listDeadLetters().size(), "dlq count");
            Job dead = store.listDeadLetters().get(0);
            assertEquals(JobStatus.DEAD_LETTER, dead.getStatus(), "dlq status");
            assertEquals("IllegalStateException: remote 500", dead.getLastError(), "last error");
            assertEquals(1L, pool.getMetrics().getDeadLettered(), "dlq metric");

            assertEquals(true, store.requeueDeadLetter(dead.getId(), Instant.now()), "requeue returns true");
            assertEquals(0, store.listDeadLetters().size(), "dlq cleared");
            assertEquals(1, store.pendingCount(), "back in pending queue");
        });

        test("WorkerPool drains concurrent batch cleanly on shutdown", () -> {
            InMemoryPriorityJobStore store = new InMemoryPriorityJobStore();
            WorkerPool pool = new WorkerPool(store, 4, RetryPolicy.defaultPolicy(), Clock.systemUTC(), 2);
            List<String> processed = Collections.synchronizedList(new ArrayList<>());

            pool.registerHandler("batch", job -> processed.add(job.getPayload()));

            pool.start();
            for (int i = 0; i < 40; i++) {
                pool.submit(Job.create("batch", "item-" + i, i % 5));
            }
            pool.shutdownAndDrain(Duration.ofSeconds(5));

            assertEquals(40, processed.size(), "all items processed");
            assertEquals(40L, pool.getMetrics().getCompleted(), "completed metric");
        });

        System.out.println("\nResults: " + passed + " passed, " + failed + " failed");
        if (failed > 0) {
            System.exit(1);
        }
    }
}
