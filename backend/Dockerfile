# ==============================================================================
# CodeClimb Backend — Multi-Stage Production Dockerfile (Java 21)
# Optimized for zero-cost / low-RAM (512 MB) container free tiers.
# ==============================================================================

# Stage 1: Build executable JAR with Maven Wrapper
FROM eclipse-temurin:21-jdk-alpine AS build

WORKDIR /app

COPY mvnw pom.xml ./
COPY .mvn .mvn

# Normalize Windows CRLF line endings and ensure Maven Wrapper is executable
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw

COPY src src

RUN ./mvnw -B -DskipTests package

# Stage 2: Minimal Java 21 JRE runtime running as a non-root user
FROM eclipse-temurin:21-jre-alpine AS runtime

WORKDIR /app

RUN addgroup -S appgroup && adduser -S appuser -G appgroup \
    && mkdir -p /tmp/codeclimb-uploads \
    && chown -R appuser:appgroup /app /tmp/codeclimb-uploads

COPY --from=build --chown=appuser:appgroup /app/target/*.jar /app/app.jar

USER appuser

EXPOSE 8080

# Free-tier memory tuning (512 MB RAM containers):
# - SerialGC minimizes GC heap overhead on single/fractional vCPU plans.
# - MaxRAMPercentage=65.0 leaves headroom for Metaspace, thread stacks, and OS.
ENV JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=65.0 -XX:+UseSerialGC -Djava.security.egd=file:/dev/./urandom"

HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
    CMD sh -c 'wget -q --spider "http://127.0.0.1:${PORT:-8080}/actuator/health" || exit 1'

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
