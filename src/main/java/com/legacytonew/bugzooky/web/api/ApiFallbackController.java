package com.legacytonew.bugzooky.web.api;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * An API address nothing else answers is a 404 problem (W6.S1), not the app's HTML error page. Every other
 * mapping under {@code /api/v1} is more specific, so this one is chosen only when none matches.
 */
@RestController
@Hidden
class ApiFallbackController {

    @RequestMapping(ApiPaths.BASE + "/**")
    ResponseEntity<ProblemDetail> notFound() {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "Nothing is at this address.");
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(problem);
    }
}
