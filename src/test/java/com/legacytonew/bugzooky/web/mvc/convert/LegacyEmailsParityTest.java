package com.legacytonew.bugzooky.web.mvc.convert;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import net.sourceforge.stripes.validation.EmailTypeConverter;
import net.sourceforge.stripes.validation.ValidationError;
import org.junit.jupiter.api.Test;

/**
 * {@link LegacyEmails} against Stripes 1.6's {@code EmailTypeConverter}, which read the people form's email
 * (W3.S10): the same text gives the same address, or an error, for every input tried, including the ones
 * probed on the running app.
 */
class LegacyEmailsParityTest {

    private static final List<String> INPUTS = List.of("a@b.tv", " a@b.tv ", "A14@B.TV", "a2@b", "Name <a1@b.tv>",
            "<a9@b.tv>", "a10@b.tv (x)", "\"q 6\"@b.tv", "a7@[1.2.3.4]", "a3@@b.tv", "a4 b@c.tv", "a5@b.tv, c@d.tv",
            "a8", "@b.tv", "a12@", "a13@b..tv", "<i>x", "a@b.tv>", "<a@b.tv", "a@-b.tv", "a.@b.tv", ".a@b.tv",
            "a..b@c.tv", "a@b_c.tv", "é@b.tv", "a@bé.tv", "a+tag@b.tv", "a@b.tv;", "group: a@b.tv;", "a@b.tv\tx",
            "\"a\"", "x@", "@", "\"\"@b.tv", "a@b.c.d.e.f", "a@b.123", "a@localhost", "mailto:a@b.tv", "a(c)@b.tv",
            "a@b.tv,", ",a@b.tv", "a b c", "Joe Q. Public <john.q.public@example.com>", "a@[ipv6:::1]",
            // only a lenient parse reads these as an address; only the "@" check refuses the group ones
            "a\\@b.tv", "\"a@b.tv\"", "<abc>", "Name <abc>", "Group:;", "a:b;", "G: ;");

    /** The address, or "invalid", the way Stripes would report it. */
    private static String legacy(String input) {
        Collection<ValidationError> errors = new ArrayList<>();
        String value = new EmailTypeConverter().convert(input.trim(), String.class, errors); // Stripes trims first
        return errors.isEmpty() ? "address " + value : "invalid";
    }

    private static String spring(String input) {
        return LegacyEmails.read(input).map(a -> "address " + a).orElse("invalid");
    }

    @Test
    void readsLikeStripes() {
        org.assertj.core.api.SoftAssertions.assertSoftly(soft -> {
            for (String input : INPUTS) {
                soft.assertThat(spring(input)).as("'%s'", input)
                        .isEqualTo(JAKARTA_MAIL_READS.getOrDefault(input, legacy(input)));
            }
        });
    }

    /**
     * DEV-032 (W4.S3): where Jakarta Mail reads an address differently from JavaMail 1.4.7, which Stripes
     * used: it refuses dots at either end of the name part, or two in a row (RFC 5322), and takes letters
     * outside ASCII (RFC 6531).
     */
    static final java.util.Map<String, String> JAKARTA_MAIL_READS = java.util.Map.of(
            "a.@b.tv", "invalid", ".a@b.tv", "invalid", "a..b@c.tv", "invalid",
            "é@b.tv", "address é@b.tv", "a@bé.tv", "address a@bé.tv");

    @Test
    void stripesReadTheDeviatingAddressesTheOtherWay() {
        JAKARTA_MAIL_READS.forEach((input, now) -> assertThat(legacy(input)).as("'%s'", input).isNotEqualTo(now));
    }

    @Test
    void theProbedCasesReadAsTheRunningAppSavedThem() {
        assertThat(LegacyEmails.read("Name <a1@b.tv>")).contains("a1@b.tv");
        assertThat(LegacyEmails.read(" NEW@Bie.TV ")).contains("NEW@Bie.TV");
        assertThat(LegacyEmails.read("a2@b")).contains("a2@b");
        assertThat(LegacyEmails.read("a10@b.tv (x)")).contains("a10@b.tv");
        assertThat(LegacyEmails.read("a3@@b.tv")).isEmpty();
        assertThat(LegacyEmails.read("a8")).isEmpty();
    }
}
