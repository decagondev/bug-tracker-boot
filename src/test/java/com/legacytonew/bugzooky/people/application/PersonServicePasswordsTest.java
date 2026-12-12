package com.legacytonew.bugzooky.people.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.people.adapter.InMemoryPersonRepository;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.support.SeededModules;
import org.junit.jupiter.api.Test;

/** W4.S5 (RISK-001): passwords are stored as BCrypt hashes, hashed once, and checked against the hash. */
class PersonServicePasswordsTest {

    private final PersonService people = new PersonService(new InMemoryPersonRepository(), SeededModules.PASSWORDS);

    @Test
    void aPlainPasswordIsStoredAsAHashThatMatchesIt() {
        Person p = people.save(new Person("fred", "secret1", "Fred", "Jones", null));

        assertThat(PersonService.isHashed(p.getPassword())).isTrue();
        assertThat(people.passwordMatches(p, "secret1")).isTrue();
        assertThat(people.passwordMatches(p, "secret2")).isFalse();
    }

    @Test
    void aHashIsNotHashedAgain() {
        Person p = people.save(new Person("fred", "secret1", "Fred", "Jones", null));
        String hash = p.getPassword();

        assertThat(people.save(p).getPassword()).isEqualTo(hash);
    }

    @Test
    void noPasswordStaysNoneAndMatchesNothing() {
        Person p = people.save(new Person("fred", null, "Fred", "Jones", null));

        assertThat(p.getPassword()).isNull();
        assertThat(people.passwordMatches(p, "anything")).isFalse();
        assertThat(people.passwordMatches(people.save(new Person("velma", "secret1", "V", "D", null)), null)).isFalse();
    }

    @Test
    void onlyABcryptHashCountsAsHashed() {
        assertThat(PersonService.isHashed(null)).isFalse();
        assertThat(PersonService.isHashed("secret1")).isFalse();
        assertThat(PersonService.isHashed("$2a$04$" + "a".repeat(53))).isTrue();
    }
}
