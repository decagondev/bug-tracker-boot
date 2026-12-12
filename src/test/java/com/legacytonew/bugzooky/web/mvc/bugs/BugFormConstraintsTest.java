package com.legacytonew.bugzooky.web.mvc.bugs;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.TreeMap;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** W4.S3: the bug form's rules are Bean Validation constraints on the form, with Stripes' messages. */
class BugFormConstraintsTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void start() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void stop() {
        factory.close();
    }

    private static BugForm valid() {
        BugForm form = new BugForm();
        form.setShortDescription("short");
        form.setLongDescription("long");
        return form;
    }

    private static Map<String, String> violations(BugForm form) {
        Map<String, String> found = new TreeMap<>();
        for (ConstraintViolation<BugForm> v : validator.validate(form)) {
            found.put(v.getPropertyPath().toString(), v.getMessage());
        }
        return found;
    }

    @Test
    void aFormWithBothDescriptionsAndNoPercentIsValid() {
        assertThat(violations(valid())).isEmpty();
    }

    @Test
    void bothDescriptionsAreRequired() {
        BugForm form = new BugForm();
        form.setShortDescription(" ");
        assertThat(violations(form)).containsExactly(
                Map.entry("longDescription", "Long Description is a required field"),
                Map.entry("shortDescription", "Short Description is a required field"));
    }

    @Test
    void aDescriptionOfOnlySpacesIsMissing() {
        BugForm form = valid();
        form.setLongDescription(" \t ");
        assertThat(violations(form)).containsExactly(Map.entry("longDescription", "Long Description is a required field"));
    }

    @Test
    void percentCompleteIsFromNoneToAll() {
        for (float ok : new float[] {0f, 0.5f, 1f}) {
            BugForm form = valid();
            form.setPercentComplete(ok);
            assertThat(violations(form)).as("%s", ok).isEmpty();
        }
        for (float bad : new float[] {-0.01f, 1.01f}) {
            BugForm form = valid();
            form.setPercentComplete(bad);
            assertThat(violations(form)).as("%s", bad)
                    .containsExactly(Map.entry("percentComplete", "Percent Complete must be a number between 0 and 100"));
        }
    }
}
