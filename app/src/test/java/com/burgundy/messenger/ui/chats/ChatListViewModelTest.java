package com.burgundy.messenger.ui.chats;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.burgundy.messenger.data.repository.ChatListRepository;
import com.burgundy.messenger.model.ChatItem;

import org.junit.Rule;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.*;

public class ChatListViewModelTest {
    @Rule public final InstantTaskExecutorRule instantExecutorRule = new InstantTaskExecutorRule();

    private static ChatItem chat(long id, String title, String preview, boolean group,
                                 boolean channel, boolean archived, int unread,
                                 boolean markedUnread, long folderOrder) {
        Map<Integer, Long> folderOrders = new HashMap<>();
        if (folderOrder >= 0) folderOrders.put(9, folderOrder);
        List<Integer> folders = folderOrder >= 0 ? Collections.singletonList(9) : Collections.emptyList();
        return new ChatItem(id, title, preview, "12:00", unread, 1000 - id, group, channel,
                id + 100, archived, false, 500 - id, folders, folderOrders,
                0, false, markedUnread);
    }

    private static List<ChatItem> sample() {
        return Arrays.asList(
                chat(1, "Alice", "Hello", false, false, false, 0, false, 20),
                chat(2, "Developers", "Build pending", true, false, false, 3, false, 50),
                chat(3, "News", "Urgent update", false, true, false, 0, true, 10),
                chat(4, "Old chat", "Archived", false, false, true, 7, false, -1),
                chat(5, "Marked", "Please read", false, false, false, 0, true, -1));
    }

    @Test public void mainAndArchiveViewsUseOnlyTheirOfficialListMembership() {
        ChatListViewModel vm = new ChatListViewModel();
        vm.updateChats(sample());
        assertEquals(Arrays.asList(1L, 2L, 3L, 5L), ids(vm.snapshot().visibleChats));
        assertEquals(Collections.singletonList(4L), ids(vm.setFilter(5, -1).visibleChats));
    }

    @Test public void categoryAndUnreadFiltersAreAppliedToLoadedSnapshot() {
        ChatListViewModel vm = new ChatListViewModel();
        vm.updateChats(sample());
        assertEquals(Arrays.asList(1L, 5L), ids(vm.setFilter(1, -1).visibleChats));
        assertEquals(Collections.singletonList(2L), ids(vm.setFilter(2, -1).visibleChats));
        assertEquals(Collections.singletonList(3L), ids(vm.setFilter(3, -1).visibleChats));
        assertEquals(Arrays.asList(2L, 3L, 5L), ids(vm.setFilter(4, -1).visibleChats));
    }

    @Test public void folderViewUsesMembershipAndTdlibFolderPositionOrder() {
        ChatListViewModel vm = new ChatListViewModel();
        vm.updateChats(sample());
        assertEquals(Arrays.asList(2L, 1L, 3L),
                ids(vm.setFilter(100, 9).visibleChats));
    }

    @Test public void queryMatchesTitleAndPreviewWithoutChangingFilter() {
        ChatListViewModel vm = new ChatListViewModel();
        vm.updateChats(sample());
        vm.setFilter(0, -1);
        assertEquals(Collections.singletonList(3L), ids(vm.setQuery("URGENT").visibleChats));
        assertEquals(0, vm.snapshot().selectedFilter);
    }

    @Test public void incomingSnapshotRetainsCurrentFilterAndQuery() {
        ChatListViewModel vm = new ChatListViewModel();
        vm.updateChats(sample());
        vm.setFilter(0, -1);
        vm.setQuery("alice");
        vm.updateChats(new ArrayList<>(sample()));
        assertEquals(Collections.singletonList(1L), ids(vm.snapshot().visibleChats));
        assertEquals("alice", vm.snapshot().query);
    }

    @Test public void duplicateChatIdsKeepLatestSnapshotAndSingleRow() {
        ChatListViewModel vm = new ChatListViewModel();
        ChatItem oldValue = chat(10, "Old", "", false, false, false, 0, false, -1);
        ChatItem newValue = chat(10, "New", "", false, false, false, 0, false, -1);
        vm.updateChats(Arrays.asList(oldValue, newValue));
        assertEquals(1, vm.snapshot().allChats.size());
        assertEquals("New", vm.snapshot().allChats.get(0).title);
    }

    @Test public void paginationRoutesToSelectedTdlibList() {
        ChatListViewModel vm = new ChatListViewModel();
        RecordingRepository repository = new RecordingRepository();
        vm.attachRepository(repository);
        vm.requestNextPage();
        assertEquals("main", repository.last);
        vm.setFilter(5, -1);
        vm.requestNextPage();
        assertEquals("archive", repository.last);
        vm.setFilter(101, 9);
        vm.requestNextPage();
        assertEquals("folder:9", repository.last);
        vm.loadFolder(9);
        assertEquals("load-folder:9", repository.last);
    }

    private static List<Long> ids(List<ChatItem> items) {
        List<Long> result = new ArrayList<>();
        for (ChatItem item : items) result.add(item.id);
        return result;
    }

    private static final class RecordingRepository implements ChatListRepository {
        String last = "";
        @Override public void loadMoreMainChats() { last = "main"; }
        @Override public void loadMoreArchivedChats() { last = "archive"; }
        @Override public void loadFolderChats(int folderId) { last = "load-folder:" + folderId; }
        @Override public void loadMoreFolderChats(int folderId) { last = "folder:" + folderId; }
    }
}
