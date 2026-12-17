package com.legacytonew.bugzooky.bugs.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.people.domain.Person;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/** W20.S3: only the person who wrote a comment may change or delete it, matched by id. */
class CommentTest {

    private static Person person(Integer id) {
        Person person = new Person("p" + id, "hash", "P", "Q", "p@example.test");
        person.setId(id);
        return person;
    }

    private static Comment by(Person author) {
        return new Comment(0, 2, author, Instant.EPOCH, "Text");
    }

    @Test
    void isWrittenByItsAuthorMatchedById() {
        assertThat(by(person(3)).writtenBy(person(3))).isTrue();
        assertThat(by(person(3)).writtenBy(person(4))).isFalse();
    }

    @Test
    void isWrittenByNobodyWhenEitherIsUnknown() {
        assertThat(by(null).writtenBy(person(3))).isFalse();
        assertThat(by(person(3)).writtenBy(null)).isFalse();
        assertThat(by(person(null)).writtenBy(person(null))).isFalse();
    }

    @Test
    void aNewCommentIsNotEdited() {
        assertThat(by(person(3)).editedDate()).isNull();
    }
}
