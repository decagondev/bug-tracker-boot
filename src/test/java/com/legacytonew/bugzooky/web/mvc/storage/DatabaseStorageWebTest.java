package com.legacytonew.bugzooky.web.mvc.storage;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.support.BugzookyWebTest;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

/**
 * The pages with components and people in the database (W5.S1, ADR-015), where every read is a new object:
 * what the legacy store's shared objects did for free, the pages must do by reading the stored person.
 */
@TestPropertySource(properties = "bugzooky.storage=jpa")
class DatabaseStorageWebTest extends BugzookyWebTest {

    @Autowired
    PersonService people;

    private void rename(String firstName, String username) {
        Person scooby = people.find(0).orElseThrow();
        scooby.setFirstName(firstName);
        scooby.setUsername(username);
        people.saveAndDelete(List.of(scooby), null);
    }

    @Test
    void renamingTheLoggedInUserRenamesThemInTheHeader() {
        loginAsScooby();
        rename("Scoob", "scooby");

        assertThat(web.get("/bugs").doc().select("#loginInfo").text()).startsWith("Welcome: Scoob Doo");
    }

    @Test
    void theLoginPageFillsInTheLoggedInUsersNameAsStored() {
        loginAsScooby();
        rename("Scooby", "scoobert");

        assertThat(web.get("/login").doc().select("input[name=username]").val()).isEqualTo("scoobert");
    }

    @Test
    void aDeletedUserIsStillGreetedAsBefore() {
        loginAsScooby();
        people.saveAndDelete(List.of(), new int[] {0});

        assertThat(web.get("/bugs").doc().select("#loginInfo").text()).as("the legacy session kept its object")
                .startsWith("Welcome: Scooby Doo");
    }
}
