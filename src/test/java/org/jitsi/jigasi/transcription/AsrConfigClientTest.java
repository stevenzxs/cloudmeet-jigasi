package org.jitsi.jigasi.transcription;

import org.junit.Test;
import static org.junit.Assert.*;

public class AsrConfigClientTest
{
    @Test
    public void rejectsHttpEndpointBeforeMakingRequest()
    {
        try
        {
            AsrConfigClient.fetch("http://example.invalid/mapi/internal/jigasi/v1/asr-config");
            fail("Expected unsafe endpoint rejection");
        }
        catch (IllegalStateException expected)
        {
            assertTrue(expected.getMessage().contains("internal API host"));
        }
    }
}
