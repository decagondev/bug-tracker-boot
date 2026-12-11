package com.legacytonew.bugzooky.web.mvc.convert;

import java.util.Optional;

import javax.mail.internet.AddressException;
import javax.mail.internet.InternetAddress;

/**
 * An email address, read the way Stripes 1.6's {@code EmailTypeConverter} read one (the admin page's people
 * form, BHV-039): JavaMail parses the text strictly as one address, the address part is kept ("Name
 * &lt;a@b.tv&gt;" is "a@b.tv"), and it must contain "@". Case is kept and no domain rule is added, so "a@b" is
 * an address. Wave 4 replaces this with Bean Validation's {@code @Email}, with the javax packages.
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
