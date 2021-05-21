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
}
