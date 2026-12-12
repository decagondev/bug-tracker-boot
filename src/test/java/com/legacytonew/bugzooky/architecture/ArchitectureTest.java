package com.legacytonew.bugzooky.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import java.util.Arrays;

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
 * Architecture guardrails. GR-12: test-only beans exist only in the test profile. GR-05: the legacy
 * Stripes code is gone (it met the new modules only through their services from W2.S4 to Wave 3's end);
 * the module rules themselves are in {@code ModuleRulesTest}.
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
    static final ArchRule noLegacyCodeIsLeft = noClasses()
            .should().resideInAPackage(LEGACY)
            .because("Wave 3's exit: Spring MVC serves every page (W3.S13 retired the last ActionBean; the Wave 3 "
                    + "gate the Stripes formatters and converters, which no page used any more). Until then GR-05 "
                    + "let the Stripes code reach the new modules only through their services and domain types");

    /** The classes still allowed to use Stripes, until W4.S2 deletes them with it. */
    static final String[] STRIPES_BRIDGE = {
            "com.legacytonew.bugzooky.web.legacy.StripesConfig",
            "com.legacytonew.bugzooky.web.legacy.SpringBootVFS",
            "com.legacytonew.bugzooky.web.legacy.StripesLegacyForms"};

    @ArchTest
    static final ArchRule onlyTheStripesBridgeUsesStripes = noClasses()
            .that().doNotHaveFullyQualifiedName(STRIPES_BRIDGE[0])
            .and().doNotHaveFullyQualifiedName(STRIPES_BRIDGE[1])
            .and().doNotHaveFullyQualifiedName(STRIPES_BRIDGE[2])
            .should().dependOnClassesThat().resideInAPackage("net.sourceforge.stripes..")
            .because("W4.S1: no new code may use Stripes; the three classes that still bridge to it (its filter, "
                    + "the classpath scanning it needs in Boot's war, and the flash scope and encrypted form "
                    + "fields) go with it in W4.S2, and then this rule names none");

    @ArchTest
    static final ArchRule noActionBeanIsLeft = noClasses()
            .should().implement("net.sourceforge.stripes.action.ActionBean")
            .because("Wave 3's exit: no ActionBean remains");

    @ArchTest
    static final ArchRule theLegacyDomainIsNoLongerBuilt = noClasses()
            .should().resideInAPackage(LEGACY_DOMAIN)
            .because("GR-05: the new code has its own domain (W2.S4); the managers were left only for the JSPs' "
                    + "<jsp:useBean>, and the last JSP that used them went with the bulk page (W3.S8); their "
                    + "source left the source viewer with the viewer (W3.S12)");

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
