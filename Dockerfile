# Multi-stage build: a full Maven+JDK image compiles the jar, then only the
# JRE and the built jar are carried into the runtime image - keeps the final
# image small and free of build tooling, which matters on Render's free tier.

FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
# Dependencies are resolved before the source is copied in, so a source-only
# change doesn't invalidate this layer's cache on the next build.
COPY pom.xml .
RUN mvn -B dependency:go-offline
COPY src src
RUN mvn -B -DskipTests package

FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
# Runs as a non-root user - never run the JVM as root in a container that
# will be reachable from the public internet.
RUN useradd --system --create-home --shell /usr/sbin/nologin appuser
COPY --from=build /build/target/*.jar app.jar
RUN chown appuser:appuser app.jar
USER appuser

EXPOSE 8080
# Render sets PORT itself; server.port in application.yml defaults to 8080,
# matching what Render's free-tier web service expects by default.
ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
