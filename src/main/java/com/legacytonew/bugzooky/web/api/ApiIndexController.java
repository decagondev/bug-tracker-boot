package com.legacytonew.bugzooky.web.api;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** The API's front door (W6.S1): which version this is and where its contract is. */
@RestController
@Tag(name = "API", description = "Which version this is and where its contract is")
class ApiIndexController {

    /** The answer to {@code GET /api/v1}. */
    record ApiIndex(String version, Map<String, String> links) {
    }

    @GetMapping(ApiPaths.BASE)
    ApiIndex index(HttpServletRequest request) {
        return new ApiIndex("v1", Map.of("openapi", request.getContextPath() + ApiPaths.OPENAPI,
                "docs", request.getContextPath() + ApiPaths.DOCS));
    }
}
