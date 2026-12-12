package com.legacytonew.bugzooky.web.mvc.convert;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;

/** The W3.S3 formatters in a real Spring MVC request, against the seed data. */
@Import(BindingPreviewConfig.class)
class BindingTest extends BugzookyWebTest {

    private String post(String query) {
        return web.post(BindingPreviewConfig.PATH + "?_csrf=" + web.csrfToken() + "&" + query).body();
    }

    private static String q(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    @Test
    void idsAndPercentagesBindToTheSeedData() {
        assertThat(post("bug=1&component=0&owner=1&percentComplete=" + q("50%")))
                .isEqualTo("bug=1 component=Component 0 owner=shaggy percent=0.5 errors=[]");
    }

    @Test
    void blankFieldsBindToNothingAndSpacesAreTrimmed() {
        assertThat(post("bug=&component=" + q("  ") + "&owner=" + q(" 0 ") + "&percentComplete=" + q(" 50 ")))
                .isEqualTo("bug=null component=null owner=scooby percent=0.5 errors=[]");
    }

    @Test
    void unknownIdsBindToNothingWithoutAnError() {
        assertThat(post("bug=99&component=99&owner=99")).isEqualTo("bug=null component=null owner=null percent=null errors=[]");
    }

    @Test
    void textThatIsntANumberIsATypeMismatch() {
        assertThat(post("bug=abc&component=1.0&owner=x&percentComplete=abc")).isEqualTo(
                "bug=null component=null owner=null percent=null errors=[bug:typeMismatch:abc,component:typeMismatch:1.0,"
                        + "owner:typeMismatch:x,percentComplete:typeMismatch:abc]");
    }

    @Test
    void aFormShowsIdsAndPercentagesTheLegacyWay() {
        Document doc = web.get(BindingPreviewConfig.PATH + "?bug=2&component=3&owner=4&percentComplete=" + q("1.5")).doc();

        assertThat(doc.select("#bug").val()).isEqualTo("2");
        assertThat(doc.select("#component").val()).isEqualTo("3");
        assertThat(doc.select("#owner").val()).isEqualTo("4");
        assertThat(doc.select("#percentComplete").val()).as("BHV-024: 1.5 shows as 1%").isEqualTo("1%");
    }
}
