package com.legacytonew.bugzooky.parity.golden;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.fasterxml.jackson.core.util.DefaultIndenter;
import com.fasterxml.jackson.core.util.DefaultPrettyPrinter;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectWriter;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * The golden files, {@code src/test/resources/golden/http/<id>.json}: read from the source tree (not
 * the classpath) so {@code -Dgolden.update=true} and the next run see the same files.
 */
public final class GoldenStore {

    public static final Path DEFAULT_DIR = Path.of("src", "test", "resources", "golden", "http");

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final ObjectWriter WRITER = MAPPER.writer(new DefaultPrettyPrinter()
            .withObjectIndenter(new DefaultIndenter("  ", "\n"))
            .withArrayIndenter(new DefaultIndenter("  ", "\n")));

    private final Path dir;

    public GoldenStore(Path dir) {
        this.dir = dir;
    }

    public static GoldenStore standard() {
        return new GoldenStore(DEFAULT_DIR);
    }

    public Path file(GoldenExchange exchange) {
        return dir.resolve(exchange.id() + ".json");
    }

    public Optional<ObjectNode> read(GoldenExchange exchange) {
        Path file = file(exchange);
        if (!Files.exists(file)) {
            return Optional.empty();
        }
        try {
            return Optional.of((ObjectNode) MAPPER.readTree(Files.readString(file, StandardCharsets.UTF_8)));
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + file, e);
        }
    }

    /** The part of a golden file that is compared: request and response, without the metadata. */
    public static ObjectNode comparable(ObjectNode file) {
        ObjectNode out = MAPPER.createObjectNode();
        out.set("request", file.get("request"));
        out.set("response", file.get("response"));
        return out;
    }

    /** Writes the file: id, title, behaviours and where it was recorded, then the snapshot. */
    public void write(GoldenExchange exchange, ObjectNode snapshot, String recordedFrom) {
        ObjectNode file = MAPPER.createObjectNode();
        file.put("id", exchange.id());
        file.put("title", exchange.title());
        exchange.behaviours().forEach(file.putArray("behaviours")::add);
        file.put("recordedFrom", recordedFrom);
        file.setAll(snapshot);
        try {
            Files.createDirectories(dir);
            Files.writeString(file(exchange), pretty(file) + "\n", StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write " + file(exchange), e);
        }
    }

    /** Ids of every golden file present. */
    public Set<String> ids() {
        if (!Files.isDirectory(dir)) {
            return Set.of();
        }
        try (Stream<Path> files = Files.list(dir)) {
            return files.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".json"))
                    .map(n -> n.substring(0, n.length() - ".json".length())).collect(Collectors.toSet());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static String pretty(JsonNode node) {
        try {
            return WRITER.writeValueAsString(node);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
