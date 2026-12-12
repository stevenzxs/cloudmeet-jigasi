package org.jitsi.jigasi.transcription;

import org.junit.Test;

import org.jivesoftware.smack.packet.Presence;

import static org.junit.Assert.assertFalse;

public class ParticipantTest
{
    @Test
    public void participantWithoutChatRoomMemberIsNotRequestingTranscription()
    {
        Participant participant = new Participant(null, "participant-id");

        assertFalse(participant.isRequestingTranscription());
    }

    @Test
    public void nullPresenceIsNotRequestingTranscription()
    {
        assertFalse(Participant.isRequestingTranscription((Presence) null));
    }
}
