package com.legacytonew.bugzooky.web.mvc.bugs;

import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.bugs.domain.Attachment;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.regex.Pattern;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.support.RequestContextUtils;

/**
 * Downloads an attachment (BHV-030), replacing {@code DownloadAttachmentActionBean} (W3.S7) at the same
 * address. The bytes, content type (with {@code ;charset=UTF-8}, as Stripes sent it) and language are
 * the original's. Two things change:
 * <ul>
 * <li>An address that names no attachment is 404 (DEV-002): before, a missing bug or position was a 500,
 * and a position or bug id that isn't a number was Stripes' developer error report, with HTTP 200.</li>
 * <li>The file name always reaches the browser (DEV-012). A name the original sent as it was still is;
 * any other gets an ASCII stand-in and the exact name in RFC 6266's {@code filename*}. Before, a name
 * outside ISO-8859-1 lost the header (BUG-017), and the browser then showed the file as one of the
 * application's pages, running any script in an uploaded HTML file (BUG-039).</li>
 * </ul>
 */
@Controller
public class AttachmentController {

    public static final String PATH = "/attachment/{bug}/{index}";
    /** A position, as the original's number converter read one (a sign, grouping and decimals aside). */
    private static final Pattern WHOLE_NUMBER = Pattern.compile("-?\\d+");

    private final BugService bugs;

    public AttachmentController(BugService bugs) {
        this.bugs = bugs;
    }

    @GetMapping(PATH)
    public void download(@PathVariable("bug") String bugId, @PathVariable("index") String index,
            HttpServletRequest request, HttpServletResponse response) throws IOException {
        Optional<Attachment> found = bug(bugId).flatMap(bug -> attachment(bug, index));
        if (found.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Attachment attachment = found.get();
        byte[] data = attachment.getData();
        // In Stripes' order: the encoding first, so a content type without a charset gets ";charset=UTF-8".
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(attachment.getContentType());
        response.setLocale(RequestContextUtils.getLocale(request));
        response.setHeader("Content-Disposition", contentDisposition(attachment.getName()));
        response.setContentLength(data.length);
        response.getOutputStream().write(data);
    }

    /** As the legacy {@code BugTypeConverter}: the trimmed text as an int. */
    private Optional<Bug> bug(String text) {
        try {
            return bugs.find(Integer.parseInt(text.trim()));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    private Optional<Attachment> attachment(Bug bug, String text) {
        String trimmed = text.trim();
        if (!WHOLE_NUMBER.matcher(trimmed).matches()) {
            return Optional.empty();
        }
        try {
            return bugs.attachment(bug, Integer.parseInt(trimmed));
        } catch (NumberFormatException e) { // too long for an int
            return Optional.empty();
        }
    }

    /**
     * The download's Content-Disposition (DEV-012). A name of printable ASCII without {@code "},
     * {@code \} or {@code %} is sent as the original sent it. Any other is sent twice, per RFC 6266: as
     * {@code filename}, with each of those characters replaced by {@code _}, for old clients; and
     * exactly, as {@code filename*} in UTF-8 (RFC 8187), which browsers prefer. No name: just
     * "attachment", so the file is still saved rather than shown.
     */
    static String contentDisposition(String name) {
        if (name == null) {
            return "attachment";
        }
        if (name.codePoints().allMatch(AttachmentController::plain)) {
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
