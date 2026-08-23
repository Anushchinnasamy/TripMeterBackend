# Multi-stage build: a full Maven+JDK image compiles the jar, then only a
# distroless JRE and the built jar are carried into the runtime image - no
# shell, no package manager, no build tooling in the final image. That
# matters twice over here: less attack surface for a public-internet-facing
# service, and a smaller image on Render's free tier.
#
# Built and run with Podman, not Docker Desktop - `podman build -t
# trip-meter-backend .` / `podman run --rm -p 8080:8080 trip-meter-backend`.
# Standard Dockerfile syntax throughout, so it needs nothing Podman-specific;
# named Containerfile because that's Podman's own default search name (it
# also accepts a literal `Dockerfile`, but this repo picked one name rather
# than keeping both). Rootless by default under Podman, which pairs with the
# distroless nonroot runtime stage below rather than fighting it.
#
# Every FROM is fully qualified with its registry host (docker.io/library/...,
# gcr.io/...) rather than a bare image name - Docker defaults unqualified
# names to Docker Hub, but Podman doesn't assume any registry unless one is
# configured in registries.conf, and a default install often has none set.
# An unqualified `FROM maven:...` fails outright on exactly that kind of
# Podman install ("short-name did not resolve to an alias") - confirmed
# against a real Podman install while testing this Containerfile.

FROM docker.io/library/maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
# Dependencies are resolved before the source is copied in, so a source-only
# change doesn't invalidate this layer's cache on the next build.
COPY pom.xml .
RUN mvn -B dependency:go-offline
COPY src src
RUN mvn -B -DskipTests package

# distroless's nonroot variant runs as a non-root user by default - never run
# the JVM as root in a container reachable from the public internet.
FROM gcr.io/distroless/java17-debian12:nonroot
WORKDIR /app
COPY --from=build /build/target/*.jar app.jar

EXPOSE 8080
# Render sets PORT itself; server.port in application.yml defaults to 8080,
# matching what Render's free-tier web service expects by default.
#
# JVM flags tuned for Render's free-tier 512 MB container:
#   MaxRAMPercentage=70   - leaves headroom for off-heap/metaspace/threads
#                            rather than letting the heap claim everything
#   UseSerialGC           - the lowest-memory-overhead collector; G1's extra
#                            bookkeeping isn't worth it on a single vCPU
#   Xss512k               - smaller per-thread stack; this app's request
#                            handling doesn't need the 1MB JVM default
#   TieredStopAtLevel=1    - C1-only JIT compilation, trading peak throughput
#                            for a faster cold start, which is what actually
#                            matters when a sleeping free-tier instance
#                            already costs the rider 30-60s on first request
# distroless has no shell, so this must stay exec form (no `sh -c` wrapping
# possible anyway) - it already was, but worth calling out since a shell-form
# ENTRYPOINT would simply fail to start here.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-XX:+UseSerialGC", "-Xss512k", "-XX:TieredStopAtLevel=1", "-jar", "app.jar"]
