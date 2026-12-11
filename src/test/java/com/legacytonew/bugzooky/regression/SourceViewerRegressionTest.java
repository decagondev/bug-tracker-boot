package com.legacytonew.bugzooky.regression;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import org.junit.jupiter.api.Test;

/**
 * The legacy source viewer's defect, gone with the viewer (W3.S12, DEV-003). The test failed while the
 * viewer was there.
 */
class SourceViewerRegressionTest extends BugzookyWebTest {

    @Test
    void RISK003_aMissingSourceFileIsNotFoundInsteadOfFailing() {
        loginAs("scooby", "scooby");

        assertThat(web.get("/bugzooky/view/WEB-INF/src/Nope.java").status())
                .as("the viewer passed the missing file on and failed with a 500").isEqualTo(404);
    }
}
