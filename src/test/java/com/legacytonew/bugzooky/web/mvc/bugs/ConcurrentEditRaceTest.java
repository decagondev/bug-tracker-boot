package com.legacytonew.bugzooky.web.mvc.bugs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.bugs.domain.ConcurrentEditException;
import com.legacytonew.bugzooky.support.BugzookyWebTest;
import com.legacytonew.bugzooky.support.Page;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/** DEV-036 (W5.S5): a bulk save that meets another save after its own check is reported as a conflict too. */
class ConcurrentEditRaceTest extends BugzookyWebTest {

    @MockitoSpyBean
    BugService bugs;

    @Test
    void aConflictBetweenTheCheckAndTheSaveIsShownNotAnError() {
        loginAsScooby();
        doThrow(new ConcurrentEditException(3)).when(bugs).saveAll(any());

        Page refused = web.get(MultiBugController.PATH + "?bugs=1&bugs=3").formFor("MultiBug.action")
                .set("bugs[1].shortDescription", "Bulk three").submit("save");

        assertThat(refused.status()).isEqualTo(200);
        assertThat(refused.body()).contains(MultiBugController.conflict(3));
        assertThat(refused.doc().select("input[name=bugs[1].version]").attr("value"))
                .isEqualTo(String.valueOf(bugs.find(3).orElseThrow().getVersion()));
    }

    @Test
    void aVersionThatIsNotANumberIsNoVersion() {
        assertThat(SingleBugController.version(" 4 ")).isEqualTo(4);
        assertThat(SingleBugController.version("four")).isNull();
        assertThat(SingleBugController.version(null)).isNull();
    }
}
