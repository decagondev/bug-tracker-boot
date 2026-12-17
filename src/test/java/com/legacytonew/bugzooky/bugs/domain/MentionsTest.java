package com.legacytonew.bugzooky.bugs.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** W22.S3: the {@code @username} mentions in a comment. */
class MentionsTest {

    @Test
    void findsEachNameOnceLowerCaseInOrderLessAFullStop() {
        assertThat(Mentions.in("@Velma, ask @shaggy.d-o_1... and @velma again (@fred)"))
                .containsExactly("velma", "shaggy.d-o_1", "fred");
    }

    @Test
    void anAtAfterALetterDigitUnderscoreOrAtIsNoMentionNorIsABareOne() {
        assertThat(Mentions.in("mail@daphne 2@x _@y @@z @ @. @-")).isEmpty();
        assertThat(Mentions.in("")).isEmpty();
        assertThat(Mentions.in(null)).isEmpty();
        assertThat(Mentions.in("x\n@daphne")).containsExactly("daphne");
    }

    @Test
    void anEditsNewMentionsAreThoseTheOldTextLacked() {
        assertThat(Mentions.added("To @velma", "To @Velma and @daphne")).containsExactly("daphne");
        assertThat(Mentions.added("To @velma", "To nobody")).isEmpty();
    }
}
