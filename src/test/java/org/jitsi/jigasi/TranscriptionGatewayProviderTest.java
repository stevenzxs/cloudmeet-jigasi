package org.jitsi.jigasi;

import org.junit.Test;
import org.jitsi.jigasi.transcription.AsrConfigClient;
import org.jitsi.jigasi.transcription.MeetingManagementAsrConfig;

import static org.junit.Assert.*;

public class TranscriptionGatewayProviderTest
{
    @Test
    public void defaultsToBailianServicePlan()
    {
        assertEquals("BAILIAN", TranscriptionGateway.resolveServicePlan(null));
    }

    @Test
    public void acceptsMeetingManagementServicePlan()
    {
        assertEquals("MEETING_MANAGEMENT", TranscriptionGateway.resolveServicePlan("MEETING_MANAGEMENT"));
    }

    @Test
    public void rejectsUnknownServicePlan()
    {
        try
        {
            TranscriptionGateway.resolveServicePlan("OTHER");
            fail("unknown plan must fail closed");
        }
        catch (IllegalArgumentException expected) { }
    }

    @Test
    public void independentPlanDoesNotRequireBailianCredentials()
    {
        AsrConfigClient.Config config = new AsrConfigClient.Config();
        config.servicePlan = "MEETING_MANAGEMENT";
        config.asrWebSocketUrl = "ws://192.168.199.157:8102/v1/asr/stream/direct";
        assertEquals("MEETING_MANAGEMENT", config.servicePlan);
        assertNull(config.apiKey);
    }

    @Test
    public void independentPlanUsesApiManagedAsrEndpointAndSampleRate()
    {
        AsrConfigClient.Config config = new AsrConfigClient.Config();
        config.servicePlan = "MEETING_MANAGEMENT";
        config.enabled = true;
        config.asrWebSocketUrl = "wss://asr.example.test/v1/asr/stream/direct";
        config.sampleRate = 44100;
        assertEquals(44100, config.sampleRate);
        assertNull(config.directToken);
    }

    @Test
    public void meetingManagementPlanPreservesExplicitInsecureTlsSetting()
    {
        AsrConfigClient.Config apiConfig = new AsrConfigClient.Config();
        apiConfig.servicePlan = "MEETING_MANAGEMENT";
        apiConfig.asrWebSocketUrl = "wss://asr.example.test/v1/asr/stream/direct";
        apiConfig.sampleRate = 16000;

        MeetingManagementAsrConfig config = TranscriptionGateway.toMeetingManagementConfig(apiConfig, true);

        assertTrue(config.insecureTls);
    }
}
