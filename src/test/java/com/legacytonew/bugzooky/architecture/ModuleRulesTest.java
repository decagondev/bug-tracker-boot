package com.legacytonew.bugzooky.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;
import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.CompositeArchRule;
import org.junit.jupiter.api.Test;

/**
 * GR-05, the module rules (PRD 4.1, W2.S1). Feature modules ({@code bugs}, {@code components},
 * {@code people}, {@code identity}) keep their repositories private; domain and application code is
 * plain Java; web layers call services; {@code shared} depends on nothing above it.
 *
 * <p>Most packages are still empty in W2.S1, so the rules allow an empty "should": they hold
 * vacuously until code arrives, and the mutation check in the devlog shows each one fails on a
 * violating class.
 */
@AnalyzeClasses(packages = "com.legacytonew.bugzooky", importOptions = ImportOption.DoNotIncludeTests.class)
class ModuleRulesTest {

    static final String BASE = "com.legacytonew.bugzooky.";
    static final List<String> FEATURES = List.of("bugs", "components", "people", "identity");
    static final List<String> MODULES = List.of("bugs", "components", "people", "identity", "shared",
            "web.legacy", "web.spa", "web.security", "web.api", "bootstrap");

    private static final String[] CORE = {BASE + "*.domain..", BASE + "*.application..", BASE + "shared.."};
    private static final String[] PORTS_AND_ADAPTERS = {BASE + "*.application.port..", BASE + "*.adapter.."};

    @ArchTest
    static final ArchRule repositoriesArePrivateToTheirModule = FEATURES.stream()
            .map(m -> noClasses().that().resideOutsideOfPackages(BASE + m + "..", BASE + "bootstrap..")
                    .should().dependOnClassesThat().resideInAnyPackage(BASE + m + ".application.port..", BASE + m + ".adapter..")
                    .as("no class outside " + m + " uses its repository ports or adapters")
                    .because("modules talk through service interfaces (PRD 4.1); only the composition root, "
                            + "bootstrap, wires ports directly").allowEmptyShould(true))
            .map(ArchRule.class::cast)
            .reduce((a, b) -> CompositeArchRule.of(a).and(b)).orElseThrow();

    @ArchTest
    static final ArchRule coreIsPlainJava = noClasses().that().resideInAnyPackage(CORE)
            .should().dependOnClassesThat().resideInAnyPackage("net.sourceforge.stripes..", "jakarta.servlet..",
                    "jakarta.servlet..", "org.springframework.web..", BASE + "web..")
            .because("domain and application code never imports Stripes, the servlet API or web classes (PRD 4.1)")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule domainHasNoFramework = noClasses().that().resideInAPackage(BASE + "*.domain..")
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework..", "net.sourceforge.stripes..")
            .because("entities and values stay framework-free, so every web layer and adapter can use them")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule webCallsServicesNotRepositories = noClasses().that().resideInAPackage(BASE + "web..")
            .should().dependOnClassesThat().resideInAnyPackage(PORTS_AND_ADAPTERS)
            .because("web layers depend on application services, never on repositories (PRD 4.1)")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule featuresDoNotDependOnWeb = noClasses()
            .that().resideInAnyPackage(FEATURES.stream().map(m -> BASE + m + "..").toArray(String[]::new))
            .should().dependOnClassesThat().resideInAPackage(BASE + "web..")
            .because("the web layers come and go (Stripes, Thymeleaf, REST); the features outlive them")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule sharedDependsOnNothingAboveIt = noClasses().that().resideInAPackage(BASE + "shared..")
            .should().dependOnClassesThat().resideInAnyPackage(FEATURES.stream().map(m -> BASE + m + "..")
                    .toArray(String[]::new))
            .orShould().dependOnClassesThat().resideInAPackage(BASE + "web..")
            .because("shared is the bottom layer")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule featureModulesHaveNoCycles = slices()
            .matching(BASE + "(*)..")
            .should().beFreeOfCycles()
            .because("a cycle between modules (or layers) makes them one module")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule nothingDependsOnTheCompositionRoot = noClasses()
            .that().resideOutsideOfPackages(BASE + "bootstrap..", BASE + "testsupport..")
            .should().dependOnClassesThat().resideInAPackage(BASE + "bootstrap..")
            .because("bootstrap may see every module's ports, so nothing may reach them through it; only the "
                    + "test-only reset hook (W2.S4) calls it, to reseed")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule onlyTheLegacyWebLayerUsesStripes = noClasses()
            .that().resideInAPackage(BASE.substring(0, BASE.length() - 1) + "..")
            .and().resideOutsideOfPackages(BASE + "web.legacy..", BASE + "testsupport..")
            .should().dependOnClassesThat().resideInAPackage("net.sourceforge.stripes..")
            .because("Stripes leaves in Wave 4; it must not spread beyond web.legacy meanwhile");

    private static String contentOf(Path p) {
        try {
            return Files.readString(p);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    @Test
    void everyModulePackageExistsAndSaysWhatItIsFor() {
        for (String module : MODULES) {
            Path info = Path.of("src", "main", "java").resolve((BASE + module).replace('.', '/')).resolve("package-info.java");
            assertThat(info).as(module).exists();
            assertThat(contentOf(info)).as(module + " says what it is for").contains("/**").contains("package " + BASE + module + ";");
        }
        assertThat(MODULES).containsAll(FEATURES);
    }
}
