package io.github.fishgames.vectrum.core.wireless;

import io.github.fishgames.vectrum.core.network.BlockCoord;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;

/**
 * Wireless networks and the blocks that belong to them (wireless transporters and coders, all dimensions).
 * <ul>
 *   <li>A network has a number, a name (not unique), an owner and a visibility: private (only its owner sees and joins
 *   it) or public.</li>
 *   <li>A block belongs to any number of networks; two transporters reach each other when they share one, and two
 *   coders of one digital network couple their cable networks when they share one.</li>
 * </ul>
 */
public final class WirelessTable {
    private static final Comparator<BlockCoord> ORDER = Comparator
            .comparing(BlockCoord::dimension).thenComparingInt(BlockCoord::x).thenComparingInt(BlockCoord::y)
            .thenComparingInt(BlockCoord::z);

    /** What a network connects: wireless transporters, or the coders of digital networks. A block only sees its kind. */
    public enum Kind {
        TRANSPORTER,
        CODER;

        public static Kind byOrdinal(int ordinal) {
            Kind[] values = values();
            return ordinal >= 0 && ordinal < values.length ? values[ordinal] : TRANSPORTER;
        }
    }

    /** Longest network name. */
    public static final int MAX_NAME_LENGTH = 32;

    /**
     * A wireless network.
     *
     * @param ownerName name of the owner when the network was created or last renamed by the owner (display only)
     * @param name      free text, may be empty and may repeat; the number tells networks apart
     */
    public record Network(int id, UUID owner, String ownerName, String name, boolean isPublic, Kind kind) {
        /** Whether the player may see and join the network. */
        public boolean visibleTo(UUID player) {
            return isPublic || owner.equals(player);
        }

        /** The name, or the number when no name is set. */
        public String displayName() {
            return name.isEmpty() ? "#" + id : name;
        }

        public Network withName(String newName) {
            return new Network(id, owner, ownerName, clean(newName), isPublic, kind);
        }

        public Network withPublic(boolean value) {
            return new Network(id, owner, ownerName, name, value, kind);
        }
    }

    /** Whether the player may rename, hide or delete the network: its owner, or an operator. */
    public static boolean mayEdit(Network network, UUID player, boolean operator) {
        return network != null && (operator || network.owner().equals(player));
    }

    /** Trims the name and cuts it to {@link #MAX_NAME_LENGTH}. */
    public static String clean(String name) {
        String trimmed = name == null ? "" : name.strip();
        return trimmed.length() > MAX_NAME_LENGTH ? trimmed.substring(0, MAX_NAME_LENGTH).strip() : trimmed;
    }

    private final Map<BlockCoord, Set<Integer>> entries = new HashMap<>();
    private final Map<Integer, List<BlockCoord>> byNetwork = new HashMap<>();
    private final Map<Integer, Network> networks = new TreeMap<>();
    private int nextId = 1;
    private long version;

    /** Change counter. */
    public long version() {
        return version;
    }

    public boolean contains(BlockCoord pos) {
        return entries.containsKey(pos);
    }

    public int size() {
        return entries.size();
    }

    // Transporters

    /** Registers a transporter that belongs to no network; no-op when present. */
    public boolean register(BlockCoord pos) {
        if (entries.containsKey(pos)) {
            return false;
        }
        entries.put(pos, new TreeSet<>());
        version++;
        return true;
    }

    /** Registers a transporter with the given networks, replacing an existing entry; unknown networks are dropped. */
    public void restore(BlockCoord pos, Collection<Integer> selected) {
        unregister(pos);
        Set<Integer> own = new TreeSet<>();
        for (int id : selected) {
            if (networks.containsKey(id)) {
                own.add(id);
            }
        }
        entries.put(pos, own);
        own.forEach(id -> index(id, pos));
        version++;
    }

    public boolean unregister(BlockCoord pos) {
        Set<Integer> own = entries.remove(pos);
        if (own == null) {
            return false;
        }
        own.forEach(id -> unindex(id, pos));
        version++;
        return true;
    }

    /** Networks of the transporter, ascending. */
    public Set<Integer> networksOf(BlockCoord pos) {
        Set<Integer> own = entries.get(pos);
        return own == null ? Set.of() : Collections.unmodifiableSet(own);
    }

    /**
     * Adds the block to the network or removes it; unknown networks and networks of the other kind are ignored.
     *
     * @param kind what the block is: a transporter only joins networks of its kind
     * @return whether it changed
     */
    public boolean select(BlockCoord pos, int id, boolean on, Kind kind) {
        Network network = networks.get(id);
        if (on && (network == null || network.kind() != kind)) {
            return false;
        }
        Set<Integer> own = entries.get(pos);
        if (own == null) {
            if (!on) {
                return false;
            }
            own = new TreeSet<>();
            entries.put(pos, own);
        }
        if (on ? !own.add(id) : !own.remove(id)) {
            return false;
        }
        if (on) {
            index(id, pos);
        } else {
            unindex(id, pos);
        }
        version++;
        return true;
    }

    /** Transporters of the network sorted by dimension, then position. */
    public List<BlockCoord> members(int id) {
        List<BlockCoord> list = byNetwork.get(id);
        if (list == null) {
            return List.of();
        }
        List<BlockCoord> sorted = new ArrayList<>(list);
        sorted.sort(ORDER);
        return sorted;
    }

    /** Transporters in any of the networks, each once, sorted by dimension, then position. */
    public List<BlockCoord> peers(Collection<Integer> ids) {
        Set<BlockCoord> found = new LinkedHashSet<>();
        for (int id : ids) {
            found.addAll(members(id));
        }
        List<BlockCoord> sorted = new ArrayList<>(found);
        sorted.sort(ORDER);
        return sorted;
    }

    /** All transporters with their networks. */
    public Map<BlockCoord, Set<Integer>> entries() {
        return Collections.unmodifiableMap(entries);
    }

    // Networks

    /** Creates a network; ids are never reused. */
    public Network create(UUID owner, String ownerName, String name, boolean isPublic, Kind kind) {
        Network network = new Network(nextId++, owner, ownerName, clean(name), isPublic, kind);
        networks.put(network.id(), network);
        version++;
        return network;
    }

    /** Deletes a network and removes it from every transporter. @return whether it existed */
    public boolean delete(int id) {
        if (networks.remove(id) == null) {
            return false;
        }
        List<BlockCoord> members = byNetwork.remove(id);
        if (members != null) {
            members.forEach(pos -> entries.get(pos).remove(id));
        }
        version++;
        return true;
    }

    public Network network(int id) {
        return networks.get(id);
    }

    /** Replaces the definition of a network (name or visibility). @return whether the network exists */
    public boolean update(Network changed) {
        if (!networks.containsKey(changed.id())) {
            return false;
        }
        networks.put(changed.id(), changed);
        version++;
        return true;
    }

    /** All networks, ascending by id. */
    public Collection<Network> networks() {
        return Collections.unmodifiableCollection(networks.values());
    }

    /**
     * The list a block shows to a player: networks of the block's kind that the player may see, plus those the block
     * already belongs to; filtered by the text (part of the name, or the number); selected ones first, then by name and
     * number.
     */
    public List<Network> list(UUID player, Set<Integer> selected, String search, Kind kind) {
        String needle = search == null ? "" : search.strip().toLowerCase(java.util.Locale.ROOT);
        if (needle.startsWith("#")) {
            needle = needle.substring(1);
        }
        List<Network> result = new ArrayList<>();
        for (Network network : networks.values()) {
            if (network.kind() != kind || !network.visibleTo(player) && !selected.contains(network.id())) {
                continue;
            }
            if (needle.isEmpty() || network.name().toLowerCase(java.util.Locale.ROOT).contains(needle)
                    || Integer.toString(network.id()).equals(needle)) {
                result.add(network);
            }
        }
        result.sort(Comparator.comparing((Network network) -> !selected.contains(network.id()))
                .thenComparing(network -> network.name().toLowerCase(java.util.Locale.ROOT))
                .thenComparingInt(Network::id));
        return result;
    }

    /** Restores a stored network; the next free id stays above every restored id. */
    public void restoreNetwork(Network network) {
        networks.put(network.id(), network);
        nextId = Math.max(nextId, network.id() + 1);
        version++;
    }

    /** Next id a new network gets; stored so that ids are not reused after a restart. */
    public int nextId() {
        return nextId;
    }

    public void restoreNextId(int next) {
        nextId = Math.max(nextId, next);
    }

    private void index(int id, BlockCoord pos) {
        byNetwork.computeIfAbsent(id, key -> new ArrayList<>()).add(pos);
    }

    private void unindex(int id, BlockCoord pos) {
        List<BlockCoord> members = byNetwork.get(id);
        if (members != null) {
            members.remove(pos);
            if (members.isEmpty()) {
                byNetwork.remove(id);
            }
        }
    }
}
