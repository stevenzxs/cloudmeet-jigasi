/*
 * Jigasi, the JItsi GAteway to SIP.
 *
 * Copyright @ 2026
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */
package org.jitsi.impl.neomedia.transform.dtls;

import org.bouncycastle.crypto.tls.ProtocolVersion;
import org.bouncycastle.crypto.tls.TlsUtils;
import org.junit.Test;

import static org.junit.Assert.*;

public class TlsClientImplTest
{
    @Test
    public void offersDtls12InsteadOfLegacyDtls10()
    {
        TlsClientImpl client = new TlsClientImpl(null);

        assertEquals(ProtocolVersion.DTLSv12, client.getClientVersion());
        assertEquals(ProtocolVersion.DTLSv10, client.getMinimumVersion());
        assertTrue(TlsUtils.isSignatureAlgorithmsExtensionAllowed(
            client.getClientVersion()));
        assertTrue(client.getCipherSuites().length > 0);
    }
}
