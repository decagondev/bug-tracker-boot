package com.legacytonew.bugzooky.support;

import java.io.File;

import org.apache.catalina.Lifecycle;
import org.apache.catalina.WebResourceRoot;
import org.apache.catalina.webresources.DirResourceSet;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.web.embedded.tomcat.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;

/**
 * Makes {@code /WEB-INF/src} exist when the app runs in tests (BUG-015).
 *
 * <p>Every legacy page's layout lists {@code /WEB-INF/src} for its "view source" menu and fails with a
 * 500 if the folder is missing (BUG-002). The build copies the Java sources there, but into the war
 * layout ({@code target/bugzooky-boot/WEB-INF/src}). {@code @SpringBootTest} serves the webapp from
 * {@code src/main/webapp} instead, so the folder is missing. This mounts the generated folder into
 * Tomcat at {@code /WEB-INF/src}, the same way Spring Boot adds its own static-resource folders.
 */
@TestConfiguration(proxyBeanMethods = false)
public class LegacySourceViewerResources {

    /** Written by the {@code copy-sources-for-viewer} antrun step in pom.xml (phase generate-resources). */
    static final File GENERATED_SOURCES = new File("target/bugzooky-boot/WEB-INF/src");

    @Bean
    WebServerFactoryCustomizer<TomcatServletWebServerFactory> mountLegacySourceFolder() {
        return factory -> factory.addContextCustomizers(context ->
                context.addLifecycleListener(event -> {
                    if (!Lifecycle.CONFIGURE_START_EVENT.equals(event.getType())) {
                        return;
                    }
                    if (!GENERATED_SOURCES.isDirectory()) {
                        throw new IllegalStateException(GENERATED_SOURCES.getAbsolutePath() + " is missing. Run the"
                                + " tests through Maven (./mvnw test), whose generate-resources phase creates it.");
                    }
                    WebResourceRoot resources = context.getResources();
                    resources.addPostResources(new DirResourceSet(resources, "/WEB-INF/src",
                            GENERATED_SOURCES.getAbsolutePath(), "/"));
                }));
    }
}
