# syntax=docker/dockerfile:1
# Build context: repository root (multi-module Maven build, ADR-0009).

FROM eclipse-temurin:25-jdk-alpine AS build
WORKDIR /workspace
COPY . .
RUN --mount=type=cache,target=/root/.m2,sharing=locked \
    ./mvnw -q -pl notification-service -am package -DskipTests \
    && cp notification-service/target/notification-service-*.jar /workspace/app.jar

FROM eclipse-temurin:25-jre-alpine
ARG OTEL_AGENT_VERSION=2.34.0
RUN addgroup -S app && adduser -S -G app -u 10001 app
WORKDIR /app
# OpenTelemetry Java agent from Maven Central: traces, metrics and logs without code changes (ADR-0007).
ADD --chmod=644 https://repo1.maven.org/maven2/io/opentelemetry/javaagent/opentelemetry-javaagent/${OTEL_AGENT_VERSION}/opentelemetry-javaagent-${OTEL_AGENT_VERSION}.jar /app/opentelemetry-javaagent.jar
COPY --from=build /workspace/app.jar app.jar
USER 10001
# The agent exports nothing until OTEL_SDK_DISABLED=false and an OTLP endpoint are set (Compose, K8s).
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -javaagent:/app/opentelemetry-javaagent.jar" \
    OTEL_SERVICE_NAME=notification-service \
    OTEL_SDK_DISABLED=true
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
