package com.pszewczykpl.jobqueue.worker;

import com.pszewczykpl.jobqueue.domain.Job;
import com.pszewczykpl.jobqueue.domain.RetryPolicy;
import com.pszewczykpl.jobqueue.port.JobHandler;
import com.pszewczykpl.jobqueue.port.JobStore;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public final class WorkerPool {
    private final JobStore store;
    private final RetryPolicy retryPolicy;
    private final Clock clock;
    private final int workerCount;
    private final long pollIntervalMillis;
    private final Map<String, JobHandler> handlers = new ConcurrentHashMap<>();
    private final QueueMetrics metrics = new QueueMetrics();
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicBoolean accepting = new AtomicBoolean(true);
    private final AtomicInteger inFlight = new AtomicInteger(0);
    private final List<Thread> workers = new ArrayList<>();

    public WorkerPool(JobStore store, int workerCount, RetryPolicy retryPolicy, Clock clock, long pollIntervalMillis) {
        if (workerCount < 1) {
            throw new IllegalArgumentException("workerCount must be >= 1");
        }
        this.store = store;
        this.workerCount = workerCount;
        this.retryPolicy = retryPolicy;
        this.clock = clock;
        this.pollIntervalMillis = Math.max(1L, pollIntervalMillis);
    }

    public void registerHandler(String jobType, JobHandler handler) {
        handlers.put(jobType, handler);
    }

    public void submit(Job job) {
        if (!accepting.get()) {
            throw new IllegalStateException("WorkerPool is shutting down and not accepting new jobs");
        }
        store.enqueue(job);
        metrics.recordEnqueued();
    }

    public QueueMetrics getMetrics() {
        return metrics;
    }

    public synchronized void start() {
        if (!running.compareAndSet(false, true)) {
            return;
        }
        accepting.set(true);
        workers.clear();
        for (int i = 0; i < workerCount; i++) {
            Thread t = new Thread(this::workerLoop, "job-worker-" + (i + 1));
            workers.add(t);
            t.start();
        }
    }

    public synchronized void shutdownAndDrain(Duration timeout) throws InterruptedException {
        accepting.set(false);
        long deadlineNanos = System.nanoTime() + timeout.toNanos();
        while ((store.pendingCount() > 0 || inFlight.get() > 0) && System.nanoTime() < deadlineNanos) {
            Thread.sleep(Math.min(pollIntervalMillis, 10L));
        }
        running.set(false);
        for (Thread t : workers) {
            long remainingMillis = Math.max(1L, (deadlineNanos - System.nanoTime()) / 1_000_000L);
            t.join(remainingMillis);
        }
    }

    private void workerLoop() {
        while (running.get() || (!accepting.get() && store.pendingCount() > 0)) {
            Optional<Job> maybeJob = store.pollReady(clock.instant());
            if (maybeJob.isEmpty()) {
                if (!running.get()) {
                    return;
                }
                try {
                    Thread.sleep(pollIntervalMillis);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
                continue;
            }
            inFlight.incrementAndGet();
            try {
                executeJob(maybeJob.get());
            } finally {
                inFlight.decrementAndGet();
            }
        }
    }

    private void executeJob(Job job) {
        JobHandler handler = handlers.get(job.getType());
        if (handler == null) {
            store.moveToDeadLetter(job, "No handler registered for type: " + job.getType());
            metrics.recordDeadLettered();
            return;
        }

        try {
            handler.handle(job);
            store.markCompleted(job);
            metrics.recordCompleted();
        } catch (Exception ex) {
            String error = formatError(ex);
            if (retryPolicy.canRetry(job.getAttempts())) {
                Duration delay = retryPolicy.delayForAttempt(job.getAttempts());
                Instant nextRun = clock.instant().plus(delay);
                store.scheduleRetry(job, nextRun, error);
                metrics.recordRetried();
            } else {
                store.moveToDeadLetter(job, error);
                metrics.recordDeadLettered();
            }
        }
    }

    private static String formatError(Exception ex) {
        String name = ex.getClass().getSimpleName();
        return ex.getMessage() == null || ex.getMessage().isBlank()
                ? name
                : name + ": " + ex.getMessage();
    }
}
