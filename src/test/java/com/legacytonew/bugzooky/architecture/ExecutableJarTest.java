package com.legacytonew.bugzooky.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;

import com.legacytonew.bugzooky.BugzookyApplication;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.servlet.support.SpringBootServletInitializer;

/** W4.S4: the app is an executable jar; nothing is left of the war. */
class ExecutableJarTest {

    @Test
    void theBuildPackagesAJar() throws Exception {
        assertThat(Files.readString(Path.of("pom.xml"))).contains("<packaging>jar</packaging>");
    }

    @Test
    void theApplicationNeedsNoServletContainerToStartIt() {
        assertThat(SpringBootServletInitializer.class.isAssignableFrom(BugzookyApplication.class)).isFalse();
    }

    @Test
    void theLayoutFilesAreOnTheClasspathNotInAWebappFolder() {
        assertThat(Path.of("src/main/webapp")).doesNotExist();
        assertThat(BugzookyApplication.class.getResource("/static/bugzooky/bugzooky.css")).isNotNull();
    }
}
