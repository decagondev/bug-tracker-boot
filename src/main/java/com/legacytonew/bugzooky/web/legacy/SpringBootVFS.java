package com.legacytonew.bugzooky.web.legacy;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import net.sourceforge.stripes.vfs.VFS;

import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.io.support.ResourcePatternResolver;

/**
 * Lets Stripes find ActionBeans and extensions when the app runs as a Spring Boot
 * executable archive ({@code java -jar bugzooky-boot.war}).
 *
 * Stripes' built-in DefaultVFS cannot list classes inside Boot's nested archives
 * (URLs like {@code jar:file:/app.war!/WEB-INF/classes!/net/...}), so it finds no
 * ActionBeans and every *.action URL returns 404. This adapter delegates the listing
 * to Spring's resource resolver, which understands those URLs.
 *
 * Registered via the {@code VFS.Classes} Stripes init parameter in {@link StripesConfig}.
 * Throwaway glue: it goes away together with Stripes at the end of the migration.
 */
public class SpringBootVFS extends VFS {

    private final ResourcePatternResolver resolver =
            new PathMatchingResourcePatternResolver(getClass().getClassLoader());

    @Override
    public boolean isValid() {
        return true;
    }

    /**
     * @param url     a classpath root URL for {@code forPath}, e.g. {@code .../classes!/net/sourceforge/stripes/examples/bugzooky}
     * @param forPath the package path being scanned, e.g. {@code net/sourceforge/stripes/examples/bugzooky}
     * @return resource paths under {@code forPath}, e.g. {@code net/.../bugzooky/ext/PersonTypeConverter.class}
     */
    @Override
    protected List<String> list(URL url, String forPath) throws IOException {
        String base = url.toString().endsWith("/") ? url.toString() : url + "/";
        String prefix = forPath.endsWith("/") ? forPath : forPath + "/";

        List<String> names = new ArrayList<>();
        for (Resource resource : resolver.getResources(base + "**/*.class")) {
            names.add(prefix + relativeTo(base, resource));
        }
        return names;
    }

    private static String relativeTo(String base, Resource resource) {
        try {
            String full = URLDecoder.decode(resource.getURL().toString(), StandardCharsets.UTF_8.name());
            String decodedBase = URLDecoder.decode(base, StandardCharsets.UTF_8.name());
            return full.substring(decodedBase.length());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
