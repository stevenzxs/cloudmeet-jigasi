/*
 * Jigasi, the JItsi GAteway to SIP.
 *
 * Copyright @ 2026 CloudMeet
 * Licensed under the Apache License, Version 2.0.
 */
package org.jitsi.jigasi;

import net.java.sip.communicator.service.protocol.CallPeer;
import net.java.sip.communicator.service.protocol.ConferenceMember;
import net.java.sip.communicator.service.protocol.ConferenceMemberState;
import org.jitsi.service.neomedia.MediaDirection;
import org.junit.Test;

import java.beans.PropertyChangeListener;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class TranscriptionGatewaySessionTest
{
    @Test
    public void resolvesFullMucJidToResource()
    {
        assertEquals("7fc6a145", TranscriptionGatewaySession
            .getConferenceMemberResourceID(
                memberWithAddress("892780184@muc.meet.jitsi/7fc6a145")));
    }

    @Test
    public void resolvesBareEndpointIdFromModernJicofo()
    {
        assertEquals("7fc6a145", TranscriptionGatewaySession
            .getConferenceMemberResourceID(
                memberWithAddress("7fc6a145")));
    }

    @Test
    public void rejectsRoomAddressWithoutEndpointResource()
    {
        assertNull(TranscriptionGatewaySession
            .getConferenceMemberResourceID(
                memberWithAddress("892780184@muc.meet.jitsi")));
    }

    @Test
    public void rejectsNullMemberAndAddress()
    {
        assertNull(TranscriptionGatewaySession
            .getConferenceMemberResourceID(null));
        assertNull(TranscriptionGatewaySession
            .getConferenceMemberResourceID(memberWithAddress(null)));
    }

    private static ConferenceMember memberWithAddress(String address)
    {
        return new ConferenceMember()
        {
            @Override
            public void addPropertyChangeListener(PropertyChangeListener l)
            {
            }

            @Override
            public String getAddress()
            {
                return address;
            }

            @Override
            public long getAudioSsrc()
            {
                return 0;
            }

            @Override
            public MediaDirection getAudioStatus()
            {
                return null;
            }

            @Override
            public CallPeer getConferenceFocusCallPeer()
            {
                return null;
            }

            @Override
            public String getDisplayName()
            {
                return null;
            }

            @Override
            public ConferenceMemberState getState()
            {
                return null;
            }

            @Override
            public long getVideoSsrc()
            {
                return 0;
            }

            @Override
            public MediaDirection getVideoStatus()
            {
                return null;
            }

            @Override
            public void removePropertyChangeListener(PropertyChangeListener l)
            {
            }
        };
    }
}
