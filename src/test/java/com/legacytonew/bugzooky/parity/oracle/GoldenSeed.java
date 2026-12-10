package com.legacytonew.bugzooky.parity.oracle;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * G2, the golden seed: the legacy app's exact starting data, read from
 * {@code src/test/resources/golden/seed.json}. Scenarios refer to it instead of repeating literals
 * ("bug 1's owner" rather than "velma"), and {@code GoldenSeedTest} proves the app still matches it.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record GoldenSeed(List<Component> components, List<Person> people, List<Bug> bugs,
                         Map<String, Integer> nextIds) {

    public static final String RESOURCE = "/golden/seed.json";

    public record Component(int id, String name) { }

    public record Person(int id, String username, String password, String firstName, String lastName,
                         String email) { }

    /** {@code attachments} is a count; openDate is the startup time and is deliberately absent. */
    public record Bug(int id, String shortDescription, String longDescription, String status, String priority,
                      int componentId, int ownerId, String dueDate, Float percentComplete, int attachments) { }

    private static GoldenSeed instance;

    /** The seed, loaded once. */
    public static synchronized GoldenSeed load() {
        if (instance == null) {
            try (InputStream in = GoldenSeed.class.getResourceAsStream(RESOURCE)) {
                if (in == null) {
                    throw new IllegalStateException("Missing test resource " + RESOURCE);
                }
                instance = new ObjectMapper().readValue(in, GoldenSeed.class);
            } catch (IOException e) {
                throw new UncheckedIOException("Cannot read " + RESOURCE, e);
            }
        }
        return instance;
    }

    public Bug bug(int id) {
        return bugs.stream().filter(b -> b.id() == id).findFirst()
                .orElseThrow(() -> new NoSuchElementException("No seed bug " + id));
    }

    public Person person(int id) {
        return people.stream().filter(p -> p.id() == id).findFirst()
                .orElseThrow(() -> new NoSuchElementException("No seed person " + id));
    }

    public Person person(String username) {
        return people.stream().filter(p -> p.username().equals(username)).findFirst()
                .orElseThrow(() -> new NoSuchElementException("No seed person " + username));
    }

    public Component component(int id) {
        return components.stream().filter(c -> c.id() == id).findFirst()
                .orElseThrow(() -> new NoSuchElementException("No seed component " + id));
    }

    public Person ownerOf(Bug bug) {
        return person(bug.ownerId());
    }

    public Component componentOf(Bug bug) {
        return component(bug.componentId());
    }
}
