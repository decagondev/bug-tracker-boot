package com.legacytonew.bugzooky.web.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/** W6.S9: the contract checker the contract tests rely on rejects every way an answer can differ. */
class OpenApiContractTest {

    private static final String JSON = "application/json";

    private static final OpenApiContract CONTRACT = OpenApiContract.parse("""
            {"paths": {
              "/things/{id}": {"get": {"responses": {
                  "200": {"content": {"application/json": {"schema": {"$ref": "#/components/schemas/Thing"}}}},
                  "404": {"content": {"application/problem+json": {"schema": {"type": "object"}}}}}},
                "delete": {"responses": {"204": {"description": "gone"}}}},
              "/things/batch": {"get": {"responses": {"200": {"content": {"application/json": {"schema":
                  {"type": "array", "items": {"type": "integer", "format": "int32"}}}}}}}},
              "/files/{id}": {"get": {"responses": {"200": {"content": {"*/*": {"schema": {"type": "string"}}}}}}},
              "/missing": {"get": {"responses": {"200": {"content": {"application/json": {"schema":
                  {"$ref": "#/components/schemas/Nowhere"}}}}}}}
            },
            "components": {"schemas": {
              "Thing": {"type": "object", "required": ["id", "name", "kind"], "properties": {
                "id": {"type": "integer", "format": "int32"},
                "name": {"type": ["string", "null"]},
                "kind": {"type": "string", "enum": ["big", "small"]},
                "due": {"type": ["string", "null"], "format": "date"},
                "at": {"type": "string", "format": "date-time"},
                "owner": {"anyOf": [{"$ref": "#/components/schemas/Owner"}, {"type": "null"}]},
                "tags": {"type": "object", "additionalProperties": {"type": "string"}},
                "open": {"type": "object", "additionalProperties": true},
                "parts": {"type": "array", "items": {"type": "integer"}}}},
              "Owner": {"type": "object", "properties": {"name": {"type": "string"}}}
            }}}""");

    private static void fits(String body) {
        CONTRACT.check("GET", "/things/1", 200, JSON, body);
    }

    private static void differs(String body, String because) {
        assertThatThrownBy(() -> fits(body)).isInstanceOf(AssertionError.class).hasMessageContaining(because);
    }

    @Test
    void anAnswerThatFitsIsNamedByItsOperationAndStatus() {
        OpenApiContract.Answer answer = CONTRACT.check("GET", "/things/7", 200, "application/json;charset=UTF-8", """
                {"id": 7, "name": null, "kind": "big", "due": "2027-01-31", "at": "2026-12-13T02:00:00Z",
                 "owner": {"name": "Fred"}, "tags": {"a": "b"}, "open": {"anything": [1]}, "parts": [1, 2]}""");

        assertThat(answer).isEqualTo(new OpenApiContract.Answer("GET", "/things/{id}", "200"));
        assertThat(answer).hasToString("GET /things/{id} 200");
        fits("{\"id\": 7, \"name\": \"x\", \"kind\": \"small\", \"owner\": null}");
    }

    @Test
    void theContractListsEveryOperationWithEachStatus() {
        assertThat(CONTRACT.documented()).hasSize(6).contains(
                new OpenApiContract.Answer("GET", "/things/{id}", "404"),
                new OpenApiContract.Answer("DELETE", "/things/{id}", "204"));
    }

    @Test
    void anOperationOrStatusTheContractLacksIsWrong() {
        assertThatThrownBy(() -> CONTRACT.check("POST", "/things/1", 200, JSON, "{}"))
                .hasMessageContaining("POST /things/1 isn't in the contract");
        assertThatThrownBy(() -> CONTRACT.check("GET", "/elsewhere", 200, JSON, "{}"))
                .hasMessageContaining("isn't in the contract");
        assertThatThrownBy(() -> CONTRACT.check("GET", "/things/1", 500, JSON, "{}"))
                .hasMessageContaining("answered 500, which the contract doesn't document");
    }

    @Test
    void aLiteralPathIsChosenBeforeAVariableOne() {
        assertThat(CONTRACT.check("GET", "/things/batch", 200, JSON, "[1, 2]").path()).isEqualTo("/things/batch");
        assertThatThrownBy(() -> CONTRACT.check("GET", "/things/batch", 200, JSON, "[\"one\"]"))
                .hasMessageContaining("$[0] is string \"one\", but the contract says integer");
    }

    @Test
    void theBodyAndItsTypeMustBeTheDocumentedOnes() {
        assertThatThrownBy(() -> CONTRACT.check("DELETE", "/things/1", 204, JSON, "{}"))
                .hasMessageContaining("a body, but the contract documents none");
        assertThatThrownBy(() -> CONTRACT.check("GET", "/things/1", 200, JSON, ""))
                .hasMessageContaining("no body, but the contract documents [application/json]");
        assertThatThrownBy(() -> CONTRACT.check("GET", "/things/1", 200, "text/html", "<p>"))
                .hasMessageContaining("content type text/html, but the contract documents [application/json]");
        assertThatThrownBy(() -> CONTRACT.check("GET", "/things/1", 200, null, "x"))
                .hasMessageContaining("content type , but");
        assertThatThrownBy(() -> CONTRACT.check("GET", "/things/1", 200, JSON, "not json"))
                .hasMessageContaining("with a body that isn't JSON");
        assertThat(CONTRACT.check("DELETE", "/things/1", 204, null, null).status()).isEqualTo("204");
        assertThat(CONTRACT.check("GET", "/files/1", 200, "image/png", "\u0089PNG").status()).isEqualTo("200");
        assertThat(CONTRACT.check("GET", "/things/1", 404, "application/problem+json", "{}").status()).isEqualTo("404");
    }

    @Test
    void aFieldMustBeRequiredOrDescribedAndOfItsType() {
        differs("{\"id\": 1, \"kind\": \"big\"}", "$.name is missing, but the contract requires it");
        differs("{\"id\": 1, \"name\": null, \"kind\": \"big\", \"extra\": 1}", "$.extra is in the answer, but not in the contract");
        differs("{\"id\": \"1\", \"name\": null, \"kind\": \"big\"}", "$.id is string \"1\", but the contract says integer");
        differs("{\"id\": 1, \"name\": 5, \"kind\": \"big\"}", "but the contract says string or null");
        differs("{\"id\": 1, \"name\": null, \"kind\": null}", "$.kind is null, but the contract says string");
        differs("{\"id\": 1, \"name\": null, \"kind\": \"huge\"}", "$.kind is \"huge\", which isn't one of");
        differs("{\"id\": 1, \"name\": null, \"kind\": \"big\", \"parts\": [1, \"two\"]}", "$.parts[1] is string");
        differs("{\"id\": 1, \"name\": null, \"kind\": \"big\", \"tags\": {\"a\": 1}}", "$.tags.a is");
        differs("{\"id\": 1, \"name\": null, \"kind\": \"big\", \"owner\": {\"name\": 3}}", "$.owner fits none of the contract's choices");
        differs("{\"id\": 1, \"name\": null, \"kind\": \"big\", \"owner\": {\"name\": \"x\", \"age\": 9}}", "$.owner fits none");
    }

    @Test
    void aFormatTheContractNamesIsChecked() {
        differs("{\"id\": 1, \"name\": null, \"kind\": \"big\", \"due\": \"31/01/2027\"}", "$.due is \"31/01/2027\", not a date");
        differs("{\"id\": 1, \"name\": null, \"kind\": \"big\", \"at\": \"2026-12-13\"}", "not a date-time");
        differs("{\"id\": 4294967296, \"name\": null, \"kind\": \"big\"}", "$.id is 4294967296, beyond the contract's int32");
        fits("{\"id\": 2147483647, \"name\": null, \"kind\": \"big\", \"due\": null}");
    }

    @Test
    void everyProblemIsListedTogether() {
        assertThatThrownBy(() -> fits("{\"id\": \"1\", \"kind\": \"huge\"}"))
                .hasMessageContaining("$.name is missing").hasMessageContaining("$.id is string")
                .hasMessageContaining("$.kind is \"huge\"").hasMessageContaining("GET /things/{id} answered 200");
    }

    @Test
    void aReferenceToNothingIsAnErrorInTheContract() {
        assertThatThrownBy(() -> CONTRACT.check("GET", "/missing", 200, JSON, "{}"))
                .hasMessageContaining("refers to #/components/schemas/Nowhere, which it doesn't hold");
    }
}
