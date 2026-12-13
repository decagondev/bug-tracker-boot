package com.legacytonew.bugzooky.web.api;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

/** The contract's title and version, as Swagger UI shows them (W6.S3 follow-up, ADR-016). */
@Configuration
@OpenAPIDefinition(info = @Info(title = "Bugzooky API", version = "v1",
        description = "The REST API of the Bugzooky migration. Every error is an RFC 9457 problem. Log in with "
                + "POST /api/v1/auth/login (or the app's login page; they share the session). Every write sends the "
                + "XSRF-TOKEN cookie's value in the X-XSRF-TOKEN header, which Swagger UI does for you."))
class ApiDocumentation {
}
