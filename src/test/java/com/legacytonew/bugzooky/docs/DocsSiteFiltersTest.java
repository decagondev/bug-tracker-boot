package com.legacytonew.bugzooky.docs;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

/**
 * The docs site's filters hide things with the {@code hidden} attribute. The site has no browser tests,
 * so this checks the source: the stylesheet must make {@code hidden} win over the components' own
 * {@code display}, and the plan filter must hide a wave with no matching slice.
 */
class DocsSiteFiltersTest {

    private static final Path ASSETS = Path.of("docs/site/assets");

    @Test
    void BUG029_hiddenBeatsTheComponentsOwnDisplay() throws Exception {
        String css = Files.readString(ASSETS.resolve("style.css")).replaceAll("\\s+", " ");
        assertThat(css).as("a [hidden] rule with display:none !important (`.slice` is display:grid)")
                .containsPattern("\\[hidden\\] ?\\{ ?display: ?none ?!important;? ?\\}");
    }

    @Test
    void BUG029_thePlanFilterHidesAWaveWithNoMatchingSlice() throws Exception {
        String js = Files.readString(ASSETS.resolve("app.js"));
        assertThat(js).as("the plan filter also hides wave cards").contains("card.hidden =");
        assertThat(js).as("and says so when nothing matches").contains("No slices have this status");
    }
}
