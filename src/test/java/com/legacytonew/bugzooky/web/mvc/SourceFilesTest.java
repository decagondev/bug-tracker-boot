package com.legacytonew.bugzooky.web.mvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Set;

import javax.servlet.ServletContext;

import org.junit.jupiter.api.Test;

class SourceFilesTest {

    @Test
    void listsTheJspsAndJavaSourcesOfTheThreeFoldersSorted() {
        ServletContext context = mock(ServletContext.class);
        when(context.getResourcePaths("/bugzooky/")).thenReturn(Set.of("/bugzooky/BugList.jsp",
                "/bugzooky/bugzooky.css", "/bugzooky/layout/"));
        when(context.getResourcePaths("/bugzooky/layout/")).thenReturn(Set.of("/bugzooky/layout/standard.jsp"));
        when(context.getResourcePaths("/WEB-INF/src/")).thenReturn(Set.of("/WEB-INF/src/Bug.java",
                "/WEB-INF/src/notes.txt"));

        assertThat(new SourceFiles(context).list()).containsExactly("/WEB-INF/src/Bug.java",
                "/bugzooky/BugList.jsp", "/bugzooky/layout/standard.jsp");
    }

    @Test
    void aMissingFolderIsSkipped() {
        ServletContext context = mock(ServletContext.class);
        when(context.getResourcePaths("/bugzooky/")).thenReturn(Set.of("/bugzooky/Login.jsp"));

        assertThat(new SourceFiles(context).list()).containsExactly("/bugzooky/Login.jsp");
    }
}
