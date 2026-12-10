package com.legacytonew.bugzooky.parity.driver;

import java.util.List;

/** The administration page: people and components. */
public interface AdminDriver extends ParityDriver {

    List<PersonRow> people();

    List<String> components();

    /** Adds a person with the administration page's "new person" row and saves. */
    Outcome addPerson(PersonRow person);

    /** Submits the components form once with these changes. */
    Outcome saveComponents(ComponentEdits edits);

    /** Submits the people form once with these changes. */
    Outcome savePeople(PeopleEdits edits);
}
