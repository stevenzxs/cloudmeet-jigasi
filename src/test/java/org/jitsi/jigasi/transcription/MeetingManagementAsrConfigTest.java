package org.jitsi.jigasi.transcription;

import org.junit.Test;

import static org.junit.Assert.*;

public class MeetingManagementAsrConfigTest
{
    @Test
    public void insecureTlsIsDisabledUnlessExplicitlyConfigured()
    {
        assertFalse(MeetingManagementAsrConfig.from("wss://asr.example.test/stream", "", 16000).insecureTls);
        assertTrue(MeetingManagementAsrConfig.from("wss://asr.example.test/stream", "", 16000, true).insecureTls);
    }
}
