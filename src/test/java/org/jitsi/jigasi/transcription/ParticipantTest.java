package org.jitsi.jigasi.transcription;

import org.junit.Test;

import static org.junit.Assert.assertFalse;

public class ParticipantTest
{
    @Test
    public void participantWithoutChatRoomMemberIsNotRequestingTranscription()
    {
        Participant participant = new Participant(null, "participant-id");

        assertFalse(participant.isRequestingTranscription());
    }
}
