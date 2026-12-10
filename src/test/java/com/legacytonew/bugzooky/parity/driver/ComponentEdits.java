package com.legacytonew.bugzooky.parity.driver;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * One submit of the components form: rename existing components (by current name), add new ones,
 * delete some (by name). The legacy page has one blank row, so it adds at most one at a time.
 */
public record ComponentEdits(Map<String, String> rename, List<String> add, Set<String> delete) {

    public ComponentEdits {
        rename = Map.copyOf(rename);
        add = List.copyOf(add);
        delete = Set.copyOf(delete);
    }

    public static ComponentEdits none() {
        return new ComponentEdits(Map.of(), List.of(), Set.of());
    }

    public ComponentEdits renaming(String from, String to) {
        Map<String, String> r = new java.util.LinkedHashMap<>(rename);
        r.put(from, to);
        return new ComponentEdits(r, add, delete);
    }

    public ComponentEdits adding(String name) {
        List<String> a = new java.util.ArrayList<>(add);
        a.add(name);
        return new ComponentEdits(rename, a, delete);
    }

    public ComponentEdits deleting(String name) {
        Set<String> d = new java.util.LinkedHashSet<>(delete);
        d.add(name);
        return new ComponentEdits(rename, add, d);
    }
}
