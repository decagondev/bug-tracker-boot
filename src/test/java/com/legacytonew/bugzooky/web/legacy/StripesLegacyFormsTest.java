package com.legacytonew.bugzooky.web.legacy;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;

import net.sourceforge.stripes.examples.bugzooky.ext.ComponentFormatter;
import com.legacytonew.bugzooky.components.domain.Component;
import net.sourceforge.stripes.validation.SimpleError;
import net.sourceforge.stripes.validation.ValidationError;
import net.sourceforge.stripes.validation.ValidationErrors;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

/** The parts of the Stripes bridge that a page test can't reach, and the legacy formatter's blanks. */
class StripesLegacyFormsTest {

    private final StripesLegacyForms forms = new StripesLegacyForms();

    private static ValidationError error(String field, String message) {
        SimpleError e = new SimpleError(message);
        e.setFieldName(field);
        return e;
    }

    @Test
    void withNothingForwardedThereIsNoBoundValueAndNoErrors() {
        MockHttpServletRequest request = new MockHttpServletRequest();

        assertThat(forms.boundValue(request, "bug", Object.class)).isEmpty();
        assertThat(forms.errors(request)).isEmpty();
        assertThat(forms.fieldsInError(request)).isEmpty();
        assertThat(forms.hasErrors(request, "bug")).isFalse();
    }

    @Test
    void errorsSortAsStripesErrorsTagSortsThem() {
        Comparator<ValidationError> order = StripesLegacyForms::compareAsErrorsTag;
        TreeSet<ValidationError> sorted = new TreeSet<>(order);
        ValidationError owner = error("bug.owner", "o");
        ValidationError component1 = error("bug.component", "c1");
        ValidationError component2 = error("bug.component", "c2");
        ValidationError global = error(ValidationErrors.GLOBAL_ERROR, "g");
        ValidationError unnamed = error(null, "n");
        sorted.addAll(List.of(owner, component1, global, component2, owner, unnamed));

        assertThat(sorted).as("form-wide first, by name, a field's own in order, the same error once")
                .containsExactly(global, unnamed, component1, component2, owner);
        assertThat(order.compare(error(null, "a"), error(null, "b"))).isZero();
    }

    @Test
    void theLegacyComponentFormatterWritesNothingForNoComponentOrNoId() {
        ComponentFormatter formatter = new ComponentFormatter();

        assertThat(formatter.format(null)).isEmpty();
        assertThat(formatter.format(new Component("new"))).isEmpty();
    }
}
