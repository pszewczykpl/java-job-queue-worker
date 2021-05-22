FROM openjdk:11-jdk-slim AS build
WORKDIR /app
COPY src ./src
RUN mkdir -p /app/out && \
    find src/main/java src/test/java -name "*.java" > sources.txt && \
    javac --release 11 -d /app/out @sources.txt

FROM openjdk:11-jre-slim
WORKDIR /app
COPY --from=build /app/out /app/out
CMD ["java", "-cp", "/app/out", "com.pszewczykpl.jobqueue.JobQueueTestRunner"]
