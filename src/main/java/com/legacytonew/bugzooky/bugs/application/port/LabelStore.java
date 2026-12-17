package com.legacytonew.bugzooky.bugs.application.port;

import com.legacytonew.bugzooky.bugs.domain.Label;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/** Where the labels and the bugs' labels are kept (W21.S1, ADR-023). */
public interface LabelStore {

    /** Every label, in no particular order. */
    List<Label> all();

    /** Adds a label with the next id; its name must be no other's, whatever the case. */
    Label add(String name);

    /** Each labelled bug's labels, by bug id, in no particular order. */
    Map<Integer, List<Label>> byBug();

    /** The bug's labels, in no particular order. */
    List<Label> of(int bugId);

    /** Makes these labels the bug's, and no others. */
    void set(int bugId, Collection<Integer> labelIds);

    /** Gives the label another name (W21.S3); it must be no other's, whatever the case. */
    void rename(int id, String name);

    /** Removes the label from the list and from every bug (W21.S3). */
    void delete(int id);

    /** Empties the store; ids start again from 0 (the test reset hook's fresh start). */
    void deleteAll();
}
