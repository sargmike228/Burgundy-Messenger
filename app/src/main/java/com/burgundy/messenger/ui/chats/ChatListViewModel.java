package com.burgundy.messenger.ui.chats;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.burgundy.messenger.data.repository.ChatListRepository;
import com.burgundy.messenger.model.ChatItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;

/**
 * Owns chat-list snapshots and local view filters across Activity recreation.
 * TDLib remains the source of truth for membership and ordering within each list.
 */
public final class ChatListViewModel extends ViewModel {
    public static final class State {
        public final List<ChatItem> allChats;
        public final List<ChatItem> visibleChats;
        public final int selectedFilter;
        public final int activeFolderId;
        public final String query;

        private State(List<ChatItem> allChats, List<ChatItem> visibleChats,
                      int selectedFilter, int activeFolderId, String query) {
            this.allChats = immutable(allChats);
            this.visibleChats = immutable(visibleChats);
            this.selectedFilter = selectedFilter;
            this.activeFolderId = activeFolderId;
            this.query = query == null ? "" : query;
        }

        private static List<ChatItem> immutable(List<ChatItem> source) {
            return Collections.unmodifiableList(new ArrayList<>(
                    source == null ? Collections.emptyList() : source));
        }
    }

    private ChatListRepository repository;
    private final MutableLiveData<State> state = new MutableLiveData<>(
            new State(Collections.emptyList(), Collections.emptyList(), 0, -1, ""));

    public LiveData<State> state() { return state; }

    public void attachRepository(ChatListRepository repository) { this.repository = repository; }

    public State snapshot() {
        State value = state.getValue();
        return value == null
                ? new State(Collections.emptyList(), Collections.emptyList(), 0, -1, "") : value;
    }

    /** Merges duplicate chat ids while preserving the authoritative input list order. */
    public State updateChats(List<ChatItem> chats) {
        LinkedHashMap<Long, ChatItem> unique = new LinkedHashMap<>();
        if (chats != null) {
            for (ChatItem chat : chats) if (chat != null) unique.put(chat.id, chat);
        }
        State old = snapshot();
        return publish(new State(new ArrayList<>(unique.values()),
                filter(new ArrayList<>(unique.values()), old.selectedFilter, old.activeFolderId, old.query),
                old.selectedFilter, old.activeFolderId, old.query));
    }

    public State setFilter(int filter, int folderId) {
        int safeFilter = Math.max(0, filter);
        int safeFolderId = safeFilter >= 100 ? Math.max(0, folderId) : -1;
        State old = snapshot();
        State next = new State(old.allChats,
                filter(old.allChats, safeFilter, safeFolderId, old.query),
                safeFilter, safeFolderId, old.query);
        publish(next);
        return next;
    }

    public State setQuery(String query) {
        State old = snapshot();
        String normalized = query == null ? "" : query.trim();
        return publish(new State(old.allChats,
                filter(old.allChats, old.selectedFilter, old.activeFolderId, normalized),
                old.selectedFilter, old.activeFolderId, normalized));
    }

    /** Starts loading a folder from TDLib; the resulting snapshot arrives through the listener. */
    public void loadFolder(int folderId) {
        ChatListRepository value = repository;
        if (value != null && folderId > 0) value.loadFolderChats(folderId);
    }

    /** Requests the next page of the official list selected by the current UI filter. */
    public void requestNextPage() {
        ChatListRepository value = repository;
        if (value == null) return;
        State current = snapshot();
        if (current.selectedFilter >= 100) {
            if (current.activeFolderId > 0) value.loadMoreFolderChats(current.activeFolderId);
        } else if (current.selectedFilter == 5) {
            value.loadMoreArchivedChats();
        } else {
            // Contacts/groups/channels/unread are local views of the official main list.
            value.loadMoreMainChats();
        }
    }

    private State publish(State next) {
        state.setValue(next);
        return next;
    }

    private static List<ChatItem> filter(List<ChatItem> source, int filter,
                                         int activeFolderId, String query) {
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.getDefault());
        List<ChatItem> result = new ArrayList<>();
        for (ChatItem item : source) {
            if (item == null) continue;
            boolean matchesQuery = needle.isEmpty()
                    || safe(item.title).toLowerCase(Locale.getDefault()).contains(needle)
                    || safe(item.preview).toLowerCase(Locale.getDefault()).contains(needle);
            boolean matchesFilter = (filter == 0 && !item.archived)
                    || (filter == 1 && !item.archived && !item.group && !item.channel)
                    || (filter == 2 && !item.archived && item.group && !item.channel)
                    || (filter == 3 && !item.archived && item.channel)
                    || (filter == 4 && !item.archived && (item.unread > 0 || item.markedAsUnread))
                    || (filter == 5 && item.archived);
            if (filter >= 100) {
                matchesFilter = activeFolderId > 0 && item.folderIds.contains(activeFolderId);
            }
            if (matchesQuery && matchesFilter) result.add(item);
        }
        if (filter >= 100 && activeFolderId > 0) {
            result.sort(Comparator.comparingLong(
                    (ChatItem item) -> item.positionOrderForFolder(activeFolderId)).reversed()
                    .thenComparing(Comparator.comparingLong((ChatItem item) -> item.id).reversed()));
        }
        return result;
    }

    private static String safe(String value) { return value == null ? "" : value; }
}
