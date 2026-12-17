package com.legacytonew.bugzooky.bugs.application;

import com.legacytonew.bugzooky.bugs.application.port.WatchStore;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.bugs.domain.Comment;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.people.domain.Person;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;

/**
 * Who watches a bug (W22.S1, ADR-024): its reporter, its owner and everyone who has commented on it, people
 * not deleted, and anyone who chose to watch it; not those who chose to stop, the owner included.
 */
@Service
public class WatchService {

    private final WatchStore choices;
    private final CommentService comments;
    private final PersonService people;

    public WatchService(WatchStore choices, CommentService comments, PersonService people) {
        this.choices = choices;
        this.comments = comments;
        this.people = people;
    }

    /** The people who watch the bug, by id. */
    public List<Person> watchers(Bug bug) {
        Map<Integer, Boolean> chosen = choices.choices(bug.getId());
        TreeSet<Integer> ids = new TreeSet<>();
        Stream.concat(Stream.of(bug.getReporter(), bug.getOwner()), comments.of(bug.getId()).stream().map(Comment::author))
                .filter(Objects::nonNull).map(Person::getId).forEach(ids::add);
        chosen.forEach((id, watching) -> {
            if (watching) {
                ids.add(id);
            } else {
                ids.remove(id);
            }
        });
        return ids.stream().flatMap(id -> people.find(id).stream()).toList();
    }

    /** Keeps the person's choice to watch the bug, or to stop. */
    public void choose(int bugId, Person person, boolean watching) {
        choices.choose(bugId, person.getId(), watching);
    }
}
