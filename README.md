# java-job-queue-worker

Resilient priority job queue and multi-threaded worker pool written in Java 11 LTS with exponential backoff retries, dead-letter queue (DLQ), and graceful drain shutdown.

## Architecture

```text
src/main/java/com/pszewczykpl/jobqueue/
├── domain/   # Job, JobStatus, RetryPolicy
├── port/     # JobStore, JobHandler
├── adapter/  # InMemoryPriorityJobStore
└── worker/   # WorkerPool, QueueMetrics
```

- **Priority & Delayed Scheduling**: jobs are ordered by descending priority, then `runAt` timestamp, then `createdAt`.
- **Exponential Backoff**: `RetryPolicy` doubles the delay per attempt with overflow protection and a configurable maximum cap.
- **Dead-Letter Queue**: jobs that exhaust `maxAttempts` or lack a registered handler are moved to DLQ with formatted exception details and can be requeued via `JobStore.requeueDeadLetter`.
- **Graceful Shutdown**: `WorkerPool.shutdownAndDrain(Duration)` stops accepting new submissions and waits for queued and in-flight jobs to complete before terminating worker threads.

## Build & Test (Java 11)

```bash
mkdir -p out
find src/main/java src/test/java -name "*.java" > sources.txt
javac --release 11 -d out @sources.txt
java -cp out com.pszewczykpl.jobqueue.JobQueueTestRunner
```

With Docker:

```bash
docker build -t java-job-queue-worker .
docker run --rm java-job-queue-worker
```

## License

MIT (c) 2021 Piotr Szewczyk
