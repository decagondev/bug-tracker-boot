package com.legacytonew.bugzooky.web.api;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Set;
import java.util.TreeSet;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * An API address nothing else answers is a 404 problem (W6.S1), not the app's HTML error page. Every other
 * mapping under {@code /api/v1} is more specific, so this one is chosen only when none matches. One that
 * another mapping takes with other methods is a 405 problem naming them in {@code Allow} (W6.S8): before,
 * this mapping caught it first, which the CSRF refusal (403) had hidden until the API took its header.
 */
@RestController
@Hidden
class ApiFallbackController {

    private final ObjectProvider<RequestMappingHandlerMapping> mappings;

    ApiFallbackController(@Qualifier("requestMappingHandlerMapping") ObjectProvider<RequestMappingHandlerMapping> mappings) {
        this.mappings = mappings;
    }

    @RequestMapping(ApiPaths.BASE + "/**")
    ResponseEntity<ProblemDetail> notFound(HttpServletRequest request) {
        Set<String> allowed = new TreeSet<>();
        mappings.getObject().getHandlerMethods().forEach((info, handler) -> {
            // This mapping matches too, but takes every method by naming none, so it adds nothing.
            if (info.getPathPatternsCondition() != null && info.getPathPatternsCondition().getMatchingCondition(request) != null) {
                info.getMethodsCondition().getMethods().stream().map(RequestMethod::name).forEach(allowed::add);
            }
        });
        if (allowed.contains(request.getMethod())) {
            return unsupported(request);
        }
        if (!allowed.isEmpty()) {
            ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.METHOD_NOT_ALLOWED,
                    request.getMethod() + " isn't one of the methods this address takes: " + String.join(", ", allowed) + ".");
            return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).header(HttpHeaders.ALLOW, String.join(", ", allowed))
                    .body(problem);
        }
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "Nothing is at this address.");
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(problem);
    }

    /**
     * BUG-104: the method is one the address takes, so only its content type can have failed to match, as an
     * upload sent as JSON does: Spring's 415, naming the type sent and, in {@code Accept}, the ones taken.
     */
    private ResponseEntity<ProblemDetail> unsupported(HttpServletRequest request) {
        Set<String> accepted = new TreeSet<>();
        mappings.getObject().getHandlerMethods().forEach((info, handler) -> {
            if (info.getPathPatternsCondition() != null && info.getPathPatternsCondition().getMatchingCondition(request) != null
                    && info.getMethodsCondition().getMethods().stream().anyMatch(m -> m.name().equals(request.getMethod()))) {
                info.getConsumesCondition().getConsumableMediaTypes().forEach(type -> accepted.add(type.toString()));
            }
        });
        MediaType sent = new ServletServerHttpRequest(request).getHeaders().getContentType();
        String named = sent == null ? MediaType.APPLICATION_OCTET_STREAM_VALUE : sent.toString();
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "Content-Type '" + named + "' is not supported.");
        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE).header(HttpHeaders.ACCEPT, String.join(", ", accepted))
                .body(problem);
    }
}
