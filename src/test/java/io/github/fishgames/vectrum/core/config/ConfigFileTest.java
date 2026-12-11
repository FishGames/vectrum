package io.github.fishgames.vectrum.core.config;

import io.github.fishgames.vectrum.core.upgrade.UpgradeEffects;
import io.github.fishgames.vectrum.core.upgrade.UpgradeType;
import io.github.fishgames.vectrum.core.upgrade.Upgrades;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigFileTest {
    @AfterEach
    void restoreDefaults() {
        VectrumConfig.set(VectrumConfig.DEFAULTS);
    }

    @Test
    void renderedDefaultsParseBackToTheDefaults() {
        ConfigFile.Result result = ConfigFile.parse(List.of(ConfigFile.render(VectrumConfig.DEFAULTS).split("\n")));

        assertEquals(List.of(), result.warnings());
        assertEquals(ConfigFile.render(VectrumConfig.DEFAULTS), ConfigFile.render(result.config()));
    }

    @Test
    void emptyFileKeepsEveryDefault() {
        ConfigFile.Result result = ConfigFile.parse(List.of());

        assertEquals(ConfigFile.render(VectrumConfig.DEFAULTS), ConfigFile.render(result.config()));
        assertEquals(List.of(), result.warnings());
    }

    @Test
    void defaultTiersFollowTheDecision() {
        VectrumConfig config = VectrumConfig.DEFAULTS;

        assertEquals(8, config.amount("vectrum:item", 0));
        assertEquals(10_000, config.amount("vectrum:item", 4));
        assertEquals(2_000, config.amount("vectrum:fluid", 0));
        assertEquals(10_000_000, config.amount("vectrum:fluid", 4));
        assertEquals(1_000, config.amount("vectrum:energy", 0));
        assertEquals(Integer.MAX_VALUE, config.amount("vectrum:energy", 4));
        assertEquals(1_000, config.amount("vectrum:source", 0));
        assertEquals(10_000, config.amount("vectrum:heat", 0));
        assertEquals(40, config.transferInterval(0));
        assertEquals(1, config.transferInterval(4));
        assertEquals(1, config.itemTypesPerTransfer(0));
        assertEquals(2, config.itemTypesPerTransfer(3));
        assertEquals(8, config.itemTypesPerTransfer(4));
        assertEquals(10, config.targetPause(1));
        assertEquals(50, config.targetPause(9));
    }

    @Test
    void tablesAreRead() {
        ConfigFile.Result result = ConfigFile.parse(List.of(
                "[tiers]", "item = [1, 2, 3, 4, 5]  # items", "speed = [20, 10, 5, 2, 1]", "item_types = [1, 2, 3, 4, 5]",
                "[performance]", "idle_interval_max = 0", "target_pause = [5]", "time_budget_micros = 0",
                "run_budget_micros = 500"));
        VectrumConfig config = result.config();

        assertEquals(List.of(), result.warnings());
        assertEquals(3, config.amount("vectrum:item", 2));
        assertEquals(2_000, config.amount("vectrum:fluid", 0));
        assertEquals(10, config.transferInterval(1));
        assertEquals(5, config.itemTypesPerTransfer(4));
        assertEquals(0, config.idleIntervalMax());
        assertEquals(5, config.targetPause(1));
        assertEquals(5, config.targetPause(9));
        assertEquals(0, config.timeBudgetMicros());
        assertEquals(500, config.runBudgetMicros());
    }

    @Test
    void invalidEntriesFallBackWithAWarning() {
        ConfigFile.Result result = ConfigFile.parse(List.of(
                "[tiers]", "item = [0, 1, 2, 3, 4]", "fluid = abc", "speed = [1, x]",
                "[nothing]", "key = 1", "garbage"));

        assertEquals(8, result.config().amount("vectrum:item", 0));
        assertEquals(2_000, result.config().amount("vectrum:fluid", 0));
        assertEquals(40, result.config().transferInterval(0));
        assertFalse(result.warnings().isEmpty());
    }

    @Test
    void tierDecidesTheUpgradeEffects() {
        VectrumConfig.set(ConfigFile.parse(List.of(
                "[tiers]", "item = [2, 4, 6, 8, 10]", "speed = [8, 6, 4, 3, 2]", "item_types = [1, 2, 3, 4, 7]")).config());

        Upgrades gold = Upgrades.EMPTY.with(UpgradeType.TIER, 2);
        Upgrades netherite = Upgrades.EMPTY.with(UpgradeType.TIER, 4);

        assertEquals(2, UpgradeEffects.amount("vectrum:item", Upgrades.EMPTY));
        assertEquals(6, UpgradeEffects.amount("vectrum:item", gold));
        assertEquals(4, UpgradeEffects.interval(gold));
        assertEquals(7, UpgradeEffects.maxTypes(netherite));
        assertEquals(8, UpgradeEffects.interval(Upgrades.EMPTY));
        // Energy moves every tick whatever the tier
        assertEquals(1, UpgradeEffects.interval(io.github.fishgames.vectrum.core.transport.TransportType.ENERGY, gold));
    }

    @Test
    void oldFilesGetTheTierTablesOnce() {
        List<String> lines = new ArrayList<>(List.of("[amount]", "item = 16", "[upgrades]", "speed = [10, 5]",
                "[wireless]", "interval = 7"));

        assertTrue(ConfigFile.migrateTiers(lines));
        ConfigFile.Result result = ConfigFile.parse(lines);

        assertEquals(List.of(), result.warnings());
        assertEquals(8, result.config().amount("vectrum:item", 0));
        assertEquals(7, result.config().wirelessInterval());
        assertFalse(lines.contains("[amount]"));
        assertFalse(lines.contains("[upgrades]"));

        // A value set afterwards is kept: the marker line says the file is migrated
        lines.set(lines.indexOf("item = [8, 16, 64, 256, 10000]"), "item = [9, 9, 9, 9, 9]");
        assertFalse(ConfigFile.migrateTiers(lines));
        assertEquals(9, ConfigFile.parse(lines).config().amount("vectrum:item", 1));
    }

    @Test
    void theFormerTargetPauseIsHalvedOnceAndOtherValuesStay() {
        List<String> former = new ArrayList<>(List.of("[performance]", "target_pause = [20, 40, 80, 100]"));

        assertTrue(ConfigFile.migratePause(former));
        assertEquals(10, ConfigFile.parse(former).config().targetPause(1));
        assertFalse(ConfigFile.migratePause(former));

        List<String> custom = new ArrayList<>(List.of("[performance]", "target_pause = [30, 60]"));
        assertTrue(ConfigFile.migratePause(custom));
        assertEquals(30, ConfigFile.parse(custom).config().targetPause(1));
        assertEquals(60, ConfigFile.parse(custom).config().targetPause(2));
    }

    @Test
    void loadWritesTheDefaultFileOnce(@TempDir Path dir) throws IOException {
        ConfigFile.Result first = ConfigFile.load(dir);
        Path file = dir.resolve(ConfigFile.FILE_NAME);

        assertTrue(Files.exists(file));
        assertEquals(List.of(), first.warnings());
        assertEquals(ConfigFile.render(VectrumConfig.DEFAULTS), Files.readString(file).replace("\r\n", "\n"));
    }

    @Test
    void anOldFileIsMigratedOnLoad(@TempDir Path dir) throws IOException {
        Path file = dir.resolve(ConfigFile.FILE_NAME);
        Files.writeString(file, "[amount]\nitem = 16\n[performance]\ntarget_pause = [20, 40, 80, 100]\n");

        ConfigFile.Result result = ConfigFile.load(dir);
        String text = Files.readString(file);

        assertEquals(8, result.config().amount("vectrum:item", 0));
        assertEquals(10, result.config().targetPause(1));
        assertTrue(text.contains(ConfigFile.TIERS_MARKER));
        assertTrue(text.contains(ConfigFile.PAUSE_MARKER));
        assertFalse(text.contains("[amount]"));
    }
}
