/*
 * Jigasi, the JItsi GAteway to SIP.
 *
 * Copyright @ 2026
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */
package org.jitsi.jigasi.xmpp;

import java.io.StringReader;
import java.util.List;
import javax.xml.parsers.DocumentBuilderFactory;
import org.jitsi.jigasi.JvbConference;
import org.jivesoftware.smack.packet.ExtensionElement;
import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;

import static org.junit.Assert.*;

public class TranscriberFeaturesExtensionTest
{
    @Test
    public void serializesTranscriberFeaturesInClientNamespace() throws Exception
    {
        TranscriberFeaturesExtension extension
            = new TranscriberFeaturesExtension();

        assertEquals("features", extension.getElementName());
        assertEquals("http://jitsi.org/protocol/transcriber",
            extension.getNamespace());

        List<? extends ExtensionElement> children
            = extension.getChildExtensions();
        assertNotNull(children);
        assertEquals(1, children.size());
        assertEquals("feature", children.get(0).getElementName());
        assertEquals("http://jitsi.org/protocol/transcriber",
            children.get(0).getNamespace());
        assertEquals(JvbConference.TRANSCRIBER_FEATURE_NAME,
            ((org.jitsi.xmpp.extensions.AbstractPacketExtension)
                children.get(0)).getAttributeAsString("var"));

        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        Document doc = factory.newDocumentBuilder().parse(
            new InputSource(new StringReader(extension.toXML())));

        Element root = doc.getDocumentElement();
        assertEquals("features", root.getTagName());
        assertEquals("http://jitsi.org/protocol/transcriber",
            root.getNamespaceURI());
        assertEquals(1, root.getElementsByTagNameNS(
            "http://jitsi.org/protocol/transcriber", "feature").getLength());

        Element child = (Element) root.getElementsByTagNameNS(
            "http://jitsi.org/protocol/transcriber", "feature").item(0);
        assertEquals("feature", child.getTagName());
        assertEquals(JvbConference.TRANSCRIBER_FEATURE_NAME,
            child.getAttribute("var"));
        assertEquals(0, child.getChildNodes().getLength());
    }
}
