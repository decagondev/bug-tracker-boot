package com.legacytonew.bugzooky.web.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import org.junit.jupiter.api.Test;

/** W6.S3 follow-up: Swagger UI shows the contract at {@code /api-docs}, without a login, like the contract. */
class SwaggerUiTest extends BugzookyWebTest {

    @Test
    void theDocsAddressOpensSwaggerUi() {
        Page docs = web.get(ApiPaths.DOCS);

        assertThat(docs.status()).isEqualTo(302);
        assertThat(docs.location()).hasValueSatisfying(l -> assertThat(l).contains("/examples" + ApiPaths.DOCS_PAGE));
        Page ui = web.get(ApiPaths.DOCS_PAGE);
        assertThat(ui.status()).isEqualTo(200);
        assertThat(ui.body()).contains("swagger-ui");
    }

    @Test
    void theUiReadsOurContract() {
        Page config = web.get(ApiPaths.OPENAPI + "/swagger-config");

        assertThat(config.status()).isEqualTo(200);
        assertThat(config.body()).contains("\"url\":\"/examples" + ApiPaths.OPENAPI + "\"")
                .contains("\"tryItOutEnabled\":true");
    }

    @Test
    void theContractHasATitleAndNamedSections() {
        String contract = web.get(ApiPaths.OPENAPI).body();

        assertThat(contract).contains("\"title\":\"Bugzooky API\"").contains("\"version\":\"v1\"")
                .contains("\"name\":\"Bugs\"").contains("\"name\":\"Reference data\"").contains("\"name\":\"API\"")
                .doesNotContain("-controller\"");
    }
}
