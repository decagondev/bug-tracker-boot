package com.legacytonew.bugzooky.web.api;

import java.util.List;

/** The signed-in person's notifications (W22.S2): how many are unread, and the newest 50, newest first. */
public record NotificationsDto(int unread, List<NotificationDto> items) {
}
