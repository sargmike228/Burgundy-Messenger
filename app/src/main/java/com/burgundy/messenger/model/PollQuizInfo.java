package com.burgundy.messenger.model;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Normalizes quiz metadata from the TDLib Poll.type union. */
public final class PollQuizInfo {
    public final boolean quiz;
    public final List<Integer> correctOptionIds;

    private PollQuizInfo(boolean quiz, List<Integer> correctOptionIds) {
        this.quiz = quiz;
        this.correctOptionIds = Collections.unmodifiableList(new ArrayList<>(correctOptionIds));
    }

    public static PollQuizInfo fromPoll(JSONObject poll) {
        JSONObject type = poll == null ? null : poll.optJSONObject("type");
        if (type == null || !"pollTypeQuiz".equals(type.optString("@type"))) {
            return new PollQuizInfo(false, Collections.emptyList());
        }
        List<Integer> ids = new ArrayList<>();
        JSONArray values = type.optJSONArray("correct_option_ids");
        if (values != null) {
            for (int i = 0; i < values.length(); i++) {
                int value = values.optInt(i, -1);
                if (value >= 0 && !ids.contains(value)) ids.add(value);
            }
        }
        // Compatibility with TDLib schemas that exposed a single correct_option_id.
        if (ids.isEmpty() && type.has("correct_option_id")) {
            int legacy = type.optInt("correct_option_id", -1);
            if (legacy >= 0) ids.add(legacy);
        }
        Collections.sort(ids);
        return new PollQuizInfo(true, ids);
    }
}
