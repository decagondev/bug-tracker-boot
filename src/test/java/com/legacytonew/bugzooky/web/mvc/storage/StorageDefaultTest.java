package com.legacytonew.bugzooky.web.mvc.storage;

import static org.assertj.core.api.Assertions.assertThat;

import com.legacytonew.bugzooky.support.BugzookyWebTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIfSystemProperty;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;

/** W5.S2 (ADR-015): with no setting, the app keeps its data in the database. */
@DisabledIfSystemProperty(named = "bugzooky.storage", matches = ".+", disabledReason = "a run on a chosen store")
class StorageDefaultTest extends BugzookyWebTest {

    @Autowired
    ApplicationContext context;

    @Test
    void everyRepositoryIsTheDatabaseOne() {
        for (String port : new String[] {"bugs.application.port.BugRepository",
                "components.application.port.ComponentRepository", "people.application.port.PersonRepository"}) {
            Object adapter = context.getBean(classFor("com.legacytonew.bugzooky." + port));
            assertThat(AopUtils.getTargetClass(adapter).getSimpleName()).as(port).startsWith("Jpa");
        }
    }

    private static Class<?> classFor(String name) {
        try {
            return Class.forName(name);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }
}
