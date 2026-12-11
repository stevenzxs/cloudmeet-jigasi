# syntax=docker/dockerfile:1

# CloudMeet Jigasi image. Runtime layout follows the docker-jitsi-meet service
# image conventions (s6-overlay lifecycle, tpl-rendered /run/jigasi/config,
# /config volume) so it can be consumed by the central cloudmeet-deploy
# compose contract (IMAGE_JIGASI).
ARG JITSI_REPO=ghcr.io/jitsi
ARG BASE_TAG=stable-11248

# The Maven build produces architecture-independent Java bytecode, so the build
# stage always runs on the builder's native platform (no QEMU emulation).
# Tests of this legacy codebase are skipped; the assembly archive is enabled
# explicitly because the pom skips it by default.
FROM --platform=$BUILDPLATFORM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /workspace
COPY . .
RUN --mount=type=cache,target=/root/.m2 \
    mvn -s /workspace/docker/maven-settings.xml \
        -Dmaven.wagon.http.retryHandler.count=3 \
        --batch-mode -DskipTests -Dassembly.skipAssembly=false install && \
    mkdir -p /tmp/jigasi-package /opt/jigasi && \
    cd /tmp/jigasi-package && \
    jar -xf /workspace/target/jigasi-linux-x64-1.1-SNAPSHOT.zip && \
    cp -a jigasi-linux-x64-1.1-SNAPSHOT/. /opt/jigasi/ && \
    # jigasi.sh expects the application jar at the package root as jigasi.jar
    mv /opt/jigasi/jigasi-1.1-SNAPSHOT.jar /opt/jigasi/jigasi.jar

FROM ${JITSI_REPO}/base-java:${BASE_TAG}

USER root

LABEL org.opencontainers.image.title="CloudMeet Jigasi"
LABEL org.opencontainers.image.description="Jitsi Gateway to SIP (jigasi), CloudMeet build."
LABEL org.opencontainers.image.url="https://github.com/stevenzxs/cloudmeet-jigasi"
LABEL org.opencontainers.image.source="https://github.com/stevenzxs/cloudmeet-jigasi"

# Release version allocated by the release workflow.
ARG JIGASI_VERSION=dev
ENV SENTRY_RELEASE=${JIGASI_VERSION}

COPY --from=build /opt/jigasi /usr/share/jigasi
COPY docker/rootfs/ /

RUN chmod 0755 \
    /usr/share/jigasi/jigasi.sh \
    /etc/s6-overlay/scripts/config \
    /etc/s6-overlay/scripts/jigasi \
    /usr/local/bin/healthcheck.sh \
    /usr/local/bin/cleanup-transcripts.sh \
    /usr/local/bin/cleanup-transcripts-loop.sh \
    /etc/s6-overlay/s6-rc.d/transcript-cleanup/run

# UDP media port range used by the SIP sessions (--min-port/--max-port).
EXPOSE 10000-20000/udp

VOLUME /config

USER s6
