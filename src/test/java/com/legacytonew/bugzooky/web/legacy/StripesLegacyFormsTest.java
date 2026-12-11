package com.legacytonew.bugzooky.web.legacy;

import static org.assertj.core.api.Assertions.assertThat;


import net.sourceforge.stripes.examples.bugzooky.ext.ComponentFormatter;
import com.legacytonew.bugzooky.components.domain.Component;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

/** The part of the Stripes bridge that a page test can't reach, and the legacy formatter's blanks. */
class StripesLegacyFormsTest {

    private final StripesLegacyForms forms = new StripesLegacyForms();

    @Test
    void withNothingSentThereIsNoSourcePage() {
        MockHttpServletRequest request = new MockHttpServletRequest();

        assertThat(forms.sentFromAPage(request)).isFalse();
    }

    @Test
    void theLegacyComponentFormatterWritesNothingForNoComponentOrNoId() {
        ComponentFormatter formatter = new ComponentFormatter();

        assertThat(formatter.format(null)).isEmpty();
        assertThat(formatter.format(new Component("new"))).isEmpty();
    }
}
