package org.jitsi.jigasi.transcription;

import java.time.Instant;

/**
 * Maps compressed ASR stream offsets back to wall-clock time. WebRTC DTX/mute
 * gaps skip audio samples on the wire; when the sender resumes after a pause,
 * the anchor shifts forward so timestamps do not drift behind wall clock.
 */
final class AsrTimelineClock
{
    private static final long GAP_RESET_MS = 1_000;

    private long anchorEpochMs = -1;
    private long audioBytesSent;

    synchronized void onAudioSent(long nowMs, long byteCount, long bytesPerMs)
    {
        if (byteCount <= 0 || bytesPerMs <= 0) return;
        long streamEndMs = anchorEpochMs < 0 ? nowMs : anchorEpochMs + audioBytesSent / bytesPerMs;
        if (anchorEpochMs < 0 || nowMs - streamEndMs > GAP_RESET_MS)
        {
            anchorEpochMs = nowMs - audioBytesSent / bytesPerMs;
        }
        audioBytesSent += byteCount;
    }

    synchronized Instant toWallClock(long nowMs, long asrStartMs, long bytesPerMs)
    {
        if (asrStartMs < 0 || anchorEpochMs < 0 || bytesPerMs <= 0)
        {
            return Instant.ofEpochMilli(nowMs);
        }
        return Instant.ofEpochMilli(anchorEpochMs + asrStartMs);
    }
}
