package io.github.fishgames.vectrum.gui;

import io.github.fishgames.vectrum.block.ChannelBlock;
import io.github.fishgames.vectrum.block.EndpointMode;
import io.github.fishgames.vectrum.core.routing.ChannelRole;
import io.github.fishgames.vectrum.core.routing.DistributionMode;
import io.github.fishgames.vectrum.core.routing.PortKey;
import io.github.fishgames.vectrum.core.routing.PortSettings;
import io.github.fishgames.vectrum.core.routing.RedstoneMode;
import io.github.fishgames.vectrum.core.routing.ResourceFilter;
import io.github.fishgames.vectrum.core.transport.TransportType;
import io.github.fishgames.vectrum.core.upgrade.UpgradeEffects;
import io.github.fishgames.vectrum.core.upgrade.UpgradeType;
import io.github.fishgames.vectrum.core.upgrade.Upgrades;
import io.github.fishgames.vectrum.registry.ModItems;
import io.github.fishgames.vectrum.registry.ModMenus;
import io.github.fishgames.vectrum.transfer.Ports;
import io.github.fishgames.vectrum.world.LevelNetworks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;

/**
 * Menu of the quantity cables: one side of the cable, nine channels, each with its own settings.
 * <ul>
 *   <li>On the universal pipe each channel also has a type (item, fluid, energy ...), chosen with the type button
 *   or taken from the storage next to the side.</li>
 *   <li>The side is the one that was clicked; the channel is chosen with the tabs.</li>
 *   <li>The server computes the view of the current channel into numbers that are synchronised as data slots.</li>
 *   <li>Buttons arrive as menu button ids ({@code BUTTON_*}); numbers chosen with the click fields arrive as messages.</li>
 *   <li>The filter slots (five per row) show the filter entries of the channel followed by one empty slot and the plus
 *   slot; with every entry one more slot appears. Five upgrade slots hold the upgrades of the side.</li>
 *   <li>The smart upgrade unlocks filter, access side, redstone, priority and the advanced settings; copy and paste are always there.</li>
 * </ul>
 */
public final class PipeMenu extends AbstractContainerMenu implements NetworkHost {
    /** Filter slots per row. */
    public static final int FILTER_COLUMNS = 5;
    /** Most filter entries of a channel. */
    public static final int FILTER_MAX = 40;
    /** Number of filter slots in the menu: every entry, one empty slot and the plus slot. */
    public static final int FILTER_CELLS = FILTER_MAX + 2;
    /**
     * Upgrade types with a slot, from top to bottom. The performance slot holds a tier upgrade, or the leftover upgrade
     * bases of an old save. The smart upgrade comes late so that the energy cable, which takes none (E183), has no gap.
     */
    public static final UpgradeType[] UPGRADES = {UpgradeType.TIER, UpgradeType.CHANNEL, UpgradeType.SMART,
            UpgradeType.DIMENSION};

    /** Quantity types in the order the menu numbers them; the same on both sides. */
    public static final List<TransportType> TYPE_ORDER = List.of(TransportType.ITEM, TransportType.FLUID,
            TransportType.ENERGY, TransportType.GAS, TransportType.SOURCE, TransportType.HEAT);

    /** Index of the first upgrade slot. */
    public static final int UPGRADE_SLOT_BASE = FILTER_CELLS;
    /** Index of the first slot of the player inventory. */
    public static final int INVENTORY_BASE = UPGRADE_SLOT_BASE + UPGRADES.length;

    // Button ids: channel tabs first
    public static final int BUTTON_CHANNEL = 0;
    public static final int BUTTON_POWER = 9;
    public static final int BUTTON_MODE = 10;
    public static final int BUTTON_ACCESS = 11;
    public static final int BUTTON_REDSTONE = 12;
    public static final int BUTTON_DISTRIBUTION = 14;
    public static final int BUTTON_CLEAR_FILTER = 15;
    public static final int BUTTON_COPY = 16;
    public static final int BUTTON_PASTE = 17;
    public static final int BUTTON_ACCESS_PREVIOUS = 18;
    public static final int BUTTON_TYPE = 19;
    public static final int BUTTON_TYPE_PREVIOUS = 20;

    // Typed values
    public static final int VALUE_QUANTITY = 0;
    public static final int VALUE_DELAY = 1;
    public static final int VALUE_PRIORITY = 2;

    public static final int MAX_PRIORITY = 99999;
    /** Longest chosen delay in ticks: one day. */
    public static final int MAX_DELAY = 24 * 60 * 60 * 20;

    /** Origin of the main panel within the screen: the filter panel hangs left of it, the tabs above it. */
    public static final int ORIGIN_X = 107;
    public static final int ORIGIN_Y = 13;

    // Flags
    private static final int FLAG_SMART = 1;
    private static final int FLAG_ENABLED = 2;
    /** The block is the energy cable: no smart upgrade, no advanced settings. */
    private static final int FLAG_ENERGY_CABLE = 4;
    private static final int FLAG_CLIPBOARD = 16;
    /** The channel has no chosen type: it takes the first type its storage offers. */
    private static final int FLAG_TYPE_AUTO = 32;
    /** The block carries several types, so the channel can choose one. */
    private static final int FLAG_TYPE_CHOICE = 64;
    /** The block is a wireless transporter: pull sends, push receives, the upgrade slots differ. */
    private static final int FLAG_WIRELESS = 128;

    // View fields
    private static final int FIELD_CHANNEL = 0;
    private static final int FIELD_CHANNELS = 1;
    private static final int FIELD_FLAGS = 2;
    private static final int FIELD_ROLE = 3;
    private static final int FIELD_ACCESS = 4;
    private static final int FIELD_QUANTITY = 5;
    private static final int FIELD_MAX_QUANTITY = 6;
    private static final int FIELD_DELAY = 7;
    private static final int FIELD_MIN_DELAY = 8;
    private static final int FIELD_PRIORITY = 9;
    private static final int FIELD_REDSTONE = 10;
    private static final int FIELD_ENABLED_MASK = 11;
    private static final int FIELD_FILTER_SIZE = 12;
    private static final int FIELD_SIDE = 13;
    private static final int FIELD_DISTRIBUTION = 14;
    /** Bit {@code i} is set when filter entry {@code i} is a blacklist entry (entries 0 to 31 and 32 to 63). */
    private static final int FIELD_BLACK_LOW = 15;
    private static final int FIELD_BLACK_HIGH = 16;
    /** Type of the channel as an index into {@link #TYPE_ORDER}. */
    private static final int FIELD_TYPE = 17;
    private static final int FIELDS = FIELD_TYPE + 1;

    private static final int REFRESH_INTERVAL = 5;

    private final int[] view = new int[FIELDS];
    private final Container filterSlots = new SimpleContainer(FILTER_CELLS);
    private final SimpleContainer upgradeSlots = new SimpleContainer(UPGRADES.length);
    /** Set while the server writes into {@link #upgradeSlots}, so that the write is not taken as a player action. */
    private boolean syncingUpgrades;
    private final ServerLevel level;
    private final BlockPos pos;
    private final Direction side;
    private int channel;
    private final UUID owner;
    private long lastRefresh = Long.MIN_VALUE;

    /** Client instance. */
    public PipeMenu(int id, Inventory inventory) {
        this(id, inventory, null, BlockPos.ZERO, Direction.DOWN);
    }

    /** Server instance. */
    public PipeMenu(int id, Inventory inventory, ServerLevel level, BlockPos pos, Direction side) {
        super(ModMenus.PIPE.get(), id);
        this.level = level;
        this.pos = pos;
        this.side = side;
        this.owner = level != null ? inventory.player.getUUID() : null;
        addDataSlots();
        for (int i = 0; i < FILTER_CELLS; i++) {
            addSlot(new GhostSlot(filterSlots, i, ORIGIN_X - 100 + 18 * (i % FILTER_COLUMNS),
                    ORIGIN_Y + 17 + 18 * (i / FILTER_COLUMNS)));
        }
        for (int i = 0; i < UPGRADES.length; i++) {
            addSlot(new UpgradeSlot(upgradeSlots, i, ORIGIN_X + 185, ORIGIN_Y + 5 + 18 * i));
        }
        upgradeSlots.addListener(container -> upgradesChanged());
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, 9 + row * 9 + column, ORIGIN_X + 8 + 18 * column, ORIGIN_Y + 107 + 18 * row));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, ORIGIN_X + 8 + 18 * column, ORIGIN_Y + 165));
        }
        refresh();
    }

    // Opening

    /** Opens the screen of the cable side for the player. */
    public static void open(ServerPlayer player, ServerLevel level, BlockPos pos, Direction side) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof ChannelBlock block) || !block.channels()) {
            return;
        }
        Component title = state.getBlock().getName();
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, ignored) -> new PipeMenu(id, inventory, level, pos, side), title));
    }

    private void addDataSlots() {
        for (int field = 0; field < FIELDS; field++) {
            int index = field;
            addDataSlot(new DataSlot() {
                @Override
                public int get() {
                    return (short) view[index];
                }

                @Override
                public void set(int value) {
                    view[index] = view[index] & 0xFFFF0000 | value & 0xFFFF;
                }
            });
            addDataSlot(new DataSlot() {
                @Override
                public int get() {
                    return (short) (view[index] >>> 16);
                }

                @Override
                public void set(int value) {
                    view[index] = view[index] & 0xFFFF | (value & 0xFFFF) << 16;
                }
            });
        }
    }

    // View accessors (client and server)

    /** The selected channel, 0 based. */
    public int channel() {
        return view[FIELD_CHANNEL];
    }

    /** Number of unlocked channels. */
    public int channels() {
        return Math.max(1, view[FIELD_CHANNELS]);
    }

    /** Whether the smart upgrade is installed. */
    public boolean smart() {
        return (view[FIELD_FLAGS] & FLAG_SMART) != 0;
    }

    /** Whether the player has copied settings that fit this cable. */
    public boolean hasClipboard() {
        return (view[FIELD_FLAGS] & FLAG_CLIPBOARD) != 0;
    }

    /** Whether the selected channel is switched on. */
    public boolean enabled() {
        return (view[FIELD_FLAGS] & FLAG_ENABLED) != 0;
    }

    /** Whether channel {@code index} is switched on. */
    public boolean enabled(int index) {
        return (view[FIELD_ENABLED_MASK] & 1 << index) != 0;
    }

    /** Whether the block carries several types, so that the channel has a type to choose. */
    public boolean hasTypeChoice() {
        return (view[FIELD_FLAGS] & FLAG_TYPE_CHOICE) != 0;
    }

    /** Whether the channel has no chosen type. */
    public boolean typeAuto() {
        return (view[FIELD_FLAGS] & FLAG_TYPE_AUTO) != 0;
    }

    /** Type the channel works with: the chosen one, or the one taken from the storage. */
    public TransportType channelType() {
        int index = view[FIELD_TYPE];
        return index >= 0 && index < TYPE_ORDER.size() ? TYPE_ORDER.get(index) : TransportType.ITEM;
    }

    /** Whether the block is a wireless transporter. */
    public boolean wireless() {
        return (view[FIELD_FLAGS] & FLAG_WIRELESS) != 0;
    }

    /** The role button never shows "push and pull" any more (E180); kept for the screen. */
    public boolean both() {
        return false;
    }

    /** Whether filter entry {@code index} is a blacklist entry. */
    public boolean blacklisted(int index) {
        if (index < 0 || index >= 64) {
            return false;
        }
        return (view[index < 32 ? FIELD_BLACK_LOW : FIELD_BLACK_HIGH] >>> (index & 31) & 1) != 0;
    }

    /** {@code true}: the channel pushes into the storage (also push and pull); {@code false}: it pulls. */
    public boolean push() {
        return view[FIELD_ROLE] != 0;
    }

    /** Chosen face of the storage; {@code null} for automatic. */
    public Direction access() {
        int value = view[FIELD_ACCESS];
        return value <= 0 ? null : Direction.from3DDataValue(value - 1);
    }

    /** Amount per transfer, as shown. */
    public int quantity() {
        return view[FIELD_QUANTITY];
    }

    /** Largest amount per transfer the upgrades allow. */
    public int maxQuantity() {
        return view[FIELD_MAX_QUANTITY];
    }

    /** Ticks between two transfers, as shown. */
    public int delay() {
        return view[FIELD_DELAY];
    }

    /** Shortest interval in ticks the upgrades allow. */
    public int minDelay() {
        return view[FIELD_MIN_DELAY];
    }

    public int priority() {
        return view[FIELD_PRIORITY];
    }

    public RedstoneMode redstone() {
        RedstoneMode[] modes = RedstoneMode.values();
        int index = view[FIELD_REDSTONE];
        return index >= 0 && index < modes.length ? modes[index] : RedstoneMode.DEFAULT;
    }

    public DistributionMode distribution() {
        DistributionMode[] modes = DistributionMode.values();
        int index = view[FIELD_DISTRIBUTION];
        return index >= 0 && index < modes.length ? modes[index] : DistributionMode.DEFAULT;
    }

    /** Number of filter entries. */
    public int filterSize() {
        return view[FIELD_FILTER_SIZE];
    }

    /** Number of filter slots in use: every entry, one empty slot and the plus slot (none beyond the limit). */
    public int filterCells() {
        int size = filterSize();
        return size < FILTER_MAX ? size + 2 : size;
    }

    /** The cable side the screen edits. */
    public Direction side() {
        return Direction.from3DDataValue(view[FIELD_SIDE]);
    }

    /** Whether the slot of the upgrade type may take upgrades. */
    public boolean hasUpgradeSlot(UpgradeType type) {
        if (type == UpgradeType.SMART && (view[FIELD_FLAGS] & FLAG_ENERGY_CABLE) != 0) {
            return false;
        }
        return type.fits(wireless() ? UpgradeType.Kind.WIRELESS : UpgradeType.Kind.CHANNEL_CABLE);
    }

    // Server view

    @Override
    public void broadcastChanges() {
        if (level != null && level.getGameTime() - lastRefresh >= REFRESH_INTERVAL) {
            refresh();
        }
        super.broadcastChanges();
    }

    private ChannelBlock conduit() {
        return level.getBlockState(pos).getBlock() instanceof ChannelBlock block && block.channels() ? block : null;
    }

    /** Type of the selected channel. */
    private TransportType type() {
        return conduit().channelType(LevelNetworks.get(level), level, pos, side, channel);
    }

    /** Types of the block; copied settings only fit blocks that carry the same ones. */
    private List<TransportType> kind() {
        return conduit().transportTypes();
    }

    /** Recomputes the view fields and the slots. */
    private void refresh() {
        if (level == null) {
            return;
        }
        lastRefresh = level.getGameTime();
        ChannelBlock conduit = conduit();
        if (conduit == null) {
            return;
        }
        LevelNetworks networks = LevelNetworks.get(level);
        if (conduit.isWireless()) {
            networks.markWireless(pos);
        }
        Upgrades upgrades = networks.upgrades(pos, side);
        syncUpgradeSlots(upgrades, networks.blockUpgrades(pos), conduit.isWireless());
        int unlocked = UpgradeEffects.channels(upgrades);
        channel = Math.max(0, Math.min(channel, unlocked - 1));
        PortSettings settings = networks.settings(pos, side, channel);
        TransportType type = type();
        // A channel in energy mode has no advanced settings (E183)
        boolean smart = UpgradeEffects.smartUnlocked(upgrades) && !TransportType.ENERGY.equals(type);
        EndpointMode defaultRole = conduit.defaultMode(level, pos, side, type);
        EndpointMode role = switch (settings.role()) {
            case PULL -> EndpointMode.SOURCE;
            case PUSH -> EndpointMode.TARGET;
            case DEFAULT -> defaultRole;
        };

        int[] next = new int[FIELDS];
        next[FIELD_CHANNEL] = channel;
        next[FIELD_CHANNELS] = unlocked;
        int flags = 0;
        if (smart) {
            flags |= FLAG_SMART;
        }
        if (settings.enabled(channel)) {
            flags |= FLAG_ENABLED;
        }
        if (conduit.isWireless()) {
            flags |= FLAG_WIRELESS;
        }
        if (conduit instanceof io.github.fishgames.vectrum.block.ConduitBlock plain && plain.directionless()) {
            flags |= FLAG_ENERGY_CABLE;
        }
        if (conduit.hasTypeChoice()) {
            flags |= FLAG_TYPE_CHOICE;
            if (conduit.transportTypes().stream().noneMatch(t -> t.id().equals(settings.type()))) {
                flags |= FLAG_TYPE_AUTO;
            }
        }
        ResourceFilter filter = smart ? settings.filter() : ResourceFilter.NONE;
        Clipboard clipboard = CLIPBOARDS.get(owner);
        if (clipboard != null && clipboard.kind().equals(kind()) && clipboard.wireless() == conduit.isWireless()) {
            flags |= FLAG_CLIPBOARD;
        }
        next[FIELD_FLAGS] = flags;
        next[FIELD_TYPE] = Math.max(0, TYPE_ORDER.indexOf(type));
        next[FIELD_ROLE] = role == EndpointMode.TARGET ? 1 : 0;
        next[FIELD_ACCESS] = settings.access() == PortSettings.AUTO_ACCESS ? 0 : settings.access() + 1;
        long maxQuantity = Math.min(Integer.MAX_VALUE, networks.throughput(type, pos, side));
        next[FIELD_MAX_QUANTITY] = (int) Math.max(1, maxQuantity);
        long quantity = settings.quantity() > 0 ? Math.min(settings.quantity(), maxQuantity) : maxQuantity;
        next[FIELD_QUANTITY] = (int) Math.max(1, quantity);
        int minDelay = networks.interval(pos, side);
        next[FIELD_MIN_DELAY] = minDelay;
        next[FIELD_DELAY] = Math.max(minDelay, settings.delay());
        next[FIELD_PRIORITY] = Math.max(-MAX_PRIORITY, Math.min(MAX_PRIORITY, settings.priority()));
        next[FIELD_REDSTONE] = settings.redstone().ordinal();
        int mask = 0;
        for (int i = 0; i < unlocked; i++) {
            if (networks.settings(pos, side, i).enabled(i)) {
                mask |= 1 << i;
            }
        }
        next[FIELD_ENABLED_MASK] = mask;
        next[FIELD_FILTER_SIZE] = filter.ids().size();
        next[FIELD_SIDE] = side.get3DDataValue();
        next[FIELD_DISTRIBUTION] = settings.mode().ordinal();
        int listed = 0;
        for (String id : filter.ids()) {
            if (listed < 64 && filter.isBlacklisted(id)) {
                next[listed < 32 ? FIELD_BLACK_LOW : FIELD_BLACK_HIGH] |= 1 << (listed & 31);
            }
            listed++;
        }
        System.arraycopy(next, 0, view, 0, FIELDS);

        List<String> ids = new ArrayList<>(filter.ids());
        for (int i = 0; i < FILTER_CELLS; i++) {
            ItemStack shown = i < ids.size() ? FilterIds.stackOf(ids.get(i), level != null ? level.registryAccess() : null) : ItemStack.EMPTY;
            if (!ItemStack.matches(filterSlots.getItem(i), shown)) {
                filterSlots.setItem(i, shown);
            }
        }
    }

    /** Shows the upgrades in the slots, as stacks of the matching upgrade item; the dimension upgrade is the block's. */
    private void syncUpgradeSlots(Upgrades upgrades, Upgrades blockUpgrades, boolean wireless) {
        syncingUpgrades = true;
        try {
            for (int i = 0; i < UPGRADES.length; i++) {
                boolean fits = UPGRADES[i].fits(wireless ? UpgradeType.Kind.WIRELESS : UpgradeType.Kind.CHANNEL_CABLE);
                int count = !fits ? 0 : (UPGRADES[i] == UpgradeType.DIMENSION ? blockUpgrades : upgrades).count(UPGRADES[i]);
                ItemStack shown = count > 0 ? ModItems.stack(UPGRADES[i], count) : ItemStack.EMPTY;
                if (UPGRADES[i] == UpgradeType.TIER && fits && count == 0 && upgrades.has(UpgradeType.BASE)) {
                    // Leftover bases of an old save sit in the performance slot until they are taken out
                    shown = ModItems.stack(UpgradeType.BASE, upgrades.count(UpgradeType.BASE));
                }
                if (!ItemStack.matches(upgradeSlots.getItem(i), shown)) {
                    upgradeSlots.setItem(i, shown);
                }
            }
        } finally {
            syncingUpgrades = false;
        }
    }

    /** A player changed an upgrade slot: stores the new counts. */
    private void upgradesChanged() {
        if (syncingUpgrades || level == null || conduit() == null) {
            return;
        }
        LevelNetworks networks = LevelNetworks.get(level);
        UpgradeType.Kind kind = conduit().isWireless() ? UpgradeType.Kind.WIRELESS : UpgradeType.Kind.CHANNEL_CABLE;
        Upgrades updated = networks.upgrades(pos, side);
        Upgrades blockUpdated = networks.blockUpgrades(pos);
        for (int i = 0; i < UPGRADES.length; i++) {
            if (!UPGRADES[i].fits(kind)) {
                continue;
            }
            ItemStack stack = upgradeSlots.getItem(i);
            if (UPGRADES[i] == UpgradeType.TIER) {
                int tier = ModItems.tierOf(stack);
                int bases = tier == 0 && !stack.isEmpty() && stack.is(ModItems.UPGRADE_BASE.get())
                        ? Math.min(stack.getCount(), UpgradeType.MAX_BASES) : 0;
                updated = updated.with(UpgradeType.TIER, tier).with(UpgradeType.BASE, bases);
                continue;
            }
            int count = !stack.isEmpty() && stack.is(ModItems.upgrade(UPGRADES[i]))
                    ? Math.min(stack.getCount(), UPGRADES[i].maxCount()) : 0;
            if (UPGRADES[i] == UpgradeType.DIMENSION) {
                blockUpdated = blockUpdated.with(UPGRADES[i], count);
            } else {
                updated = updated.with(UPGRADES[i], count);
            }
        }
        networks.setUpgrades(pos, side, updated);
        networks.setBlockUpgrades(pos, blockUpdated);
        conduit().refresh(level, pos);
        refresh();
    }

    // Changes

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (level == null || !stillValid(player) || conduit() == null) {
            return false;
        }
        if (id >= BUTTON_CHANNEL && id < BUTTON_CHANNEL + PortKey.CHANNELS) {
            if (id < view[FIELD_CHANNELS]) {
                channel = id;
            }
            refresh();
            return true;
        }
        switch (id) {
            case BUTTON_POWER -> {
                update(settings -> settings.withEnabled(!settings.enabled(channel), channel), false);
                conduit().refresh(level, pos);
            }
            case BUTTON_MODE -> {
                update(settings -> settings.withRole(push() ? ChannelRole.PULL : ChannelRole.PUSH), false);
                conduit().refresh(level, pos);
            }
            case BUTTON_ACCESS -> update(settings -> {
                // Automatic, then the six faces in order
                int next = settings.access() + 1;
                return settings.withAccess(next > 5 ? PortSettings.AUTO_ACCESS : next);
            }, true);
            case BUTTON_ACCESS_PREVIOUS -> update(settings -> {
                // The same order backwards: automatic comes before the last face
                int previous = settings.access() == PortSettings.AUTO_ACCESS ? 5 : settings.access() - 1;
                return settings.withAccess(previous < 0 ? PortSettings.AUTO_ACCESS : previous);
            }, true);
            case BUTTON_TYPE -> changeType(1);
            case BUTTON_TYPE_PREVIOUS -> changeType(-1);
            case BUTTON_REDSTONE -> update(settings -> settings.withRedstone(settings.redstone().next()), true);
            case BUTTON_DISTRIBUTION -> update(settings -> {
                DistributionMode[] modes = DistributionMode.values();
                return settings.withMode(modes[(settings.mode().ordinal() + 1) % modes.length]);
            }, true);
            case BUTTON_CLEAR_FILTER -> update(settings -> settings.withFilter(settings.filter().cleared()), true);
            case BUTTON_COPY -> copy();
            case BUTTON_PASTE -> paste();
            default -> {
                return false;
            }
        }
        refresh();
        return true;
    }

    /** Settings of a channel that a player copied; the name stays with the channel it belongs to. */
    private record Clipboard(List<TransportType> kind, boolean wireless, PortSettings settings, boolean enabled) {
    }

    private static final Map<UUID, Clipboard> CLIPBOARDS = new HashMap<>();

    private void copy() {
        if (channel < channels()) {
            PortSettings settings = LevelNetworks.get(level).settings(pos, side, channel);
            CLIPBOARDS.put(owner, new Clipboard(kind(), conduit().isWireless(), settings, settings.enabled(channel)));
        }
    }

    private void paste() {
        Clipboard clipboard = CLIPBOARDS.get(owner);
        if (clipboard == null || !clipboard.kind().equals(kind()) || clipboard.wireless() != conduit().isWireless() || channel >= channels()) {
            return;
        }
        boolean smart = smart();
        PortSettings copied = clipboard.settings();
        update(current -> {
            PortSettings next = current.withPriority(copied.priority()).withRole(copied.role())
                    .withQuantity(copied.quantity()).withDelay(copied.delay()).withType(copied.type())
                    .withEnabled(clipboard.enabled(), channel);
            // What the smart upgrade unlocks is only taken over when it is installed here
            return smart ? next.withFilter(copied.filter()).withRedstone(copied.redstone())
                    .withAccess(copied.access()).withMode(copied.mode()) : next;
        }, false);
        conduit().refresh(level, pos);
    }

    /**
     * Chooses the next or previous type of the channel: automatic first, then the types of the block in order. Left
     * click goes forward, right click backward.
     */
    private void changeType(int direction) {
        ChannelBlock conduit = conduit();
        if (!conduit.hasTypeChoice() || channel >= channels()) {
            return;
        }
        List<String> choices = new ArrayList<>();
        choices.add("");
        conduit.transportTypes().forEach(t -> choices.add(t.id()));
        update(settings -> {
            int current = Math.max(0, choices.indexOf(settings.type()));
            return settings.withType(choices.get(Math.floorMod(current + direction, choices.size())));
        }, false);
        conduit.refresh(level, pos);
    }

    /** Changes the stored settings of the selected channel. */
    private void update(UnaryOperator<PortSettings> change, boolean needsSmart) {
        if (needsSmart && !smart() || channel >= channels()) {
            return;
        }
        LevelNetworks networks = LevelNetworks.get(level);
        networks.setSettings(pos, side, channel, change.apply(networks.settings(pos, side, channel)));
    }

    /** Number chosen with the click fields of the screen; the values are limited to what the upgrades allow. */
    public void setValue(int field, int value) {
        if (level == null || conduit() == null) {
            return;
        }
        switch (field) {
            case VALUE_QUANTITY -> {
                int max = view[FIELD_MAX_QUANTITY];
                int chosen = Math.max(1, Math.min(value, max));
                update(settings -> settings.withQuantity(chosen >= max ? 0 : chosen), false);
            }
            case VALUE_DELAY -> {
                int min = view[FIELD_MIN_DELAY];
                int chosen = Math.max(min, Math.min(value, MAX_DELAY));
                update(settings -> settings.withDelay(chosen <= min ? 0 : chosen), false);
            }
            case VALUE_PRIORITY -> {
                int chosen = Math.max(-MAX_PRIORITY, Math.min(MAX_PRIORITY, value));
                update(settings -> settings.withPriority(chosen), true);
            }
            default -> {
                return;
            }
        }
        refresh();
    }

    // Networks (wireless transporter)

    @Override
    public ServerLevel networkLevel() {
        return level;
    }

    @Override
    public BlockPos networkPos() {
        return pos;
    }

    @Override
    public boolean hostsNetworks() {
        return level != null && conduit().isWireless();
    }

    @Override
    public void networksChanged() {
        conduit().refresh(level, pos);
        refresh();
    }

    // Filter slots

    /** Adds a filter entry (drop from a recipe viewer or a stack in a filter slot). */
    public void addFilterId(String id) {
        if (level != null && id != null && smart()) {
            ResourceFilter filter = LevelNetworks.get(level).settings(pos, side, channel).filter();
            if (filter.ids().size() >= FILTER_MAX && !filter.ids().contains(id)) {
                return;
            }
            update(settings -> settings.withFilter(settings.filter().with(id)), true);
            refresh();
        }
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (slotId >= 0 && slotId < FILTER_CELLS) {
            if (level != null && clickType == ClickType.PICKUP && smart() && slotId < filterCells()) {
                ghostClick(slotId, getCarried(), button);
            }
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    /**
     * Stack in a filter slot: adds the entry. Empty hand on an entry: a left click swaps the entry between whitelist
     * and blacklist, a right click removes it (the empty and the plus slot do nothing; the plus slot opens the id
     * field on the client).
     */
    private void ghostClick(int index, ItemStack carried, int button) {
        LevelNetworks networks = LevelNetworks.get(level);
        ResourceFilter filter = networks.settings(pos, side, channel).filter();
        if (carried.isEmpty()) {
            List<String> ids = new ArrayList<>(filter.ids());
            if (index < ids.size()) {
                String id = ids.get(index);
                update(settings -> settings.withFilter(button == 1 ? settings.filter().without(id)
                        : settings.filter().toggled(id)), true);
            }
        } else {
            addFilterId(FilterIds.idOf(carried, button == 1 || fluidOnly()));
        }
        refresh();
    }

    /** Whether a bucket means its fluid: the channel carries fluids, or the side has a fluid storage but no item storage. */
    private boolean fluidOnly() {
        if (conduit().hasTypeChoice() && TransportType.FLUID.equals(type())) {
            return true;
        }
        BlockPos neighbour = pos.relative(side);
        if (!level.hasChunkAt(neighbour)) {
            return false;
        }
        Direction facing = side.getOpposite();
        return Ports.find(TransportType.ITEM, level, neighbour, facing) == null
                && Ports.find(TransportType.FLUID, level, neighbour, facing) != null;
    }

    /** Shift click: an upgrade from the inventory into its slot, from an upgrade slot back into the inventory. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < UPGRADE_SLOT_BASE) {
            return ItemStack.EMPTY;
        }
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        if (index < INVENTORY_BASE) {
            if (!moveItemStackTo(stack, INVENTORY_BASE, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            boolean moved = false;
            for (int target = UPGRADE_SLOT_BASE; target < INVENTORY_BASE && !stack.isEmpty(); target++) {
                if (slots.get(target).mayPlace(stack)) {
                    moved |= moveItemStackTo(stack, target, target + 1, false);
                }
            }
            if (!moved) {
                return ItemStack.EMPTY;
            }
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        if (level == null) {
            return true;
        }
        return conduit() != null
                && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64;
    }

    /** Upgrade slot of one upgrade type: holds as many upgrades as the type allows. */
    private final class UpgradeSlot extends Slot {
        private final UpgradeType type;

        UpgradeSlot(Container container, int index, int x, int y) {
            super(container, index, x, y);
            this.type = UPGRADES[index];
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            if (!hasUpgradeSlot(type)) {
                return false;
            }
            if (type == UpgradeType.TIER) {
                // One performance upgrade per side; leftover bases can be taken out but not put in
                return ModItems.tierOf(stack) > 0 && !hasItem();
            }
            return stack.is(ModItems.upgrade(type));
        }

        @Override
        public boolean isActive() {
            return hasUpgradeSlot(type);
        }

        @Override
        public int getMaxStackSize() {
            return type == UpgradeType.TIER ? UpgradeType.MAX_BASES : Math.min(type.maxCount(), 64);
        }

        @Override
        public int getMaxStackSize(ItemStack stack) {
            return type == UpgradeType.TIER ? (ModItems.tierOf(stack) > 0 ? 1 : UpgradeType.MAX_BASES)
                    : getMaxStackSize();
        }
    }

    /** Filter slot: shows an entry, takes and gives nothing; only active with the smart upgrade. */
    private final class GhostSlot extends Slot {
        GhostSlot(Container container, int index, int x, int y) {
            super(container, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }

        @Override
        public boolean isActive() {
            return smart() && index < filterCells();
        }
    }
}
