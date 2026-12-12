/*
 * Jigasi, the JItsi GAteway to SIP.
 *
 * Copyright @ 2026
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */
package org.jitsi.jigasi;

import org.junit.Test;
import static org.junit.Assert.*;

public class JvbConferenceTest
{
    @Test
    public void testTranscriptionSessionAdvertisesTranscriberFeature()
    {
        assertTrue(JvbConference.shouldAdvertiseTranscriberFeature(
            TranscriptionGatewaySession.class));
    }

    @Test
    public void testSipSessionDoesNotAdvertiseTranscriberFeature()
    {
        assertFalse(JvbConference.shouldAdvertiseTranscriberFeature(
            SipGatewaySession.class));
    }
}
