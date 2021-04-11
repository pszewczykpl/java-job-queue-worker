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
}
