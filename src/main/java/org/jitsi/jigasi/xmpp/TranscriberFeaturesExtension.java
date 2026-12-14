/*
 * Jigasi, the JItsi GAteway to SIP.
 *
 * Copyright @ 2026
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */
package org.jitsi.jigasi.xmpp;

import org.jitsi.jigasi.JvbConference;
import org.jitsi.xmpp.extensions.AbstractPacketExtension;

/**
 * Packet extension advertising the transcriber capability in MUC join
 * presence:
 * <pre>
 * &lt;features xmlns="jabber:client"&gt;
 *   &lt;feature var="http://jitsi.org/protocol/transcriber"/&gt;
 * &lt;/features&gt;
 * </pre>
 */
public class TranscriberFeaturesExtension
    extends AbstractPacketExtension
{
    /**
     * Jicofo parses the features element in the jabber:client namespace;
     * TranscriptionStatusExtension uses a separate namespace so the legacy
     * namespace-deduplicating presence interceptor keeps both extensions.
     */
    private static final String NAMESPACE = "jabber:client";

    /**
     * Constructs the nested transcriber features extension.
     */
    public TranscriberFeaturesExtension()
    {
        super(NAMESPACE, "features");
        addChildExtension(new FeatureExtension());
    }

    /**
     * Nested feature element carrying the transcriber URI.
     */
    private static final class FeatureExtension
        extends AbstractPacketExtension
    {
        FeatureExtension()
        {
            super(NAMESPACE, "feature");
            setAttribute("var", JvbConference.TRANSCRIBER_FEATURE_NAME);
        }
    }
}
