#!/bin/bash

# When the REST API is enabled (JIGASI_REST_PORT > 0) probe its health
# endpoint; /about/health fails while the SIP provider is not registered.
# Otherwise fall back to the s6 service state.
port="${JIGASI_REST_PORT:--1}"
if [ "$port" -gt 0 ] 2>/dev/null; then
    curl --fail-with-body "http://127.0.0.1:${port}/about/health"
else
    s6-svstat -o up /run/service/jigasi | grep -q true
fi
