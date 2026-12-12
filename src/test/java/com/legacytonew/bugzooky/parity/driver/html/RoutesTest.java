package com.legacytonew.bugzooky.parity.driver.html;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.parity.driver.Screen;
import com.legacytonew.bugzooky.web.legacy.LegacyAddresses;
import org.junit.jupiter.api.Test;

/** The harness's route table (W4.S7) and the app's own mapping of the original's addresses (DEV-011). */
class RoutesTest {

    @Test
    void theAppMovesExactlyThePagesTheTableMoves() {
        assertThat(LegacyAddresses.MOVED.keySet()).containsExactlyInAnyOrderElementsOf(Routes.CLEAN.moved().keySet());
    }

    @Test
    void theAppSendsEachAddressWhereTheTableOpensIt() {
        for (String original : java.util.List.of("/bugzooky/BugList.action?sort=id", "/bugzooky/SingleBug.action",
                "/bugzooky/SingleBug.action?bug=3&bug.shortDescription=x", "/bugzooky/SingleBug.action?bug=",
                "/bugzooky/SingleBug.action?bug=%3Ci%3Ex%26amp%3B", "/bugzooky/MultiBug.action?bugs%5B0%5D=2",
                "/bugzooky/AdministerPeople.action", "/bugzooky/Login.action?login=&username=a",
                "/bugzooky/Logout.action", "/bugzooky/Register.action")) {
            int q = original.indexOf('?');
            String app = LegacyAddresses.newAddress(q < 0 ? original : original.substring(0, q),
                    q < 0 ? null : original.substring(q + 1), true);
            assertThat(Routes.CLEAN.address(original)).as(original).isEqualTo(app);
        }
    }

    @Test
    void theOriginalsTableKeepsEveryAddress() {
        assertThat(Routes.ORIGINAL.page(Screen.BUG_LIST)).isEqualTo("/bugzooky/BugList.action");
        assertThat(Routes.ORIGINAL.bug("<i>")).isEqualTo("/bugzooky/SingleBug.action?bug=%3Ci%3E");
        assertThat(Routes.ORIGINAL.address("/bugzooky/MultiBug.action?x=1")).isEqualTo("/bugzooky/MultiBug.action?x=1");
    }

    @Test
    void theCleanTableOpensEachScreenAndBugAtItsNewAddress() {
        assertThat(Routes.CLEAN.page(Screen.EXIT)).isEqualTo("/logout");
        assertThat(Routes.CLEAN.page(Screen.ADMIN)).isEqualTo("/admin/components");
        assertThat(Routes.CLEAN.page(Screen.BUG_FORM)).isEqualTo("/bugs/new");
        assertThat(Routes.CLEAN.bug("7")).isEqualTo("/bugs/7");
        assertThat(Routes.CLEAN.bug(" ")).isEqualTo("/bugs/new");
        assertThat(Routes.CLEAN.address("/bugzooky/AdministerBugzooky.jsp")).isEqualTo("/bugzooky/AdministerBugzooky.jsp");
    }
}
