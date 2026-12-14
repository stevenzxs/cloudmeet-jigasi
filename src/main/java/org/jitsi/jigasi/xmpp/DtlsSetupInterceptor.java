/*
 * Jigasi, the JItsi GAteway to SIP.
 *
 * Copyright @ 2026
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */
package org.jitsi.jigasi.xmpp;

import java.util.List;
import org.jitsi.xmpp.extensions.jingle.ContentPacketExtension;
import org.jitsi.xmpp.extensions.jingle.DtlsFingerprintPacketExtension;
import org.jitsi.xmpp.extensions.jingle.IceUdpTransportPacketExtension;
import org.jitsi.xmpp.extensions.jingle.JingleAction;
import org.jitsi.xmpp.extensions.jingle.JingleIQ;
import org.jivesoftware.smack.StanzaListener;
import org.jivesoftware.smack.filter.StanzaFilter;
import org.jivesoftware.smack.packet.ExtensionElement;
import org.jivesoftware.smack.packet.Stanza;

/**
 * Ensures outgoing Jingle {@code session-accept} stanzas carry an explicit
 * DTLS {@code setup} attribute on their fingerprints.
 *
 * <p>The legacy {@code CallPeerMediaHandlerJabberImpl} copies fingerprint hash
 * and value but omits {@code setup} when answering Jingle offers. Modern JVB
 * requires an explicit answerer role ({@code active}) to complete DTLS;
 * without it JVB logs "Starting the DTLS stack before it knows its role" and
 * terminates ICE without forwarding conference audio.</p>
 */
public final class DtlsSetupInterceptor
{
    private static final String SETUP_ACTIVE = "active";

    public static final StanzaFilter FILTER = stanza ->
        stanza instanceof JingleIQ
            && ((JingleIQ) stanza).getAction() == JingleAction.SESSION_ACCEPT;

    public static final StanzaListener LISTENER = stanza ->
        ensureDtlsSetup(stanza);

    private DtlsSetupInterceptor()
    {
    }

    /**
     * Adds {@code setup="active"} to any fingerprint missing a setup value on
     * a Jingle session-accept stanza.
     * @return true if at least one fingerprint was updated
     */
    public static boolean ensureDtlsSetup(Stanza stanza)
    {
        if (!(stanza instanceof JingleIQ)
                || ((JingleIQ) stanza).getAction() != JingleAction.SESSION_ACCEPT)
        {
            return false;
        }

        boolean updated = false;
        for (ContentPacketExtension content : ((JingleIQ) stanza).getContentList())
        {
            IceUdpTransportPacketExtension transport = content.getFirstChildOfType(
                IceUdpTransportPacketExtension.class);
            if (transport == null)
            {
                continue;
            }
            List<? extends ExtensionElement> children = transport.getChildExtensions();
            for (ExtensionElement child : children)
            {
                if (child instanceof DtlsFingerprintPacketExtension)
                {
                    DtlsFingerprintPacketExtension fingerprint
                        = (DtlsFingerprintPacketExtension) child;
                    String setup = fingerprint.getSetup();
                    if (setup == null || setup.trim().isEmpty())
                    {
                        fingerprint.setSetup(SETUP_ACTIVE);
                        updated = true;
                    }
                }
            }
        }
        return updated;
    }
}
