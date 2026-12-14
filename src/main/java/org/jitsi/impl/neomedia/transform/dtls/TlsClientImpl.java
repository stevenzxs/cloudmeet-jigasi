/*
 * Jigasi, the JItsi GAteway to SIP.
 *
 * Copyright @ 2016-2026
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */
package org.jitsi.impl.neomedia.transform.dtls;

import java.io.IOException;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.Vector;
import org.bouncycastle.crypto.tls.Certificate;
import org.bouncycastle.crypto.tls.CertificateRequest;
import org.bouncycastle.crypto.tls.DefaultTlsClient;
import org.bouncycastle.crypto.tls.DefaultTlsSignerCredentials;
import org.bouncycastle.crypto.tls.HashAlgorithm;
import org.bouncycastle.crypto.tls.ProtocolVersion;
import org.bouncycastle.crypto.tls.SignatureAlgorithm;
import org.bouncycastle.crypto.tls.SignatureAndHashAlgorithm;
import org.bouncycastle.crypto.tls.TlsAuthentication;
import org.bouncycastle.crypto.tls.TlsClientContext;
import org.bouncycastle.crypto.tls.TlsCredentials;
import org.bouncycastle.crypto.tls.TlsECCUtils;
import org.bouncycastle.crypto.tls.TlsFatalAlert;
import org.bouncycastle.crypto.tls.TlsSRTPUtils;
import org.bouncycastle.crypto.tls.TlsUtils;
import org.bouncycastle.crypto.tls.UseSRTPData;
import org.jitsi.utils.logging.Logger;

/**
 * DTLS 1.2 capable replacement for the pinned 2019 libjitsi TlsClientImpl.
 *
 * <p>The pinned libjitsi hardcodes ProtocolVersion.DTLSv10 in
 * getClientVersion(), which modern JVB rejects with a fatal protocol_version
 * (70) alert. Because jigasi.jar precedes lib/*.jar on the classpath, this
 * class in the same package takes precedence without changing dependencies.
 * All SRTP negotiation, certificate verification and error handling mirror
 * the pinned implementation.</p>
 */
public class TlsClientImpl
    extends DefaultTlsClient
{
    private static final Logger logger = Logger.getLogger(TlsClientImpl.class);

    private final TlsAuthentication authentication
        = new TlsAuthenticationImpl();

    private int chosenProtectionProfile;

    private final byte[] mki = TlsUtils.EMPTY_BYTES;

    private final DtlsPacketTransformer packetTransformer;

    public TlsClientImpl(DtlsPacketTransformer packetTransformer)
    {
        super();
        this.packetTransformer = packetTransformer;
    }

    @Override
    public synchronized TlsAuthentication getAuthentication() throws IOException
    {
        return authentication;
    }

    int getChosenProtectionProfile()
    {
        return chosenProtectionProfile;
    }

    @Override
    public int[] getCipherSuites()
    {
        return new int[] {
            49195, 49187, 49161, 49199, 49191, 49171,
            162, 64, 50, 158, 103, 51
        };
    }

    @Override
    @SuppressWarnings("rawtypes")
    public Hashtable getClientExtensions() throws IOException
    {
        Hashtable extensions = super.getClientExtensions();

        // DTLS 1.2 requires the signature_algorithms extension when using
        // SHA-256+ signatures; BC 1.54's DefaultTlsClient does not add it.
        if (TlsUtils.isSignatureAlgorithmsExtensionAllowed(
                ProtocolVersion.DTLSv12)
                && (extensions == null
                    || TlsUtils.getSignatureAlgorithmsExtension(extensions) == null))
        {
            if (extensions == null)
            {
                extensions = new Hashtable();
            }
            Vector sigAlgs = new Vector();
            sigAlgs.addElement(new SignatureAndHashAlgorithm(
                HashAlgorithm.sha256, SignatureAlgorithm.rsa));
            sigAlgs.addElement(new SignatureAndHashAlgorithm(
                HashAlgorithm.sha1, SignatureAlgorithm.rsa));
            sigAlgs.addElement(new SignatureAndHashAlgorithm(
                HashAlgorithm.sha256, SignatureAlgorithm.ecdsa));
            sigAlgs.addElement(new SignatureAndHashAlgorithm(
                HashAlgorithm.sha1, SignatureAlgorithm.ecdsa));
            TlsUtils.addSignatureAlgorithmsExtension(extensions, sigAlgs);
        }

        if (extensions == null)
        {
            extensions = new Hashtable();
        }

        // BC 1.54 advertises [uncompressed, prime-compressed, char2-compressed]
        // even for prime curves only; modern BouncyCastle rejects char2 point
        // formats without binary curves with illegal_parameter(47).
        TlsECCUtils.addSupportedPointFormatsExtension(
            extensions, new short[] { 0 });

        if (!isSrtpDisabled()
                && TlsSRTPUtils.getUseSRTPExtension(extensions) == null)
        {
            TlsSRTPUtils.addUseSRTPExtension(
                extensions,
                new UseSRTPData(DtlsControlImpl.SRTP_PROTECTION_PROFILES, mki));
        }
        return extensions;
    }

    @Override
    public ProtocolVersion getClientVersion()
    {
        return ProtocolVersion.DTLSv12;
    }

    org.bouncycastle.crypto.tls.TlsContext getContext()
    {
        return context;
    }

    private DtlsControlImpl getDtlsControl()
    {
        return packetTransformer.getDtlsControl();
    }

    @Override
    public ProtocolVersion getMinimumVersion()
    {
        return ProtocolVersion.DTLSv10;
    }

    private Properties getProperties()
    {
        return packetTransformer.getProperties();
    }

    @Override
    public void init(TlsClientContext context)
    {
        super.init(context);
    }

    private boolean isSrtpDisabled()
    {
        return getProperties().isSrtpDisabled();
    }

    @Override
    public void notifyAlertRaised(short alertLevel, short alertDescription,
                                  String message, Throwable cause)
    {
        packetTransformer.notifyAlertRaised(
            this, alertLevel, alertDescription, message, cause);
    }

    @Override
    @SuppressWarnings("rawtypes")
    public void processServerExtensions(Hashtable serverExtensions)
        throws IOException
    {
        if (isSrtpDisabled())
        {
            super.processServerExtensions(serverExtensions);
            return;
        }

        UseSRTPData useSRTPData
            = TlsSRTPUtils.getUseSRTPExtension(serverExtensions);
        if (useSRTPData == null)
        {
            IOException ioe = new IOException(
                "DTLS extended server hello does not include the use_srtp extension!");
            logger.error(ioe.getMessage(), ioe);
            throw ioe;
        }

        int chosenProfile;
        int[] protectionProfiles = useSRTPData.getProtectionProfiles();
        if (protectionProfiles.length == 1)
        {
            chosenProfile = DtlsControlImpl.chooseSRTPProtectionProfile(
                new int[] { protectionProfiles[0] });
        }
        else
        {
            chosenProfile = 0;
        }
        if (chosenProfile == 0)
        {
            TlsFatalAlert fatalAlert = new TlsFatalAlert((short) 47);
            logger.error("No chosen SRTP protection profile!", fatalAlert);
            throw fatalAlert;
        }

        byte[] serverMki = useSRTPData.getMki();
        if (Arrays.equals(serverMki, mki))
        {
            super.processServerExtensions(serverExtensions);
            this.chosenProtectionProfile = chosenProfile;
        }
        else
        {
            TlsFatalAlert fatalAlert = new TlsFatalAlert((short) 47);
            logger.error("Server's MKI does not match the one offered by this client!",
                fatalAlert);
            throw fatalAlert;
        }
    }

    private final class TlsAuthenticationImpl implements TlsAuthentication
    {
        private TlsCredentials clientCredentials;

        @Override
        public TlsCredentials getClientCredentials(CertificateRequest certificateRequest)
            throws IOException
        {
            if (clientCredentials == null)
            {
                CertificateInfo certificateInfo
                    = getDtlsControl().getCertificateInfo();
                boolean isEc = certificateInfo.getKeyPair().getPrivate()
                    instanceof org.bouncycastle.crypto.params.ECPrivateKeyParameters;
                clientCredentials = new DefaultTlsSignerCredentials(
                    context,
                    certificateInfo.getCertificate(),
                    certificateInfo.getKeyPair().getPrivate(),
                    new SignatureAndHashAlgorithm(
                        HashAlgorithm.sha256,
                        isEc ? SignatureAlgorithm.ecdsa : SignatureAlgorithm.rsa));
            }
            return clientCredentials;
        }

        @Override
        public void notifyServerCertificate(Certificate serverCertificate)
            throws IOException
        {
            try
            {
                getDtlsControl().verifyAndValidateCertificate(serverCertificate);
            }
            catch (Exception e)
            {
                logger.error("Failed to verify and/or validate server certificate!", e);
                if (e instanceof IOException)
                {
                    throw (IOException) e;
                }
                throw new IOException(e);
            }
        }
    }
}
