package org.jitsi.jigasi.transcription;

import org.junit.Test;

import static org.junit.Assert.*;

/** Focused configuration and capability tests for the Bailian provider. */
public class BailianStreamingTranscriptionServiceTest
{
    @Test
    public void missingCredentialsFailClosedBeforeSessionCreation()
    {
        BailianStreamingTranscriptionService service
            = new BailianStreamingTranscriptionService(null, null,
                BailianStreamingTranscriptionService.DEFAULT_MODEL);

        assertFalse(service.isConfiguredProperly());
        try
        {
            service.initStreamingSession(null);
            fail("Expected missing Bailian settings to fail closed");
        }
        catch (IllegalStateException expected)
        {
            assertTrue(expected.getMessage().contains("required configuration"));
        }
    }

    @Test
    public void providerSupportsStreamingButNotFragmentTranscription()
    {
        BailianStreamingTranscriptionService service
            = new BailianStreamingTranscriptionService("key", "workspace-123",
                BailianStreamingTranscriptionService.DEFAULT_MODEL);

        assertTrue(service.isConfiguredProperly());
        assertTrue(service.supportsStreamRecognition());
        assertFalse(service.supportsFragmentTranscription());
    }

    @Test(expected = IllegalArgumentException.class)
    public void invalidWorkspaceIdIsRejected()
    {
        new BailianStreamingTranscriptionService("key", "invalid.workspace",
            BailianStreamingTranscriptionService.DEFAULT_MODEL);
    }
}
