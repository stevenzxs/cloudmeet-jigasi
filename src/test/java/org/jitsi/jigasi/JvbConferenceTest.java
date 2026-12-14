/*
 * Jigasi, the JItsi GAteway to SIP.
 *
 * Copyright @ 2026
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */
package org.jitsi.jigasi;

import org.jitsi.jigasi.xmpp.TranscriberFeaturesExtension;
import org.jitsi.xmpp.extensions.jitsimeet.TranscriptionStatusExtension;
import org.jivesoftware.smack.packet.Presence;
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

    @Test
    public void testTranscriptionSessionProvidesTranscriberPresenceExtension()
    {
        TranscriberFeaturesExtension ext
            = JvbConference.getTranscriberPresenceExtension(
                TranscriptionGatewaySession.class);

        assertNotNull(ext);

        Presence presence = new Presence(Presence.Type.available);
        presence.addExtension(ext);
        String xml = presence.toXML().toString();
        org.w3c.dom.Document doc = parseXml(xml);
        org.w3c.dom.NodeList features = doc.getElementsByTagNameNS(
            "http://jitsi.org/protocol/transcriber", "features");
        assertEquals(1, features.getLength());
        org.w3c.dom.Element feature = (org.w3c.dom.Element)
            doc.getElementsByTagNameNS(
                "http://jitsi.org/protocol/transcriber", "feature").item(0);
        assertNotNull(feature);
        assertEquals(JvbConference.TRANSCRIBER_FEATURE_NAME,
            feature.getAttribute("var"));
    }

    private static org.w3c.dom.Document parseXml(String xml)
    {
        try
        {
            javax.xml.parsers.DocumentBuilderFactory factory
                = javax.xml.parsers.DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            return factory.newDocumentBuilder().parse(
                new org.xml.sax.InputSource(new java.io.StringReader(xml)));
        }
        catch (Exception e)
        {
            throw new AssertionError("Invalid XML: " + xml, e);
        }
    }

    @Test
    public void testSipSessionProvidesNoTranscriberPresenceExtension()
    {
        assertNull(JvbConference.getTranscriberPresenceExtension(
            SipGatewaySession.class));
    }

    @Test
    public void testOnlyTranscriptionSessionProvidesInitialPresenceExtensions()
    {
        java.util.List<org.jivesoftware.smack.packet.ExtensionElement> transcriberExts
            = JvbConference.getTranscriberInitialPresenceExtensions(
                TranscriptionGatewaySession.class);

        assertEquals(2, transcriberExts.size());
        assertTrue(transcriberExts.get(0) instanceof TranscriberFeaturesExtension);
        assertTrue(transcriberExts.get(1) instanceof TranscriptionStatusExtension);
        assertEquals(TranscriptionStatusExtension.Status.ON,
            ((TranscriptionStatusExtension) transcriberExts.get(1)).getStatus());
        // Legacy ChatRoomJabberImpl presence interceptor deduplicates extensions
        // by namespace; distinct namespaces are required so neither is dropped.
        assertNotEquals(transcriberExts.get(0).getNamespace(),
            transcriberExts.get(1).getNamespace());

        assertTrue(JvbConference.getTranscriberInitialPresenceExtensions(
            SipGatewaySession.class).isEmpty());
    }
}
