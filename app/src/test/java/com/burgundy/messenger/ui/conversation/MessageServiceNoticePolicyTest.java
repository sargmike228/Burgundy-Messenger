package com.burgundy.messenger.ui.conversation;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class MessageServiceNoticePolicyTest {
    @Test public void usesFallbackTitleAndMatchingAccessibleTextWithoutAction() {
        MessageServiceNoticePolicy.Presentation presentation =
                MessageServiceNoticePolicy.present(null, "", false);

        assertEquals("Системное событие", presentation.text);
        assertEquals(presentation.text, presentation.contentDescription);
        assertFalse(presentation.hasRelatedMessageAction);
    }

    @Test public void appendsSubtitleAndRelatedActionAndDescribesItsPurpose() {
        MessageServiceNoticePolicy.Presentation presentation =
                MessageServiceNoticePolicy.present("Контакт изменил данные", "Обновлён профиль", true);

        assertEquals("Контакт изменил данные\nОбновлён профиль\nОткрыть связанное сообщение  ›",
                presentation.text);
        assertEquals(presentation.text + ". Нажмите, чтобы открыть связанное сообщение",
                presentation.contentDescription);
        assertTrue(presentation.hasRelatedMessageAction);
    }
}
