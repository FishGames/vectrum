package io.github.fishgames.vectrum.core.routing;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Filter over resource ids (for example {@code "minecraft:cobblestone"}). An empty filter passes everything.
 * <ul>
 *   <li>Every entry is either a whitelist or a blacklist entry; the entries keep the order they were added in.</li>
 *   <li>A blacklisted id never passes; a whitelisted id always passes.</li>
 *   <li>Any other id passes only when the filter has no whitelist entry.</li>
 *   <li>An id with a variant ({@code minecraft:potion@minecraft:healing}) is also covered by the entry of its plain
 *   item id: that entry lets every variant pass (or blocks every variant); an entry with the variant only affects
 *   that variant. A blacklist entry of either kind wins.</li>
 * </ul>
 * The default kind ({@link #blacklist()}) is the kind of entries that are added without a kind. Immutable.
 */
public final class ResourceFilter {
    /** Separator between an item id and the variant of a stack (same as {@code ResourceIds.VARIANT}). */
    private static final char VARIANT = '@';

    /** Empty filter. */
    public static final ResourceFilter NONE = new ResourceFilter(false, Map.of());

    private final boolean blacklist;
    /** Id to "is a blacklist entry", in the order of insertion. */
    private final Map<String, Boolean> entries;
    private final Set<String> ids;
    private final boolean hasWhitelist;

    /** Filter whose entries all have the same kind. */
    public ResourceFilter(boolean blacklist, Set<String> ids) {
        this(blacklist, kinds(blacklist, ids));
    }

    /** Filter with a kind per entry. */
    public ResourceFilter(boolean blacklist, Map<String, Boolean> entries) {
        this.blacklist = blacklist;
        this.entries = Collections.unmodifiableMap(new LinkedHashMap<>(entries));
        this.ids = this.entries.keySet();
        boolean white = false;
        for (boolean black : this.entries.values()) {
            white |= !black;
        }
        this.hasWhitelist = white;
    }

    private static Map<String, Boolean> kinds(boolean blacklist, Set<String> ids) {
        Map<String, Boolean> result = new LinkedHashMap<>();
        for (String id : ids) {
            result.put(id, blacklist);
        }
        return result;
    }

    /** The id without its variant ({@code minecraft:potion} for {@code minecraft:potion@minecraft:healing}). */
    public static String plainId(String id) {
        int at = id.indexOf(VARIANT);
        return at < 0 ? id : id.substring(0, at);
    }

    /** Whether both ids can match the same resource: they are equal, or one is the plain item id of the other. */
    public static boolean overlap(String a, String b) {
        return a.equals(b) || plainId(a).equals(b) || a.equals(plainId(b));
    }

    /** Kind of entries that are added without a kind. */
    public boolean blacklist() {
        return blacklist;
    }

    /** The listed ids in the order they were added in. */
    public Set<String> ids() {
        return ids;
    }

    /** Whether no id is listed. */
    public boolean isEmpty() {
        return entries.isEmpty();
    }

    /** Whether the id is listed as a blacklist entry. */
    public boolean isBlacklisted(String id) {
        return Boolean.TRUE.equals(entries.get(id));
    }

    /** Whether all entries have the same kind (always true for an empty filter). */
    public boolean uniform() {
        boolean white = false;
        boolean black = false;
        for (boolean entry : entries.values()) {
            white |= !entry;
            black |= entry;
        }
        return !(white && black);
    }

    /** Whether the resource passes. */
    public boolean matches(String id) {
        if (entries.isEmpty()) {
            return true;
        }
        Boolean black = entries.get(id);
        int at = id.indexOf(VARIANT);
        if (at >= 0) {
            // An id with a variant ("minecraft:potion@minecraft:healing") is also covered by the plain item id
            Boolean plain = entries.get(id.substring(0, at));
            if (Boolean.TRUE.equals(black) || Boolean.TRUE.equals(plain)) {
                return false;
            }
            return black != null || plain != null || !hasWhitelist;
        }
        if (black != null) {
            return !black;
        }
        return !hasWhitelist;
    }

    /** With the id appended as an entry of the default kind; an id that is already listed keeps its place and kind. */
    public ResourceFilter with(String id) {
        return with(id, blacklist);
    }

    /** With the id appended as an entry of the given kind; an id that is already listed keeps its place and kind. */
    public ResourceFilter with(String id, boolean black) {
        if (entries.containsKey(id)) {
            return this;
        }
        Map<String, Boolean> copy = new LinkedHashMap<>(entries);
        copy.put(id, black);
        return new ResourceFilter(blacklist, copy);
    }

    public ResourceFilter without(String id) {
        if (!entries.containsKey(id)) {
            return this;
        }
        Map<String, Boolean> copy = new LinkedHashMap<>(entries);
        copy.remove(id);
        return new ResourceFilter(blacklist, copy);
    }

    /** With the kind of one entry swapped (whitelist and blacklist). */
    public ResourceFilter toggled(String id) {
        if (!entries.containsKey(id)) {
            return this;
        }
        Map<String, Boolean> copy = new LinkedHashMap<>(entries);
        copy.put(id, !entries.get(id));
        return new ResourceFilter(blacklist, copy);
    }

    /** With the given default kind, which is also given to every entry. */
    public ResourceFilter withBlacklist(boolean blacklist) {
        return new ResourceFilter(blacklist, kinds(blacklist, ids));
    }

    /** Filter reduced to the ids matching {@code relevant}; {@link #NONE} when none remain. */
    public ResourceFilter restrictedTo(Predicate<String> relevant) {
        if (entries.isEmpty()) {
            return this;
        }
        Map<String, Boolean> kept = new LinkedHashMap<>();
        for (Map.Entry<String, Boolean> entry : entries.entrySet()) {
            if (relevant.test(entry.getKey())) {
                kept.put(entry.getKey(), entry.getValue());
            }
        }
        return kept.isEmpty() ? NONE : new ResourceFilter(blacklist, kept);
    }

    /** Same default kind with no ids. */
    public ResourceFilter cleared() {
        return new ResourceFilter(blacklist, Map.of());
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof ResourceFilter filter && blacklist == filter.blacklist && entries.equals(filter.entries);
    }

    @Override
    public int hashCode() {
        return Objects.hash(blacklist, entries);
    }

    @Override
    public String toString() {
        return "ResourceFilter[blacklist=" + blacklist + ", entries=" + entries + "]";
    }
}
