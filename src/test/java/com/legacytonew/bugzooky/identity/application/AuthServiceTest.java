package com.legacytonew.bugzooky.identity.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.legacytonew.bugzooky.identity.application.AuthService.LoginResult;
import com.legacytonew.bugzooky.identity.application.AuthService.LoginResult.Outcome;
import com.legacytonew.bugzooky.identity.application.AuthService.RegistrationProblem;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.support.SeededModules;
import org.junit.jupiter.api.Test;

class AuthServiceTest {

    private final SeededModules app = new SeededModules();
    private final AuthService auth = app.auth;

    @Test
    void theRightPasswordLogsInAndTheUsernameIgnoresCase() {
        LoginResult result = auth.login("SCOOBY", "scooby");

        assertThat(result.succeeded()).isTrue();
        assertThat(result.person().getId()).isZero();
    }

    @Test
    void aWrongPasswordFailsAndPasswordsAreCaseSensitive() {
        assertThat(auth.login("scooby", "wrong")).isEqualTo(new LoginResult(Outcome.WRONG_PASSWORD, null));
        assertThat(auth.login("scooby", "Scooby").outcome()).isEqualTo(Outcome.WRONG_PASSWORD);
        assertThat(auth.login("scooby", null).succeeded()).isFalse();
    }

    @Test
    void anUnknownUsernameIsReportedBeforeThePasswordIsLookedAt() {
        assertThat(auth.login("nobody", "scooby")).isEqualTo(new LoginResult(Outcome.UNKNOWN_USERNAME, null));
        assertThat(auth.login(null, null).outcome()).isEqualTo(Outcome.UNKNOWN_USERNAME);
    }

    @Test
    void aPersonWithNoPasswordCantLogInWithAnyPassword() {
        app.people.saveAndDelete(List.of(new Person("adminmade", null, "A", "M", "a@example.test")), null);

        assertThat(auth.login("adminmade", "anything")).as("was a NullPointerException (BUG-009, DEV-009)")
                .isEqualTo(new LoginResult(Outcome.WRONG_PASSWORD, null));
        assertThat(auth.login("adminmade", "").outcome()).isEqualTo(Outcome.WRONG_PASSWORD);
    }

    @Test
    void registrationNeedsAFreeUsernameIgnoringCase() {
        assertThat(auth.registrationProblems("Fred", "secret", "secret"))
                .containsExactly(RegistrationProblem.USERNAME_TAKEN);
        assertThat(auth.registrationProblems("newuser", "secret", "secret")).isEmpty();
    }

    @Test
    void aGivenConfirmationMustMatchExactly() {
        assertThat(auth.registrationProblems("newuser", "secret", "Secret"))
                .containsExactly(RegistrationProblem.PASSWORDS_DIFFER);
        assertThat(auth.registrationProblems("velma", "secret", "other"))
                .containsExactlyInAnyOrder(RegistrationProblem.USERNAME_TAKEN, RegistrationProblem.PASSWORDS_DIFFER);
        assertThat(auth.registrationProblems("newuser", "secret", null))
                .as("step 1 has no confirmation yet").isEmpty();
    }

    @Test
    void registeringSavesThePersonWithTheNextIdSoTheyCanLogIn() {
        Person registered = auth.register(new Person("newuser", "secret", "New", "User", null));

        assertThat(registered.getId()).isEqualTo(6);
        assertThat(auth.login("newuser", "secret").person()).isSameAs(registered);
    }
}
