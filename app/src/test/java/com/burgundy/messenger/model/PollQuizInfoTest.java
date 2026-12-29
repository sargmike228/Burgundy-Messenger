package com.burgundy.messenger.model;

import org.json.JSONObject;
import org.junit.Test;

import static org.junit.Assert.*;

public class PollQuizInfoTest {
    @Test public void parsesMultipleCorrectOptionIdsFromPinnedTdlibSchema() throws Exception {
        PollQuizInfo info = PollQuizInfo.fromPoll(new JSONObject(
                "{\"type\":{\"@type\":\"pollTypeQuiz\",\"correct_option_ids\":[0,2,3]}}"));
        assertTrue(info.quiz);
        assertEquals(3, info.correctOptionIds.size());
        assertEquals(Integer.valueOf(0), info.correctOptionIds.get(0));
        assertEquals(Integer.valueOf(2), info.correctOptionIds.get(1));
        assertEquals(Integer.valueOf(3), info.correctOptionIds.get(2));
    }

    @Test public void removesDuplicateAndInvalidOptionIds() throws Exception {
        PollQuizInfo info = PollQuizInfo.fromPoll(new JSONObject(
                "{\"type\":{\"@type\":\"pollTypeQuiz\",\"correct_option_ids\":[2,-1,2,0]}}"));
        assertEquals(2, info.correctOptionIds.size());
        assertEquals(Integer.valueOf(0), info.correctOptionIds.get(0));
        assertEquals(Integer.valueOf(2), info.correctOptionIds.get(1));
    }

    @Test public void supportsLegacySingleCorrectOptionField() throws Exception {
        PollQuizInfo info = PollQuizInfo.fromPoll(new JSONObject(
                "{\"type\":{\"@type\":\"pollTypeQuiz\",\"correct_option_id\":1}}"));
        assertTrue(info.quiz);
        assertEquals(1, info.correctOptionIds.size());
        assertEquals(Integer.valueOf(1), info.correctOptionIds.get(0));
    }

    @Test public void regularPollHasNoCorrectOptionIndexes() throws Exception {
        PollQuizInfo info = PollQuizInfo.fromPoll(new JSONObject(
                "{\"type\":{\"@type\":\"pollTypeRegular\"}}"));
        assertFalse(info.quiz);
        assertTrue(info.correctOptionIds.isEmpty());
    }
}
