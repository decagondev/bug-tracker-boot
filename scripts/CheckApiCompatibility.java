import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * Guardrail GR-14: no breaking change to the API's contract without a version bump. Compares the committed
 * contract ({@code docs/api/openapi-v1.json}, kept by W6.S9's snapshot check) at a base commit with the one at
 * the head, and fails on a change that could break a client written against the base:
 *
 * <ul>
 *   <li>an operation removed, or one of its success (2xx) answers;</li>
 *   <li>a parameter or a request body that is newly required, or a parameter whose type changed;</li>
 *   <li>a field a client may send that is newly required, no longer accepts a type (null included) or an enum
 *       value it accepted;</li>
 *   <li>a field of an answer that is removed, no longer always there, or may now hold a type it didn't
 *       (null included).</li>
 * </ul>
 *
 * Adding operations, answers, optional fields and enum values a client sends is not breaking. A breaking
 * change passes only with a new major version: {@code info.version} raised, or a new
 * {@code docs/api/openapi-vN.json} with a higher N beside the old one.
 *
 * <pre>
 *   java scripts/CheckApiCompatibility.java                 # the last commit (HEAD~1..HEAD)
 *   java scripts/CheckApiCompatibility.java main HEAD       # main against HEAD (CI)
 *   java scripts/CheckApiCompatibility.java --staged        # HEAD against what is staged (pre-commit)
 * </pre>
 *
 * Exit 0 when compatible, 1 when not, 2 on a usage, git or JSON error. No dependencies, so it runs as
 * {@code java scripts/CheckApiCompatibility.java} anywhere a JDK is.
 */
public class CheckApiCompatibility {

    static final String CONTRACT = "docs/api/openapi-v1.json";

    public static void main(String[] args) {
        try {
            String base;
            String head;
            if (args.length == 1 && args[0].equals("--staged")) {
                base = "HEAD";
                head = ""; // the index
            } else if (args.length <= 2 && (args.length == 0 || !args[0].startsWith("-"))) {
                base = args.length > 0 ? args[0] : "HEAD~1";
                head = args.length > 1 ? args[1] : "HEAD";
            } else {
                System.err.println("Usage: java scripts/CheckApiCompatibility.java [<base> [<head>]] | --staged");
                System.exit(2);
                return;
            }
            String before = show(base, CONTRACT);
            if (before == null) {
                System.out.println("GR-14 OK: no contract at " + base + " to stay compatible with.");
                return;
            }
            String after = show(head, CONTRACT);
            List<String> breaks = after == null ? List.of("the contract " + CONTRACT + " was removed")
                    : breakingChanges(parse(before), parse(after));
            if (breaks.isEmpty()) {
                System.out.println("GR-14 OK: the contract is compatible with " + base + ".");
                return;
            }
            if (after != null && major(parse(after)) > major(parse(before)) || newerContract(head)) {
                System.out.println("GR-14 OK: " + breaks.size() + " breaking change(s), with a new major version.");
                return;
            }
            breaks.forEach(b -> System.err.println("GR-14: " + b));
            System.err.println("GR-14: a breaking change to the API needs a new major version (info.version, or a new "
                    + "docs/api/openapi-vN.json), so clients of the old one aren't broken.");
            System.exit(1);
        } catch (IllegalStateException | IllegalArgumentException | UncheckedIOException e) {
            System.err.println("GR-14 check failed to run: " + e.getMessage());
            System.exit(2);
        }
    }

    // --- The comparison ---

    /** Each change from {@code before} to {@code after} that could break a client of {@code before}. */
    @SuppressWarnings("unchecked")
    static List<String> breakingChanges(Map<String, Object> before, Map<String, Object> after) {
        List<String> found = new ArrayList<>();
        Schemas oldSchemas = Schemas.of(before);
        Schemas newSchemas = Schemas.of(after);
        Map<String, Object> oldPaths = map(before.get("paths"));
        Map<String, Object> newPaths = map(after.get("paths"));
        for (Map.Entry<String, Object> path : oldPaths.entrySet()) {
            Map<String, Object> oldOps = map(path.getValue());
            Map<String, Object> newOps = map(newPaths.get(path.getKey()));
            for (String method : List.of("get", "put", "post", "delete", "patch")) {
                if (!oldOps.containsKey(method)) {
                    continue;
                }
                String op = method.toUpperCase() + " " + path.getKey();
                if (!newOps.containsKey(method)) {
                    found.add(op + " was removed");
                    continue;
                }
                Map<String, Object> o = map(oldOps.get(method));
                Map<String, Object> n = map(newOps.get(method));
                parameters(op, o, n, oldSchemas, newSchemas, found);
                requestBody(op, o, n, oldSchemas, newSchemas, found);
                responses(op, o, n, oldSchemas, newSchemas, found);
            }
        }
        return found;
    }

    private static void parameters(String op, Map<String, Object> o, Map<String, Object> n, Schemas os, Schemas ns,
            List<String> found) {
        Map<String, Map<String, Object>> oldParams = params(o);
        for (Map.Entry<String, Map<String, Object>> p : params(n).entrySet()) {
            Map<String, Object> old = oldParams.get(p.getKey());
            boolean required = Boolean.TRUE.equals(p.getValue().get("required"));
            if (old == null) {
                if (required) {
                    found.add(op + ": the parameter " + p.getKey() + " is new and required");
                }
                continue;
            }
            if (required && !Boolean.TRUE.equals(old.get("required"))) {
                found.add(op + ": the parameter " + p.getKey() + " is now required");
            }
            Set<String> oldTypes = os.types(map(old.get("schema")));
            Set<String> newTypes = ns.types(map(p.getValue().get("schema")));
            if (!newTypes.containsAll(oldTypes)) {
                found.add(op + ": the parameter " + p.getKey() + " no longer takes " + minus(oldTypes, newTypes));
            }
        }
    }

    private static void requestBody(String op, Map<String, Object> o, Map<String, Object> n, Schemas os, Schemas ns,
            List<String> found) {
        Map<String, Object> oldBody = map(o.get("requestBody"));
        Map<String, Object> newBody = map(n.get("requestBody"));
        if (newBody.isEmpty()) {
            return;
        }
        if (Boolean.TRUE.equals(newBody.get("required")) && !Boolean.TRUE.equals(oldBody.get("required"))) {
            found.add(op + ": the request body is now required");
        }
        for (Map.Entry<String, Object> media : map(map(newBody.get("content"))).entrySet()) {
            Map<String, Object> oldMedia = map(map(oldBody.get("content")).get(media.getKey()));
            if (!oldMedia.isEmpty()) {
                compare(op + " request " + media.getKey(), map(oldMedia.get("schema")), map(map(media.getValue()).get("schema")),
                        os, ns, true, found, new HashSet<>());
            }
        }
    }

    private static void responses(String op, Map<String, Object> o, Map<String, Object> n, Schemas os, Schemas ns,
            List<String> found) {
        Map<String, Object> newResponses = map(n.get("responses"));
        for (Map.Entry<String, Object> r : map(o.get("responses")).entrySet()) {
            if (!r.getKey().startsWith("2")) {
                continue;
            }
            if (!newResponses.containsKey(r.getKey())) {
                found.add(op + ": the " + r.getKey() + " answer was removed");
                continue;
            }
            Map<String, Object> newContent = map(map(newResponses.get(r.getKey())).get("content"));
            for (Map.Entry<String, Object> media : map(map(r.getValue()).get("content")).entrySet()) {
                if (!newContent.containsKey(media.getKey())) {
                    found.add(op + ": the " + r.getKey() + " answer is no longer " + media.getKey());
                    continue;
                }
                compare(op + " " + r.getKey() + " answer", map(map(media.getValue()).get("schema")),
                        map(map(newContent.get(media.getKey())).get("schema")), os, ns, false, found, new HashSet<>());
            }
        }
    }

    /**
     * Compares a schema a client sends ({@code request}) or reads, field by field. A client may send what the
     * old schema took, so the new one must take it all; a client may rely on what the old one answered, so the
     * new one must answer no more than that.
     */
    private static void compare(String where, Map<String, Object> oldSchema, Map<String, Object> newSchema, Schemas os,
            Schemas ns, boolean request, List<String> found, Set<String> seen) {
        String ref = os.refName(oldSchema) + ">" + ns.refName(newSchema);
        if (!seen.add(ref)) {
            return; // a schema that contains itself, already compared
        }
        Map<String, Object> o = os.resolve(oldSchema);
        Map<String, Object> n = ns.resolve(newSchema);
        Set<String> oldTypes = os.types(oldSchema);
        Set<String> newTypes = ns.types(newSchema);
        if (request && !newTypes.containsAll(oldTypes)) {
            found.add(where + " no longer takes " + minus(oldTypes, newTypes));
        } else if (!request && !oldTypes.containsAll(newTypes)) {
            found.add(where + " may now be " + minus(newTypes, oldTypes));
        }
        List<Object> oldEnum = list(o.get("enum"));
        List<Object> newEnum = list(n.get("enum"));
        if (request && !oldEnum.isEmpty() && !newEnum.isEmpty() && !newEnum.containsAll(oldEnum)) {
            found.add(where + " no longer takes " + minus(new TreeSet<>(oldEnum.stream().map(String::valueOf).toList()),
                    new TreeSet<>(newEnum.stream().map(String::valueOf).toList())));
        }
        Map<String, Object> oldProps = map(o.get("properties"));
        Map<String, Object> newProps = map(n.get("properties"));
        Set<String> oldRequired = new LinkedHashSet<>(list(o.get("required")).stream().map(String::valueOf).toList());
        Set<String> newRequired = new LinkedHashSet<>(list(n.get("required")).stream().map(String::valueOf).toList());
        for (Map.Entry<String, Object> p : oldProps.entrySet()) {
            String field = where + "." + p.getKey();
            if (!newProps.containsKey(p.getKey())) {
                if (!request) {
                    found.add(field + " was removed");
                }
                continue;
            }
            if (!request && oldRequired.contains(p.getKey()) && !newRequired.contains(p.getKey())) {
                found.add(field + " is no longer always there");
            }
            compare(field, map(p.getValue()), map(newProps.get(p.getKey())), os, ns, request, found, seen);
        }
        if (request) {
            for (String added : newRequired) {
                if (!oldRequired.contains(added)) {
                    found.add(where + "." + added + " is now required");
                }
            }
        }
        if (!map(o.get("items")).isEmpty() && !map(n.get("items")).isEmpty()) {
            compare(where + "[]", map(o.get("items")), map(n.get("items")), os, ns, request, found, seen);
        }
    }

    /** The schemas of one contract, to follow its {@code $ref}s and {@code anyOf}s. */
    private record Schemas(Map<String, Object> components) {

        static Schemas of(Map<String, Object> contract) {
            return new Schemas(map(map(contract.get("components")).get("schemas")));
        }

        String refName(Map<String, Object> schema) {
            Object ref = schema.get("$ref");
            if (ref != null) {
                return String.valueOf(ref);
            }
            for (Object option : list(schema.get("anyOf"))) {
                Object inner = map(option).get("$ref");
                if (inner != null) {
                    return String.valueOf(inner);
                }
            }
            return "inline@" + System.identityHashCode(schema);
        }

        /** The schema itself: a {@code $ref} followed, or the one non-null choice of an {@code anyOf}. */
        Map<String, Object> resolve(Map<String, Object> schema) {
            Map<String, Object> s = schema;
            for (Object option : list(s.get("anyOf"))) {
                Map<String, Object> o = map(option);
                if (!"null".equals(o.get("type"))) {
                    s = o;
                    break;
                }
            }
            Object ref = s.get("$ref");
            if (ref instanceof String r && r.startsWith("#/components/schemas/")) {
                return map(components.get(r.substring("#/components/schemas/".length())));
            }
            return s;
        }

        /** The JSON types a value of the schema may have: "object" for a reference, "null" if it may be null. */
        Set<String> types(Map<String, Object> schema) {
            Set<String> types = new TreeSet<>();
            for (Object option : list(schema.get("anyOf"))) {
                types.addAll(types(map(option)));
            }
            if (schema.containsKey("$ref")) {
                types.addAll(typesOf(resolve(schema)));
            }
            types.addAll(typesOf(schema));
            return types;
        }

        private static Set<String> typesOf(Map<String, Object> schema) {
            Set<String> types = new TreeSet<>();
            Object type = schema.get("type");
            if (type instanceof String t) {
                types.add(t);
            } else if (type instanceof List<?> l) {
                l.forEach(t -> types.add(String.valueOf(t)));
            }
            if (Boolean.TRUE.equals(schema.get("nullable"))) {
                types.add("null");
            }
            if (types.contains("integer") && types.contains("number")) {
                types.remove("integer");
            }
            return types;
        }
    }

    private static Map<String, Map<String, Object>> params(Map<String, Object> operation) {
        Map<String, Map<String, Object>> found = new LinkedHashMap<>();
        for (Object p : list(operation.get("parameters"))) {
            Map<String, Object> param = map(p);
            found.put(param.get("in") + " " + param.get("name"), param);
        }
        return found;
    }

    static int major(Map<String, Object> contract) {
        String version = String.valueOf(map(contract.get("info")).getOrDefault("version", "0"));
        String digits = version.replaceFirst("^[vV]", "").split("[.\\-+]")[0];
        try {
            return Integer.parseInt(digits);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String minus(Set<String> from, Set<String> taken) {
        Set<String> rest = new TreeSet<>(from);
        rest.removeAll(taken);
        return String.join(", ", rest);
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> map(Object value) {
        return value instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
    }

    @SuppressWarnings("unchecked")
    static List<Object> list(Object value) {
        return value instanceof List<?> l ? (List<Object>) l : List.of();
    }

    // --- git ---

    /** A file at a commit ({@code ""} for the index), or null if it isn't there. */
    private static String show(String commit, String path) {
        Result r = run("git", "show", commit + ":" + path);
        return r.exit() == 0 ? r.output() : null;
    }

    /** Whether the head has a contract with a higher version number in its name than v1. */
    private static boolean newerContract(String head) {
        Result r = head.isEmpty() ? run("git", "ls-files", "docs/api/") : run("git", "ls-tree", "--name-only", head, "docs/api/");
        if (r.exit() != 0) {
            throw new IllegalStateException("git couldn't list docs/api/ at " + (head.isEmpty() ? "the index" : head));
        }
        return r.output().lines().map(l -> l.replaceFirst(".*/", ""))
                .filter(name -> name.matches("openapi-v\\d+\\.json"))
                .anyMatch(name -> Integer.parseInt(name.replaceAll("\\D", "")) > 1);
    }

    private record Result(int exit, String output) { }

    private static Result run(String... command) {
        try {
            Process p = new ProcessBuilder(command).redirectErrorStream(false).start();
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            p.getErrorStream().readAllBytes();
            return new Result(p.waitFor(), out);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted", e);
        }
    }

    // --- A small JSON reader: objects, arrays, strings, numbers, true, false, null ---

    static Map<String, Object> parse(String json) {
        Reader r = new Reader(json);
        Object value = r.value();
        r.skipSpace();
        if (r.at < json.length()) {
            throw new IllegalArgumentException("not one JSON value: text after it at " + r.at);
        }
        if (!(value instanceof Map)) {
            throw new IllegalArgumentException("the contract isn't a JSON object");
        }
        return map(value);
    }

    private static final class Reader {
        private final String s;
        private int at;

        Reader(String s) {
            this.s = Objects.requireNonNull(s);
        }

        Object value() {
            skipSpace();
            if (at >= s.length()) {
                throw new IllegalArgumentException("the JSON ends early");
            }
            char c = s.charAt(at);
            switch (c) {
                case '{' -> {
                    at++;
                    Map<String, Object> m = new LinkedHashMap<>();
                    skipSpace();
                    if (peek('}')) {
                        return m;
                    }
                    do {
                        skipSpace();
                        String key = string();
                        skipSpace();
                        expect(':');
                        m.put(key, value());
                        skipSpace();
                    } while (peek(','));
                    expect('}');
                    return m;
                }
                case '[' -> {
                    at++;
                    List<Object> l = new ArrayList<>();
                    skipSpace();
                    if (peek(']')) {
                        return l;
                    }
                    do {
                        l.add(value());
                        skipSpace();
                    } while (peek(','));
                    expect(']');
                    return l;
                }
                case '"' -> {
                    return string();
                }
                default -> {
                    for (String word : List.of("true", "false", "null")) {
                        if (s.startsWith(word, at)) {
                            at += word.length();
                            return word.equals("null") ? null : Boolean.valueOf(word);
                        }
                    }
                    int start = at;
                    while (at < s.length() && "+-.eE0123456789".indexOf(s.charAt(at)) >= 0) {
                        at++;
                    }
                    if (start == at) {
                        throw new IllegalArgumentException("unexpected '" + c + "' at " + at);
                    }
                    return Double.valueOf(s.substring(start, at));
                }
            }
        }

        String string() {
            expect('"');
            StringBuilder b = new StringBuilder();
            while (at < s.length() && s.charAt(at) != '"') {
                char c = s.charAt(at++);
                if (c == '\\') {
                    char e = s.charAt(at++);
                    switch (e) {
                        case 'n' -> b.append('\n');
                        case 't' -> b.append('\t');
                        case 'r' -> b.append('\r');
                        case 'b' -> b.append('\b');
                        case 'f' -> b.append('\f');
                        case 'u' -> {
                            b.append((char) Integer.parseInt(s.substring(at, at + 4), 16));
                            at += 4;
                        }
                        default -> b.append(e);
                    }
                } else {
                    b.append(c);
                }
            }
            expect('"');
            return b.toString();
        }

        boolean peek(char c) {
            if (at < s.length() && s.charAt(at) == c) {
                at++;
                return true;
            }
            return false;
        }

        void expect(char c) {
            if (!peek(c)) {
                throw new IllegalArgumentException("expected '" + c + "' at " + at);
            }
        }

        void skipSpace() {
            while (at < s.length() && Character.isWhitespace(s.charAt(at))) {
                at++;
            }
        }
    }
}
