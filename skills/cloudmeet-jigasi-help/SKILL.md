---
name: cloudmeet-jigasi-help
description: Use when the user asks to release or deploy CloudMeet Jigasi, inspect its release workflow, configure its Bailian (百炼) streaming ASR / transcription, or perform the post-release systemd deployment handoff. Remote deployment is only through ssh-mcp-server and only after explicit confirmation.
---

# CloudMeet Jigasi Release and Deployment

## Scope

- Repository: `stevenzxs/cloudmeet-jigasi`
- Workflow: `.github/workflows/release-jigasi.yml`
- Release asset: `cloudmeet-jigasi-<version>.tar.gz`, containing the runnable Maven assembly (jigasi.sh, jigasi.jar at the package root, lib tree).
- The same workflow publishes a multi-platform (`linux/amd64`, `linux/arm64`) GHCR image `ghcr.io/stevenzxs/cloudmeet-jigasi` built from the allocated release commit, tagged `<version>` and `v<version>`. The immutable digest-pinned reference `ghcr.io/stevenzxs/cloudmeet-jigasi@sha256:<digest>` is recorded in the Actions run summary and the GitHub Release notes; use that exact reference for `IMAGE_JIGASI` in Compose-based deployments.
- The release workflow allocates a version and builds a GitHub Release plus the GHCR image; it never deploys to a server.
- XMPP/SIP credentials and all other runtime configuration must remain external to the archive and the image. The image renders `sip-communicator.properties` from environment variables at container start (`JIGASI_XMPP_PASSWORD`, `JIGASI_SIP_PASSWORD`, ...), never from build inputs.
- Bailian (百炼) streaming ASR: enabled by default (`JIGASI_BAILIAN_ASR_ENABLED` defaults to `true`) and fail-closed — the container refuses to start transcription unless both `JIGASI_BAILIAN_API_KEY` and `BAILIAN_WORKSPACE_ID` (Beijing Workspace) are provided. Optional: `JIGASI_BAILIAN_ASR_MODEL` (default `qwen-audio-3.0-asr-flash-streaming`). Audio recording stays disabled; final transcripts (TXT/JSON) are written under `JIGASI_TRANSCRIPT_DIR` (default `/var/lib/jigasi/transcripts`) with private permissions and a 7-day retention enforced by the `transcript-cleanup` s6 service (hourly sweep via `.cloudmeet-expiry` markers).

## Release workflow

1. Use GitHub Actions MCP tools to verify `release-jigasi.yml` is active in `stevenzxs/cloudmeet-jigasi` if availability is not known.
2. Trigger the workflow exactly once with `ref: "main"`; do not substitute another ref or dispatch a duplicate run.
3. Record the returned run ID and URL. Monitor that exact run using `get_run` until it reaches a terminal state. Dispatch acceptance or a successful build job alone is not release success: the `publish-release` job must also succeed, which requires both the archive artifact and the `publish-image` job.
4. On success, report the allocated immutable version, asset name, GHCR image tags and immutable digest-pinned reference, and GitHub Release URL. On failure, report the failed job and error details; do not claim an asset, image or release exists unless verified.
5. A completed release does not authorize deployment. Continue to deployment only if the user explicitly requests it.

## Explicit server deployment via ssh-mcp-server only

Never run local `ssh`, `scp`, `systemctl`, shell SSH clients, deployment scripts that connect remotely, or any other remote access path. Do not request passwords, keys, passphrases or tokens; credentials belong in the configured MCP profiles.

1. If the user did not name a profile, call `ssh_monitor` with `action: "list"`, show the configured profile names and ask the user to select one. Never guess a profile based on host similarity.
2. For a selected profile not yet tested in this task, call `ssh_monitor` with `action: "test"` before any other remote operation. Proceed only if its state is `ready`. Stop for `limited`, `no-route` or `rejected` and report the result.
3. Obtain and display the exact target host/profile, install directory, systemd unit name, archive version and archive source. Do not infer a directory or unit from repository names, previous sessions or defaults. Ask the user to confirm all target details before any mutation.
4. Verify the release asset exists and download it locally using an available GitHub/release mechanism. Run `deploy/deploy-jigasi.sh` only as a local preflight if useful; that script never deploys.
5. Transfer the archive with the specific `ssh_upload` MCP tool. Verify the remote file exists and matches the intended archive before installation. On transfer failure, stop; do not install or restart.
6. Use `ssh_exec` for short remote commands, or `ssh_exec` with `detach: true` for slow work and follow it with `ssh_job_status` / `ssh_job_output`. Install only into the user-confirmed directory, retain existing runtime configuration (`sip-communicator.properties`, passwords and other files under the Jigasi home), point the confirmed systemd unit at the new executable, and restart only that confirmed unit. Do not overwrite secrets or unrelated files.
7. For a user-confirmed Compose-based installation instead of systemd, first inspect the confirmed compose configuration to identify the host bind-mount source for `JIGASI_TRANSCRIPT_DIR` (container default `/var/lib/jigasi/transcripts`) and the Jigasi runtime UID/GID. Ensure the host directory is writable by that identity so transcript files and retention metadata can be created. If it is not writable, show the exact host path and proposed owner/mode, then obtain explicit confirmation before changing permissions. Apply changes to the transcript directory itself only (normally `chown 1000:1000 <confirmed-host-path>` and `chmod 750 <confirmed-host-path>` for the current image's `s6` UID/GID); do not recursively change existing transcript files unless separately authorized. Verify the host and container mount show the expected owner/mode. Then set the confirmed `IMAGE_JIGASI` value to the released digest-pinned reference `ghcr.io/stevenzxs/cloudmeet-jigasi@sha256:<digest>` in the confirmed environment/configuration and recreate only the confirmed Jigasi service from the confirmed compose files via `ssh_exec`. Never overwrite other environment values, secrets or compose files, and never pull or restart unrelated services.
8. Verify the service and transcript directory. For systemd use `ssh_service_status`; for Compose inspect the specific container and its effective image. Check useful service output without exposing secrets. Report profile, host, installed version, service status, transcript-directory owner/mode and any failure. Never report success when the MCP tool could not verify it.

## Safety and failure handling

- No remote mutation before explicit confirmation of profile/host, install directory, deployment mode and version. For Compose transcript-directory permission changes, separately confirm the exact host path, UID/GID and mode first.
- A connection test that is not `ready`, a failed file transfer, failed installation, failed restart or unverifiable service state is a stop condition. Report what completed and what did not; do not silently retry or target a different server.
- Do not use or ask the user to paste SSH credentials.
- Never deploy automatically after release, and never dispatch another release run automatically after failure.
