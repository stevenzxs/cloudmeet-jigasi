package org.jitsi.jigasi.transcription;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Tracks the shared Jitsi message ID for an in-progress utterance so that
 * consecutive ASR partials update the same client-side line and the final
 * result replaces them instead of appending unrelated lines.
 */
final class MeetingAsrMessageIds
{
    private final AtomicLong counter = new AtomicLong();
    private UUID currentUtteranceId;

    synchronized UUID forResult(boolean interim)
    {
        if (interim)
        {
            if (currentUtteranceId == null)
            {
                currentUtteranceId = nextId();
            }
            return currentUtteranceId;
        }

        UUID completed = currentUtteranceId;
        currentUtteranceId = null;
        return completed != null ? completed : nextId();
    }

    private UUID nextId()
    {
        return UUID.nameUUIDFromBytes(
            ("meeting-asr:" + counter.incrementAndGet()).getBytes(StandardCharsets.UTF_8));
    }
}
