package io.github.fishgames.vectrum.core.upgrade;

import io.github.fishgames.vectrum.core.config.VectrumConfig;
import io.github.fishgames.vectrum.core.transport.TransportType;

/** Effects of upgrades: amount per transfer, transfer interval, item type count, feature unlocks. */
public final class UpgradeEffects {
    private UpgradeEffects() {
    }

    /** Performance tier of a side: 0 none, 1 iron, 2 gold, 3 diamond, 4 netherite. */
    public static int tier(Upgrades upgrades) {
        return Math.min(Math.max(upgrades.count(UpgradeType.TIER), 0), UpgradeType.TIERS);
    }

    /** Amount per transfer of a layer at the tier of the upgrades (energy: per tick). */
    public static long amount(String layerId, Upgrades upgrades) {
        return VectrumConfig.get().amount(layerId, tier(upgrades));
    }

    /** Ticks between transfers at the tier of the upgrades; energy moves every tick whatever the tier. */
    public static int interval(Upgrades upgrades) {
        return VectrumConfig.get().transferInterval(tier(upgrades));
    }

    /** Ticks between transfers of a layer: one for energy, otherwise as {@link #interval(Upgrades)}. */
    public static int interval(TransportType type, Upgrades upgrades) {
        return TransportType.ENERGY.equals(type) ? 1 : interval(upgrades);
    }

    /** Item types allowed per transfer to one target. */
    public static int maxTypes(Upgrades upgrades) {
        return VectrumConfig.get().itemTypesPerTransfer(tier(upgrades));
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
