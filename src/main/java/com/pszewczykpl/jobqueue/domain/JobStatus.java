package com.pszewczykpl.jobqueue.domain;

public enum JobStatus {
    PENDING,
    RUNNING,
    COMPLETED,
    RETRY_SCHEDULED,
    DEAD_LETTER
}
