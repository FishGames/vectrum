package io.github.fishgames.vectrum.core.config;

import io.github.fishgames.vectrum.core.transport.TransportType;
import io.github.fishgames.vectrum.core.upgrade.UpgradeType;

/**
 * Immutable settings read from {@code config/vectrum.toml}.
 *
 * <p>The performance tables are indexed by the performance tier of a port side: 0 none, 1 iron, 2 gold, 3 diamond,
 * 4 netherite (E181). A shorter list repeats its last entry for the higher tiers.
 */
public final class VectrumConfig {
    /** Number of tiers including none. */
    public static final int TIER_COUNT = UpgradeType.TIERS + 1;

    /** Transport layers that have an amount table, in the order of {@link #amountTables}. */
    static final String[] AMOUNT_LAYERS = {
            TransportType.ITEM.id(), TransportType.FLUID.id(), TransportType.ENERGY.id(), TransportType.GAS.id(),
            TransportType.SOURCE.id(), TransportType.HEAT.id()};

    public static final VectrumConfig DEFAULTS = new VectrumConfig(
            new long[][]{
                    {8, 16, 64, 256, 10_000},
                    {2_000, 4_000, 16_000, 64_000, 10_000_000},
                    {1_000, 5_000, 100_000, 50_000_000, Integer.MAX_VALUE},
                    {2_000, 4_000, 16_000, 64_000, 10_000_000},
                    {1_000, 2_000, 8_000, 32_000, 1_000_000},
                    {10_000, 20_000, 80_000, 320_000, 10_000_000}},
            new int[]{40, 20, 10, 5, 1},
            new int[]{1, 1, 1, 2, 8},
            10, 20,
            40, new int[]{10, 20, 40, 50}, 10_000, 2_000, 100);

    private static volatile VectrumConfig current = DEFAULTS;

    /** Amount per transfer by layer (see {@link #AMOUNT_LAYERS}) and tier; energy is an amount per tick. */
    private final long[][] amounts;
    private final int[] speed;
    private final int[] itemTypes;
    private final int wirelessInterval;
    private final int redstoneInterval;
    private final int idleIntervalMax;
    private final int[] targetPause;
    private final long timeBudgetMicros;
    private final long runBudgetMicros;
    private final int refreshInterval;

    public VectrumConfig(long[][] amounts, int[] speed, int[] itemTypes,
                         int wirelessInterval, int redstoneInterval,
                         int idleIntervalMax, int[] targetPause, long timeBudgetMicros, long runBudgetMicros,
                         int refreshInterval) {
        this.amounts = new long[amounts.length][];
        for (int i = 0; i < amounts.length; i++) {
            this.amounts[i] = amounts[i].clone();
        }
        this.speed = speed.clone();
        this.itemTypes = itemTypes.clone();
        this.wirelessInterval = wirelessInterval;
        this.redstoneInterval = redstoneInterval;
        this.idleIntervalMax = idleIntervalMax;
        this.targetPause = targetPause.clone();
        this.timeBudgetMicros = timeBudgetMicros;
        this.runBudgetMicros = runBudgetMicros;
        this.refreshInterval = refreshInterval;
    }

    /** Settings in effect. */
    public static VectrumConfig get() {
        return current;
    }

    public static void set(VectrumConfig config) {
        current = config;
    }

    // Amounts

    /** Amount per transfer and source side without an upgrade; unknown layers use the item amount. */
    public long baseAmount(String layerId) {
        return amount(layerId, 0);
    }

    /**
     * Amount per transfer of a source side with the performance tier {@code tier} (energy: per tick); unknown layers
     * use the item amount.
     */
    public long amount(String layerId, int tier) {
        int index = 0;
        for (int i = 0; i < AMOUNT_LAYERS.length; i++) {
            if (AMOUNT_LAYERS[i].equals(layerId)) {
                index = i;
                break;
            }
        }
        long[] table = amounts[index];
        return table[Math.min(Math.max(tier, 0), table.length - 1)];
    }

    // Tier tables

    /** Ticks between two transfers at a tier (energy always moves every tick). */
    public int transferInterval(int tier) {
        return speed[Math.min(Math.max(tier, 0), speed.length - 1)];
    }

    /** Item types per transfer and target at a tier. */
    public int itemTypesPerTransfer(int tier) {
        return itemTypes[Math.min(Math.max(tier, 0), itemTypes.length - 1)];
    }

    // Intervals

    public int wirelessInterval() {
        return wirelessInterval;
    }

    public int redstoneInterval() {
        return redstoneInterval;
    }

    // Performance

    /** Longest wait in ticks of a source that moves nothing; 0 keeps the regular interval. */
    public int idleIntervalMax() {
        return idleIntervalMax;
    }

    /** Wait in ticks of a target after its {@code failures}-th refusal in a row (1-based, last entry repeats). */
    public int targetPause(int failures) {
        return targetPause[Math.min(Math.max(failures, 1), targetPause.length) - 1];
    }

    /** Microseconds per server tick all transfers may use; 0 means unlimited. */
    public long timeBudgetMicros() {
        return timeBudgetMicros;
    }

    /** Microseconds one run of one source block may use; the rest waits for its next run; 0 means unlimited. */
    public long runBudgetMicros() {
        return runBudgetMicros;
    }

    /** Ticks between two state checks of a source; 0 checks on every tick. */
    public int refreshInterval() {
        return refreshInterval;
    }

    long[] amountTable(String layerId) {
        for (int i = 0; i < AMOUNT_LAYERS.length; i++) {
            if (AMOUNT_LAYERS[i].equals(layerId)) {
                return amounts[i].clone();
            }
        }
        return amounts[0].clone();
    }

    int[] speedTable() {
        return speed.clone();
    }

    int[] itemTypesTable() {
        return itemTypes.clone();
    }

    int[] targetPauseTable() {
        return targetPause.clone();
    }
}
