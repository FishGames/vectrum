package io.github.fishgames.vectrum.core.routing;

import java.util.Objects;

/**
 * Settings of a port side, or of one channel of it.
 *
 * @param priority higher = served first as target; default 0
 * @param mode     distribution mode when the channel is a source
 * @param filter   applies to source (outgoing) and target (incoming)
 * @param redstone redstone control of the channel
 * @param name     name given by the player; empty = the default name of the block
 * @param enabled  {@code null}: the default of the channel (channel 0 on, the others off)
 * @param role     chosen role; {@link ChannelRole#DEFAULT} follows the default role of the block
 * @param access   face of the storage that is accessed, as {@link io.github.fishgames.vectrum.core.network.Direction}
 *                 ordinal; {@link #AUTO_ACCESS} = the face towards the cable
 * @param quantity units per transfer; 0 = as many as the upgrades allow
 * @param delay    ticks between two transfers; 0 = as fast as the upgrades allow
 * @param type     transport type id of the channel on blocks that carry several types; empty = chosen from the
 *                 storage next to the side
 */
public record PortSettings(int priority, DistributionMode mode, ResourceFilter filter, RedstoneMode redstone,
                           String name, Boolean enabled, ChannelRole role, int access, long quantity, int delay,
                           String type) {
    /** Longest name a player can give. */
    public static final int MAX_NAME_LENGTH = 24;
    /** Value of {@link #access} for the face towards the cable. */
    public static final int AUTO_ACCESS = -1;

    public static final PortSettings DEFAULT = new PortSettings(0, DistributionMode.DEFAULT, ResourceFilter.NONE,
            RedstoneMode.DEFAULT, "");

    public PortSettings {
        Objects.requireNonNull(mode, "mode");
        Objects.requireNonNull(filter, "filter");
        Objects.requireNonNull(redstone, "redstone");
        Objects.requireNonNull(role, "role");
        name = normalize(name);
        access = access < 0 || access >= io.github.fishgames.vectrum.core.network.Direction.VALUES.length
                ? AUTO_ACCESS : access;
        quantity = Math.max(0, quantity);
        delay = Math.max(0, delay);
        type = type == null ? "" : type;
    }

    /** Settings without a chosen transport type. */
    public PortSettings(int priority, DistributionMode mode, ResourceFilter filter, RedstoneMode redstone,
                        String name, Boolean enabled, ChannelRole role, int access, long quantity, int delay) {
        this(priority, mode, filter, redstone, name, enabled, role, access, quantity, delay, "");
    }

    /** Settings without the channel fields: no chosen state, role or access, no quantity or delay limit. */
    public PortSettings(int priority, DistributionMode mode, ResourceFilter filter, RedstoneMode redstone,
                        String name) {
        this(priority, mode, filter, redstone, name, null, ChannelRole.DEFAULT, AUTO_ACCESS, 0, 0, "");
    }

    /** Trimmed and cut to {@link #MAX_NAME_LENGTH}; {@code null} becomes empty. */
    public static String normalize(String name) {
        if (name == null) {
            return "";
        }
        String trimmed = name.strip();
        return trimmed.length() > MAX_NAME_LENGTH ? trimmed.substring(0, MAX_NAME_LENGTH).strip() : trimmed;
    }

    public boolean isDefault() {
        return equals(DEFAULT);
    }

    /** Whether the channel is on: the chosen state, or the default of the channel (only channel 0 is on). */
    public boolean enabled(int channel) {
        return enabled != null ? enabled : channel == 0;
    }

    public PortSettings withPriority(int priority) {
        return new PortSettings(priority, mode, filter, redstone, name, enabled, role, access, quantity, delay, type);
    }

    public PortSettings withMode(DistributionMode mode) {
        return new PortSettings(priority, mode, filter, redstone, name, enabled, role, access, quantity, delay, type);
    }

    public PortSettings withFilter(ResourceFilter filter) {
        return new PortSettings(priority, mode, filter, redstone, name, enabled, role, access, quantity, delay, type);
    }

    public PortSettings withRedstone(RedstoneMode redstone) {
        return new PortSettings(priority, mode, filter, redstone, name, enabled, role, access, quantity, delay, type);
    }

    public PortSettings withName(String name) {
        return new PortSettings(priority, mode, filter, redstone, name, enabled, role, access, quantity, delay, type);
    }

    /** Stores the state; a state equal to the default of {@code channel} is stored as unchosen. */
    public PortSettings withEnabled(boolean on, int channel) {
        Boolean stored = on == (channel == 0) ? null : on;
        return new PortSettings(priority, mode, filter, redstone, name, stored, role, access, quantity, delay, type);
    }

    public PortSettings withRole(ChannelRole role) {
        return new PortSettings(priority, mode, filter, redstone, name, enabled, role, access, quantity, delay, type);
    }

    public PortSettings withAccess(int access) {
        return new PortSettings(priority, mode, filter, redstone, name, enabled, role, access, quantity, delay, type);
    }

    public PortSettings withQuantity(long quantity) {
        return new PortSettings(priority, mode, filter, redstone, name, enabled, role, access, quantity, delay, type);
    }

    public PortSettings withDelay(int delay) {
        return new PortSettings(priority, mode, filter, redstone, name, enabled, role, access, quantity, delay, type);
    }

    public PortSettings withType(String type) {
        return new PortSettings(priority, mode, filter, redstone, name, enabled, role, access, quantity, delay, type);
    }
}
