import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Checks that every line on standard input is one JSON object with the fields a log collector needs
 * (W9.S6): {@code @timestamp}, {@code log.level} and {@code message}, as the prod profile writes them
 * (Elastic Common Schema). Use it on a container's logs:
 *
 * <pre>docker compose --profile app logs --no-log-prefix app | java scripts/CheckJsonLogs.java</pre>
 *
 * Exit 0 when every line passes and there is at least one, 1 otherwise. No JSON library: a line passes if
 * it starts with <code>{</code>, ends with <code>}</code>, has balanced braces outside its strings, and
 * names the three fields.
 */
public class CheckJsonLogs {

    public static void main(String[] args) throws Exception {
        List<String> bad = new ArrayList<>();
        int lines = 0;
        try (BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8))) {
            for (String line = in.readLine(); line != null; line = in.readLine()) {
                if (line.isBlank()) {
                    continue;
                }
                lines++;
                if (!isLogEntry(line.strip())) {
                    bad.add(line.length() > 120 ? line.substring(0, 120) + "…" : line);
                }
            }
        }
        if (lines == 0) {
            System.err.println("JSON logs: no lines to check.");
            System.exit(1);
        }
        if (!bad.isEmpty()) {
            System.err.println("JSON logs: " + bad.size() + " of " + lines + " lines are not log entries:");
            bad.forEach(l -> System.err.println("  " + l));
            System.exit(1);
        }
        System.out.println("JSON logs OK: " + lines + " lines, each one JSON object with @timestamp, log.level and message.");
    }

    static boolean isLogEntry(String line) {
        if (!line.startsWith("{") || !line.endsWith("}")) {
            return false;
        }
        int depth = 0;
        boolean inString = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inString) {
                if (c == '\\') {
                    i++;
                } else if (c == '"') {
                    inString = false;
                }
            } else if (c == '"') {
                inString = true;
            } else if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0 && i != line.length() - 1) {
                    return false; // something after the object: two entries on a line, or text
                }
            }
        }
        return depth == 0 && !inString && line.contains("\"@timestamp\":\"") && line.contains("\"level\":\"")
                && line.contains("\"message\":\"");
    }
}
