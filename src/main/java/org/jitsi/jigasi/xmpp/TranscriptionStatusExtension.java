/*
 * Jigasi, the JItsi GAteway to SIP.
 *
 * Copyright @ 2026
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */
package org.jitsi.jigasi.xmpp;

/**
 * Transcription status presence extension using a dedicated namespace
 * ({@code http://jitsi.org/protocol/transcriber}) instead of
 * {@code jabber:client}.
 *
 * <p>The legacy {@code ChatRoomJabberImpl} presence interceptor deduplicates
 * outgoing presence extensions by namespace, which would otherwise drop
 * either {@link TranscriberFeaturesExtension} (required by Jicofo in
 * {@code jabber:client}) or the transcription status. lib-jitsi-meet matches
 * {@code <transcription-status>} by element name and status attribute
 * regardless of namespace.</p>
 */
public class TranscriptionStatusExtension
    extends org.jitsi.xmpp.extensions.jitsimeet.TranscriptionStatusExtension
{
    public static final String NAMESPACE
        = "http://jitsi.org/protocol/transcriber";

    public TranscriptionStatusExtension()
    {
        super();
        setNamespace(NAMESPACE);
    }
}
