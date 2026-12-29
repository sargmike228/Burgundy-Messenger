package com.burgundy.messenger.model;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Typed, immutable snapshot of the poll union nested in a TDLib messagePoll content object.
 * Keeps server option indexes intact; callers must never re-sort or flatten poll options.
 */
public final class PollData {
    public final boolean present;
    public final long id;
    public final String question;
    public final List<String> options;
    public final List<Integer> voteCounts;
    public final List<Integer> votePercentages;
    public final List<Boolean> chosenOptions;
    public final List<Boolean> beingChosenOptions;
    public final List<Integer> correctOptionIds;
    public final int totalVoterCount;
    public final boolean anonymous;
    public final boolean closed;
    public final boolean allowsMultiple;
    public final boolean quiz;

    private PollData(boolean present, long id, String question, List<String> options,
                     List<Integer> voteCounts, List<Integer> votePercentages,
                     List<Boolean> chosenOptions, List<Boolean> beingChosenOptions,
                     List<Integer> correctOptionIds, int totalVoterCount, boolean anonymous,
                     boolean closed, boolean allowsMultiple, boolean quiz) {
        this.present = present;
        this.id = id;
        this.question = question == null ? "" : question;
        this.options = immutable(options);
        this.voteCounts = immutable(voteCounts);
        this.votePercentages = immutable(votePercentages);
        this.chosenOptions = immutable(chosenOptions);
        this.beingChosenOptions = immutable(beingChosenOptions);
        this.correctOptionIds = immutable(correctOptionIds);
        this.totalVoterCount = Math.max(0, totalVoterCount);
        this.anonymous = anonymous;
        this.closed = closed;
        this.allowsMultiple = allowsMultiple;
        this.quiz = quiz;
    }

    public static PollData fromContent(JSONObject content) {
        JSONObject poll = content == null ? null : content.optJSONObject("poll");
        if (poll == null) return empty();

        JSONObject formattedQuestion = poll.optJSONObject("question");
        String question = formattedQuestion == null ? "" : formattedQuestion.optString("text");
        List<String> options = new ArrayList<>();
        List<Integer> counts = new ArrayList<>();
        List<Integer> percentages = new ArrayList<>();
        List<Boolean> chosen = new ArrayList<>();
        List<Boolean> beingChosen = new ArrayList<>();
        JSONArray optionArray = poll.optJSONArray("options");
        if (optionArray != null) {
            for (int i = 0; i < optionArray.length(); i++) {
                JSONObject option = optionArray.optJSONObject(i);
                JSONObject formattedOption = option == null ? null : option.optJSONObject("text");
                options.add(formattedOption == null ? "" : formattedOption.optString("text"));
                counts.add(option == null ? 0 : Math.max(0, option.optInt("voter_count")));
                percentages.add(option == null ? 0 : clampPercent(option.optInt("vote_percentage")));
                chosen.add(option != null && option.optBoolean("is_chosen"));
                beingChosen.add(option != null && option.optBoolean("is_being_chosen"));
            }
        }
        JSONObject type = poll.optJSONObject("type");
        boolean allowsMultiple = type != null && type.optBoolean("allow_multiple_answers");
        PollQuizInfo quizInfo = PollQuizInfo.fromPoll(poll);
        return new PollData(true, poll.optLong("id"), question, options, counts, percentages,
                chosen, beingChosen, quizInfo.correctOptionIds,
                poll.optInt("total_voter_count"), poll.optBoolean("is_anonymous", true),
                poll.optBoolean("is_closed"), allowsMultiple, quizInfo.quiz);
    }

    public static PollData empty() {
        return new PollData(false, 0, "", Collections.emptyList(), Collections.emptyList(),
                Collections.emptyList(), Collections.emptyList(), Collections.emptyList(),
                Collections.emptyList(), 0, true, false, false, false);
    }

    private static int clampPercent(int percentage) {
        return Math.max(0, Math.min(100, percentage));
    }

    private static <T> List<T> immutable(List<T> source) {
        return Collections.unmodifiableList(new ArrayList<>(source == null
                ? Collections.emptyList() : source));
    }
}
