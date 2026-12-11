package io.github.fishgames.vectrum.core.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Reader and writer of {@code vectrum.toml}: {@code [section]} headers, {@code key = integer} and
 * {@code key = [integer, ...]} lines, {@code #} comments.
 */
public final class ConfigFile {
    public static final String FILE_NAME = "vectrum.toml";

    private static final long MAX_AMOUNT = Integer.MAX_VALUE;
    private static final int MAX_TICKS = 72_000;
    private static final int MAX_TIERS = VectrumConfig.TIER_COUNT;
    private static final int MAX_PAUSES = 16;

    private ConfigFile() {
    }

    /** Parsed settings and the problems found while reading. */
    public record Result(VectrumConfig config, List<String> warnings) {
    }

    /** Loads {@code dir/vectrum.toml}; writes the defaults when the file is missing. */
    public static Result load(Path dir) {
        Path file = dir.resolve(FILE_NAME);
        if (!Files.exists(file)) {
            List<String> warnings = new ArrayList<>();
            try {
                Files.createDirectories(dir);
                Files.writeString(file, render(VectrumConfig.DEFAULTS), StandardCharsets.UTF_8);
            } catch (IOException e) {
                warnings.add("Cannot write " + file + ": " + e.getMessage());
            }
            return new Result(VectrumConfig.DEFAULTS, warnings);
        }
        try {
            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            boolean migrated = migrateTiers(lines);
            migrated |= migratePause(lines);
            if (migrated) {
                Files.write(file, lines, StandardCharsets.UTF_8);
            }
            return parse(lines);
        } catch (IOException e) {
            return new Result(VectrumConfig.DEFAULTS, List.of("Cannot read " + file + ": " + e.getMessage()));
        }
    }

    /** Marker line of a file that already has the amounts per tier (E181). */
    static final String TIERS_MARKER = "# tiers: amount, speed and item types per performance tier";

    /** Marker line of a file whose target pause has already been halved once (E182). */
    static final String PAUSE_MARKER = "# pause: halved";

    private static final String FORMER_PAUSE = "[20,40,80,100]";

    /**
     * Once per file: the amounts, the throughput, speed and item type tables of the time before the performance tiers
     * are dropped and the tier tables with their defaults are added. Settings of other sections stay as they are.
     */
    static boolean migrateTiers(List<String> lines) {
        for (String line : lines) {
            if (line.trim().equals(TIERS_MARKER)) {
                return false;
            }
        }
        String section = "";
        List<String> kept = new ArrayList<>();
        for (String raw : lines) {
            String line = stripComment(raw).trim();
            if (line.startsWith("[") && line.endsWith("]") && !line.contains("=")) {
                section = line.substring(1, line.length() - 1).trim();
                if (section.equals("amount") || section.equals("upgrades")) {
                    continue;
                }
            } else if (section.equals("amount") || section.equals("upgrades")) {
                continue;
            } else if (raw.trim().startsWith("# amounts:")) {
                continue;
            }
            kept.add(raw);
        }
        while (!kept.isEmpty() && kept.get(kept.size() - 1).trim().isEmpty()) {
            kept.remove(kept.size() - 1);
        }
        kept.add(0, TIERS_MARKER);
        if (!kept.isEmpty()) {
            kept.add("");
        }
        kept.addAll(List.of(renderTiers(VectrumConfig.DEFAULTS).split("\n")));
        lines.clear();
        lines.addAll(kept);
        return true;
    }

    /**
     * Once per file: a target pause that still holds the former default is replaced by the halved default. The marker
     * line keeps later starts from changing a value the player set on purpose.
     */
    static boolean migratePause(List<String> lines) {
        for (String line : lines) {
            if (line.trim().equals(PAUSE_MARKER)) {
                return false;
            }
        }
        for (int i = 0; i < lines.size(); i++) {
            String line = stripComment(lines.get(i));
            int eq = line.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            String key = line.substring(0, eq).trim();
            if (key.equals("target_pause") && line.substring(eq + 1).trim().replaceAll("\\s+", "").equals(FORMER_PAUSE)) {
                lines.set(i, key + " = " + list(VectrumConfig.DEFAULTS.targetPauseTable()));
            }
        }
        lines.add(0, PAUSE_MARKER);
        return true;
    }

    private static String renderTiers(VectrumConfig config) {
        StringBuilder out = new StringBuilder();
        out.append("[tiers]\n");
        out.append("item = ").append(list(config.amountTable("vectrum:item"))).append('\n');
        out.append("fluid = ").append(list(config.amountTable("vectrum:fluid"))).append('\n');
        out.append("energy = ").append(list(config.amountTable("vectrum:energy"))).append('\n');
        out.append("gas = ").append(list(config.amountTable("vectrum:gas"))).append('\n');
        out.append("source = ").append(list(config.amountTable("vectrum:source"))).append('\n');
        out.append("heat = ").append(list(config.amountTable("vectrum:heat"))).append('\n');
        out.append("speed = ").append(list(config.speedTable())).append('\n');
        out.append("item_types = ").append(list(config.itemTypesTable())).append('\n');
        return out.toString();
    }

    /** Settings written to a new file. */
    public static String render(VectrumConfig config) {
        StringBuilder out = new StringBuilder();
        out.append(TIERS_MARKER).append('\n');
        out.append(PAUSE_MARKER).append('\n');
        out.append("# Lists: none, iron, gold, diamond, netherite. Energy is an amount per tick.\n");
        out.append(renderTiers(config)).append('\n');
        out.append("[wireless]\n");
        out.append("interval = ").append(config.wirelessInterval()).append("\n\n");
        out.append("[redstone]\n");
        out.append("interval = ").append(config.redstoneInterval()).append("\n\n");
        out.append("[performance]\n");
        out.append("idle_interval_max = ").append(config.idleIntervalMax()).append('\n');
        out.append("target_pause = ").append(list(config.targetPauseTable())).append('\n');
        out.append("time_budget_micros = ").append(config.timeBudgetMicros()).append('\n');
        out.append("run_budget_micros = ").append(config.runBudgetMicros()).append('\n');
        out.append("refresh_interval = ").append(config.refreshInterval()).append('\n');
        return out.toString();
    }

    /** Parses file lines; missing or invalid entries keep their default and add a warning. */
    public static Result parse(List<String> lines) {
        List<String> warnings = new ArrayList<>();
        Map<String, String> values = new HashMap<>();
        String section = "";
        for (int i = 0; i < lines.size(); i++) {
            String line = stripComment(lines.get(i)).trim();
            if (line.isEmpty()) {
                continue;
            }
            if (line.startsWith("[") && line.endsWith("]") && !line.contains("=")) {
                section = line.substring(1, line.length() - 1).trim();
                continue;
            }
            int eq = line.indexOf('=');
            if (eq <= 0) {
                warnings.add("Line " + (i + 1) + " ignored: " + line);
                continue;
            }
            values.put(section + "." + line.substring(0, eq).trim(), line.substring(eq + 1).trim());
        }

        VectrumConfig d = VectrumConfig.DEFAULTS;
        Reader reader = new Reader(values, warnings);
        long[][] amounts = new long[VectrumConfig.AMOUNT_LAYERS.length][];
        String[] keys = {"item", "fluid", "energy", "gas", "source", "heat"};
        for (int i = 0; i < keys.length; i++) {
            amounts[i] = reader.table("tiers." + keys[i], d.amountTable(VectrumConfig.AMOUNT_LAYERS[i]), 1, MAX_AMOUNT,
                    MAX_TIERS);
        }
        VectrumConfig config = new VectrumConfig(amounts,
                toInts(reader.table("tiers.speed", toLongs(d.speedTable()), 1, MAX_TICKS, MAX_TIERS)),
                toInts(reader.table("tiers.item_types", toLongs(d.itemTypesTable()), 1, 1024, MAX_TIERS)),
                (int) reader.number("wireless.interval", d.wirelessInterval(), 1, MAX_TICKS),
                (int) reader.number("redstone.interval", d.redstoneInterval(), 1, MAX_TICKS),
                (int) reader.number("performance.idle_interval_max", d.idleIntervalMax(), 0, MAX_TICKS),
                toInts(reader.table("performance.target_pause", toLongs(d.targetPauseTable()), 1, MAX_TICKS,
                        MAX_PAUSES)),
                reader.number("performance.time_budget_micros", d.timeBudgetMicros(), 0, 1_000_000),
                reader.number("performance.run_budget_micros", d.runBudgetMicros(), 0, 1_000_000),
                (int) reader.number("performance.refresh_interval", d.refreshInterval(), 0, MAX_TICKS));
        reader.reportUnknown();
        return new Result(config, warnings);
    }

    private static String stripComment(String line) {
        int hash = line.indexOf('#');
        return hash < 0 ? line : line.substring(0, hash);
    }

    private static String list(long[] values) {
        StringBuilder out = new StringBuilder("[");
        for (int i = 0; i < values.length; i++) {
            out.append(i == 0 ? "" : ", ").append(values[i]);
        }
        return out.append(']').toString();
    }

    private static String list(int[] values) {
        return list(toLongs(values));
    }

    private static long[] toLongs(int[] values) {
        long[] out = new long[values.length];
        for (int i = 0; i < values.length; i++) {
            out[i] = values[i];
        }
        return out;
    }

    private static int[] toInts(long[] values) {
        int[] out = new int[values.length];
        for (int i = 0; i < values.length; i++) {
            out[i] = (int) values[i];
        }
        return out;
    }

    /** Typed access to the raw values with range checks. */
    private static final class Reader {
        private final Map<String, String> values;
        private final List<String> warnings;
        private final Set<String> used = new HashSet<>();

        Reader(Map<String, String> values, List<String> warnings) {
            this.values = values;
            this.warnings = warnings;
        }

        long number(String key, long fallback, long min, long max) {
            String raw = take(key);
            if (raw == null) {
                return fallback;
            }
            Long parsed = parseLong(raw);
            if (parsed == null || parsed < min || parsed > max) {
                warnings.add(key + " must be a number from " + min + " to " + max + ", using " + fallback);
                return fallback;
            }
            return parsed;
        }

        long[] table(String key, long[] fallback, long min, long max, int maxEntries) {
            String raw = take(key);
            if (raw == null) {
                return fallback;
            }
            long[] parsed = parseList(raw, min, max, maxEntries);
            if (parsed == null) {
                warnings.add(key + " must be a list of 1 to " + maxEntries + " numbers from " + min + " to " + max
                        + ", using the default");
                return fallback;
            }
            return parsed;
        }

        void reportUnknown() {
            for (String key : values.keySet()) {
                if (!used.contains(key)) {
                    warnings.add("Unknown setting " + key + " ignored");
                }
            }
        }

        private String take(String key) {
            used.add(key);
            return values.get(key);
        }

        private static Long parseLong(String raw) {
            try {
                return Long.parseLong(raw.replace("_", ""));
            } catch (NumberFormatException e) {
                return null;
            }
        }

        private static long[] parseList(String raw, long min, long max, int maxEntries) {
            if (!raw.startsWith("[") || !raw.endsWith("]")) {
                return null;
            }
            String body = raw.substring(1, raw.length() - 1).trim();
            if (body.isEmpty()) {
                return null;
            }
            String[] parts = body.split(",");
            if (parts.length > maxEntries) {
                return null;
            }
            long[] out = new long[parts.length];
            for (int i = 0; i < parts.length; i++) {
                Long value = parseLong(parts[i].trim());
                if (value == null || value < min || value > max) {
                    return null;
                }
                out[i] = value;
            }
            return out;
        }
    }
}
