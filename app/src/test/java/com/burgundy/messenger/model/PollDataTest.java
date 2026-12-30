package com.burgundy.messenger.model;

import org.json.JSONObject;
import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.*;

public class PollDataTest {
    private JSONObject fixture(String name) throws Exception {
        try (InputStream input = getClass().getResourceAsStream("/tdlib/polls/" + name)) {
            assertNotNull("Missing poll fixture " + name, input);
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[2048];
            int read;
            while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
            return new JSONObject(new String(output.toByteArray(), StandardCharsets.UTF_8));
        }
    }

    @Test public void mapsSingleChoicePollAndServerVote() throws Exception {
        PollData poll = PollData.fromContent(fixture("regular_single_choice.json"));
        assertTrue(poll.present);
        assertEquals(91001L, poll.id);
        assertEquals("Which season?", poll.question);
        assertEquals(2, poll.options.size());
        assertEquals(Integer.valueOf(60), poll.votePercentages.get(1));
        assertEquals(Integer.valueOf(6), poll.voteCounts.get(1));
        assertTrue(poll.chosenOptions.get(0));
        assertTrue(poll.anonymous);
        assertFalse(poll.allowsMultiple);
        assertFalse(poll.quiz);
    }

    @Test public void mapsMultiChoiceAndOptimisticBeingChosenState() throws Exception {
        PollData poll = PollData.fromContent(fixture("regular_multi_pending.json"));
        assertTrue(poll.present);
        assertTrue(poll.allowsMultiple);
        assertFalse(poll.anonymous);
        assertTrue(poll.chosenOptions.get(0));
        assertTrue(poll.beingChosenOptions.get(0));
    }

    @Test public void mapsClosedQuizCorrectAnswers() throws Exception {
        PollData poll = PollData.fromContent(fixture("quiz_closed.json"));
        assertTrue(poll.quiz);
        assertTrue(poll.closed);
        assertEquals(1, poll.correctOptionIds.size());
        assertEquals(Integer.valueOf(1), poll.correctOptionIds.get(0));
    }

    @Test public void absentPollReturnsEmptyValue() throws Exception {
        PollData poll = PollData.fromContent(new JSONObject().put("@type", "messageText"));
        assertFalse(poll.present);
        assertTrue(poll.options.isEmpty());
        assertTrue(poll.anonymous);
    }
}
