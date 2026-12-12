package com.legacytonew.bugzooky.web.mvc;

import java.text.DateFormat;
import java.util.Date;
import java.util.Locale;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Dates as the legacy pages print them (BHV-049, BUG-019, preserved): the medium style of the server's
 * locale whatever the browser asks for, and {@code Date.toString()} when it sends no Accept-Language.
 */
@Component("legacyDates")
public class LegacyDates {

    public String medium(Date date) {
        if (date == null) {
            return "";
        }
        if (currentRequest().getHeader("Accept-Language") == null) {
            return date.toString();
        }
        return DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.getDefault()).format(date);
    }

    private static HttpServletRequest currentRequest() {
        return ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getRequest();
    }
}
