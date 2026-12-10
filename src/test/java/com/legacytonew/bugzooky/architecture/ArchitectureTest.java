package com.legacytonew.bugzooky.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import java.util.Arrays;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import com.legacytonew.bugzooky.testsupport.TestResetController;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Architecture guardrails. GR-12: test-only beans exist only in the test profile. GR-05 baseline
 * (W1.S12): the rules that already hold on the legacy code, so Wave 2 can't break them; the full
 * module rules follow in W2.S1.
 */
@AnalyzeClasses(packages = {"com.legacytonew.bugzooky", "net.sourceforge.stripes.examples.bugzooky"},
        importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String LEGACY = "net.sourceforge.stripes.examples.bugzooky..";
    private static final String LEGACY_DOMAIN = "net.sourceforge.stripes.examples.bugzooky.biz..";
    private static final String HOSTING = "com.legacytonew.bugzooky..";
    private static final String TEST_SUPPORT = "com.legacytonew.bugzooky.testsupport..";

    @ArchTest
    static final ArchRule testSupportBeansOnlyExistInTheTestProfile = classes()
            .that().resideInAPackage(TEST_SUPPORT).and().areMetaAnnotatedWith(Component.class)
            .should(beInOnlyTheTestProfile())
            .because("GR-12: the reset hook must return 404 outside the test profile");

    @ArchTest
    static final ArchRule nothingElseUsesTestSupport = noClasses()
            .that().resideOutsideOfPackage(TEST_SUPPORT)
            .should().dependOnClassesThat().resideInAPackage(TEST_SUPPORT)
            .because("GR-12: production code must not reach the test-only reset code");

    @ArchTest
    static final ArchRule legacyCodeDoesNotKnowItsHost = noClasses()
            .that().resideInAPackage(LEGACY)
            .should().dependOnClassesThat().resideInAPackage(HOSTING)
            .because("the legacy app stays unchanged until its wave replaces it (ADR-009)");

    @ArchTest
    static final ArchRule legacyDomainHasNoWebDependencies = noClasses()
            .that().resideInAPackage(LEGACY_DOMAIN)
            .should().dependOnClassesThat().resideInAnyPackage("javax.servlet..", "net.sourceforge.stripes.action..",
                    "net.sourceforge.stripes.controller..", "net.sourceforge.stripes.validation..",
                    "net.sourceforge.stripes.examples.bugzooky", "net.sourceforge.stripes.examples.bugzooky.ext..")
            .because("GR-05: the domain must not depend on the web layer; the legacy domain already complies");

    @ArchTest
    static final ArchRule hostingCodeOnlyTouchesTheLegacyDomainForTests = noClasses()
            .that().resideInAPackage(HOSTING).and().resideOutsideOfPackage(TEST_SUPPORT)
            .should().dependOnClassesThat().resideInAPackage(LEGACY_DOMAIN)
            .because("GR-05: until Wave 2 the hosting code only configures Stripes; it doesn't use the domain");

    private static ArchCondition<JavaClass> beInOnlyTheTestProfile() {
        return new ArchCondition<>("be annotated @Profile(\"" + TestResetController.PROFILE + "\")") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                boolean ok = item.tryGetAnnotationOfType(Profile.class)
                        .map(p -> Arrays.equals(p.value(), new String[] {TestResetController.PROFILE})).orElse(false);
                events.add(new SimpleConditionEvent(item, ok, item.getName()
                        + (ok ? " is" : " is not") + " limited to the test profile"));
            }
        };
    }
}
