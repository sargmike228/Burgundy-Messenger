package com.burgundy.messenger.model;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class MessageItemTest {
    @Test
    public void outgoingTextMessageIsEditable() {
        MessageItem item = new MessageItem(10, 100, "hello", "12:00", true, "messageText", 0, "", 0);
        assertTrue(item.editable);
        assertTrue("sent".equals(item.deliveryState));
    }

    @Test
    public void incomingOrMediaMessageIsNotEditable() {
        MessageItem incoming = new MessageItem(11, 101, "hello", "12:01", false, "messageText", 0, "", 0);
        MessageItem media = new MessageItem(12, 102, "Фото", "12:02", true, "messagePhoto", 7, "photo.jpg", 100);
        assertFalse(incoming.editable);
        assertFalse(media.editable);
    }

    @Test
    public void mediaMetadataIsPreserved() {
        MessageItem item = new MessageItem(12, 102, "Файл", "12:02", true, "messageDocument", 7, "report.pdf", 2048);
        assertTrue(item.fileId > 0);
        assertTrue(item.fileName.endsWith(".pdf"));
        assertTrue(item.fileSize == 2048);
    }

    @Test
    public void reactionStateIsAvailableForRenderingAndRemoval() {
        MessageItem item = new MessageItem(12, 102, "hello", "12:02", false, "messageText",
                0, "", 0, "\u2764 2", "\u2764");
        assertTrue(item.reactionSummary.endsWith("2"));
        assertTrue(item.chosenReaction.startsWith("\u2764"));
    }

    @Test
    public void pollStatePreservesChoicesAndResults() {
        MessageItem item = new MessageItem(13, 103, "Опрос", "12:03", false, "messagePoll",
                0, "", 0, "", "", "Вопрос?",
                Arrays.asList("Да", "Нет"), Arrays.asList(3, 1),
                Arrays.asList(true, false), false, true);
        assertTrue(item.pollQuestion.endsWith("?"));
        assertTrue(item.pollOptions.size() == 2);
        assertTrue(item.pollOptionVoteCounts.get(0) == 3);
        assertTrue(item.pollChosenOptions.get(0));
        assertTrue(item.pollAllowsMultiple);
        MessageItem pending = new MessageItem(14, 104, "sending", "12:04", true, "messageText",
                0, "", 0, "", "", "", Arrays.asList(), Arrays.asList(), Arrays.asList(),
                false, false, "sending");
        assertTrue("sending".equals(pending.deliveryState));
    }
}
