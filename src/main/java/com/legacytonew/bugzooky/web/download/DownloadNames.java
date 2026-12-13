package com.legacytonew.bugzooky.web.download;

import java.nio.charset.StandardCharsets;

/**
 * How a download names its file (DEV-012), shared by the page's download ({@code AttachmentController},
 * W3.S7) and the API's (W6.S6): every name survives, and the file is always saved rather than shown.
 */
public final class DownloadNames {

    private DownloadNames() {
    }

    /**
     * The download's Content-Disposition (DEV-012). A name of printable ASCII without {@code "},
     * {@code \} or {@code %} is sent as the original sent it. Any other is sent twice, per RFC 6266: as
     * {@code filename}, with each of those characters replaced by {@code _}, for old clients; and
     * exactly, as {@code filename*} in UTF-8 (RFC 8187), which browsers prefer. No name: just
     * "attachment", so the file is still saved rather than shown.
     */
    public static String contentDisposition(String name) {
        if (name == null) {
            return "attachment";
        }
        if (name.codePoints().allMatch(DownloadNames::plain)) {
            return "attachment;filename=\"" + name + "\"";
        }
        StringBuilder fallback = new StringBuilder();
        name.codePoints().forEach(c -> fallback.append(plain(c) ? (char) c : '_'));
        StringBuilder encoded = new StringBuilder();
        for (byte b : name.getBytes(StandardCharsets.UTF_8)) {
            int c = b & 0xff;
            if (attrChar(c)) {
                encoded.append((char) c);
            } else {
                encoded.append('%').append(Character.toUpperCase(Character.forDigit(c >> 4, 16)))
                        .append(Character.toUpperCase(Character.forDigit(c & 0xf, 16)));
            }
        }
        return "attachment;filename=\"" + fallback + "\";filename*=UTF-8''" + encoded;
    }

    /** Sent as it is inside quotes, and not percent-decoded by browsers. */
    private static boolean plain(int c) {
        return c >= 0x20 && c < 0x7f && c != '"' && c != '\\' && c != '%';
    }

    /** RFC 8187 attr-char: sent unencoded in {@code filename*}. */
    private static boolean attrChar(int c) {
        return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9'
                || "!#$&+-.^_`|~".indexOf(c) >= 0;
    }
}
