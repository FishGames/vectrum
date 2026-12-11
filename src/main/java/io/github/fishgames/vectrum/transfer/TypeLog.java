package io.github.fishgames.vectrum.transfer;

import java.util.ArrayList;
import java.util.List;

/**
 * Item types that a target of higher priority would have taken in this round but was held back from by the limit on
 * the number of types per transfer. Lower priority targets of the same round must not take these types: they would
 * take away from the higher target what it is entitled to (it takes them in a later round). The ports of the loaders
 * keep their own kind of type (stack or variant) in it; to this class they are plain objects.
 */
public final class TypeLog {
    private final List<Object> held = new ArrayList<>(2);

    /** The held types; ports read and append to this list. */
    @SuppressWarnings("unchecked")
    public <T> List<T> held() {
        return (List<T>) held;
    }

    public int size() {
        return held.size();
    }

    /** A log with the same types; changes to it do not reach this log. */
    public TypeLog copy() {
        TypeLog copy = new TypeLog();
        copy.held.addAll(held);
        return copy;
    }

    /** Appends the types of {@code other} after its first {@code skip} entries (those that were copied from this log). */
    public void addFrom(TypeLog other, int skip) {
        for (int i = skip; i < other.held.size(); i++) {
            Object type = other.held.get(i);
            if (!held.contains(type)) {
                held.add(type);
            }
        }
    }
}
