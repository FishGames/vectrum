package io.github.fishgames.vectrum.core.upgrade;

import io.github.fishgames.vectrum.core.config.VectrumConfig;

import java.util.Locale;

/** Upgrade types with their maximum count per block. */
public enum UpgradeType {
    /** Amount per transfer multiplied by the configured factor. */
    THROUGHPUT(false),
    /** Interval per transfer taken from the configured table. */
    SPEED(false),
    /** More item types per transfer. */
    TYPES(false),
    /** Wireless transporter only, one per block: allows links across dimensions. */
    DIMENSION(true),
    /** Channel cables: unlocks filter, side, redstone and the advanced settings. */
    SMART(false),
    /** Channel cables: unlocks one more channel per upgrade. */
    CHANNEL(false);

    public static final UpgradeType[] VALUES = values();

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
            case THROUGHPUT, SPEED, TYPES -> kind != Kind.WIRELESS;
            case SMART, CHANNEL -> kind == Kind.CHANNEL_CABLE || kind == Kind.WIRELESS;
            case DIMENSION -> kind == Kind.WIRELESS;
        };
    }

    /** Maximum number that can be installed. */
    public int maxCount() {
        VectrumConfig config = VectrumConfig.get();
        return switch (this) {
            case THROUGHPUT -> config.maxThroughputUpgrades();
            case SPEED -> config.maxSpeedUpgrades();
            case TYPES -> config.maxTypeUpgrades();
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
}
