package com.legacytonew.bugzooky.web.api;

import com.legacytonew.bugzooky.web.security.PublicEndpoint;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.headers.Header;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.MethodParameter;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.method.HandlerMethod;

/**
 * The API's conventions (ADR-016) written into the OpenAPI contract, so that it says what every operation
 * can answer and the contract tests (W6.S9) can hold each answer to it. Read from what each handler
 * declares, not listed by hand per endpoint, so a new endpoint is described the same way:
 * <ul>
 *   <li>bodies are JSON ({@code springdoc.default-produces-media-type}); an attachment's download is the
 *   stored file, whatever its type;</li>
 *   <li>a 201 carries the new resource's address in {@code Location};</li>
 *   <li>refusals are {@code application/problem+json}, one {@code Problem} schema: 400 for input that
 *   can't be used, 401 unless the endpoint is public, 403 for a write without the CSRF token, 404 for an
 *   id that names nothing, 409 for a change carrying a {@code version} that is no longer current (not a
 *   create, which has none to be stale), 413 for
 *   an upload over the limit;</li>
 *   <li>an answer's fields are all present, nulls included, so each is required, and one of a reference
 *   type (not a list or map) may be null.</li>
 * </ul>
 */
@Configuration
class ApiContractConventions {

    static final String PROBLEM = "Problem";
    static final String PROBLEM_TYPE = "application/problem+json";

    private static final Map<String, String> PROBLEMS = Map.of(
            "400", "The input can't be used: the problem's errors name each field and why",
            "401", "Not logged in (for the login itself: the username or password is wrong)",
            "403", "Refused: a write needs the XSRF-TOKEN cookie's value in the X-XSRF-TOKEN header",
            "404", "Nothing has that id",
            "409", "Someone else changed it first: the version sent is no longer the current one",
            "413", "The file is over the 10 MB limit");

    /** The records the API answers with, by schema name, found from the handlers' return types. */
    private final Map<String, Class<?>> answers = new ConcurrentHashMap<>();

    @Bean
    OperationCustomizer apiConventions() {
        return (operation, handler) -> {
            collectRecords(handler.getReturnType().getGenericParameterType(), answers);
            return describe(operation, handler);
        };
    }

    @Bean
    OpenApiCustomizer problemSchemaAndAnswerFields() {
        return openApi -> {
            if (openApi.getComponents() == null) {
                openApi.setComponents(new Components());
            }
            openApi.getComponents().addSchemas(PROBLEM, problem());
            answers.forEach((name, type) -> {
                Schema<?> schema = openApi.getComponents().getSchemas().get(name);
                if (schema != null) {
                    describeFields(schema, type);
                }
            });
        };
    }

    /**
     * An answer's JSON holds every field of its record, null ones too (Jackson's default), so every field is
     * required, and one of a reference type other than a list or map may be null.
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    static void describeFields(Schema schema, Class<?> type) {
        List<String> required = new ArrayList<>();
        for (RecordComponent component : type.getRecordComponents()) {
            Schema property = (Schema) schema.getProperties().get(component.getName());
            if (property == null) {
                continue;
            }
            required.add(component.getName());
            Class<?> field = component.getType();
            if (field.isPrimitive() || List.class.isAssignableFrom(field) || Map.class.isAssignableFrom(field)) {
                continue;
            }
            if (property.get$ref() != null) {
                schema.addProperty(component.getName(), new Schema<>().anyOf(List.of(
                        new Schema<>().$ref(property.get$ref()), new Schema<>().types(Set.of("null")))));
            } else if (property.getTypes() != null) {
                Set<String> types = new LinkedHashSet<>(property.getTypes());
                types.add("null");
                property.setTypes(types);
            }
        }
        schema.setRequired(required);
    }

    /** The records a return type holds: itself, a list's or entity's element, and their record fields. */
    static void collectRecords(Type type, Map<String, Class<?>> into) {
        if (type instanceof ParameterizedType p) {
            Arrays.stream(p.getActualTypeArguments()).forEach(t -> collectRecords(t, into));
        } else if (type instanceof Class<?> c && c.isRecord() && into.putIfAbsent(c.getSimpleName(), c) == null) {
            Arrays.stream(c.getRecordComponents()).forEach(r -> collectRecords(r.getGenericType(), into));
        }
    }

    static Operation describe(Operation operation, HandlerMethod handler) {
        ApiResponses responses = operation.getResponses();
        responses.forEach((code, response) -> {
            if (code.equals("201")) {
                response.addHeaderObject("Location", new Header().description("The new resource's address")
                        .schema(new StringSchema().format("uri-reference")));
            }
        });
        if (returnsBytes(handler)) {
            responses.get("200").content(new Content().addMediaType("*/*",
                    new MediaType().schema(new StringSchema().format("binary"))));
        }
        for (String status : refusals(handler)) {
            responses.addApiResponse(status, new ApiResponse().description(PROBLEMS.get(status))
                    .content(new Content().addMediaType(PROBLEM_TYPE,
                            new MediaType().schema(new Schema<>().$ref("#/components/schemas/" + PROBLEM)))));
        }
        return operation;
    }

    /** The refusals this handler can answer, from what it declares. */
    static List<String> refusals(HandlerMethod handler) {
        Map<String, Boolean> found = new TreeMap<>();
        MethodParameter[] parameters = handler.getMethodParameters();
        boolean takesInput = Arrays.stream(parameters).anyMatch(p -> p.hasParameterAnnotation(RequestBody.class)
                || p.hasParameterAnnotation(RequestPart.class) || p.hasParameterAnnotation(RequestParam.class));
        boolean upload = Arrays.stream(parameters).anyMatch(p -> p.hasParameterAnnotation(RequestPart.class));
        found.put("400", takesInput);
        found.put("401", !isPublic(handler) || isLogin(handler));
        found.put("403", isWrite(handler));
        found.put("404", Arrays.stream(parameters).anyMatch(p -> p.hasParameterAnnotation(PathVariable.class)));
        found.put("409", !isCreate(handler) && Arrays.stream(parameters).filter(p -> p.hasParameterAnnotation(RequestBody.class))
                .anyMatch(p -> carriesVersion(p.getGenericParameterType())));
        found.put("413", upload);
        return found.entrySet().stream().filter(Map.Entry::getValue).map(Map.Entry::getKey).toList();
    }

    /** As the login check decides it (HandlerLookup): the method or its class is marked public. */
    private static boolean isPublic(HandlerMethod handler) {
        return handler.hasMethodAnnotation(PublicEndpoint.class)
                || AnnotatedElementUtils.hasAnnotation(handler.getBeanType(), PublicEndpoint.class);
    }

    /** A create answers 201: it has no version to be stale, even when its input type carries one. */
    private static boolean isCreate(HandlerMethod handler) {
        ResponseStatus status = handler.getMethodAnnotation(ResponseStatus.class);
        return status != null && status.value() == HttpStatus.CREATED;
    }

    /** The login is public, but a wrong username or password is a 401. */
    private static boolean isLogin(HandlerMethod handler) {
        return handler.getMethod().getName().equals("login");
    }

    private static boolean isWrite(HandlerMethod handler) {
        return handler.hasMethodAnnotation(PostMapping.class) || handler.hasMethodAnnotation(PutMapping.class)
                || handler.hasMethodAnnotation(DeleteMapping.class) || handler.hasMethodAnnotation(PatchMapping.class);
    }

    private static boolean returnsBytes(HandlerMethod handler) {
        return handler.getReturnType().getParameterType() == ResponseEntity.class
                && handler.getReturnType().getGenericParameterType() instanceof ParameterizedType p
                && p.getActualTypeArguments()[0] == byte[].class;
    }

    /** A record with a {@code version} component, itself or in a list it holds (a bulk save's rows). */
    static boolean carriesVersion(Type type) {
        if (type instanceof ParameterizedType p) {
            return Arrays.stream(p.getActualTypeArguments()).anyMatch(ApiContractConventions::carriesVersion);
        }
        if (!(type instanceof Class<?> c) || !c.isRecord()) {
            return false;
        }
        for (RecordComponent component : c.getRecordComponents()) {
            if (component.getName().equals("version") || carriesVersion(component.getGenericType())) {
                return true;
            }
        }
        return false;
    }

    /** RFC 9457's members as this API fills them, and the field errors of a 400. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static Schema problem() {
        Schema fieldError = new ObjectSchema()
                .addProperty("field", new StringSchema().description("The input's field, such as bugs[0].priority"))
                .addProperty("message", new StringSchema())
                .required(List.of("field", "message"));
        return new ObjectSchema().description("An RFC 9457 problem")
                .addProperty("type", new StringSchema().format("uri-reference"))
                .addProperty("title", new StringSchema())
                .addProperty("status", new IntegerSchema())
                .addProperty("detail", new StringSchema())
                .addProperty("instance", new StringSchema().format("uri-reference"))
                .addProperty("errors", new ArraySchema().items(fieldError).description("400 only: each field and why"))
                .required(List.of("title", "status"));
    }
}
