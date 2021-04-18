package com.pszewczykpl.jobqueue.port;

import com.pszewczykpl.jobqueue.domain.Job;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface JobStore {
    void enqueue(Job job);

    Optional<Job> pollReady(Instant now);

    void markCompleted(Job job);

    void scheduleRetry(Job job, Instant nextRunAt, String error);

    void moveToDeadLetter(Job job, String error);

    boolean requeueDeadLetter(String jobId, Instant runAt);

    Optional<Job> findById(String id);

    List<Job> listDeadLetters();

    int pendingCount();
}
