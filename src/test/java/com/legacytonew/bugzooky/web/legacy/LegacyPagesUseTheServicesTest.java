package com.legacytonew.bugzooky.web.legacy;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;

import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.components.application.ComponentService;
import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.identity.application.AuthService;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * W2.S4: the legacy Stripes pages and the new services work on one copy of the data. The ActionBeans
 * write through the services (Stripes' SpringInterceptor injects them), and the JSPs and type converters
 * read the same data through the managers. If either side kept its own copy, one of these fails.
 */
class LegacyPagesUseTheServicesTest extends BugzookyWebTest {

    @Autowired
    BugService bugs;

    @Autowired
    ComponentService components;

    @Autowired
    PersonService people;

    @Autowired
    AuthService auth;

    @Test
    void aBugSavedOnThePageIsWhatTheServiceHolds() {
        loginAsScooby();

        Page saved = web.get("/bugzooky/SingleBug.action?bug=2").formFor("SingleBug.action")
                .set("bug.shortDescription", "Edited on the page")
                .file("newAttachment", "notes.txt", "text/plain", "hello".getBytes(StandardCharsets.UTF_8))
                .submit("save");

        assertThat(saved.status()).as(saved.toString()).isEqualTo(302);
        Bug bug = bugs.find(2).orElseThrow();
        assertThat(bug.getShortDescription()).isEqualTo("Edited on the page");
        assertThat(bug.getAttachments()).extracting(a -> a.getName()).containsExactly("notes.txt");
    }

    @Test
    void aNewBugFromThePageGetsTheServicesNextIdAndOpenDate() {
        loginAsScooby();

        Page saved = web.get("/bugzooky/SingleBug.action").formFor("SingleBug.action")
                .set("bug.shortDescription", "New from the page")
                .set("bug.longDescription", "Saved through BugService")
                .submit("save");

        assertThat(saved.status()).as(saved.toString()).isEqualTo(302);
        assertThat(bugs.find(5)).hasValueSatisfying(b -> {
            assertThat(b.getShortDescription()).isEqualTo("New from the page");
            assertThat(b.getOpenDate()).isNotNull();
        });
    }

    @Test
    void dataChangedThroughTheServicesShowsOnThePages() {
        components.saveAndDelete(List.of(new Component("Made by a service")), new int[] {4});
        loginAsScooby();

        Page form = web.get("/bugzooky/SingleBug.action");
        List<String> offered = form.doc().select("select[name=bug.component] option").stream()
                .map(o -> o.text()).collect(Collectors.toList());

        assertThat(offered).contains("Made by a service").doesNotContain("Component 4");
        assertThat(bugListRows()).hasSize(5);
    }

    @Test
    void registeringOnThePageCreatesThePersonInTheService() {
        Page step2 = web.get("/bugzooky/Register.action").formFor("Register.action")
                .set("user.firstName", "Mystery")
                .set("user.lastName", "Inc")
                .set("user.username", "mysteryinc")
                .submit("gotoStep2");
        Page done = step2.formFor("Register.action")
                .set("user.password", "secret1")
                .set("confirmPassword", "secret1")
                .submit("register");

        assertThat(done.status()).as(done.toString()).isEqualTo(302);
        assertThat(people.findByUsername("mysteryinc")).hasValueSatisfying(p -> assertThat(p.getId()).isEqualTo(6));
        assertThat(auth.login("mysteryinc", "secret1").succeeded()).isTrue();
    }

    @Test
    void theResetHookRestoresTheSeedAndTheIds() {
        components.saveAndDelete(List.of(), new int[] {0, 1});
        bugs.save(new Bug(), null);

        assertThat(web.post("/__test/reset").status()).isEqualTo(204);

        assertThat(components.findAll()).extracting(Component::getName)
                .containsExactly("Component 0", "Component 1", "Component 2", "Component 3", "Component 4");
        assertThat(bugs.findAll()).hasSize(5);
        assertThat(bugs.save(new Bug(), null).getId()).as("ids start again").isEqualTo(5);
    }

    @Test
    void aRequestCannotReachIntoAnInjectedService() {
        Page result = web.get("/bugzooky/Login.action").formFor("Login.action")
                .set("username", "scooby")
                .set("password", "scooby")
                .add("authService", "x")
                .add("authService.people", "x")
                .submit("login");

        assertThat(result.status()).as(result.toString()).isEqualTo(302);
        assertThat(auth.login("fred", "fred").succeeded()).as("the service is untouched").isTrue();
        assertThat(loginAs("fred", "fred").status()).as("and the next request still gets it").isEqualTo(302);
    }
}
