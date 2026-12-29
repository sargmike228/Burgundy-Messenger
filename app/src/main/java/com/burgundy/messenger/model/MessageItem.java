package com.burgundy.messenger.model;

import java.util.ArrayList;
import java.util.List;

public final class MessageItem {
    public final long id;
    public final long date;
    /** Forum topic identifier; 0 means the ordinary chat history. */
    public int forumTopicId;
    public final String text;
    public final String time;
    public final boolean outgoing;
    public final String contentType;
    public final boolean editable;
    /** Capabilities copied from the authoritative TDLib Message object. */
    public boolean canBeEditedByServer;
    public boolean canBeForwarded;
    public boolean canBeDeletedOnlyForSelf;
    public boolean canBeDeletedForAllUsers;
    public boolean isPinned;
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
    /** Correct option indexes. Quiz messages may have multiple correct answers. */
    public final List<Integer> pollCorrectOptionIds = new ArrayList<>();
    /** Legacy first correct option index, retained for call-site compatibility. */
    public final int pollCorrectOptionId;
    /** Server-reported option percentages and total voter count, when available. */
    public List<Integer> pollVotePercentages = new ArrayList<>();
    /** TDLib optimistic state for options whose setPollAnswer request is in flight. */
    public List<Boolean> pollBeingChosenOptions = new ArrayList<>();
    public int pollTotalVoterCount;
    public boolean pollIsAnonymous = true;
    public final String deliveryState;
    public final List<TextEntity> textEntities;
    /** True when media timestamp entities target media attached to this message (not its reply). */
    public boolean hasTimestampedMedia;
    /** Inline markup is rendered below this exact message; chat-level reply markup is separate. */
    public BotKeyboard botKeyboard = BotKeyboard.empty();
    /** Structured media/service metadata normalized from the original TDLib content object. */
    public MessageContentDescriptor contentDescriptor = MessageContentDescriptor.empty();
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
    /** Returns an otherwise identical immutable snapshot with an updated server delivery state. */
    public MessageItem withDeliveryState(String state) {
        MessageItem copy = new MessageItem(id, date, text, time, outgoing, contentType,
                fileId, fileName, fileSize, reactionSummary, chosenReaction, pollQuestion,
                pollOptions, pollOptionVoteCounts, pollChosenOptions, pollClosed,
                pollAllowsMultiple, pollIsQuiz, pollCorrectOptionId, state, textEntities);
        copy.forumTopicId = forumTopicId;
        copy.botKeyboard = botKeyboard;
        copy.contentDescriptor = contentDescriptor;
        copy.pollCorrectOptionIds.addAll(pollCorrectOptionIds);
        copy.canBeEditedByServer = canBeEditedByServer;
        copy.canBeForwarded = canBeForwarded;
        copy.canBeDeletedOnlyForSelf = canBeDeletedOnlyForSelf;
        copy.canBeDeletedForAllUsers = canBeDeletedForAllUsers;
        copy.isPinned = isPinned;
        copy.pollVotePercentages = new ArrayList<>(pollVotePercentages);
        copy.pollBeingChosenOptions = new ArrayList<>(pollBeingChosenOptions);
        copy.pollTotalVoterCount = pollTotalVoterCount;
        copy.pollIsAnonymous = pollIsAnonymous;
        copy.hasTimestampedMedia = hasTimestampedMedia;
        return copy;
    }

}
