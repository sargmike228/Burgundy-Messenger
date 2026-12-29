package com.burgundy.messenger.ui.conversation;

import com.burgundy.messenger.model.MessageItem;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.*;

public class PollPresentationTest {
    private MessageItem poll(boolean closed, boolean multiple, boolean quiz,
                             boolean outgoing, int total, int correctIndex) {
        MessageItem item = new MessageItem(44, 1, "", "12:00", outgoing, "messagePoll",
                0, "", 0, "", "", "Choose a colour", Arrays.asList("Red", "Green", "Blue"),
                Arrays.asList(3, 5, 2), Arrays.asList(false, false, false),
                closed, multiple, quiz, correctIndex, "", new ArrayList<>());
        item.pollVotePercentages = new ArrayList<>(Arrays.asList(30, 50, 20));
        item.pollTotalVoterCount = total;
        item.pollIsAnonymous = true;
        return item;
    }

    @Test public void showsAuthoritativePercentagesAndTotalVoters() {
        PollPresentation presentation = PollPresentation.from(
                poll(false, false, false, false, 10, -1), Collections.emptySet());
        assertTrue(presentation.showResults);
        assertEquals(10, presentation.totalVoters);
        assertEquals(50, presentation.options.get(1).percentage);
        assertEquals("Red", presentation.options.get(0).text);
        assertTrue(presentation.canStop); // The final permission comes from messageProperties.can_be_edited.
    }

    @Test public void multipleChoiceStartsWithExistingServerSelection() {
        MessageItem item = poll(false, true, false, false, 10, -1);
        item.pollChosenOptions.set(1, true);
        Set<Integer> selection = PollPresentation.initialSelection(item);
        assertEquals(new HashSet<>(Collections.singletonList(1)), selection);
        PollPresentation presentation = PollPresentation.from(item, selection);
        assertTrue(presentation.multipleChoice);
        assertTrue(presentation.options.get(1).pending);
        assertTrue(presentation.hasPendingSelection);
    }

    @Test public void quizRevealsCorrectAnswerOnlyAfterClose() {
        MessageItem item = poll(false, false, true, false, 10, 1);
        PollPresentation open = PollPresentation.from(item, Collections.emptySet());
        assertFalse(open.options.get(1).correct);
        item = poll(true, false, true, false, 10, 1);
        PollPresentation closed = PollPresentation.from(item, Collections.emptySet());
        assertTrue(closed.closed);
        assertTrue(closed.options.get(1).correct);
        assertFalse(closed.canVote);
    }

    @Test public void quizDisablesAnotherAttemptAfterUserHasVoted() {
        MessageItem item = poll(false, false, true, false, 10, 1);
        item.pollChosenOptions.set(2, true);
        assertFalse(PollPresentation.from(item, Collections.emptySet()).canVote);
    }

    @Test public void openPollIsEligibleForServerPermissionCheckRegardlessOfSender() {
        assertTrue(PollPresentation.from(poll(false, false, false, true, 0, -1),
                Collections.emptySet()).canStop);
        // Group/channel admins may be permitted to stop polls they did not create.
        assertTrue(PollPresentation.from(poll(false, false, false, false, 0, -1),
                Collections.emptySet()).canStop);
        assertFalse(PollPresentation.from(poll(true, false, false, true, 10, -1),
                Collections.emptySet()).canStop);
    }

    @Test public void changingLastMultipleChoiceOptionEnablesVoteRetraction() {
        MessageItem item = poll(false, true, false, false, 10, -1);
        item.pollChosenOptions.set(1, true);
        Set<Integer> edited = new HashSet<>(); // User explicitly removed the only selected answer.
        PollPresentation presentation = PollPresentation.from(item, edited);
        assertFalse(presentation.hasPendingSelection);
        assertTrue(presentation.hasPendingChanges);
        assertFalse(presentation.options.get(1).pending);
        assertTrue(presentation.options.get(1).chosen); // Server snapshot remains immutable until TDLib confirms.
    }

    @Test public void unchangedMultipleChoiceSelectionDoesNotEnableVoteButton() {
        MessageItem item = poll(false, true, false, false, 10, -1);
        item.pollChosenOptions.set(0, true);
        PollPresentation presentation = PollPresentation.from(item, PollPresentation.initialSelection(item));
        assertFalse(presentation.hasPendingChanges);
    }

    @Test public void emptyPollPresentationIsSafe() {
        PollPresentation presentation = PollPresentation.from(null, Collections.emptySet());
        assertTrue(presentation.closed);
        assertFalse(presentation.canVote);
        assertTrue(presentation.options.isEmpty());
        assertFalse(presentation.hasPendingChanges);
    }

    @Test public void showsTdlibBeingChosenStateWithoutEnablingSecondTap() {
        MessageItem item = poll(false, false, false, false, 0, -1);
        item.pollBeingChosenOptions = new ArrayList<>(Arrays.asList(true, false, false));
        PollPresentation presentation = PollPresentation.from(item, Collections.emptySet());
        assertTrue(presentation.options.get(0).beingChosen);
        assertFalse(presentation.options.get(1).beingChosen);
    }

    @Test public void progressPercentagesAreClamped() {
        MessageItem item = poll(true, false, false, false, 10, -1);
        item.pollVotePercentages = new ArrayList<>(Arrays.asList(-5, 145, 20));
        PollPresentation result = PollPresentation.from(item, Collections.emptySet());
        assertEquals(0, result.options.get(0).percentage);
        assertEquals(100, result.options.get(1).percentage);
    }
}
