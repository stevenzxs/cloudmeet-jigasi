package org.jitsi.jigasi.transcription;

import org.junit.Test;
import static org.junit.Assert.*;

public class AsrConfigClientTest
{
    @Test
    public void acceptsUnifiedSavedBailianRuntimeValues()
    {
        AsrConfigClient.Config config = AsrConfigClient.parse("{\"enabled\":true,\"apiKey\":\"saved-asr\",\"workspaceId\":\"workspace-9\",\"model\":\"streaming-model\",\"servicePlan\":\"BAILIAN\"}");
        assertTrue(config.enabled);
        assertEquals("saved-asr", config.apiKey);
        assertEquals("workspace-9", config.workspaceId);
        assertEquals("streaming-model", config.model);
        assertEquals("BAILIAN", config.servicePlan);
    }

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
