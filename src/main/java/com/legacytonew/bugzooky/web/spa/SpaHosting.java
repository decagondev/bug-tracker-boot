package com.legacytonew.bugzooky.web.spa;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import java.io.IOException;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.resource.PathResourceResolver;

/**
 * The React app at {@code /examples/app/} (W7.S2, ADR-004): its build is in the jar under {@code static/app/}.
 * The folder's address shows its {@code index.html}, and the address without the slash is sent to the
 * folder, so the page's relative addresses resolve inside it.
 * <p>
 * Since W9.S1 an address inside the folder that isn't one of the build's files is one of the app's own
 * routes ({@code /app/bugs/3}): it gets the app's page too, so a link to a screen, a reload and a bookmark
 * work, and the app's router shows the screen. An address that names a file (its last part has a dot) and
 * isn't in the build stays not found, so a missing script is never answered with a page.
 */
@Configuration
class SpaHosting implements WebMvcConfigurer {

    /** Where the app is served, under the context path. */
    static final String PATH = "/app";
    private static final String FILES = "classpath:/static/app/";

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addRedirectViewController(PATH, PATH + "/").setStatusCode(HttpStatus.MOVED_PERMANENTLY);
        registry.addViewController(PATH + "/").setViewName("forward:" + PATH + "/index.html");
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler(PATH + "/**").addResourceLocations(FILES).resourceChain(true)
                .addResolver(new FilesThenTheAppsPage());
    }

    /** The build's file at the path if there is one; else, for a path that names no file, the app's page. */
    static final class FilesThenTheAppsPage extends PathResourceResolver {

        @Override
        protected Resource getResource(String resourcePath, Resource location) throws IOException {
            Resource file = super.getResource(resourcePath, location);
            if (file != null || namesAFile(resourcePath)) {
                return file;
            }
            return super.getResource("index.html", location);
        }

        /** Whether the path's last part has a dot, as a file's name does and none of the app's routes do. */
        static boolean namesAFile(String path) {
            return path.substring(path.lastIndexOf('/') + 1).contains(".");
        }
    }
}
