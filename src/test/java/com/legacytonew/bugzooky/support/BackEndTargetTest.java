package com.legacytonew.bugzooky.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;
import org.junit.jupiter.api.Test;

/** W14.S2, ADR-021: which back end a web test talks to, the embedded one or one named on the command line. */
class BackEndTargetTest {

    private static final URI EMBEDDED = URI.create("http://localhost:4321/examples");

    @Test
    void aTestThatChecksAnyBackEndTalksToTheOneNamed() {
        assertThat(BackEndTarget.choose("http://localhost:8787/examples/", true, EMBEDDED))
                .isEqualTo(URI.create("http://localhost:8787/examples"));
    }

    @Test
    void withNoneNamedItTalksToTheEmbeddedOne() {
        assertThat(BackEndTarget.choose(null, true, EMBEDDED)).isEqualTo(EMBEDDED);
        assertThat(BackEndTarget.choose(" ", true, EMBEDDED)).isEqualTo(EMBEDDED);
    }

    @Test
    void aTestTiedToTheJavaBackEndIgnoresTheOneNamed() {
        assertThat(BackEndTarget.choose("http://localhost:8787/examples", false, EMBEDDED)).isEqualTo(EMBEDDED);
    }

    @Test
    void anAddressThatIsNoWebAddressIsRefusedRatherThanQuietlyIgnored() {
        assertThatThrownBy(() -> BackEndTarget.choose("localhost:8787", true, EMBEDDED))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("api.external");
    }
}
