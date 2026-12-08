# CloudMeet Jigasi release and deployment

`release-jigasi.yml` (manual dispatch on `main`) allocates the next version from
`deploy/version-ledger.json` and publishes two artifacts from the same commit:

1. **`cloudmeet-jigasi-<version>.tar.gz`** — GitHub Release asset with the Maven
   assembly contents, for systemd/host deployments.
2. **`ghcr.io/stevenzxs/cloudmeet-jigasi`** — multi-platform image
   (`linux/amd64`, `linux/arm64`) tagged `<version>` and `v<version>`. The
   release notes and workflow summary record the immutable digest
   `ghcr.io/stevenzxs/cloudmeet-jigasi@sha256:...`.

The Maven assembly names the application jar `jigasi-1.1-SNAPSHOT.jar`, while
`jigasi.sh` expects it at the package root as `jigasi.jar`; both the archive
step and the image build rename it, so the tarball and image are directly
runnable.

## Container image (Compose)

The image follows the docker-jitsi-meet service image layout on the pinned
`ghcr.io/jitsi/base-java` lifecycle (s6-overlay, `tpl`-rendered configuration):

- CloudMeet Jigasi build installed at `/usr/share/jigasi` (same contents as the
  Release tarball).
- `/config` volume; files there are copied into `/run/jigasi/config` at
  container start, then `sip-communicator.properties` is rendered from
  `docker/rootfs/defaults/sip-communicator.properties`.
- Configuration via environment: `XMPP_SERVER`, `XMPP_PORT`, `XMPP_AUTH_DOMAIN`,
  `JIGASI_XMPP_USER`, `JIGASI_XMPP_PASSWORD`, `JIGASI_BREWERY_MUC`,
  `JIGASI_SIP_SERVER`, `JIGASI_SIP_USER`, `JIGASI_SIP_PASSWORD`, plus the
  optional variables documented in the template
  (`JIGASI_REST_PORT`, `JIGASI_HEALTH_CHECK_SIP_URI`, ...).
- SIP/RTP media uses the UDP port range 10000-20000 (`JIGASI_PORT_MIN` /
  `JIGASI_PORT_MAX`).
- Runs as the unprivileged `s6` user; `usr/local/bin/healthcheck.sh` probes the
  REST `/about/health` endpoint when `JIGASI_REST_PORT` is set, and otherwise
  checks the s6 service state.
- The bundled native library (`libhwaddressretriever.so`) ships for linux-x64
  only; other architectures run without it.

Set the digest reference as `IMAGE_JIGASI` in the central cloudmeet-deploy
compose environment:

```
IMAGE_JIGASI=ghcr.io/stevenzxs/cloudmeet-jigasi@sha256:<digest from release notes>
```

## Tarball (systemd)

`deploy-jigasi.sh` is a local preflight only: it validates the archive and
prints the target summary, but never connects to a server. Actual transfer and
systemd operations go through `cloudmeet-jigasi-help` and ssh-mcp-server after
explicit target confirmation. It requires `JIGASI_ARCHIVE`,
`JIGASI_HOST`, `JIGASI_SSH_USER`, `JIGASI_INSTALL_DIR` and `JIGASI_SERVICE`.

## Tests

```
node --test deploy/version-ledger.test.cjs deploy/workflow.test.cjs deploy/deploy-jigasi.test.cjs
```
