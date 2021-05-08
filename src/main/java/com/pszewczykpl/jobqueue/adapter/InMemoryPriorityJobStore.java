package com.pszewczykpl.jobqueue.adapter;

import com.pszewczykpl.jobqueue.domain.Job;
import com.pszewczykpl.jobqueue.port.JobStore;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;

public final class InMemoryPriorityJobStore implements JobStore {
    private final PriorityQueue<Job> queue = new PriorityQueue<>();
    private final Map<String, Job> jobsById = new HashMap<>();
    private final List<Job> deadLetters = new ArrayList<>();

    @Override
    public synchronized void enqueue(Job job) {
        jobsById.put(job.getId(), job);
        queue.offer(job);
    }

    @Override
    public synchronized Optional<Job> pollReady(Instant now) {
        if (queue.isEmpty()) {
            return Optional.empty();
        }

        List<Job> deferred = new ArrayList<>();
        Job selected = null;
        while (!queue.isEmpty()) {
            Job candidate = queue.poll();
            if (!candidate.getRunAt().isAfter(now)) {
                selected = candidate.withRunning();
                jobsById.put(selected.getId(), selected);
                break;
            }
            deferred.add(candidate);
        }

        for (Job job : deferred) {
            queue.offer(job);
        }

        return Optional.ofNullable(selected);
    }

    @Override
    public synchronized void markCompleted(Job job) {
        Job completed = job.withCompleted();
        jobsById.put(completed.getId(), completed);
    }

    @Override
    public synchronized void scheduleRetry(Job job, Instant nextRunAt, String error) {
        Job retryJob = job.withRetryScheduled(nextRunAt, error);
        jobsById.put(retryJob.getId(), retryJob);
        queue.offer(retryJob);
    }

    @Override
    public synchronized void moveToDeadLetter(Job job, String error) {
        Job dlqJob = job.withDeadLetter(error);
        jobsById.put(dlqJob.getId(), dlqJob);
        deadLetters.add(dlqJob);
    }

    @Override
    public synchronized boolean requeueDeadLetter(String jobId, Instant runAt) {
        Iterator<Job> it = deadLetters.iterator();
        while (it.hasNext()) {
            Job dead = it.next();
            if (dead.getId().equals(jobId)) {
                it.remove();
                Job fresh = dead.withRequeued(runAt);
                jobsById.put(fresh.getId(), fresh);
                queue.offer(fresh);
                return true;
            }
        }
        return false;
    }

    @Override
    public synchronized Optional<Job> findById(String id) {
        return Optional.ofNullable(jobsById.get(id));
    }

    @Override
    public synchronized List<Job> listDeadLetters() {
        return Collections.unmodifiableList(new ArrayList<>(deadLetters));
    }

    @Override
    public synchronized int pendingCount() {
        return queue.size();
    }
}
