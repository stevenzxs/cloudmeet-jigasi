/*
 * Jigasi, the JItsi GAteway to SIP.
 *
 * Copyright @ 2026
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */
package org.jitsi.jigasi.xmpp;

import org.jitsi.xmpp.extensions.jingle.ContentPacketExtension;
import org.jitsi.xmpp.extensions.jingle.DtlsFingerprintPacketExtension;
import org.jitsi.xmpp.extensions.jingle.IceUdpTransportPacketExtension;
import org.jitsi.xmpp.extensions.jingle.JingleAction;
import org.jitsi.xmpp.extensions.jingle.JingleIQ;
import org.junit.Test;

import static org.junit.Assert.*;

public class DtlsSetupInterceptorTest
{
    @Test
    public void fillsMissingSetupOnSessionAccept()
    {
        JingleIQ iq = new JingleIQ(JingleAction.SESSION_ACCEPT, "sid-1");
        DtlsFingerprintPacketExtension fp = new DtlsFingerprintPacketExtension();
        fp.setHash("sha-1");
        fp.setFingerprint("97:00:1E:8B:35:4F:C5:D4:84:9A:9A:FB:02:3C:B9:B1:26:AD:76:EB");

        IceUdpTransportPacketExtension transport
            = new IceUdpTransportPacketExtension();
        transport.addChildExtension(fp);
        ContentPacketExtension content = new ContentPacketExtension();
        content.addChildExtension(transport);
        iq.addContent(content);

        assertTrue(DtlsSetupInterceptor.ensureDtlsSetup(iq));
        assertEquals("active", fp.getSetup());

        // Idempotent
        assertFalse(DtlsSetupInterceptor.ensureDtlsSetup(iq));
        assertEquals("active", fp.getSetup());
    }

    @Test
    public void preservesExplicitSetupAndIgnoresOtherActions()
    {
        JingleIQ initiate = new JingleIQ(JingleAction.SESSION_INITIATE, "sid-2");
        DtlsFingerprintPacketExtension offerFp = new DtlsFingerprintPacketExtension();
        IceUdpTransportPacketExtension transport
            = new IceUdpTransportPacketExtension();
        transport.addChildExtension(offerFp);
        ContentPacketExtension content = new ContentPacketExtension();
        content.addChildExtension(transport);
        initiate.addContent(content);
        assertFalse(DtlsSetupInterceptor.ensureDtlsSetup(initiate));
        assertNull(offerFp.getSetup());

        JingleIQ accept = new JingleIQ(JingleAction.SESSION_ACCEPT, "sid-3");
        DtlsFingerprintPacketExtension acceptFp = new DtlsFingerprintPacketExtension();
        acceptFp.setSetup("passive");
        transport = new IceUdpTransportPacketExtension();
        transport.addChildExtension(acceptFp);
        content = new ContentPacketExtension();
        content.addChildExtension(transport);
        accept.addContent(content);
        assertFalse(DtlsSetupInterceptor.ensureDtlsSetup(accept));
        assertEquals("passive", acceptFp.getSetup());
    }
}
