/*
 * Jigasi, the JItsi GAteway to SIP.
 *
 * Copyright @ 2026
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */
package org.jitsi.jigasi.xmpp;

import org.jitsi.xmpp.extensions.jitsimeet.TranscriptionStatusExtension;
import org.junit.Test;

import static org.junit.Assert.*;

public class TranscriptionStatusExtensionTest
{
    @Test
    public void serializesUppercaseOnStatusInClientNamespace()
    {
        TranscriptionStatusExtension ext = new TranscriptionStatusExtension();
        ext.setStatus(TranscriptionStatusExtension.Status.ON);

        assertEquals("transcription-status", ext.getElementName());
        assertEquals("jabber:client", ext.getNamespace());
        assertEquals("ON", ext.getAttributeAsString("status"));
        assertEquals(TranscriptionStatusExtension.Status.ON, ext.getStatus());
        assertEquals(
            "<transcription-status xmlns='jabber:client' status='ON'/>",
            ext.toXML());
    }

    @Test
    public void serializesUppercaseOffStatusInClientNamespace()
    {
        TranscriptionStatusExtension ext = new TranscriptionStatusExtension();
        ext.setStatus(TranscriptionStatusExtension.Status.OFF);

        assertEquals("OFF", ext.getAttributeAsString("status"));
        assertEquals(TranscriptionStatusExtension.Status.OFF, ext.getStatus());
        assertEquals(
            "<transcription-status xmlns='jabber:client' status='OFF'/>",
            ext.toXML());
    }
}
