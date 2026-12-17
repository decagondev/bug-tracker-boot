package com.legacytonew.bugzooky.web.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.regex.Pattern;

/**
 * The bug list as a CSV file (W20.S4, RFC 4180), written alike by the Hono back end: a byte-order mark so a
 * spreadsheet reads it as UTF-8, a header row, CRLF line ends, and a field in quotes, its quotes doubled, when it
 * holds a comma, a quote or a line break, or starts or ends with a space. A text that starts as a formula would
 * ({@code = + - @}, a tab or a carriage return) gets a leading apostrophe, so a spreadsheet shows it rather than
 * runs it.
 */
final class BugsCsv {

    static final String HEADER =
            "ID,Short description,Status,Priority,Component,Owner,Opened,Changed,Due date,Percent complete";

    private static final Pattern NEEDS_QUOTES = Pattern.compile("[,\"\r\n]|^ | $");
    private static final Pattern FORMULA = Pattern.compile("^[=+\\-@\t\r]");

    private BugsCsv() {
    }

    static String of(List<BugSummaryDto> bugs) {
        StringBuilder csv = new StringBuilder("\uFEFF").append(HEADER).append("\r\n");
        for (BugSummaryDto b : bugs) {
            csv.append(String.join(",", String.valueOf(b.id()), text(b.shortDescription()), text(b.status()),
                    text(b.priority()), text(b.component() == null ? null : b.component().name()),
                    text(b.owner() == null ? null : b.owner().username()),
                    b.openDate() == null ? "" : b.openDate().toString(),
                    b.updatedDate() == null ? "" : b.updatedDate().toString(),
                    b.dueDate() == null ? "" : b.dueDate().toString(), number(b.percentComplete())))
                    .append("\r\n");
        }
        return csv.toString();
    }

    /** A text field: disarmed if it starts like a formula, then quoted if it needs to be. */
    static String text(String value) {
        if (value == null) {
            return "";
        }
        String safe = FORMULA.matcher(value).find() ? "'" + value : value;
        return NEEDS_QUOTES.matcher(safe).find() ? "\"" + safe.replace("\"", "\"\"") + "\"" : safe;
    }

    /** A number as JavaScript writes it: no ".0" on a whole one. */
    static String number(Float value) {
        return value == null ? "" : new BigDecimal(Float.toString(value)).stripTrailingZeros().toPlainString();
    }
}
