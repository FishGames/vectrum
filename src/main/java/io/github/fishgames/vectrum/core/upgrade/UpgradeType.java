package io.github.fishgames.vectrum.core.upgrade;

import java.util.Locale;

/**
 * Upgrade types with their maximum count per block. The order is the order of the stored counts in a save
 * ({@code vectrum_networks.dat}, see {@code LevelNetworks}); new types are only added at the end.
 */
public enum UpgradeType {
    /**
     * Performance tier (E181): the stored count is the tier, 0 none, 1 iron, 2 gold, 3 diamond, 4 netherite. Sets the
     * amount per transfer, the interval and the item types per transfer. One per port side.
     */
    TIER(false),
    /**
     * Leftover upgrade bases: what saves made before the tiers hold in place of their throughput, speed and types
     * upgrades. They only sit in the performance slot until the player takes them out; they do nothing.
     */
    BASE(false),
    /** Wireless transporter only, one per block: allows links across dimensions. */
    DIMENSION(true),
    /** Channel cables: unlocks filter, side, redstone and the advanced settings. Not for the energy cable (E183). */
    SMART(false),
    /** Channel cables: unlocks one more channel per upgrade. */
    CHANNEL(false);

    public static final UpgradeType[] VALUES = values();

    /** Number of performance tiers above none: iron, gold, diamond, netherite. */
    public static final int TIERS = 4;
    /** Most leftover bases a side holds (one stack). */
    public static final int MAX_BASES = 64;

    private final boolean wireless;

    UpgradeType(boolean wireless) {
        this.wireless = wireless;
    }

    /** {@code true}: fits the wireless transporter only; {@code false}: fits cables and endpoints only. */
    public boolean wireless() {
        return wireless;
    }

    /** The kinds of block that take upgrades. */
    public enum Kind {
        /** Cables with one setting per side (universal pipe). */
        LEGACY_CABLE,
        /** Cables with channels (single-type cables). */
        CHANNEL_CABLE,
        /** Wireless transporter: channels per side, no throughput limit. */
        WIRELESS
    }

    /** Whether the upgrade can be installed in a block of the kind. */
    public boolean fits(Kind kind) {
        return switch (this) {
            case TIER, BASE -> kind != Kind.WIRELESS;
            case SMART, CHANNEL -> kind == Kind.CHANNEL_CABLE || kind == Kind.WIRELESS;
            case DIMENSION -> kind == Kind.WIRELESS;
        };
    }

    /** Maximum number that can be installed (for {@link #TIER} the highest tier). */
    public int maxCount() {
        return switch (this) {
            case TIER -> TIERS;
            case BASE -> MAX_BASES;
            case DIMENSION, SMART -> 1;
            case CHANNEL -> io.github.fishgames.vectrum.core.routing.PortKey.CHANNELS - 1;
        };
    }

    /** Lower-case name. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Case-insensitive lookup by name; {@code null} when unknown. */
    public static UpgradeType byId(String id) {
        for (UpgradeType type : VALUES) {
            if (type.id().equalsIgnoreCase(id)) {
                return type;
            }
        }
        return null;
    }

    /** Names of the performance tiers by tier number minus one. */
    public static final String[] TIER_NAMES = {"iron", "gold", "diamond", "netherite"};

    /** Tier number (1 to 4) of a tier name, or 0 when the name is no tier. */
    public static int tierByName(String name) {
        for (int i = 0; i < TIER_NAMES.length; i++) {
            if (TIER_NAMES[i].equalsIgnoreCase(name)) {
                return i + 1;
            }
        }
        return 0;
    }
}
