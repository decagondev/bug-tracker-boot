package com.legacytonew.bugzooky.web.mvc.bugs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.bugs.domain.Attachment;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import java.util.Locale;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/** The download outside a running server: no locale-to-charset mapping to lean on. */
class AttachmentControllerTest {

    @Test
    void theContentTypeSaysUtf8InAnyLanguage() throws Exception {
        // Spring Boot's Tomcat maps only English and French to UTF-8; Stripes set it for every request.
        BugService bugs = mock(BugService.class);
        Bug bug = new Bug();
        Attachment file = new Attachment();
        file.setName("notes.txt");
        file.setContentType("text/plain");
        file.setData(new byte[] {'h', 'i'});
        when(bugs.find(1)).thenReturn(Optional.of(bug));
        when(bugs.attachment(bug, 0)).thenReturn(Optional.of(file));
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/attachment/1/0");
        request.addPreferredLocale(Locale.GERMANY);
        MockHttpServletResponse response = new MockHttpServletResponse();

        new AttachmentController(bugs).download("1", "0", request, response);

        assertThat(response.getContentType()).isEqualTo("text/plain;charset=UTF-8");
        assertThat(response.getContentAsString()).isEqualTo("hi");
    }
}
