package com.legacytonew.bugzooky.regression;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import org.junit.jupiter.api.Test;

/**
 * BUG-021: every save of the admin people form failed with HTTP 500, because Stripes'
 * {@code EmailTypeConverter} needs JavaMail and the war didn't ship it.
 */
class AdminPeopleSaveRegressionTest extends BugzookyWebTest {

    @Test
    void BUG021_savingTheAdminPeopleFormWithANewPersonWorks() {
        loginAsScooby();
        Page admin = web.get("/bugzooky/AdministerComponents.action");
        String row = "people[" + admin.doc().select("input[type=hidden][name~=^people\\[\\d+\\]$]").size() + "]";

        Page saved = web.follow(admin.formFor("AdministerPeople.action")
                .set(row + ".username", "nopass").set(row + ".firstName", "No").set(row + ".lastName", "Pass")
                .set(row + ".email", "no@pass.tv").submit("Save"));

        assertThat(saved.status()).isEqualTo(200);
        assertThat(web.get("/bugzooky/AdministerComponents.action").doc()
                .select("input[name~=^people\\[\\d+\\]\\.username$]").eachAttr("value")).contains("nopass");
    }

    @Test
    void BUG021_aBadEmailIsAValidationErrorNotAServerError() {
        loginAsScooby();
        Page admin = web.get("/bugzooky/AdministerComponents.action");
        String row = "people[" + admin.doc().select("input[type=hidden][name~=^people\\[\\d+\\]$]").size() + "]";

        Page saved = web.follow(admin.formFor("AdministerPeople.action")
                .set(row + ".username", "bademail").set(row + ".firstName", "Bad").set(row + ".lastName", "Mail")
                .set(row + ".email", "not-an-email").submit("Save"));

        assertThat(saved.status()).isEqualTo(200);
        assertThat(saved.doc().select("div:containsOwn(Please fix the following errors:) + ol > li").eachText())
                .containsExactly("The value (not-an-email) entered is not a valid email address");
    }
}
