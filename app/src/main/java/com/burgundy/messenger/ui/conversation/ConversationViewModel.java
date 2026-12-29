package com.burgundy.messenger.ui.conversation;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.burgundy.messenger.data.repository.MessageRepository;
import com.burgundy.messenger.model.MessageItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;

/**
 * Owns one conversation window across Activity recreation. A state key consists of chat id and
 * forum topic id, so two topics in one supergroup never share a message window or scroll anchor.
 * TDLib remains the source of truth; this class only merges immutable snapshots from updates.
 */
public final class ConversationViewModel extends ViewModel {
    private static final Comparator<MessageItem> MESSAGE_ORDER = (left, right) -> {
        int byDate = Long.compare(left.date, right.date);
        return byDate != 0 ? byDate : Long.compare(left.id, right.id);
    };

    public static final class State {
        public final long chatId;
        public final int forumTopicId;
        public final List<MessageItem> messages;
        public final boolean loadingOlder;
        public final int scrollPosition;
        public final int scrollOffset;

        private State(long chatId, int forumTopicId, List<MessageItem> messages,
                      boolean loadingOlder, int scrollPosition, int scrollOffset) {
            this.chatId = chatId;
            this.forumTopicId = Math.max(0, forumTopicId);
            this.messages = Collections.unmodifiableList(new ArrayList<>(
                    messages == null ? Collections.emptyList() : messages));
            this.loadingOlder = loadingOlder;
            this.scrollPosition = Math.max(-1, scrollPosition);
            this.scrollOffset = scrollOffset;
        }

        private State withMessages(List<MessageItem> next) {
            return new State(chatId, forumTopicId, next, loadingOlder, scrollPosition, scrollOffset);
        }
    }

    private MessageRepository repository;
    private final MutableLiveData<State> state = new MutableLiveData<>(
            new State(0, 0, Collections.emptyList(), false, -1, 0));

    public LiveData<State> state() { return state; }

    /** The repository holds no Activity reference and can safely be reattached after recreation. */
    public void attachRepository(MessageRepository repository) { this.repository = repository; }

    public void openRemoteChat(long chatId, long fromMessageId) {
        openRemoteChat(chatId, snapshot().forumTopicId, fromMessageId);
    }

    public void openRemoteChat(long chatId, int forumTopicId, long fromMessageId) {
        MessageRepository value = repository;
        if (value != null && chatId > 0) {
            value.openChat(chatId, Math.max(0, forumTopicId), Math.max(0, fromMessageId));
        }
    }

    public void closeRemoteChat(long chatId) {
        closeRemoteChat(chatId, snapshot().forumTopicId);
    }

    public void closeRemoteChat(long chatId, int forumTopicId) {
        MessageRepository value = repository;
        if (value != null && chatId > 0) value.closeChat(chatId, Math.max(0, forumTopicId));
    }

    public void requestOlderMessages(long chatId, long fromMessageId) {
        State current = snapshot();
        MessageRepository value = repository;
        if (value != null && chatId > 0 && fromMessageId > 0 && current.chatId == chatId) {
            value.loadOlderMessages(chatId, current.forumTopicId, fromMessageId);
        }
    }

    public void sendText(long chatId, String text, long replyToMessageId) {
        State current = snapshot();
        MessageRepository value = repository;
        if (value != null && chatId > 0 && current.chatId == chatId
                && text != null && !text.trim().isEmpty()) {
            value.sendText(chatId, current.forumTopicId, text, Math.max(0, replyToMessageId));
        }
    }

    public void sendScheduledText(long chatId, String text, long replyToMessageId, long sendDate) {
        State current = snapshot();
        MessageRepository value = repository;
        if (value != null && chatId > 0 && current.chatId == chatId
                && text != null && !text.trim().isEmpty() && sendDate > 0) {
            value.sendScheduledText(chatId, current.forumTopicId, text,
                    Math.max(0, replyToMessageId), sendDate);
        }
    }

    public void updateDraft(long chatId, String text, long replyToMessageId) {
        State current = snapshot();
        MessageRepository value = repository;
        if (value != null && chatId > 0 && current.chatId == chatId && text != null) {
            value.updateDraft(chatId, current.forumTopicId, text, Math.max(0, replyToMessageId));
        }
    }

    public void updateDraft(long chatId, int forumTopicId, String text, long replyToMessageId) {
        MessageRepository value = repository;
        if (value != null && chatId > 0 && text != null) {
            value.updateDraft(chatId, Math.max(0, forumTopicId), text, Math.max(0, replyToMessageId));
        }
    }

    public void clearDraft(long chatId) {
        State current = snapshot();
        MessageRepository value = repository;
        if (value != null && chatId > 0 && current.chatId == chatId) {
            value.clearDraft(chatId, current.forumTopicId);
        }
    }

    public void clearDraft(long chatId, int forumTopicId) {
        MessageRepository value = repository;
        if (value != null && chatId > 0) value.clearDraft(chatId, Math.max(0, forumTopicId));
    }

    public void sendTyping(long chatId) {
        State current = snapshot();
        MessageRepository value = repository;
        if (value != null && chatId > 0 && current.chatId == chatId) {
            value.sendTyping(chatId, current.forumTopicId);
        }
    }

    public void cancelTyping(long chatId) {
        State current = snapshot();
        MessageRepository value = repository;
        if (value != null && chatId > 0 && current.chatId == chatId) {
            value.cancelTyping(chatId, current.forumTopicId);
        }
    }

    public State snapshot() {
        State value = state.getValue();
        return value == null ? new State(0, 0, Collections.emptyList(), false, -1, 0) : value;
    }

    public State openChat(long chatId) { return openChat(chatId, 0); }

    public State openChat(long chatId, int forumTopicId) {
        State current = snapshot();
        int topicId = Math.max(0, forumTopicId);
        if (current.chatId == chatId && current.forumTopicId == topicId) return current;
        return publish(new State(chatId, topicId, Collections.emptyList(), false, -1, 0));
    }

    private boolean matches(State current, long chatId) {
        return chatId > 0 && current.chatId == chatId;
    }

    private static boolean matchesTopic(State current, MessageItem message) {
        // A zero topic id means the aggregate chat history. Forum topic windows are strict.
        return current.forumTopicId == 0 || message.forumTopicId == current.forumTopicId;
    }

    public State mergeLatest(long chatId, List<MessageItem> incoming) {
        State current = snapshot();
        if (!matches(current, chatId) || incoming == null || incoming.isEmpty()) return current;
        LinkedHashMap<Long, MessageItem> merged = new LinkedHashMap<>();
        for (MessageItem message : current.messages) if (message != null) merged.put(message.id, message);
        for (MessageItem message : incoming) {
            if (message != null && matchesTopic(current, message)) merged.put(message.id, message);
        }
        List<MessageItem> next = new ArrayList<>(merged.values());
        next.sort(MESSAGE_ORDER);
        return publish(current.withMessages(next));
    }

    public State prependOlder(long chatId, List<MessageItem> older) {
        State current = snapshot();
        if (!matches(current, chatId) || older == null || older.isEmpty()) return current;
        LinkedHashMap<Long, MessageItem> merged = new LinkedHashMap<>();
        for (MessageItem message : current.messages) if (message != null) merged.put(message.id, message);
        for (MessageItem message : older) {
            if (message != null && matchesTopic(current, message)) merged.put(message.id, message);
        }
        List<MessageItem> next = new ArrayList<>(merged.values());
        next.sort(MESSAGE_ORDER);
        return publish(current.withMessages(next));
    }

    public State upsert(long chatId, MessageItem message) {
        State current = snapshot();
        if (!matches(current, chatId) || message == null || !matchesTopic(current, message)) {
            return current;
        }
        List<MessageItem> next = new ArrayList<>(current.messages);
        boolean replaced = false;
        for (int i = 0; i < next.size(); i++) {
            if (next.get(i).id == message.id) {
                next.set(i, message);
                replaced = true;
                break;
            }
        }
        if (!replaced) next.add(message);
        next.sort(MESSAGE_ORDER);
        return publish(current.withMessages(next));
    }

    /** Update only a message already visible in the loaded window. */
    public State updateExisting(long chatId, MessageItem message) {
        State current = snapshot();
        if (!matches(current, chatId) || message == null || !matchesTopic(current, message)) {
            return current;
        }
        List<MessageItem> next = new ArrayList<>(current.messages);
        for (int i = 0; i < next.size(); i++) {
            if (next.get(i).id == message.id) {
                next.set(i, message);
                return publish(current.withMessages(next));
            }
        }
        return current;
    }

    public State remove(long chatId, List<Long> messageIds) {
        State current = snapshot();
        if (!matches(current, chatId) || messageIds == null || messageIds.isEmpty()) return current;
        Set<Long> deleted = new HashSet<>(messageIds);
        List<MessageItem> next = new ArrayList<>();
        for (MessageItem message : current.messages) {
            if (message != null && !deleted.contains(message.id)) next.add(message);
        }
        return publish(current.withMessages(next));
    }

    public State replaceMessages(long chatId, List<MessageItem> messages) {
        State current = snapshot();
        if (!matches(current, chatId) || messages == null) return current;
        List<MessageItem> next = new ArrayList<>();
        for (MessageItem message : messages) {
            if (message != null && matchesTopic(current, message)) next.add(message);
        }
        next.sort(MESSAGE_ORDER);
        return publish(current.withMessages(next));
    }

    public State setLoadingOlder(long chatId, boolean loading) {
        State current = snapshot();
        if (!matches(current, chatId) || current.loadingOlder == loading) return current;
        return publish(new State(current.chatId, current.forumTopicId, current.messages, loading,
                current.scrollPosition, current.scrollOffset));
    }

    public State saveScrollAnchor(long chatId, int position, int offset) {
        State current = snapshot();
        if (!matches(current, chatId)) return current;
        return publish(new State(current.chatId, current.forumTopicId, current.messages,
                current.loadingOlder, position, offset));
    }

    private State publish(State next) {
        state.setValue(next);
        return next;
    }
}
