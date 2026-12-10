package com.legacytonew.bugzooky.testsupport;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Captures and restores the static, in-memory state of the legacy managers (BugManager,
 * PersonManager, ComponentManager) without changing their code.
 *
 * <p>The legacy managers keep their data in {@code private static} fields filled by a static
 * initialiser, which can't be re-run. Instead, {@link #capture} deep-copies every static field once
 * (at startup, before any request) and {@link #restore} writes a fresh deep copy back. All fields are
 * copied in one pass with a shared identity map, so shared references survive: a bug's owner is the
 * same {@code Person} object as the one in PersonManager's map, exactly as in the seed.
 *
 * <p>Test support only: used by {@link TestResetController}, which exists only in the {@code test}
 * profile (GR-12). From Wave 2 the managers become repositories and this class is deleted (W2.S7).
 */
public final class LegacyStateSnapshot {

    /** Classes whose objects are copied field by field. Anything else must be immutable. */
    private static final String MODEL_PACKAGE = "net.sourceforge.stripes.examples.bugzooky.biz";

    private final Map<Field, Object> saved;

    private LegacyStateSnapshot(Map<Field, Object> saved) {
        this.saved = saved;
    }

    /** Deep-copies every non-final static field of the given classes (initialising them first). */
    public static LegacyStateSnapshot capture(Class<?>... holders) {
        Map<Field, Object> live = new LinkedHashMap<>();
        for (Class<?> holder : holders) {
            for (Field f : holder.getDeclaredFields()) {
                int m = f.getModifiers();
                if (Modifier.isStatic(m) && !Modifier.isFinal(m) && !f.isSynthetic()) {
                    f.setAccessible(true);
                    live.put(f, read(f));
                }
            }
        }
        return new LegacyStateSnapshot(deepCopyAll(live));
    }

    /** Puts a fresh copy of the captured state back into the static fields. */
    public synchronized void restore() {
        Map<Field, Object> copy = deepCopyAll(saved);
        copy.forEach((f, value) -> {
            Object current = read(f);
            if (current instanceof Map && value instanceof Map) {
                // Keep the same map instance, in case anything holds a reference to it.
                @SuppressWarnings("unchecked") Map<Object, Object> target = (Map<Object, Object>) current;
                target.clear();
                target.putAll((Map<?, ?>) value);
            } else {
                write(f, value);
            }
        });
    }

    /** Read-only view of the captured values, for tests. */
    Map<Field, Object> savedState() {
        return saved;
    }

    private static Map<Field, Object> deepCopyAll(Map<Field, Object> source) {
        IdentityHashMap<Object, Object> seen = new IdentityHashMap<>();
        Map<Field, Object> out = new LinkedHashMap<>();
        source.forEach((f, v) -> out.put(f, copy(v, seen)));
        return out;
    }

    @SuppressWarnings("unchecked")
    static Object copy(Object value, IdentityHashMap<Object, Object> seen) {
        if (value == null || isImmutable(value)) {
            return value;
        }
        Object done = seen.get(value);
        if (done != null) {
            return done;
        }
        if (value instanceof Date) {
            Date d = (Date) ((Date) value).clone();
            seen.put(value, d);
            return d;
        }
        if (value instanceof byte[]) {
            byte[] b = ((byte[]) value).clone();
            seen.put(value, b);
            return b;
        }
        if (value instanceof TreeMap) {
            TreeMap<Object, Object> m = new TreeMap<>(((TreeMap<Object, Object>) value).comparator());
            seen.put(value, m);
            ((Map<Object, Object>) value).forEach((k, v) -> m.put(copy(k, seen), copy(v, seen)));
            return m;
        }
        if (value instanceof Map) {
            Map<Object, Object> m = new LinkedHashMap<>();
            seen.put(value, m);
            ((Map<Object, Object>) value).forEach((k, v) -> m.put(copy(k, seen), copy(v, seen)));
            return m;
        }
        if (value instanceof List) {
            List<Object> l = new ArrayList<>();
            seen.put(value, l);
            for (Object o : (Collection<Object>) value) {
                l.add(copy(o, seen));
            }
            return l;
        }
        if (value.getClass().getName().startsWith(MODEL_PACKAGE + ".")) {
            return copyBean(value, seen);
        }
        throw new IllegalStateException("Don't know how to copy " + value.getClass().getName()
                + "; teach LegacyStateSnapshot about it");
    }

    private static Object copyBean(Object value, IdentityHashMap<Object, Object> seen) {
        try {
            Object clone = value.getClass().getDeclaredConstructor().newInstance();
            seen.put(value, clone);
            for (Class<?> c = value.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
                for (Field f : c.getDeclaredFields()) {
                    if (Modifier.isStatic(f.getModifiers())) {
                        continue;
                    }
                    f.setAccessible(true);
                    f.set(clone, copy(f.get(value), seen));
                }
            }
            return clone;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot copy " + value.getClass().getName(), e);
        }
    }

    private static boolean isImmutable(Object v) {
        return v instanceof String || v instanceof Number || v instanceof Boolean
                || v instanceof Character || v instanceof Enum;
    }

    private static Object read(Field f) {
        try {
            return f.get(null);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void write(Field f, Object value) {
        try {
            f.set(null, value);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }
}
