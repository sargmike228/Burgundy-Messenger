package com.burgundy.messenger.ui.conversation;

import com.burgundy.messenger.model.MessageItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Pure, testable poll presentation state derived from the latest TDLib message snapshot.
 * Option indexes are TDLib's documented zero-based indexes used by setPollAnswer.
 */
public final class PollPresentation {
    public static final class Option {
        public final int index;
        public final String text;
        public final int voteCount;
        public final int percentage;
        public final boolean chosen;
        public final boolean pending;
        public final boolean correct;
        public final boolean beingChosen;

        private Option(int index, String text, int voteCount, int percentage,
                       boolean chosen, boolean pending, boolean correct, boolean beingChosen) {
            this.index = index;
            this.text = text == null ? "" : text;
            this.voteCount = Math.max(0, voteCount);
            this.percentage = Math.max(0, Math.min(100, percentage));
            this.chosen = chosen;
            this.pending = pending;
            this.correct = correct;
            this.beingChosen = beingChosen;
        }
    }

    public final String metadata;
    public final int totalVoters;
    public final boolean showResults;
    public final boolean multipleChoice;
    public final boolean closed;
    public final boolean quiz;
    public final boolean canVote;
    public final boolean canStop;
    public final boolean hasPendingSelection;
    public final boolean hasPendingChanges;
    public final List<Option> options;

    private PollPresentation(String metadata, int totalVoters, boolean showResults,
                             boolean multipleChoice, boolean closed, boolean quiz,
                             boolean canVote, boolean canStop, boolean hasPendingSelection,
                             boolean hasPendingChanges, List<Option> options) {
        this.metadata = metadata;
        this.totalVoters = totalVoters;
        this.showResults = showResults;
        this.multipleChoice = multipleChoice;
        this.closed = closed;
        this.quiz = quiz;
        this.canVote = canVote;
        this.canStop = canStop;
        this.hasPendingSelection = hasPendingSelection;
        this.hasPendingChanges = hasPendingChanges;
        this.options = Collections.unmodifiableList(new ArrayList<>(options));
    }

    /** Keeps the server's currently selected options when a user changes a multi-answer poll. */
    public static Set<Integer> initialSelection(MessageItem item) {
        Set<Integer> result = new HashSet<>();
        if (item == null) return result;
        for (int i = 0; i < item.pollChosenOptions.size(); i++) {
            if (Boolean.TRUE.equals(item.pollChosenOptions.get(i))) result.add(i);
        }
        return result;
    }

    public static PollPresentation from(MessageItem item, Set<Integer> pendingSelection) {
        if (item == null) {
            return new PollPresentation("Опрос", 0, false, false, true,
                    false, false, false, false, false, Collections.emptyList());
        }
        Set<Integer> pending = pendingSelection == null
                ? Collections.emptySet() : new HashSet<>(pendingSelection);
        Set<Integer> serverSelection = initialSelection(item);
        boolean pendingChanges = !pending.equals(serverSelection);
        boolean chosenByUser = false;
        int summedVotes = 0;
        boolean hasVisibleResult = false;
        for (int i = 0; i < item.pollOptions.size(); i++) {
            if (i < item.pollChosenOptions.size() && Boolean.TRUE.equals(item.pollChosenOptions.get(i))) {
                chosenByUser = true;
            }
            int votes = i < item.pollOptionVoteCounts.size()
                    ? Math.max(0, item.pollOptionVoteCounts.get(i)) : 0;
            summedVotes += votes;
            int percentage = i < item.pollVotePercentages.size()
                    ? clampPercent(item.pollVotePercentages.get(i)) : -1;
            if (percentage > 0 || votes > 0) hasVisibleResult = true;
        }
        int total = Math.max(0, item.pollTotalVoterCount);
        if (total == 0) total = summedVotes;
        boolean results = item.pollClosed || chosenByUser || hasVisibleResult;
        boolean multi = item.pollAllowsMultiple && !item.pollIsQuiz;
        boolean canVote = !item.pollClosed && !(item.pollIsQuiz && chosenByUser);
        String type = item.pollIsQuiz ? "Викторина"
                : multi ? "Можно выбрать несколько ответов" : "Опрос";
        String privacy = item.pollIsAnonymous ? "Анонимный" : "Публичный";
        List<Option> options = new ArrayList<>();
        boolean pendingExists = false;
        for (int i = 0; i < item.pollOptions.size(); i++) {
            boolean chosen = i < item.pollChosenOptions.size()
                    && Boolean.TRUE.equals(item.pollChosenOptions.get(i));
            boolean draft = pending.contains(i);
            int votes = i < item.pollOptionVoteCounts.size()
                    ? Math.max(0, item.pollOptionVoteCounts.get(i)) : 0;
            int percentage;
            if (i < item.pollVotePercentages.size()) {
                percentage = clampPercent(item.pollVotePercentages.get(i));
            } else {
                percentage = summedVotes == 0 ? 0 : clampPercent(Math.round(votes * 100f / summedVotes));
            }
            boolean correct = item.pollIsQuiz && item.pollClosed
                    && (item.pollCorrectOptionIds.contains(i) || item.pollCorrectOptionId == i);
            boolean beingChosen = i < item.pollBeingChosenOptions.size()
                    && Boolean.TRUE.equals(item.pollBeingChosenOptions.get(i));
            options.add(new Option(i, item.pollOptions.get(i), votes, percentage, chosen, draft,
                    correct, beingChosen));
            pendingExists |= draft;
        }
        String voters = formatVoterCount(total);
        String metadata = type + " · " + privacy + " · " + voters
                + (item.pollClosed ? " · Завершён" : "");
        return new PollPresentation(metadata, total, results, multi, item.pollClosed,
                item.pollIsQuiz, canVote, !item.pollClosed,
                pendingExists, pendingChanges, options);
    }

    private static String formatVoterCount(int count) {
        int mod100 = count % 100;
        int mod10 = count % 10;
        String noun = mod100 >= 11 && mod100 <= 14 ? "голосов"
                : mod10 == 1 ? "голос" : mod10 >= 2 && mod10 <= 4 ? "голоса" : "голосов";
        return count + " " + noun;
    }

    private static int clampPercent(int value) {
        return Math.max(0, Math.min(100, value));
    }
}
