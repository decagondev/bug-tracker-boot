package com.legacytonew.bugzooky.web.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.web.mvc.BadRequestPage;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.csrf.MissingCsrfTokenException;

/** W4.S5: a missing or wrong CSRF token is the 400 page; any other refusal a bare 403. */
class NotFromAPageHandlerTest {

    @Test
    void aMissingTokenIsTheNotFromAPagePage() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        new NotFromAPageHandler().handle(new MockHttpServletRequest(), response, new MissingCsrfTokenException(null));

        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getContentAsString()).contains("can&#39;t be processed");
    }

    @Test
    void anyOtherRefusalIsForbidden() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        new NotFromAPageHandler().handle(new MockHttpServletRequest(), response, new AccessDeniedException("no"));

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(BadRequestPage.NOT_FROM_A_PAGE).isNotBlank();
    }
}
