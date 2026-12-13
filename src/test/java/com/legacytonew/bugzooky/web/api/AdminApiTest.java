package com.legacytonew.bugzooky.web.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * W6.S7: components and people can be added, changed and deleted through the API, with the admin page's
 * rules (BHV-038, BHV-039): a component's name 3 to 25 characters after trimming; a person's username 3 to
 * 15 and unused by anyone else ignoring case (DEV-030), first and last names required and at most 25, an
 * email optional and read as the page reads one, a password of 6 to 20 for a new person (DEV-009). A deleted
 * component or person stays on the bugs that name them (BHV-040). Any logged-in user can administer (BHV-042).
 */
class AdminApiTest extends BugzookyWebTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String COMPONENTS = ApiPaths.BASE + "/components";
    private static final String PEOPLE = ApiPaths.BASE + "/people";

    private static JsonNode json(Page page) {
        return JSON.readTree(page.body());
    }

    private static List<String> fields(Page refused) {
        assertThat(refused.status()).as(refused.body()).isEqualTo(400);
        assertThat(refused.header("Content-Type")).hasValueSatisfying(t -> assertThat(t).startsWith("application/problem+json"));
        return json(refused).get("errors").valueStream().map(e -> e.get("field").asString()).toList();
    }

    private static void assertProblem(Page page, int status) {
        assertThat(page.status()).as(page.body()).isEqualTo(status);
        assertThat(page.header("Content-Type")).hasValueSatisfying(t -> assertThat(t).startsWith("application/problem+json"));
    }

    private static String person(String username, String password) {
        return """
                {"username": "%s", "firstName": "Fred", "lastName": "Jones", "email": "Fred <fred@mystery.inc>"%s}"""
                .formatted(username, password == null ? "" : ", \"password\": \"" + password + "\"");
    }

    @Test
    void aComponentIsAddedRenamedAndDeleted() {
        loginAsScooby();

        Page added = web.json("POST", COMPONENTS, "{\"name\": \"  Printer  \"}");

        assertThat(added.status()).as(added.body()).isEqualTo(201);
        assertThat(added.location()).hasValue("/examples" + COMPONENTS + "/5");
        assertThat(json(added).get("name").asString()).as("trimmed, as the page").isEqualTo("Printer");
        assertThat(json(web.get(COMPONENTS + "/5")).get("name").asString()).isEqualTo("Printer");

        Page renamed = web.json("PUT", COMPONENTS + "/5", "{\"name\": \"Scanner\"}");
        assertThat(renamed.status()).as(renamed.body()).isEqualTo(200);
        assertThat(json(renamed).get("name").asString()).isEqualTo("Scanner");

        assertThat(web.send("DELETE", COMPONENTS + "/5").status()).isEqualTo(403); // no CSRF header
        Page deleted = deleteWithToken(COMPONENTS + "/5");
        assertThat(deleted.status()).as(deleted.body()).isEqualTo(204);
        assertProblem(web.get(COMPONENTS + "/5"), 404);
        assertThat(json(web.get(COMPONENTS)).valueStream().map(c -> c.get("name").asString())).doesNotContain("Scanner");
        assertProblem(deleteWithToken(COMPONENTS + "/5"), 404);
    }

    @Test
    void aComponentNameIsThreeToTwentyFiveCharactersAfterTrimming() {
        loginAsScooby();

        assertThat(fields(web.json("POST", COMPONENTS, "{\"name\": \"   \"}"))).containsExactly("name");
        assertThat(fields(web.json("POST", COMPONENTS, "{}"))).containsExactly("name");
        assertThat(fields(web.json("POST", COMPONENTS, "{\"name\": \" ab \"}"))).containsExactly("name");
        assertThat(fields(web.json("PUT", COMPONENTS + "/1", "{\"name\": \"%s\"}".formatted("x".repeat(26)))))
                .containsExactly("name");
        assertThat(web.json("POST", COMPONENTS, "{\"name\": \"abc\"}").status()).isEqualTo(201);
        assertThat(web.json("POST", COMPONENTS, "{\"name\": \"%s\"}".formatted("x".repeat(25))).status()).isEqualTo(201);
        assertThat(web.json("POST", COMPONENTS, "{\"name\": \"abc\"}").status()).as("names may repeat").isEqualTo(201);
        assertProblem(web.json("PUT", COMPONENTS + "/99", "{\"name\": \"Nobody\"}"), 404);
    }

    @Test
    void aDeletedComponentOrPersonStaysOnTheirBugs() {
        loginAsScooby();
        JsonNode bug = json(web.get(ApiPaths.BASE + "/bugs/1"));
        int component = bug.get("component").get("id").asInt();
        int owner = bug.get("owner").get("id").asInt();

        assertThat(deleteWithToken(COMPONENTS + "/" + component).status()).isEqualTo(204);
        assertThat(deleteWithToken(PEOPLE + "/" + owner).status()).isEqualTo(204);

        JsonNode after = json(web.get(ApiPaths.BASE + "/bugs/1"));
        assertThat(after.get("component")).isEqualTo(bug.get("component"));
        assertThat(after.get("owner")).isEqualTo(bug.get("owner"));
    }

    @Test
    void aPersonIsAddedWithAPasswordTheyCanLogInWith() {
        loginAsScooby();

        Page added = web.json("POST", PEOPLE, person("fred2", "ascot1"));

        assertThat(added.status()).as(added.body()).isEqualTo(201);
        assertThat(added.location()).hasValue("/examples" + PEOPLE + "/6");
        JsonNode fred = json(added);
        assertThat(fred.get("username").asString()).isEqualTo("fred2");
        assertThat(fred.get("email").asString()).as("the address part, as the page").isEqualTo("fred@mystery.inc");
        assertThat(fred.has("password")).isFalse();
        assertThat(added.body()).doesNotContain("ascot1");
        assertThat(json(web.get(PEOPLE + "/6")).get("lastName").asString()).isEqualTo("Jones");

        startNewSession();
        assertThat(loginAs("fred2", "ascot1").status()).as("the new person can log in").isEqualTo(302);
    }

    @Test
    void aPersonsRulesAreThePagesAndEveryBrokenOneIsNamed() {
        loginAsScooby();

        Page refused = web.json("POST", PEOPLE, """
                {"username": "ab", "firstName": " ", "lastName": "%s", "email": "not an address", "password": "short"}"""
                .formatted("x".repeat(26)));

        assertThat(fields(refused)).containsExactly("username", "firstName", "lastName", "email", "password");
        assertThat(fields(web.json("POST", PEOPLE, "{}"))).containsExactly("username", "firstName", "lastName", "password");
        assertThat(fields(web.json("POST", PEOPLE, person("x".repeat(16), "%s".formatted("p".repeat(21))))))
                .containsExactly("username", "password");
        assertThat(web.json("POST", PEOPLE, person("abc", "p".repeat(6)).replace(", \"email\": \"Fred <fred@mystery.inc>\"", ""))
                .status()).as("email optional; 3 and 6 allowed").isEqualTo(201);
        assertThat(web.json("POST", PEOPLE, person("x".repeat(15), "p".repeat(20))).status()).isEqualTo(201);
    }

    @Test
    void aUsernameSomeoneElseHasIsRefusedIgnoringCase() {
        loginAsScooby();

        Page taken = web.json("POST", PEOPLE, person("SHAGGY", "ascot1"));

        assertThat(fields(taken)).containsExactly("username");
        assertThat(taken.body()).contains("SHAGGY").contains("taken");
        JsonNode shaggy = json(web.get(PEOPLE + "/1"));
        Page ownCase = web.json("PUT", PEOPLE + "/1", """
                {"username": "Shaggy", "firstName": "%s", "lastName": "%s"}"""
                .formatted(shaggy.get("firstName").asString(), shaggy.get("lastName").asString()));
        assertThat(ownCase.status()).as("a person may change the case of their own").isEqualTo(200);
        assertThat(fields(web.json("PUT", PEOPLE + "/1", """
                {"username": "scooby", "firstName": "S", "lastName": "R"}"""))).containsExactly("username");
        assertThat(deleteWithToken(PEOPLE + "/2").status()).isEqualTo(204);
        assertThat(web.json("POST", PEOPLE, person("scrappy", "ascot1")).status())
                .as("a deleted person's name is free").isEqualTo(201);
    }

    @Test
    void aChangeKeepsThePasswordAndCannotSetOne() {
        loginAsScooby();

        Page changed = web.json("PUT", PEOPLE + "/0", """
                {"username": "scooby", "firstName": "Scooby", "lastName": "Doo", "email": ""}""");

        assertThat(changed.status()).as(changed.body()).isEqualTo(200);
        assertThat(json(changed).get("lastName").asString()).isEqualTo("Doo");
        assertThat(json(changed).get("email").isNull()).as("a blank email clears it").isTrue();
        assertThat(fields(web.json("PUT", PEOPLE + "/0", person("scooby", "taken0")))).containsExactly("password");
        startNewSession();
        assertThat(loginAs("scooby", "scooby").status()).as("the password is unchanged").isEqualTo(302);
        loginAsScooby();
        assertProblem(web.json("PUT", PEOPLE + "/99", person("nobody", null)), 404);
        assertProblem(deleteWithToken(PEOPLE + "/99"), 404);
    }

    /** W6.S10: the admin page's save, all or nothing (BHV-038): renames and additions, then deletions. */
    @Test
    void aComponentBatchRenamesAddsAndDeletesInOneSave() {
        loginAsScooby();

        Page saved = web.json("POST", COMPONENTS + "/batch", """
                {"save": [{"id": 1, "name": " Renamed One "}, {"name": "Brand New"}], "delete": [2, 3]}""");

        assertThat(saved.status()).as(saved.body()).isEqualTo(200);
        assertThat(json(saved).valueStream().map(c -> c.get("name").asString()).toList())
                .containsExactly("Component 0", "Renamed One", "Component 4", "Brand New");
        assertThat(web.json("POST", COMPONENTS + "/batch", "{\"delete\": [4]}").status()).as("only deletions").isEqualTo(200);
        assertThat(web.json("POST", COMPONENTS + "/batch", "{}").status()).as("nothing to do").isEqualTo(200);
    }

    @Test
    void aRefusedComponentBatchChangesNothingAndNamesEachRow() {
        loginAsScooby();

        Page refused = web.json("POST", COMPONENTS + "/batch", """
                {"save": [{"id": 1, "name": "Renamed One"}, {"id": 2, "name": "ab"}, {"name": " "}, {"id": 99, "name": "Ghost"}],
                 "delete": [0, 98]}""");

        assertThat(fields(refused)).containsExactly("save[1].name", "save[2].name", "save[3].id", "delete[1]");
        assertThat(json(web.get(COMPONENTS)).valueStream().map(c -> c.get("name").asString()).toList())
                .containsExactly("Component 0", "Component 1", "Component 2", "Component 3", "Component 4");
        assertThat(fields(web.json("POST", COMPONENTS + "/batch", "{\"save\": [null]}"))).containsExactly("save[0]");
    }

    @Test
    void aPeopleBatchChangesAddsAndDeletesInOneSave() {
        loginAsScooby();

        Page saved = web.json("POST", PEOPLE + "/batch", """
                {"save": [{"id": 1, "username": "shaggy2", "firstName": "Norville", "lastName": "Rogers"},
                          {"username": "fred2", "firstName": "Fred", "lastName": "Jones", "email": "f@mystery.inc", "password": "ascot1"}],
                 "delete": [3]}""");

        assertThat(saved.status()).as(saved.body()).isEqualTo(200);
        assertThat(json(saved).valueStream().map(p -> p.get("username").asString()).toList())
                .containsExactly("scooby", "shaggy2", "scrappy", "velma", "fred", "fred2");
        startNewSession();
        assertThat(loginAs("fred2", "ascot1").status()).as("the new person can log in").isEqualTo(302);
    }

    @Test
    void aRefusedPeopleBatchChangesNothingAndNamesEachRow() {
        loginAsScooby();

        Page refused = web.json("POST", PEOPLE + "/batch", """
                {"save": [{"id": 1, "username": "shaggy2", "firstName": "Norville", "lastName": "Rogers"},
                          {"id": 2, "username": "SCOOBY", "firstName": "", "lastName": "Doo", "password": "nope00"},
                          {"username": "newbie", "firstName": "New", "lastName": "Bie", "email": "bad"},
                          {"username": "Shaggy2", "firstName": "Twin", "lastName": "Two", "password": "ascot1"}]}""");

        assertThat(fields(refused)).containsExactly("save[1].username", "save[1].firstName", "save[1].password",
                "save[2].email", "save[2].password", "save[3].username");
        assertThat(json(web.get(PEOPLE + "/1")).get("username").asString()).isEqualTo("shaggy");
        Page swapped = web.json("POST", PEOPLE + "/batch", """
                {"save": [{"id": 0, "username": "shaggy", "firstName": "Scooby", "lastName": "Doo"},
                          {"id": 1, "username": "scooby", "firstName": "Shaggy", "lastName": "Rogers"}]}""");
        assertThat(swapped.status()).as("two people may swap usernames in one save").isEqualTo(200);
        assertThat(fields(web.json("POST", PEOPLE + "/batch", "{\"save\": [null]}"))).containsExactly("save[0]");
        assertThat(fields(web.json("POST", PEOPLE + "/batch", "{\"save\": [{\"id\": 99, \"username\": \"ghost\", "
                + "\"firstName\": \"G\", \"lastName\": \"H\"}], \"delete\": [97]}"))).containsExactly("save[0].id", "delete[0]");
    }

    private Page deleteWithToken(String path) {
        return web.json("DELETE", path, "");
    }
}
