package com.legacytonew.bugzooky.web.mvc;

import java.util.List;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;

import javax.servlet.ServletContext;

import org.springframework.stereotype.Component;

/**
 * The source files the layout's footer offers (BHV-045), for the Thymeleaf pages: the same list as the
 * legacy {@code ViewResourceActionBean.getAvailableResources()}, the JSPs and the Java sources in the
 * war, sorted. Goes when the source viewer is retired (DEV-003, W3.S12).
 */
@Component("sourceFiles")
public class SourceFiles {

    private static final List<String> FOLDERS = List.of("/bugzooky/", "/bugzooky/layout/", "/WEB-INF/src/");

    private final ServletContext servletContext;

    public SourceFiles(ServletContext servletContext) {
        this.servletContext = servletContext;
    }

    /** Every {@code .jsp} and {@code .java} file directly in the three folders, sorted. */
    public SortedSet<String> list() {
        SortedSet<String> files = new TreeSet<>();
        for (String folder : FOLDERS) {
            Set<String> paths = servletContext.getResourcePaths(folder);
            if (paths != null) {
                files.addAll(paths);
            }
        }
        files.removeIf(file -> !file.endsWith(".jsp") && !file.endsWith(".java"));
        return files;
    }
}
