package com.pszewczykpl.jobqueue.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public final class Job implements Comparable<Job> {
    private final String id;
    private final String type;
    private final String payload;
    private final int priority;
    private final int attempts;
    private final JobStatus status;
    private final Instant createdAt;
    private final Instant runAt;
    private final String lastError;

    public Job(
            String id,
            String type,
            String payload,
            int priority,
            int attempts,
            JobStatus status,
            Instant createdAt,
            Instant runAt,
            String lastError) {
        this.id = Objects.requireNonNull(id, "id");
        this.type = Objects.requireNonNull(type, "type");
        this.payload = Objects.requireNonNull(payload, "payload");
        this.priority = priority;
        this.attempts = attempts;
        this.status = Objects.requireNonNull(status, "status");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.runAt = Objects.requireNonNull(runAt, "runAt");
        this.lastError = lastError;
    }

    public static Job create(String type, String payload, int priority) {
        Instant now = Instant.now();
        return createScheduled(type, payload, priority, now);
    }

    public static Job createScheduled(String type, String payload, int priority, Instant runAt) {
        Instant now = Instant.now();
        return new Job(
                UUID.randomUUID().toString(),
                type,
                payload,
                priority,
                0,
                JobStatus.PENDING,
                now,
                runAt,
                null);
    }

    public String getId() {
        return id;
    }

    public String getType() {
        return type;
    }

    public String getPayload() {
        return payload;
    }

    public int getPriority() {
        return priority;
    }

    public int getAttempts() {
        return attempts;
    }

    public JobStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getRunAt() {
        return runAt;
    }

    public String getLastError() {
        return lastError;
    }

    public Job withRunning() {
        return new Job(id, type, payload, priority, attempts + 1, JobStatus.RUNNING, createdAt, runAt, lastError);
    }

    public Job withCompleted() {
        return new Job(id, type, payload, priority, attempts, JobStatus.COMPLETED, createdAt, runAt, null);
    }
}
