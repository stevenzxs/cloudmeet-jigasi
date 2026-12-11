package org.jitsi.jigasi.transcription;

import org.jitsi.jigasi.stats.Statistics;
import org.jitsi.xmpp.extensions.colibri.ColibriStatsExtension;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

/** Tests the transcription capability advertised by Jigasi in its brewery. */
public class BreweryTranscriptionCapabilityTest
{
    @Test
    public void advertisesTranscriptionCapabilityWhenEnabled()
    {
        ColibriStatsExtension status = Statistics.createBreweryStatus(
            0, 0, false, true);

        assertEquals("true", status.getValueAsString(
            Statistics.SUPPORTS_TRANSCRIPTION));
    }

    @Test
    public void doesNotAdvertiseTranscriptionCapabilityWhenDisabled()
    {
        ColibriStatsExtension status = Statistics.createBreweryStatus(
            0, 0, false, false);

        assertEquals("false", status.getValueAsString(
            Statistics.SUPPORTS_TRANSCRIPTION));
    }
}
