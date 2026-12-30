package com.burgundy.messenger.model;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Safe, localized summary for TDLib service-message content.
 * Unknown service subtypes remain identifiable without exposing arbitrary raw payloads.
 */
public final class ServiceMessageDescriptor {
    public final String tdlibType;
    public final String title;
    public final String detail;
    public final long referencedMessageId;
    public final int affectedUserCount;
    public final boolean recognized;

    private ServiceMessageDescriptor(String tdlibType, String title, String detail,
                                     long referencedMessageId, int affectedUserCount,
                                     boolean recognized) {
        this.tdlibType = clean(tdlibType);
        this.title = clean(title);
        this.detail = clean(detail);
        this.referencedMessageId = Math.max(0L, referencedMessageId);
        this.affectedUserCount = Math.max(0, affectedUserCount);
        this.recognized = recognized;
    }

    public static ServiceMessageDescriptor empty() {
        return new ServiceMessageDescriptor("", "", "", 0L, 0, false);
    }

    public static ServiceMessageDescriptor fromJson(JSONObject content) {
        if (content == null) return empty();
        String type = content.optString("@type", "");
        if (!isServiceType(type)) return empty();

        String title;
        String detail = "";
        long referencedMessageId = 0L;
        int userCount = 0;
        switch (type) {
            case "messageBasicGroupChatCreate":
            case "messageGroupChatCreate":
                title = "Создана группа";
                detail = firstNonEmpty(content.optString("title"), countUsers(content));
                userCount = readUserCount(content);
                break;
            case "messageSupergroupChatCreate":
                title = "Создана супергруппа или канал";
                detail = content.optString("title", "");
                break;
            case "messageChannelChatCreate":
                title = "Создан канал";
                detail = content.optString("title", "");
                break;
            case "messageChatAddMembers":
                userCount = readUserCount(content);
                title = userCount == 1 ? "Добавлен участник"
                        : userCount > 1 ? "Добавлены участники" : "Изменился состав чата";
                detail = userCount > 0 ? countUsers(content) : "";
                break;
            case "messageChatJoinByLink":
                title = "Участник присоединился по ссылке";
                break;
            case "messageChatJoinByRequest":
                title = "Заявка на вступление одобрена";
                break;
            case "messageChatDeleteMember":
                title = "Участник покинул чат или был удалён";
                break;
            case "messageChatChangeTitle":
                title = "Изменено название чата";
                detail = content.optString("title", "");
                break;
            case "messageChatChangePhoto":
                title = "Изменена фотография чата";
                break;
            case "messageChatDeletePhoto":
                title = "Удалена фотография чата";
                break;
            case "messageChatOwnerChanged":
                title = "Изменился владелец чата";
                break;
            case "messageChatOwnerLeft":
                title = "Владелец покинул чат";
                break;
            case "messageChatHasProtectedContentToggled": {
                boolean protectedNow = content.optBoolean("new_has_protected_content",
                        content.optBoolean("has_protected_content"));
                title = protectedNow ? "Защита контента включена" : "Защита контента отключена";
                referencedMessageId = Math.max(0L, content.optLong("request_message_id"));
                break;
            }
            case "messageChatHasProtectedContentDisableRequested":
                title = "Запрошено отключение защиты контента";
                break;
            case "messageChatSetMessageAutoDeleteTime": {
                int seconds = Math.max(0, content.optInt("message_auto_delete_time"));
                title = seconds == 0 ? "Автоудаление сообщений отключено" : "Изменён срок автоудаления";
                detail = seconds == 0 ? "" : formatDuration(seconds);
                break;
            }
            case "messageChatSetTheme":
                title = "Изменена тема чата";
                detail = content.optString("theme_name", "");
                break;
            case "messageChatSetBackground":
                title = "Изменён фон чата";
                break;
            case "messageChatBoost":
                title = "Чат получил буст";
                int boostCount = Math.max(0, content.optInt("boost_count"));
                detail = boostCount > 0 ? boostCount + (boostCount == 1 ? " буст" : " бустов") : "";
                break;
            case "messagePinMessage":
                title = "Сообщение закреплено";
                referencedMessageId = Math.max(0L, content.optLong("message_id"));
                detail = referencedMessageId > 0 ? "Закреплённое сообщение доступно в истории чата" : "";
                break;
            case "messageScreenshotTaken":
                title = "Сделан снимок экрана";
                break;
            case "messageForumTopicCreated":
                title = "Создана тема форума";
                detail = firstNonEmpty(content.optString("name"), "");
                break;
            case "messageForumTopicEdited":
                title = "Изменена тема форума";
                detail = firstNonEmpty(content.optString("name"), "");
                break;
            case "messageForumTopicIsClosedToggled":
                title = content.optBoolean("is_closed") ? "Тема форума закрыта" : "Тема форума открыта";
                break;
            case "messageForumTopicIsHiddenToggled":
                title = content.optBoolean("is_hidden") ? "Тема форума скрыта" : "Тема форума показана";
                break;
            case "messageCall": {
                boolean video = content.optBoolean("is_video");
                JSONObject discardReason = content.optJSONObject("discard_reason");
                String reasonType = discardReason == null ? "" : discardReason.optString("@type");
                String mediaCall = video ? "видеозвонок" : "аудиозвонок";
                if ("callDiscardReasonMissed".equals(reasonType)) {
                    title = "Пропущенный " + mediaCall;
                } else if ("callDiscardReasonDeclined".equals(reasonType)) {
                    title = "Отклонён " + mediaCall;
                } else {
                    title = video ? "Видеозвонок" : "Аудиозвонок";
                }
                int duration = Math.max(0, content.optInt("duration"));
                detail = duration > 0 ? "Длительность: " + formatDuration(duration) : "";
                break;
            }
            case "messageVideoChatScheduled":
                title = "Запланирован групповой видеочат";
                break;
            case "messageVideoChatStarted":
                title = "Групповой видеочат начался";
                break;
            case "messageVideoChatEnded": {
                title = "Групповой видеочат завершён";
                int duration = Math.max(0, content.optInt("duration"));
                detail = duration > 0 ? "Длительность: " + formatDuration(duration) : "";
                break;
            }
            case "messageGroupCall": {
                boolean missed = content.optBoolean("was_missed");
                boolean video = content.optBoolean("is_video");
                title = (missed ? "Пропущенный групповой " : "Групповой ")
                        + (video ? "видеозвонок" : "аудиозвонок");
                int duration = Math.max(0, content.optInt("duration"));
                if (duration > 0) detail = "Длительность: " + formatDuration(duration);
                JSONArray participants = content.optJSONArray("other_participant_ids");
                int participantCount = participants == null ? 0 : participants.length();
                if (participantCount > 0) {
                    String participantsText = countWithRussianNoun(participantCount,
                            " другой участник", " других участника", " других участников");
                    detail = detail.isEmpty() ? participantsText : detail + " · " + participantsText;
                }
                break;
            }
            case "messageInviteVideoChatParticipants":
                title = "Приглашены участники видеочата";
                userCount = readUserCount(content);
                detail = userCount > 0 ? countUsers(content) : "";
                break;
            case "messagePaymentSuccessful":
                title = "Платёж успешно выполнен";
                detail = firstNonEmpty(content.optString("invoice_name"), "");
                break;
            case "messagePaymentSuccessfulBot":
                title = "Платёж принят ботом";
                break;
            case "messagePaymentRefunded":
                title = "Платёж возвращён";
                break;
            case "messageGift":
                title = "Получен подарок";
                break;
            case "messageGiftedPremium":
                title = "Подарена подписка Premium";
                break;
            case "messageGiftedStars":
                title = "Подарены Telegram Stars";
                break;
            case "messageGiftedTon":
                title = "Получен подарок TON";
                break;
            case "messagePremiumGiftCode":
                title = "Отправлен подарок с подпиской Premium";
                break;
            case "messageWebAppDataReceived":
                title = "Получены данные от мини-приложения";
                break;
            case "messageWebAppDataSent":
                title = "Отправлены данные мини-приложению";
                break;
            case "messageContactRegistered":
                title = "Контакт присоединился к Telegram";
                break;
            case "messageBotWriteAccessAllowed":
                title = "Боту разрешено отправлять сообщения";
                break;
            case "messagePassportDataReceived":
                title = "Получены данные для проверки личности";
                break;
            case "messagePassportDataSent":
                title = "Переданы данные для проверки личности";
                break;
            case "messageProximityAlertTriggered":
                title = "Сработало уведомление о близости пользователей";
                break;
            case "messageGameScore":
                title = "Обновлён результат игры";
                break;
            case "messageGiveaway":
            case "messageGiveawayCreated":
                title = "Запущен розыгрыш";
                break;
            case "messageGiveawayCompleted":
                title = "Розыгрыш завершён";
                int winners = Math.max(0, content.optInt("winners_count"));
                detail = winners > 0 ? "Победителей: " + winners : "";
                break;
            case "messageGiveawayPrizeStars":
                title = "Розыгрыш с призами Telegram Stars";
                break;
            case "messageGiveawayWinners":
                title = "Опубликованы результаты розыгрыша";
                break;
            case "messageDirectMessagePriceChanged":
                title = "Изменена стоимость личных сообщений";
                break;
            case "messagePaidMessagePriceChanged":
                title = "Изменена стоимость сообщений";
                break;
            case "messagePaidMessagesRefunded":
                title = "Оплата за сообщения возвращена";
                break;
            case "messageRefundedUpgradedGift":
                title = "Обновлённый подарок возвращён";
                break;
            case "messageUpgradedGift": {
                title = "Подарок обновлён";
                JSONObject origin = content.optJSONObject("origin");
                if (origin != null && "upgradedGiftOriginUpgrade".equals(origin.optString("@type"))) {
                    referencedMessageId = Math.max(0L, origin.optLong("gift_message_id"));
                }
                break;
            }
            case "messageUpgradedGiftPurchaseOffer":
                title = "Получено предложение о подарке";
                break;
            case "messageUpgradedGiftPurchaseOfferRejected":
                title = "Предложение о покупке подарка отклонено";
                break;
            case "messageSuggestedPostApprovalFailed":
                title = "Не удалось одобрить предложенную публикацию";
                break;
            case "messageSuggestedPostApproved":
                title = "Предложенная публикация одобрена";
                break;
            case "messageSuggestedPostDeclined":
                title = "Предложенная публикация отклонена";
                break;
            case "messageSuggestedPostPaid":
                title = "Предложенная публикация оплачена";
                break;
            case "messageSuggestedPostRefunded":
                title = "Оплата за предложенную публикацию возвращена";
                break;
            case "messageSuggestBirthdate":
                title = "Предложено изменить дату рождения профиля";
                break;
            case "messageSuggestProfilePhoto":
                title = "Предложена фотография профиля";
                break;
            case "messageCustomServiceAction":
                title = firstNonEmpty(content.optString("text"), "Системное сообщение");
                break;
            case "messageChecklistTasksDone": {
                title = "Обновлён список задач";
                referencedMessageId = Math.max(0L, content.optLong("checklist_message_id"));
                JSONArray done = content.optJSONArray("marked_as_done_task_ids");
                JSONArray notDone = content.optJSONArray("marked_as_not_done_task_ids");
                int doneCount = done == null ? 0 : done.length();
                int notDoneCount = notDone == null ? 0 : notDone.length();
                if (doneCount > 0 && notDoneCount > 0) {
                    detail = doneCount + " выполнено · " + notDoneCount + " снято";
                } else if (doneCount > 0) {
                    detail = countWithRussianNoun(doneCount,
                            " задача отмечена", " задачи отмечены", " задач отмечено");
                } else if (notDoneCount > 0) {
                    detail = countWithRussianNoun(notDoneCount,
                            " отметка снята", " отметки сняты", " отметок снято");
                }
                break;
            }
            case "messageChecklistTasksAdded": {
                title = "В список добавлены задачи";
                referencedMessageId = Math.max(0L, content.optLong("checklist_message_id"));
                JSONArray tasks = content.optJSONArray("tasks");
                int count = tasks == null ? 0 : tasks.length();
                detail = count > 0 ? countWithRussianNoun(count,
                        " новая задача", " новые задачи", " новых задач") : "";
                break;
            }
            case "messageChatUpgradeTo":
                title = "Чат преобразован в супергруппу";
                break;
            case "messageChatUpgradeFrom":
                title = "Чат преобразован из группы";
                break;
            case "messageChatShared":
                title = "Поделились чатом";
                break;
            case "messageUsersShared":
                title = "Поделились пользователями";
                break;
            default:
                title = genericTitle(type);
                break;
        }
        return new ServiceMessageDescriptor(type, title, detail, referencedMessageId, userCount, true);
    }

    public static boolean isServiceType(String type) {
        if (type == null || type.isEmpty()) return false;
        if (type.startsWith("messageChat") || type.startsWith("messageForumTopic")) return true;
        switch (type) {
            case "messageBasicGroupChatCreate":
            case "messageGroupChatCreate":
            case "messageSupergroupChatCreate":
            case "messageChannelChatCreate":
            case "messagePinMessage":
            case "messageScreenshotTaken":
            case "messageCall":
            case "messageVideoChatScheduled":
            case "messageVideoChatStarted":
            case "messageVideoChatEnded":
            case "messageGroupCall":
            case "messageInviteVideoChatParticipants":
            case "messagePaymentSuccessful":
            case "messagePaymentSuccessfulBot":
            case "messagePaymentRefunded":
            case "messageGift":
            case "messageGiftedPremium":
            case "messageGiftedStars":
            case "messageGiftedTon":
            case "messagePremiumGiftCode":
            case "messageWebAppDataReceived":
            case "messageWebAppDataSent":
            case "messageContactRegistered":
            case "messageBotWriteAccessAllowed":
            case "messagePassportDataReceived":
            case "messagePassportDataSent":
            case "messageProximityAlertTriggered":
            case "messageGameScore":
            case "messageGiveaway":
            case "messageGiveawayCompleted":
            case "messageGiveawayCreated":
            case "messageGiveawayPrizeStars":
            case "messageGiveawayWinners":
            case "messageDirectMessagePriceChanged":
            case "messagePaidMessagePriceChanged":
            case "messagePaidMessagesRefunded":
            case "messageRefundedUpgradedGift":
            case "messageUpgradedGift":
            case "messageUpgradedGiftPurchaseOffer":
            case "messageUpgradedGiftPurchaseOfferRejected":
            case "messageSuggestedPostApprovalFailed":
            case "messageSuggestedPostApproved":
            case "messageSuggestedPostDeclined":
            case "messageSuggestedPostPaid":
            case "messageSuggestedPostRefunded":
            case "messageSuggestBirthdate":
            case "messageSuggestProfilePhoto":
            case "messageCustomServiceAction":
            case "messageChecklistTasksDone":
            case "messageChecklistTasksAdded":
            case "messageChatUpgradeTo":
            case "messageChatUpgradeFrom":
            case "messageChatShared":
            case "messageUsersShared":
                return true;
            default:
                return false;
        }
    }

    /**
     * True when this service event describes another message that can be opened.
     * Some TDLib service constructors carry the target ID directly; others expose it
     * through getRepliedMessage(chat_id, message_id).
     */
    public boolean hasRelatedMessageAction() {
        return referencedMessageId > 0 || requiresRepliedMessageLookup();
    }

    public boolean requiresRepliedMessageLookup() {
        switch (tdlibType) {
            case "messageGameScore":
            case "messagePaymentSuccessful":
            case "messageChatSetBackground":
            case "messageGiveawayCompleted":
            case "messageChecklistTasksDone":
            case "messageChecklistTasksAdded":
            case "messageSuggestedPostApprovalFailed":
            case "messageSuggestedPostApproved":
            case "messageSuggestedPostDeclined":
            case "messageSuggestedPostPaid":
            case "messageSuggestedPostRefunded":
            case "messageUpgradedGiftPurchaseOfferRejected":
            case "messageChatHasProtectedContentToggled":
                return referencedMessageId <= 0;
            default:
                return false;
        }
    }

    public String signature() {
        return tdlibType + '|' + title + '|' + detail + '|' + referencedMessageId + '|'
                + affectedUserCount + '|' + recognized;
    }

    private static int readUserCount(JSONObject content) {
        JSONArray ids = content.optJSONArray("member_user_ids");
        if (ids != null) return ids.length();
        JSONArray members = content.optJSONArray("members");
        if (members != null) return members.length();
        JSONArray userIds = content.optJSONArray("user_ids");
        return userIds == null ? 0 : userIds.length();
    }

    private static String countUsers(JSONObject content) {
        int count = readUserCount(content);
        if (count <= 0) return "";
        return countWithRussianNoun(count, " участник", " участника", " участников");
    }

    private static String countWithRussianNoun(int count, String one, String few, String many) {
        if (count <= 0) return "";
        int lastTwo = count % 100;
        int last = count % 10;
        String suffix = last == 1 && lastTwo != 11 ? one
                : last >= 2 && last <= 4 && (lastTwo < 12 || lastTwo > 14) ? few : many;
        return count + suffix;
    }

    private static String genericTitle(String type) {
        if (type.startsWith("messageForumTopic")) return "Событие темы форума";
        if (type.startsWith("messageChat")) return "Событие чата";
        if (type.startsWith("message")) return "Системное событие";
        return "Системное сообщение";
    }

    private static String formatDuration(int seconds) {
        if (seconds <= 0) return "";
        int minutes = seconds / 60;
        int remainder = seconds % 60;
        if (minutes >= 60) return String.format(java.util.Locale.ROOT, "%d:%02d:%02d",
                minutes / 60, minutes % 60, remainder);
        return String.format(java.util.Locale.ROOT, "%d:%02d", minutes, remainder);
    }

    private static String firstNonEmpty(String first, String fallback) {
        return first == null || first.trim().isEmpty() ? clean(fallback) : first.trim();
    }

    private static String clean(String value) { return value == null ? "" : value.trim(); }
}
