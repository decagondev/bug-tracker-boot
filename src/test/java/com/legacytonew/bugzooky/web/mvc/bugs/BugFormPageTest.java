package com.legacytonew.bugzooky.web.mvc.bugs;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

import com.legacytonew.bugzooky.web.mvc.LegacyDates;
import org.junit.jupiter.api.Test;

/** What a page test can't control: the order the fields in error arrive in. */
class BugFormPageTest {

    @Test
    void theCursorGoesToTheFirstFieldInErrorOnThePageWhateverOrderTheErrorsCameIn() {
        // Stripes' ValidationErrors is a HashMap; its order happened to match the page for every case tried.
        var lastFirst = new LinkedHashSet<>(List.of("bug.shortDescription", "bug.dueDate", "bug.owner"));

        BugFormPage page = new BugFormPage.Builder(null, lastFirst, Map.of(), new LegacyDates())
                .components(List.of()).people(List.of()).build();

        assertThat(page.focusId("bug.owner")).isNotNull();
        assertThat(page.focusScript("bug.owner")).doesNotContain("select()");
        assertThat(page.focusId("bug.shortDescription")).isNull();
        assertThat(page.focusScript("bug.dueDate")).isNull();
    }
}
