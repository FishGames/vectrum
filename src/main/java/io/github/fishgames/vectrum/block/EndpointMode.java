package io.github.fishgames.vectrum.block;

/**
 * Role of a conduit side that touches an inventory (stored in LevelNetworks by ordinal; the ordinals never change).
 * The player-facing names are Pull ({@link #SOURCE}: the cable takes goods out of the block) and Push
 * ({@link #TARGET}: the cable puts goods into the block).
 */
public enum EndpointMode {
    /** Side switched off. */
    OFF("off"),
    /** Source: goods flow from the block into the network. Shown as "Pull". */
    SOURCE("out"),
    /** Target: goods flow from the network into the block. Shown as "Push". */
    TARGET("in");

    /** Default role of new sides: target (shown as Push). */
    public static final EndpointMode DEFAULT = TARGET;

    private final String name;

    EndpointMode(String name) {
        this.name = name;
    }

    /** Next role in the wrench cycle: target (Push), source (Pull), off. */
    public EndpointMode next() {
        return switch (this) {
            case TARGET -> SOURCE;
            case SOURCE -> OFF;
            case OFF -> TARGET;
        };
    }

    /** Short name used by commands and translation keys: {@code out} (source, shown Pull), {@code in} (target, shown Push), {@code off}. */
    public String shortName() {
        return name;
    }

    public String translationKey() {
        return "mode.vectrum." + name;
    }

    public static EndpointMode byOrdinal(int ordinal) {
        EndpointMode[] values = values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : DEFAULT;
    }
}
