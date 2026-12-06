package io.github.fishgames.vectrum.core.upgrade;

import io.github.fishgames.vectrum.core.config.VectrumConfig;
import io.github.fishgames.vectrum.core.util.SaturatedMath;

/** Effects of upgrades: amount per transfer, transfer interval, item type count, feature unlocks. */
public final class UpgradeEffects {
    private UpgradeEffects() {
    }

    /** Amount per transfer: {@code base} times the configured factor, saturating at {@link Long#MAX_VALUE}. */
    public static long throughput(long base, Upgrades upgrades) {
        return SaturatedMath.multiplySaturated(base,
                VectrumConfig.get().throughputFactor(upgrades.count(UpgradeType.THROUGHPUT)));
    }

    /** Ticks between transfers from the configured speed table. */
    public static int interval(Upgrades upgrades) {
        return VectrumConfig.get().transferInterval(upgrades.count(UpgradeType.SPEED));
    }

    /** Item types allowed per transfer to one target. */
    public static int maxTypes(Upgrades upgrades) {
        return VectrumConfig.get().itemTypesPerTransfer(upgrades.count(UpgradeType.TYPES));
    }

    /** Whether the smart upgrade (filter, side, redstone, advanced settings) is installed. */
    public static boolean smartUnlocked(Upgrades upgrades) {
        return upgrades.has(UpgradeType.SMART);
    }

    /** Number of channels: one plus one per channel upgrade. */
    public static int channels(Upgrades upgrades) {
        return 1 + upgrades.count(UpgradeType.CHANNEL);
    }

    public static boolean dimensionUnlocked(Upgrades upgrades) {
        return upgrades.has(UpgradeType.DIMENSION);
    }

    /** Whether two wireless transporters can link: same dimension, or both have the dimension upgrade. */
    public static boolean canLink(boolean sameDimension, Upgrades sender, Upgrades receiver) {
        return sameDimension || dimensionUnlocked(sender) && dimensionUnlocked(receiver);
    }
}
