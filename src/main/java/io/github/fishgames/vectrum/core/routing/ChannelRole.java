package io.github.fishgames.vectrum.core.routing;

import java.util.Locale;

/** Role chosen for a channel; {@link #DEFAULT} follows the default role of the block. */
public enum ChannelRole {
    /** No role chosen. */
    DEFAULT,
    /** Goods leave the storage into the network. */
    PULL,
    /** Goods leave the network into the storage. */
    PUSH;

    /** Lower-case name. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Case-insensitive lookup by name; {@link #DEFAULT} when unknown. */
    public static ChannelRole byId(String id) {
        for (ChannelRole role : values()) {
            if (role.id().equalsIgnoreCase(id)) {
                return role;
            }
        }
        return DEFAULT;
    }
}
