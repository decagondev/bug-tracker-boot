package com.legacytonew.bugzooky.parity.driver.html;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.parity.driver.Screen;
import org.junit.jupiter.api.Test;

class RoutesTest {

    @Test
    void theOriginalsPagesAreWhereStripesBoundThem() {
        assertThat(Routes.ORIGINAL.page(Screen.BUG_LIST)).isEqualTo("/bugzooky/BugList.action");
        assertThat(Routes.ORIGINAL.page(Screen.EXIT)).isEqualTo("/bugzooky/Logout.action");
        assertThat(Routes.ORIGINAL.page(Screen.NOT_FOUND)).isNull();
        assertThat(Routes.ORIGINAL.bug("<i>")).isEqualTo("/bugzooky/SingleBug.action?bug=%3Ci%3E");
        assertThat(Routes.ORIGINAL.address("/bugzooky/MultiBug.action?x=1")).isEqualTo("/bugzooky/MultiBug.action?x=1");
    }
}
