/*
 * Jigasi, the JItsi GAteway to SIP.
 *
 * Copyright @ 2026
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */
package org.jitsi.impl.neomedia.transform.dtls;

import org.bouncycastle.crypto.params.ECPublicKeyParameters;
import org.junit.Test;

import static org.junit.Assert.*;

public class DtlsEcdsaCertificateSupportTest
{
    @Test
    public void seedsDtlsControlWithEcdsaP256Certificate() throws Exception
    {
        CertificateInfo info = DtlsEcdsaCertificateSupport.createEcdsaCertificateInfo();

        assertNotNull(info);
        assertTrue(info.getKeyPair().getPublic() instanceof ECPublicKeyParameters);
        assertEquals("sha-256", info.localFingerprintHashFunction);
        assertTrue(info.localFingerprint.matches(
            "([0-9A-F]{2}:){31}[0-9A-F]{2}"));
    }
}
