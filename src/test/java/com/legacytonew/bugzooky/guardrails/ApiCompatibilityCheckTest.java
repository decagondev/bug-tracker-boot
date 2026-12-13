package com.legacytonew.bugzooky.guardrails;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * GR-14 ({@code scripts/CheckApiCompatibility.java}) on a throwaway git repository: a change to the committed
 * contract that could break a client fails, unless the major version goes up.
 */
class ApiCompatibilityCheckTest {

    private static final String CONTRACT = "docs/api/openapi-v1.json";

    /** A small contract in the API's style: one list and one create, a record with a nullable field. */
    private static final String BASE = """
            {"openapi": "3.1.0", "info": {"title": "Bugzooky", "version": "1.0"},
             "paths": {
              "/bugs": {
               "get": {"parameters": [{"name": "status", "in": "query", "required": false, "schema": {"type": "string"}}],
                       "responses": {"200": {"content": {"application/json": {"schema": {"type": "array",
                                     "items": {"$ref": "#/components/schemas/Bug"}}}}}, "401": {}}},
               "post": {"requestBody": {"content": {"application/json": {"schema": {"$ref": "#/components/schemas/BugInput"}}}},
                        "responses": {"201": {"content": {"application/json": {"schema": {"$ref": "#/components/schemas/Bug"}}}}}}
              },
              "/bugs/{id}": {"get": {"parameters": [{"name": "id", "in": "path", "required": true, "schema": {"type": "integer"}}],
                                     "responses": {"200": {"content": {"application/json": {"schema": {"$ref": "#/components/schemas/Bug"}}}}}}}
             },
             "components": {"schemas": {
              "Bug": {"type": "object", "required": ["id", "owner", "dueDate"], "properties": {
                "id": {"type": "integer"}, "dueDate": {"type": ["string", "null"]},
                "owner": {"anyOf": [{"$ref": "#/components/schemas/Person"}, {"type": "null"}]}}},
              "Person": {"type": "object", "required": ["username"], "properties": {"username": {"type": "string"}}},
              "BugInput": {"type": "object", "properties": {"priority": {"type": "string", "enum": ["High", "Low"]},
                "dueDate": {"type": ["string", "null"]}, "note": {"type": "string"}}}
             }}}
            """;

    @TempDir
    Path dir;

    private GitRepo repo;

    @BeforeEach
    void initRepository() throws Exception {
        repo = new GitRepo(dir);
        repo.write(CONTRACT, BASE);
        repo.commit("W6.S9: the contract");
    }

    @Test
    void addingOperationsAnswersAndOptionalFieldsIsCompatible() throws Exception {
        String grown = BASE
                .replace("\"401\": {}", "\"401\": {}, \"400\": {}")
                .replace("\"note\": {\"type\": \"string\"}", "\"note\": {\"type\": \"string\"}, \"tag\": {\"type\": \"string\"}")
                .replace("\"enum\": [\"High\", \"Low\"]", "\"enum\": [\"High\", \"Low\", \"Trivial\"]")
                .replace("\"id\": {\"type\": \"integer\"},", "\"id\": {\"type\": \"integer\"}, \"preview\": {\"type\": \"string\"},")
                .replace("\"/bugs/{id}\":", "\"/bugs/batch\": {\"post\": {\"responses\": {\"200\": {}}}}, \"/bugs/{id}\":")
                .replace("\"required\": false, \"schema\": {\"type\": \"string\"}}]",
                        "\"required\": false, \"schema\": {\"type\": \"string\"}}, "
                                + "{\"name\": \"q\", \"in\": \"query\", \"required\": false, \"schema\": {\"type\": \"string\"}}]");
        change(grown);

        GitRepo.Result r = check();

        assertThat(r.exit()).as(r.output()).isZero();
        assertThat(r.output()).contains("GR-14 OK: the contract is compatible");
    }

    @Test
    void removingAnOperationOrASuccessAnswerBreaks() throws Exception {
        change(BASE.replace("\"/bugs/{id}\": {\"get\"", "\"/bugs/{id}\": {\"put\"")
                .replace("\"responses\": {\"201\":", "\"responses\": {\"202\":"));

        assertBreaks("GET /bugs/{id} was removed", "POST /bugs: the 201 answer was removed");
    }

    @Test
    void anAnswerThatLosesAFieldOrMayNowBeNullBreaks() throws Exception {
        change(BASE.replace("\"required\": [\"id\", \"owner\", \"dueDate\"]", "\"required\": [\"id\", \"dueDate\"]")
                .replace("\"id\": {\"type\": \"integer\"}, \"dueDate\": {\"type\": [\"string\", \"null\"]},",
                        "\"id\": {\"type\": [\"integer\", \"null\"]},")
                .replace("\"required\": [\"username\"]", "\"required\": []"));

        // Bug is answered by three operations, so each of them is named: 4 changes, 3 times.
        assertBreaks(12, "GET /bugs 200 answer[].id may now be null", "GET /bugs 200 answer[].dueDate was removed",
                "GET /bugs 200 answer[].owner is no longer always there", "POST /bugs 201 answer.owner.username is no longer always there",
                "GET /bugs/{id} 200 answer.dueDate was removed");
    }

    @Test
    void aRequestThatNoLongerTakesWhatItTookBreaks() throws Exception {
        change(BASE.replace("\"enum\": [\"High\", \"Low\"]", "\"enum\": [\"High\"]")
                .replace("\"dueDate\": {\"type\": [\"string\", \"null\"]}, \"note\"", "\"dueDate\": {\"type\": \"string\"}, \"note\"")
                .replace("\"BugInput\": {\"type\": \"object\", \"properties\"", "\"BugInput\": {\"type\": \"object\", \"required\": [\"note\"], \"properties\"")
                .replace("\"post\": {\"requestBody\": {", "\"post\": {\"requestBody\": {\"required\": true, ")
                .replace("\"required\": false, \"schema\": {\"type\": \"string\"}", "\"required\": true, \"schema\": {\"type\": \"integer\"}"));

        assertBreaks("GET /bugs: the parameter query status is now required", "GET /bugs: the parameter query status no longer takes string",
                "POST /bugs: the request body is now required", "POST /bugs request application/json.priority no longer takes Low",
                "POST /bugs request application/json.dueDate no longer takes null", "POST /bugs request application/json.note is now required");
    }

    @Test
    void aNewRequiredParameterOrAnAnswerOfAnotherTypeBreaks() throws Exception {
        change(BASE.replace("\"required\": false, \"schema\": {\"type\": \"string\"}}]",
                        "\"required\": false, \"schema\": {\"type\": \"string\"}}, "
                                + "{\"name\": \"page\", \"in\": \"query\", \"required\": true, \"schema\": {\"type\": \"integer\"}}]")
                .replace("\"responses\": {\"200\": {\"content\": {\"application/json\": {\"schema\": {\"$ref\": \"#/components/schemas/Bug\"}}}}}}}",
                        "\"responses\": {\"200\": {\"content\": {\"text/plain\": {\"schema\": {\"type\": \"string\"}}}}}}}"));

        assertBreaks("GET /bugs: the parameter query page is new and required", "GET /bugs/{id}: the 200 answer is no longer application/json");
    }

    @Test
    void aBreakingChangeWithANewMajorVersionPasses() throws Exception {
        change(BASE.replace("\"version\": \"1.0\"", "\"version\": \"2.0\"").replace("\"/bugs/{id}\": {\"get\"", "\"/bugs/{id}\": {\"put\""));

        GitRepo.Result r = check();

        assertThat(r.exit()).as(r.output()).isZero();
        assertThat(r.output()).contains("1 breaking change(s), with a new major version");
    }

    @Test
    void aBreakingChangeBesideANewerContractPasses() throws Exception {
        repo.write("docs/api/openapi-v2.json", BASE.replace("\"/bugs/{id}\": {\"get\"", "\"/bugs/{id}\": {\"put\""));
        change(BASE.replace("\"/bugs/{id}\": {\"get\"", "\"/bugs/{id}\": {\"put\""));

        assertThat(check().exit()).isZero();
    }

    @Test
    void removingTheContractBreaksAndNoBaseContractPasses() throws Exception {
        repo.delete(CONTRACT);
        repo.write("README.md", "x");
        repo.commit("W6.S10: remove it");

        GitRepo.Result removed = check();
        assertThat(removed.exit()).isEqualTo(1);
        assertThat(removed.output()).contains("the contract docs/api/openapi-v1.json was removed");

        repo.write("README.md", "y");
        repo.commit("W6.S10: still none");
        assertThat(check().output()).contains("no contract at HEAD~1");
    }

    @Test
    void theStagedContractIsCheckedBeforeACommit() throws Exception {
        repo.write(CONTRACT, BASE.replace("\"/bugs/{id}\": {\"get\"", "\"/bugs/{id}\": {\"put\""));
        repo.git("add", "-A");

        GitRepo.Result r = check("--staged");

        assertThat(r.exit()).isEqualTo(1);
        assertThat(r.output()).contains("GET /bugs/{id} was removed");
    }

    @Test
    void aContractThatIsNotJsonOrABadUsageStopsTheCheck() throws Exception {
        assertThat(checkAfter("{\"openapi\": \"3.1.0\", \"paths\": [1, 2.5e1, true, false, null, \"\\u0041\\n\\t\\r\\b\\f\\/\"] "))
                .contains("expected '}'");
        assertThat(checkAfter("[1]")).contains("isn't a JSON object");
        assertThat(checkAfter("{} {}")).contains("text after it");
        assertThat(checkAfter("{\"a\": @}")).contains("unexpected '@'");
        assertThat(checkAfter("{\"a\": ")).contains("the JSON ends early");
        assertThat(check("--nonsense").exit()).isEqualTo(2);
    }

    private void change(String contract) throws Exception {
        repo.write(CONTRACT, contract);
        repo.commit("W6.S10: change the contract");
    }

    /** The check's output for a commit of {@code contract} after one of the base contract. */
    private String checkAfter(String contract) throws Exception {
        repo.write(CONTRACT, BASE);
        repo.git("add", "-A");
        repo.git("commit", "-q", "--no-verify", "--allow-empty", "-m", "W6.S10: the base contract again");
        change(contract);
        GitRepo.Result r = check();
        assertThat(r.exit()).as(r.output()).isEqualTo(2);
        return r.output();
    }

    private void assertBreaks(String... breaks) throws Exception {
        assertBreaks(breaks.length, breaks);
    }

    private void assertBreaks(int count, String... breaks) throws Exception {
        GitRepo.Result r = check();
        assertThat(r.exit()).as(r.output()).isEqualTo(1);
        assertThat(r.output()).contains(breaks).contains("needs a new major version");
        assertThat(r.output().lines().filter(l -> l.startsWith("GR-14: ") && !l.contains("needs a new major")))
                .as(r.output()).hasSize(count);
    }

    private GitRepo.Result check(String... args) throws Exception {
        return repo.run("CheckApiCompatibility.java", args);
    }
}
