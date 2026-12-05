package net.akabox.enhancedenchantbook.listener;

import java.util.HashSet;
import java.util.Set;

/** Skip only a matching synchronous application initiated by this listener. */
final class ScopedApplications<T> {
    private final Set<T> active = new HashSet<>();
    boolean contains(T key) { return active.contains(key); }
    void run(T key, Runnable work) {
        boolean added = active.add(key);
        try { work.run(); }
        finally { if (added) active.remove(key); }
    }
}
