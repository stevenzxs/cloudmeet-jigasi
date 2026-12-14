/*
 * Jigasi, the JItsi GAteway to SIP.
 *
 * Copyright @ 2026
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */
package org.jitsi.jigasi.xmpp;

import org.junit.Test;

import static org.junit.Assert.*;

public class TranscriptionStatusExtensionTest
{
    @Test
    public void serializesUppercaseOnStatusOutsideClientNamespace()
    {
        TranscriptionStatusExtension ext = new TranscriptionStatusExtension();
        ext.setStatus(TranscriptionStatusExtension.Status.ON);

        assertEquals("transcription-status", ext.getElementName());
        assertEquals("http://jitsi.org/protocol/transcriber", ext.getNamespace());
        assertEquals("ON", ext.getAttributeAsString("status"));
        assertEquals(TranscriptionStatusExtension.Status.ON, ext.getStatus());
        assertEquals(
            "<transcription-status xmlns='http://jitsi.org/protocol/transcriber'"
                + " status='ON'/>",
            ext.toXML());
    }

    @Test
    public void serializesUppercaseOffStatusOutsideClientNamespace()
    {
        TranscriptionStatusExtension ext = new TranscriptionStatusExtension();
        ext.setStatus(TranscriptionStatusExtension.Status.OFF);

        assertEquals("OFF", ext.getAttributeAsString("status"));
        assertEquals(TranscriptionStatusExtension.Status.OFF, ext.getStatus());
        assertEquals(
            "<transcription-status xmlns='http://jitsi.org/protocol/transcriber'"
                + " status='OFF'/>",
            ext.toXML());
    }
}
