package org.jitsi.jigasi.transcription;

import org.junit.Test;
import static org.junit.Assert.*;

public class MeetingManagementAsrConfigTest
{
    @Test public void allowsTokenlessVerifiedWebSocketEndpoint()
    {
        MeetingManagementAsrConfig config = MeetingManagementAsrConfig.from("ws://192.168.199.157:8102/v1/asr/stream/direct", "", 16000);
        assertEquals("ws", config.endpoint.getScheme());
        assertTrue(config.endpoint.toString().contains("sample_rate=16000"));
        assertFalse(config.endpoint.toString().contains("token="));
    }

    @Test public void tokenIsOnlyTheDedicatedDirectToken()
    {
        MeetingManagementAsrConfig config = MeetingManagementAsrConfig.from("ws://localhost:8102/v1/asr/stream/direct", "service secret", 16000);
        assertTrue(config.endpoint.toString().contains("token=service+secret"));
    }

    @Test(expected = IllegalStateException.class) public void rejectsHttpEndpoint()
    {
        MeetingManagementAsrConfig.from("http://localhost/asr", "", 16000);
    }
}
