package org.jitsi.jigasi.transcription;

import org.junit.Test;

import java.util.UUID;

import static org.junit.Assert.*;

/** Verifies Jitsi message ID continuity across an utterance's partials and final result. */
public class MeetingAsrMessageIdsTest
{
    @Test
    public void partialsAndFinalOfSameUtteranceShareMessageId()
    {
        MeetingAsrMessageIds ids = new MeetingAsrMessageIds();

        UUID first = ids.forResult(true);
        UUID second = ids.forResult(true);
        UUID third = ids.forResult(true);
        UUID completed = ids.forResult(false);

        assertEquals(first, second);
        assertEquals(second, third);
        assertEquals(third, completed);
    }

    @Test
    public void nextUtteranceGetsNewMessageId()
    {
        MeetingAsrMessageIds ids = new MeetingAsrMessageIds();

        UUID first = ids.forResult(true);
        assertEquals(first, ids.forResult(false));

        UUID second = ids.forResult(true);
        assertNotEquals(first, second);
        assertEquals(second, ids.forResult(false));
    }

    @Test
    public void finalWithoutPriorPartialGetsUniqueMessageId()
    {
        MeetingAsrMessageIds ids = new MeetingAsrMessageIds();

        UUID first = ids.forResult(false);
        UUID second = ids.forResult(false);

        assertNotNull(first);
        assertNotNull(second);
        assertNotEquals(first, second);
    }
}
