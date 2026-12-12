package com.legacytonew.bugzooky.web.mvc;

import java.util.List;
import java.util.stream.Collectors;

import jakarta.servlet.http.HttpServletRequest;

/** Which button a legacy form's post names, chosen the way Stripes chose its event. */
public final class LegacyEvents {

    private LegacyEvents() {
    }

    /**
     * The event a post names: {@code _eventName} if sent, else the one button named (an image button
     * sends {@code name.x}), else the page's default, the first of {@code events}. Null when it names two
     * buttons, or one the page doesn't have: no page could send that (DEV-010; two buttons were a 500).
     */
    public static String chosen(HttpServletRequest request, List<String> events) {
        String named = request.getParameter("_eventName");
        if (named != null) {
            return events.contains(named) ? named : null;
        }
        List<String> sent = events.stream()
                .filter(e -> request.getParameter(e) != null || request.getParameter(e + ".x") != null)
                .collect(Collectors.toList());
        return sent.isEmpty() ? events.get(0) : sent.size() == 1 ? sent.get(0) : null;
    }
}
