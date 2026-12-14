/*
 * Jigasi, the JItsi GAteway to SIP.
 *
 * Copyright @ 2026
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */
package org.jitsi.impl.neomedia.transform.dtls;

import java.lang.reflect.Field;
import java.math.BigInteger;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.spec.ECGenParameterSpec;
import java.util.Date;
import javax.security.auth.x500.X500Principal;
import org.bouncycastle.crypto.AsymmetricCipherKeyPair;
import org.bouncycastle.crypto.util.PrivateKeyFactory;
import org.bouncycastle.crypto.util.PublicKeyFactory;
import org.bouncycastle.x509.X509V3CertificateGenerator;

/**
 * Seeds {@link DtlsControlImpl}'s certificate cache with an ECDSA P-256
 * certificate for transcription sessions.
 *
 * <p>Modern JVB's DTLS CertificateRequest only accepts ECDSA signatures
 * (SHA256withECDSA) and rejects RSA CertificateVerify with
 * illegal_parameter(47). Seeding the shared cache ensures both the XMPP
 * DTLS fingerprint and the TLS Certificate/CertificateVerify use the same
 * ECDSA certificate.</p>
 */
public final class DtlsEcdsaCertificateSupport
{
    private static final char[] HEX = "0123456789ABCDEF".toCharArray();

    private DtlsEcdsaCertificateSupport()
    {
    }

    /**
     * Installs an ECDSA P-256 certificate into DtlsControlImpl's static cache.
     * Existing instances created before this call are unaffected.
     */
    public static synchronized void installEcdsaCertificateCache()
    {
        try
        {
            CertificateInfo info = createEcdsaCertificateInfo();
            Field cacheField = DtlsControlImpl.class.getDeclaredField("certificateInfoCache");
            cacheField.setAccessible(true);
            cacheField.set(null, info);
        }
        catch (Exception e)
        {
            throw new IllegalStateException("Failed to install ECDSA DTLS certificate", e);
        }
    }

    static CertificateInfo createEcdsaCertificateInfo()
    {
        try
        {
            KeyPairGenerator kpg = KeyPairGenerator.getInstance("EC");
            kpg.initialize(new ECGenParameterSpec("secp256r1"));
            KeyPair jcaPair = kpg.generateKeyPair();

            AsymmetricCipherKeyPair bcPair = new AsymmetricCipherKeyPair(
                PublicKeyFactory.createKey(jcaPair.getPublic().getEncoded()),
                PrivateKeyFactory.createKey(jcaPair.getPrivate().getEncoded()));

            X509V3CertificateGenerator generator = new X509V3CertificateGenerator();
            X500Principal dn = new X500Principal("CN=libjitsi-transcriber");
            generator.setIssuerDN(dn);
            generator.setSubjectDN(dn);
            generator.setSerialNumber(BigInteger.valueOf(System.currentTimeMillis()));
            generator.setNotBefore(new Date(System.currentTimeMillis() - 86400000L));
            generator.setNotAfter(new Date(System.currentTimeMillis() + 86400000L));
            generator.setPublicKey(jcaPair.getPublic());
            generator.setSignatureAlgorithm("SHA256withECDSA");

            byte[] der = generator.generate(
                jcaPair.getPrivate(), new SecureRandom()).getEncoded();
            org.bouncycastle.asn1.x509.Certificate x509
                = org.bouncycastle.asn1.x509.Certificate.getInstance(der);

            byte[] digest = MessageDigest.getInstance("SHA-256").digest(der);
            StringBuilder fp = new StringBuilder(digest.length * 3 - 1);
            for (int i = 0; i < digest.length; i++)
            {
                if (i > 0)
                {
                    fp.append(':');
                }
                fp.append(HEX[(digest[i] >> 4) & 0xF])
                  .append(HEX[digest[i] & 0xF]);
            }

            return new CertificateInfo(
                bcPair,
                new org.bouncycastle.crypto.tls.Certificate(
                    new org.bouncycastle.asn1.x509.Certificate[] { x509 }),
                "sha-256",
                fp.toString(),
                System.currentTimeMillis());
        }
        catch (Exception e)
        {
            throw new IllegalStateException("Failed to generate ECDSA DTLS certificate", e);
        }
    }
}
