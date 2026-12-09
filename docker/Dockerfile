# The image of the application, built from the distribution of `sbt dist` (target/universal/briventory-*.zip).
# Built by the CI/CD pipeline: GitLab (jobs preview_deployment and release_deployment, registry of the GitLab project)
# and GitHub (workflow .github/workflows/release.yml, GitHub Container Registry).
#
# The database is external to this image: its address and credentials are given by the environment (BRIVENTORY_DB_*,
# see conf/application.conf and docker/compose.yml).

# The registry of the base images: Docker Hub by default; the GitLab pipeline gives the dependency proxy of its group
# (--build-arg DOCKER_HUB=…), which keeps a copy of each image. library/ is required: <registry>/debian is not always
# read as an official image.
ARG DOCKER_HUB=docker.io

# Pre-build op
FROM ${DOCKER_HUB}/library/debian:trixie-slim AS unzip

RUN apt-get update \
    && apt-get --no-install-recommends -y install unzip \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /app/

# Binaries
COPY ./target/universal/briventory-*.zip .
RUN unzip briventory-*.zip \
    && rm briventory-*.zip \
    && mv briventory-*/* . \
    && rm -r briventory-* \
    && chmod +x /app/bin/briventory

# Startup script
COPY ./docker/briventory.sh .
RUN chmod +x briventory.sh

# Actual image
FROM ${DOCKER_HUB}/library/eclipse-temurin:25-jre-noble

# Given by the CI (dist, then the deployments); empty in a local build.
ARG BRIVENTORY_VERSION
ARG BRIVENTORY_MAINTAINER
ARG BRIVENTORY_DESCRIPTION
LABEL maintainer="${BRIVENTORY_MAINTAINER}" \
      version="${BRIVENTORY_VERSION}" \
      description="${BRIVENTORY_DESCRIPTION}" \
      org.opencontainers.image.title="Briventory" \
      org.opencontainers.image.version="${BRIVENTORY_VERSION}" \
      org.opencontainers.image.description="${BRIVENTORY_DESCRIPTION}" \
      org.opencontainers.image.licenses="MIT"

ENV TZ="Europe/Zurich"

WORKDIR /app/
COPY --from=unzip /app/ .
RUN ln -sf "/usr/share/zoneinfo/Europe/Zurich" /etc/localtime \
    && groupadd -r -g 900 briventory \
    && useradd -r -g briventory -M -s /sbin/nologin -u 900 briventory \
    && mkdir var logs \
    && touch production.conf \
    && chown -R briventory:briventory var logs production.conf

EXPOSE 9000/tcp
USER briventory
ENTRYPOINT ["/app/briventory.sh"]
