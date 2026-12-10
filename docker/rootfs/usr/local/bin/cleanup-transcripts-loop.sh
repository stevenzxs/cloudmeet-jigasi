#!/command/with-contenv bash
set -euo pipefail

while true; do
    /usr/local/bin/cleanup-transcripts.sh
    sleep 3600
done
