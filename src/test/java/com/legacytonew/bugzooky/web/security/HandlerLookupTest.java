package com.legacytonew.bugzooky.web.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/** W4.S5: asking which handler will answer leaves nothing on the request for the real dispatch. */
class HandlerLookupTest extends BugzookyWebTest {

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private ObjectProvider<RequestMappingHandlerMapping> mappings;

    @Test
    void findingTheHandlerLeavesTheRequestAsItWas() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/examples/bugzooky/SingleBug.action");
        request.setContextPath("/examples");
        request.setServletPath("/bugzooky/SingleBug.action");

        assertThat(new HandlerLookup(mappings).find(request)).isNotNull();
        assertThat(Collections.list(request.getAttributeNames())).isEmpty();
    }

    @Test
    void anAddressNothingAnswersHasNoHandler() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/examples/nothing/here");
        request.setContextPath("/examples");
        request.setServletPath("/nothing/here");

        assertThat(new HandlerLookup(mappings).find(request)).isNull();
    }
}
