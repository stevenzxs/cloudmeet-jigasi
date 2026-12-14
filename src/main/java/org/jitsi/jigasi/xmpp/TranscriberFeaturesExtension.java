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
     * Distinct from TranscriptionStatusExtension's "jabber:client" namespace:
     * the legacy ChatRoomJabberImpl presence interceptor deduplicates presence
     * extensions by namespace and would otherwise drop one of the two.
     */
    private static final String NAMESPACE
        = "http://jitsi.org/protocol/transcriber";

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
