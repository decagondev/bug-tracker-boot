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

    @ArchTest
    static final ArchRule noStripesIsLeft = noClasses()
            .should().dependOnClassesThat().resideInAPackage("net.sourceforge.stripes..")
            .because("W4.S2: Stripes is out of the application (from W4.S1 only three bridge classes could use "
                    + "it; W4.S2 deleted them); the tests keep it only as an oracle for the converter parity tests");

    @ArchTest
    static final ArchRule noJavaxServletOrMailIsLeft = noClasses()
            .should().dependOnClassesThat().resideInAnyPackage("javax.servlet..", "javax.mail..")
            .because("W4.S3: the app runs on the Jakarta packages (Spring Boot 3, Tomcat 10.1, Jakarta Mail)");

    @ArchTest
    static final ArchRule noXsltViewOrServerSentEvents = noClasses()
            .should().dependOnClassesThat().resideInAPackage("org.springframework.web.servlet.view.xslt..")
            .orShould().dependOnClassesThat().haveFullyQualifiedName(
                    "org.springframework.web.servlet.mvc.method.annotation.SseEmitter")
            .orShould().dependOnClassesThat().haveFullyQualifiedName(
                    "org.springframework.web.servlet.view.FragmentsRendering")
            .because("GR-08 suppresses two spring-webmvc 6.2 advisories, in XsltView and in server-sent "
                    + "fragment rendering, on the grounds that the app uses neither (RISK-002, W4.S3)");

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
