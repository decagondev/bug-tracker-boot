package com.legacytonew.bugzooky.web.api;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

/** The contract's title and version, as Swagger UI shows them (W6.S3 follow-up, ADR-016). */
@Configuration
@OpenAPIDefinition(info = @Info(title = "Bugzooky API", version = "v1",
        description = "The REST API of the Bugzooky migration. Every error is an RFC 9457 problem. Log in through "
                + "the app's login page first: the API uses that session until the SPA's own login (W6.S8)."))
class ApiDocumentation {
}
