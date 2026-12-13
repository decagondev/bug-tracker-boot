package com.legacytonew.bugzooky.web.rules;

import java.util.Optional;

import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;

/**
 * An email address, read the way Stripes 1.6's {@code EmailTypeConverter} read one (the admin page's people
 * form, BHV-039): JavaMail parses the text strictly as one address, the address part is kept ("Name
 * &lt;a@b.tv&gt;" is "a@b.tv"), and it must contain "@". Case is kept and no domain rule is added, so "a@b" is
 * an address. Since W4.S3 Jakarta Mail parses it, a little differently (DEV-032). Shared by the admin page and
 * the API's people (W6.S7).
 */
public final class LegacyEmails {

    private LegacyEmails() {
    }

    /** The address, or empty if Stripes would have said "is not a valid email address". The text is trimmed. */
    public static Optional<String> read(String text) {
        try {
            String address = new InternetAddress(text.trim(), true).getAddress();
            return address != null && address.contains("@") ? Optional.of(address) : Optional.empty();
        } catch (AddressException e) {
            return Optional.empty();
        }
    }
}
