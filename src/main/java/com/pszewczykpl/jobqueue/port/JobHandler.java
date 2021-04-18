package com.pszewczykpl.jobqueue.port;

import com.pszewczykpl.jobqueue.domain.Job;

@FunctionalInterface
public interface JobHandler {
    void handle(Job job) throws Exception;
}
