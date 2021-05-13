package com.pszewczykpl.jobqueue.worker;

import java.util.concurrent.atomic.AtomicLong;

public final class QueueMetrics {
    private final AtomicLong enqueued = new AtomicLong();
    private final AtomicLong completed = new AtomicLong();
    private final AtomicLong retried = new AtomicLong();
    private final AtomicLong deadLettered = new AtomicLong();

    public void recordEnqueued() {
        enqueued.incrementAndGet();
    }

    public void recordCompleted() {
        completed.incrementAndGet();
    }

    public void recordRetried() {
        retried.incrementAndGet();
    }

    public void recordDeadLettered() {
        deadLettered.incrementAndGet();
    }

    public long getEnqueued() {
        return enqueued.get();
    }

    public long getCompleted() {
        return completed.get();
    }

    public long getRetried() {
        return retried.get();
    }

    public long getDeadLettered() {
        return deadLettered.get();
    }
}
