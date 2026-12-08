#!/usr/bin/env bash
set -euo pipefail

usage() {
  cat <<'EOF'
Usage: deploy/deploy-jigasi.sh [--help]

Local deployment preflight only. This script never connects to or changes a server.
Actual transfer and systemd operations must be performed through cloudmeet-jigasi-help
using ssh-mcp-server after explicit target confirmation.

Required environment:
  JIGASI_ARCHIVE      Path to cloudmeet-jigasi-<major>.<minor>.<patch>.tar.gz
  JIGASI_HOST         Explicit target host for the preflight summary
  JIGASI_SSH_USER     Target SSH username (metadata only; no connection made)
  JIGASI_INSTALL_DIR  Explicit installation directory
  JIGASI_SERVICE      Explicit systemd unit name
EOF
}

fail() {
  echo "Error: $*" >&2
  exit 1
}

if [[ "${1:-}" == "--help" || "${1:-}" == "-h" ]]; then
  usage
  exit 0
fi
[[ $# -eq 0 ]] || fail "Unknown argument: $1 (use --help)"

: "${JIGASI_ARCHIVE:?JIGASI_ARCHIVE is required}"
: "${JIGASI_HOST:?JIGASI_HOST is required}"
: "${JIGASI_SSH_USER:?JIGASI_SSH_USER is required}"
: "${JIGASI_INSTALL_DIR:?JIGASI_INSTALL_DIR is required}"
: "${JIGASI_SERVICE:?JIGASI_SERVICE is required}"

[[ -f "$JIGASI_ARCHIVE" ]] || fail "Archive not found: $JIGASI_ARCHIVE"
archive_name="$(basename "$JIGASI_ARCHIVE")"
if [[ ! "$archive_name" =~ ^cloudmeet-jigasi-((0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*))\.tar\.gz$ ]]; then
  fail "Archive name must be cloudmeet-jigasi-<major>.<minor>.<patch>.tar.gz"
fi
version="${BASH_REMATCH[1]}"
tar -tzf "$JIGASI_ARCHIVE" >/dev/null 2>&1 || fail "Archive is not a readable gzip tar file"

# The tarball must be a directly runnable Jigasi package: the jigasi.sh
# launcher, the application jar at the package root, and the bundled lib tree.
has_launcher=false
has_jar=false
has_lib=false
while IFS= read -r member; do
  case "$member" in
    jigasi.sh|./jigasi.sh) has_launcher=true ;;
    jigasi.jar|./jigasi.jar) has_jar=true ;;
    lib/*|./lib/*) has_lib=true ;;
  esac
done < <(tar -tzf "$JIGASI_ARCHIVE")
$has_launcher || fail "Archive must contain the jigasi.sh launcher"
$has_jar || fail "Archive must contain jigasi.jar at the package root"
$has_lib || fail "Archive must contain the bundled lib tree"

[[ "$JIGASI_HOST" != *$'\n'* && "$JIGASI_HOST" != -* ]] || fail "Invalid host"
[[ "$JIGASI_SSH_USER" =~ ^[A-Za-z_][A-Za-z0-9_.-]*$ ]] || fail "Invalid SSH username"
[[ "$JIGASI_INSTALL_DIR" == /* && "$JIGASI_INSTALL_DIR" != *$'\n'* ]] || fail "Install directory must be an absolute path"
[[ "$JIGASI_SERVICE" =~ ^[A-Za-z0-9_.@-]+\.service$ ]] || fail "Service must be an explicit systemd .service unit"

cat <<EOF
CloudMeet Jigasi deployment preflight (no server changes performed)
  archive: $JIGASI_ARCHIVE
  version: $version
  target:  $JIGASI_SSH_USER@$JIGASI_HOST
  install: $JIGASI_INSTALL_DIR
  service: $JIGASI_SERVICE

This script does not connect to the target. Use cloudmeet-jigasi-help and
ssh-mcp-server for remote deployment after confirming this target.
EOF
