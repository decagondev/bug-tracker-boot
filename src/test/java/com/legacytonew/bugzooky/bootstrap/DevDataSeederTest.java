package com.legacytonew.bugzooky.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import com.legacytonew.bugzooky.bugs.adapter.InMemoryBugRepository;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.components.adapter.InMemoryComponentRepository;
import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.parity.oracle.GoldenSeed;
import com.legacytonew.bugzooky.people.adapter.InMemoryPersonRepository;
import com.legacytonew.bugzooky.people.domain.Person;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The new repositories start with exactly the legacy app's data: every field of the golden seed
 * (G2), the same ids, and the same next ids. If this fails, W2.S4's switch would change pages.
 */
class DevDataSeederTest {

    private final GoldenSeed seed = GoldenSeed.load();
    private final InMemoryComponentRepository components = new InMemoryComponentRepository();
    private final InMemoryPersonRepository people = new InMemoryPersonRepository();
    private final InMemoryBugRepository bugs = new InMemoryBugRepository();
    private final org.springframework.security.crypto.password.PasswordEncoder passwords =
            new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(4);
    private final DevDataSeeder seeder = new DevDataSeeder(components, people, bugs,
            new com.legacytonew.bugzooky.bugs.adapter.InMemoryCommentStore(),
            new com.legacytonew.bugzooky.bugs.adapter.InMemoryHistoryStore(),
                new com.legacytonew.bugzooky.bugs.adapter.InMemoryLabelStore(),
                new com.legacytonew.bugzooky.bugs.adapter.InMemoryLinkStore(),
                new com.legacytonew.bugzooky.bugs.adapter.InMemoryWatchStore(),
                new com.legacytonew.bugzooky.bugs.adapter.InMemoryNotificationStore(), passwords);

    @BeforeEach
    void seed() {
        seeder.afterPropertiesSet();
    }

    @Test
    void componentsMatchTheGoldenSeed() {
        assertThat(components.findAll()).extracting(Component::getId, Component::getName)
                .containsExactlyElementsOf(seed.components().stream()
                        .map(c -> org.assertj.core.groups.Tuple.tuple(c.id(), c.name())).toList());
    }

    @Test
    void peopleMatchTheGoldenSeed() {
        assertThat(people.findAll()).hasSameSizeAs(seed.people());
        for (Person p : people.findAll()) {
            GoldenSeed.Person g = seed.person(p.getId());
            assertThat(List.of(p.getUsername(), p.getFirstName(), p.getLastName(), p.getEmail()))
                    .as("person " + p.getId())
                    .containsExactly(g.username(), g.firstName(), g.lastName(), g.email());
            // Stored as a BCrypt hash of the original's password (RISK-001, W4.S5)
            assertThat(passwords.matches(g.password(), p.getPassword())).as("person " + p.getId() + "'s password").isTrue();
            assertThat(p.getPassword()).isNotEqualTo(g.password());
        }
    }

    @Test
    void bugsMatchTheGoldenSeedAndPointAtTheSeededObjects() {
        assertThat(bugs.findAll()).hasSameSizeAs(seed.bugs());
        for (Bug b : bugs.findAll()) {
            GoldenSeed.Bug g = seed.bug(b.getId());
            String as = "bug " + b.getId();
            assertThat(b.getShortDescription()).as(as).isEqualTo(g.shortDescription());
            assertThat(b.getLongDescription()).as(as).isEqualTo(g.longDescription());
            assertThat(b.getStatus().name()).as(as).isEqualTo(g.status());
            assertThat(b.getPriority().name()).as(as).isEqualTo(g.priority());
            assertThat(b.getComponent()).as(as).isSameAs(components.findById(g.componentId()).orElseThrow());
            assertThat(b.getOwner()).as(as).isSameAs(people.findById(g.ownerId()).orElseThrow());
            assertThat(b.getDueDate()).as(as).isNull();
            assertThat(b.getPercentComplete()).as(as).isEqualTo(g.percentComplete());
            assertThat(b.getAttachments()).as(as).hasSize(g.attachments());
            assertThat(b.getOpenDate()).as(as + " opened at startup").isNotNull();
        }
        assertThat(seed.bugs()).allSatisfy(g -> assertThat(g.dueDate()).isNull());
    }

    @Test
    void theNextIdsMatchTheLegacyManagers() {
        assertThat(components.save(new Component("new")).getId()).isEqualTo(seed.nextIds().get("component"));
        assertThat(people.save(new Person()).getId()).isEqualTo(seed.nextIds().get("person"));
        assertThat(bugs.save(new Bug()).getId()).isEqualTo(seed.nextIds().get("bug"));
    }

    @Test
    void seedingOnlyFillsEmptyRepositories() {
        seeder.afterPropertiesSet();
        assertThat(components.findAll()).as("a second start doesn't seed again").hasSize(5);
        assertThatThrownBy(seeder::seed).isInstanceOf(IllegalStateException.class);
    }
}
