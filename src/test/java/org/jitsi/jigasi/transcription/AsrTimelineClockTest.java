package org.jitsi.jigasi.transcription;

import org.junit.Test;

import java.time.Instant;

import static org.junit.Assert.*;

/** Verifies ASR segment timestamps follow the audio timeline across batch flushes and DTX gaps. */
public class AsrTimelineClockTest
{
    private static final long BYTES_PER_MS = 32; // 16 kHz * 2 bytes / 1000

    @Test
    public void batchedFinalsKeepDistinctAudioOffsets()
    {
        AsrTimelineClock clock = new AsrTimelineClock();
        long start = 1_700_000_000_000L;

        clock.onAudioSent(start, 16000 * 2 * 20 / 1000, BYTES_PER_MS); // 20s of PCM sent in one backlog burst
        long now = start + 25_000; // ASR flushes 25s behind real time

        Instant first = clock.toWallClock(now, 0, BYTES_PER_MS);
        Instant second = clock.toWallClock(now, 4_000, BYTES_PER_MS);
        Instant third = clock.toWallClock(now, 9_500, BYTES_PER_MS);

        assertEquals(Instant.ofEpochMilli(start), first);
        assertEquals(Instant.ofEpochMilli(start + 4_000), second);
        assertEquals(Instant.ofEpochMilli(start + 9_500), third);
    }

    @Test
    public void anchorAdvancesAcrossDtxSilenceGap()
    {
        AsrTimelineClock clock = new AsrTimelineClock();
        long start = 1_700_000_000_000L;

        clock.onAudioSent(start, 10_000 * BYTES_PER_MS, BYTES_PER_MS); // 10s of speech
        long resume = start + 250_000; // 4 minutes later after browser DTX silence
        clock.onAudioSent(resume, 5_000 * BYTES_PER_MS, BYTES_PER_MS); // 5s of new speech

        // New utterance starts at the first new sample (offset 10s on the compressed ASR stream),
        // which must map to wall-clock resume time, not start + 10s.
        Instant mapped = clock.toWallClock(resume + 6_000, 10_000, BYTES_PER_MS);
        assertEquals(Instant.ofEpochMilli(resume), mapped);
    }

    @Test
    public void missingOffsetFallsBackToNow()
    {
        AsrTimelineClock clock = new AsrTimelineClock();
        long now = 1_700_000_000_000L;
        assertEquals(Instant.ofEpochMilli(now), clock.toWallClock(now, -1, BYTES_PER_MS));
    }
}
