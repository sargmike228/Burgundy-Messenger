package com.burgundy.messenger.model;

import java.util.ArrayList;
import java.util.List;

public final class MessageItem {
    public final long id;
    public final long date;
    public final String text;
    public final String time;
    public final boolean outgoing;
    public final String contentType;
    public final boolean editable;
    public final int fileId;
    public final String fileName;
    public final long fileSize;
    public final String reactionSummary;
    public final String chosenReaction;
    public final String pollQuestion;
    public final List<String> pollOptions;
    public final List<Integer> pollOptionVoteCounts;
    public final List<Boolean> pollChosenOptions;
    public final boolean pollClosed;
    public final boolean pollAllowsMultiple;
    public final boolean pollIsQuiz;
    public final int pollCorrectOptionId;
    public final String deliveryState;
    public final List<TextEntity> textEntities;
    public MessageItem(long id, long date, String text, String time, boolean outgoing, String contentType,
                       int fileId, String fileName, long fileSize) {
        this(id, date, text, time, outgoing, contentType, fileId, fileName, fileSize, "", "");
    }

    public MessageItem(long id, long date, String text, String time, boolean outgoing, String contentType,
                       int fileId, String fileName, long fileSize,
                       String reactionSummary, String chosenReaction) {
        this(id, date, text, time, outgoing, contentType, fileId, fileName, fileSize,
                reactionSummary, chosenReaction, "", new ArrayList<>(), new ArrayList<>(),
                new ArrayList<>(), false, false, false, -1, outgoing ? "sent" : "",
                new ArrayList<>());
    }

    public MessageItem(long id, long date, String text, String time, boolean outgoing, String contentType,
                       int fileId, String fileName, long fileSize, String reactionSummary,
                       String chosenReaction, String pollQuestion, List<String> pollOptions,
                       List<Integer> pollOptionVoteCounts, List<Boolean> pollChosenOptions,
                       boolean pollClosed, boolean pollAllowsMultiple) {
        this(id, date, text, time, outgoing, contentType, fileId, fileName, fileSize,
                reactionSummary, chosenReaction, pollQuestion, pollOptions, pollOptionVoteCounts,
                pollChosenOptions, pollClosed, pollAllowsMultiple, false, -1,
                outgoing ? "sent" : "", new ArrayList<>());
    }

    public MessageItem(long id, long date, String text, String time, boolean outgoing, String contentType,
                       int fileId, String fileName, long fileSize, String reactionSummary,
                       String chosenReaction, String pollQuestion, List<String> pollOptions,
                       List<Integer> pollOptionVoteCounts, List<Boolean> pollChosenOptions,
                       boolean pollClosed, boolean pollAllowsMultiple, String deliveryState) {
        this(id, date, text, time, outgoing, contentType, fileId, fileName, fileSize,
                reactionSummary, chosenReaction, pollQuestion, pollOptions, pollOptionVoteCounts,
                pollChosenOptions, pollClosed, pollAllowsMultiple, false, -1,
                deliveryState, new ArrayList<>());
    }

    public MessageItem(long id, long date, String text, String time, boolean outgoing, String contentType,
                       int fileId, String fileName, long fileSize, String reactionSummary,
                       String chosenReaction, String pollQuestion, List<String> pollOptions,
                       List<Integer> pollOptionVoteCounts, List<Boolean> pollChosenOptions,
                       boolean pollClosed, boolean pollAllowsMultiple, String deliveryState,
                       List<TextEntity> textEntities) {
        this(id, date, text, time, outgoing, contentType, fileId, fileName, fileSize,
                reactionSummary, chosenReaction, pollQuestion, pollOptions, pollOptionVoteCounts,
                pollChosenOptions, pollClosed, pollAllowsMultiple, false, -1,
                deliveryState, textEntities);
    }

    public MessageItem(long id, long date, String text, String time, boolean outgoing, String contentType,
                       int fileId, String fileName, long fileSize, String reactionSummary,
                       String chosenReaction, String pollQuestion, List<String> pollOptions,
                       List<Integer> pollOptionVoteCounts, List<Boolean> pollChosenOptions,
                       boolean pollClosed, boolean pollAllowsMultiple, boolean pollIsQuiz,
                       int pollCorrectOptionId, String deliveryState, List<TextEntity> textEntities) {
        this.id = id;
        this.date = date;
        this.text = text;
        this.time = time;
        this.outgoing = outgoing;
        this.contentType = contentType;
        this.editable = outgoing && "messageText".equals(contentType);
        this.fileId = fileId;
        this.fileName = fileName;
        this.fileSize = fileSize;
        this.reactionSummary = reactionSummary;
        this.chosenReaction = chosenReaction;
        this.pollQuestion = pollQuestion == null ? "" : pollQuestion;
        this.pollOptions = new ArrayList<>(pollOptions);
        this.pollOptionVoteCounts = new ArrayList<>(pollOptionVoteCounts);
        this.pollChosenOptions = new ArrayList<>(pollChosenOptions);
        this.pollClosed = pollClosed;
        this.pollAllowsMultiple = pollAllowsMultiple;
        this.pollIsQuiz = pollIsQuiz;
        this.pollCorrectOptionId = pollCorrectOptionId;
        this.deliveryState = deliveryState == null ? "" : deliveryState;
        this.textEntities = new ArrayList<>(textEntities);
    }
}
