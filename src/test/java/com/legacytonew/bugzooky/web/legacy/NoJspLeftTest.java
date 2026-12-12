package com.legacytonew.bugzooky.web.legacy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Wave 3's exit: no JSP remains. The entry address {@code /bugzooky/index.jsp} is still answered, by
 * {@link JspViewsOnlyFilter}, without a JSP behind it (Wave 3 gate). Since W4.S1 there is no JSP engine
 * either: Jasper and JSTL are gone.
 */
class NoJspLeftTest {

    @Test
    void theWebappHasNoJsp() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src/main/webapp"))) {
            List<String> jsps = files.map(Path::toString).filter(p -> p.endsWith(".jsp") || p.endsWith(".jspf")).toList();
            assertThat(jsps).isEmpty();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"org.apache.jasper.servlet.JspServlet", "jakarta.servlet.jsp.jstl.core.Config"})
    void noJspEngineOrTagLibraryIsOnTheClasspath(String className) {
        assertThatThrownBy(() -> Class.forName(className)).isInstanceOf(ClassNotFoundException.class);
    }
}
