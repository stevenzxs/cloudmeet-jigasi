#!/command/with-contenv bash
set -euo pipefail

root="${JIGASI_TRANSCRIPT_DIR:-/var/lib/jigasi/transcripts}"
if [[ ! -d "$root" ]]; then
    exit 0
fi

now="$(date -u +%s)"
while IFS= read -r -d '' marker; do
    expiry="$(cat "$marker" 2>/dev/null || true)"
    if [[ "$expiry" =~ ^[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9:.+-]+Z$ ]]; then
        expiry_epoch="$(date -u -d "$expiry" +%s 2>/dev/null || true)"
        if [[ "$expiry_epoch" =~ ^[0-9]+$ ]] && (( expiry_epoch <= now )); then
            dir="$(dirname "$marker")"
            case "$dir" in
                "$root"/*) rm -rf -- "$dir" ;;
                *) echo 'FATAL: transcript expiry marker escaped configured root' >&2; exit 1 ;;
            esac
        fi
    else
        echo 'WARN: invalid transcript expiry marker; leaving files untouched' >&2
    fi
done < <(find "$root" -mindepth 2 -maxdepth 2 -type f -name '.cloudmeet-expiry' -print0)

# Do not remove unfinished directories without a valid expiry marker.
