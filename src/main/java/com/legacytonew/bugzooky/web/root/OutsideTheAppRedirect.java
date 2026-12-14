package com.legacytonew.bugzooky.web.root;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.apache.catalina.connector.Request;
import org.apache.catalina.connector.Response;
import org.apache.catalina.valves.ValveBase;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.tomcat.ConfigurableTomcatWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.stereotype.Component;

/**
 * An address outside the app goes to the same address inside it (after W6.S3, asked for by the
 * maintainer): {@code /} to {@code /examples/}, {@code /api-docs} to {@code /examples/api-docs}. The app
 * lives under {@code /examples}, as the original did, and Tomcat answered anything else with a bare 404
 * before Spring saw it, so this is a Tomcat engine valve: it runs before Tomcat's "no app here" answer.
 * Reads only (GET, HEAD); anything else, and every address inside the app, goes on as before.
 */
@Component
class OutsideTheAppRedirect implements WebServerFactoryCustomizer<ConfigurableTomcatWebServerFactory> {

    private final String contextPath;

    OutsideTheAppRedirect(@Value("${server.servlet.context-path}") String contextPath) {
        this.contextPath = contextPath;
    }

    @Override
    public void customize(ConfigurableTomcatWebServerFactory factory) {
        factory.addEngineValves(new Valve(contextPath));
    }

    static final class Valve extends ValveBase {

        private final String contextPath;

        Valve(String contextPath) {
            super(true);
            this.contextPath = contextPath;
        }

        @Override
        public void invoke(Request request, Response response) throws IOException, ServletException {
            String method = request.getMethod();
            // An address Tomcat has already refused (an encoded slash, say) has no app either: leave its
            // 400 alone, or the browser is sent to /examples/examples/… again and again (BUG-054).
            boolean refused = response.getStatus() >= HttpServletResponse.SC_BAD_REQUEST;
            if (request.getContext() == null && !refused && ("GET".equals(method) || "HEAD".equals(method))) {
                response.setStatus(302);
                response.setHeader("Location", location(request.getRequestURI(), request.getQueryString()));
                return;
            }
            getNext().invoke(request, response);
        }

        /** The same path and query under the app; leading slashes become one, so the path can't name a host. */
        String location(String path, String query) {
            return contextPath + "/" + path.replaceFirst("^/+", "") + (query == null ? "" : "?" + query);
        }
    }
}
