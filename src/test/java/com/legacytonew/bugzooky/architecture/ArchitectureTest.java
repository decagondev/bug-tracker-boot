package com.legacytonew.bugzooky.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import java.util.Arrays;
import java.util.stream.Stream;

import com.tngtech.archunit.base.DescribedPredicate;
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
 * Architecture guardrails. GR-12: test-only beans exist only in the test profile. GR-05: how the legacy
 * Stripes code and the new modules may meet (baseline W1.S12, rewritten in W2.S4 when the legacy code
 * started calling the services); the module rules themselves are in {@code ModuleRulesTest}.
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

    /** The packages the legacy code may use since W2.S4: each feature's services and domain types. */
    private static final String[] SERVICES_AND_DOMAIN = Stream.of("bugs", "components", "people", "identity")
            .flatMap(m -> Stream.of("com.legacytonew.bugzooky." + m + ".application",
                    "com.legacytonew.bugzooky." + m + ".domain"))
            .toArray(String[]::new);

    @ArchTest
    static final ArchRule legacyCodeUsesOnlyServicesAndDomainTypes = noClasses()
            .that().resideInAPackage(LEGACY)
            .should().dependOnClassesThat(DescribedPredicate.and(
                    JavaClass.Predicates.resideInAPackage(HOSTING),
                    DescribedPredicate.not(JavaClass.Predicates.resideInAnyPackage(SERVICES_AND_DOMAIN))))
            .because("GR-05 (W2.S4): the Stripes code reaches the new modules only through their services and "
                    + "domain types, never ports, adapters, the composition root or the hosting code");

    @ArchTest
    static final ArchRule onlyTheJspsUseTheManagers = noClasses()
            .that().haveSimpleNameNotEndingWith("Manager")
            .should().dependOnClassesThat().haveSimpleNameEndingWith("Manager")
            .because("ActionBeans (W2.S4) and type converters (W2.S5) get services through @SpringBean; the "
                    + "managers are left only for the JSPs' <jsp:useBean>, until Wave 3 replaces the JSPs");

    @ArchTest
    static final ArchRule legacyDomainHasNoWebDependencies = noClasses()
            .that().resideInAPackage(LEGACY_DOMAIN).and().haveSimpleNameNotEndingWith("Manager")
            .should().dependOnClassesThat().resideInAnyPackage("javax.servlet..", "net.sourceforge.stripes.action..",
                    "net.sourceforge.stripes.controller..", "net.sourceforge.stripes.validation..",
                    "net.sourceforge.stripes.examples.bugzooky", "net.sourceforge.stripes.examples.bugzooky.ext..")
            .because("GR-05: the domain must not depend on the web layer. Exception since W2.S4: the managers, "
                    + "now read-only windows onto the services that look them up through the Stripes request");

    @ArchTest
    static final ArchRule newCodeNeverUsesTheLegacyDomain = noClasses()
            .that().resideInAPackage(HOSTING)
            .should().dependOnClassesThat().resideInAPackage(LEGACY_DOMAIN)
            .because("GR-05 (W2.S4): the new code has its own domain; the test reset hook no longer needs "
                    + "the legacy managers either");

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
