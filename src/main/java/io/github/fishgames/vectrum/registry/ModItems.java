package io.github.fishgames.vectrum.registry;

import io.github.fishgames.vectrum.core.upgrade.UpgradeType;
import io.github.fishgames.vectrum.item.DiagnosticItem;
import io.github.fishgames.vectrum.item.UpgradeItem;
import io.github.fishgames.vectrum.item.WrenchItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Map;
import java.util.List;
import java.util.function.Supplier;

/** Item registrations. */
public final class ModItems {
    private static final List<Registered<Item>> ALL = new ArrayList<>();
    private static final List<Registered<Item>> PLAIN = new ArrayList<>();

    public static final Registered<Item> ITEM_PIPE = blockItem(ModBlocks.ITEM_PIPE);
    public static final Registered<Item> FLUID_PIPE = blockItem(ModBlocks.FLUID_PIPE);
    public static final Registered<Item> ENERGY_CABLE = blockItem(ModBlocks.ENERGY_CABLE);
    /** {@code null} unless the gas module is on. */
    public static final Registered<Item> GAS_PIPE = ModBlocks.GAS_PIPE == null ? null : blockItem(ModBlocks.GAS_PIPE);
    /** {@code null} unless the source module is on. */
    public static final Registered<Item> SOURCE_PIPE = ModBlocks.SOURCE_PIPE == null ? null : blockItem(ModBlocks.SOURCE_PIPE);
    /** {@code null} unless the heat module is on. */
    public static final Registered<Item> HEAT_PIPE = ModBlocks.HEAT_PIPE == null ? null : blockItem(ModBlocks.HEAT_PIPE);
    public static final Registered<Item> REDSTONE_CABLE = blockItem(ModBlocks.REDSTONE_CABLE);
    public static final Registered<Item> NETWORK_CABLE = blockItem(ModBlocks.NETWORK_CABLE);
    public static final Registered<Item> CODER = blockItem(ModBlocks.CODER);
    public static final Registered<Item> WIRELESS_TRANSPORTER = blockItem(ModBlocks.WIRELESS_TRANSPORTER);
    public static final Registered<Item> UNIVERSAL_PIPE = blockItem(ModBlocks.UNIVERSAL_PIPE);
    public static final Registered<Item> ITEM_ENDPOINT = blockItem(ModBlocks.ITEM_ENDPOINT);
    public static final Registered<Item> WRENCH = plainItem("wrench", () -> new WrenchItem(new Item.Properties().stacksTo(1)));
    public static final Registered<Item> DIAGNOSTIC_TOOL = plainItem("diagnostic_tool",
            () -> new DiagnosticItem(new Item.Properties().stacksTo(1)));

    /** Base item every upgrade is crafted from. */
    public static final Registered<Item> UPGRADE_BASE = plainItem("upgrade_base", () -> new Item(new Item.Properties()));

    private static final Map<UpgradeType, Registered<Item>> UPGRADES = new EnumMap<>(UpgradeType.class);
    /** The performance upgrades by tier minus one: iron, gold, diamond, netherite. */
    private static final List<Registered<Item>> TIERS = new ArrayList<>();
    /** Upgrades of the time before the performance tiers; they only turn back into an upgrade base. */
    public static final List<Registered<Item>> RETIRED = new ArrayList<>();
    /** Names of the retired upgrades: throughput, speed, types. */
    public static final String[] RETIRED_NAMES = {"throughput", "speed", "types"};

    static {
        for (UpgradeType type : UpgradeType.VALUES) {
            if (type == UpgradeType.TIER || type == UpgradeType.BASE) {
                continue;
            }
            UPGRADES.put(type, plainItem(type.id() + "_upgrade", () -> new UpgradeItem(type, 0,
                    new Item.Properties())));
        }
        for (int tier = 1; tier <= UpgradeType.TIERS; tier++) {
            int number = tier;
            TIERS.add(plainItem(UpgradeType.TIER_NAMES[tier - 1] + "_upgrade",
                    () -> new UpgradeItem(UpgradeType.TIER, number, new Item.Properties())));
        }
        for (String name : RETIRED_NAMES) {
            RETIRED.add(plainItem(name + "_upgrade", () -> new Item(new Item.Properties())));
        }
    }

    private ModItems() {
    }

    /** Registry id of an upgrade item (for the performance upgrade the iron one, see {@link #tierId}). */
    public static net.minecraft.resources.ResourceLocation upgradeId(UpgradeType type) {
        return switch (type) {
            case TIER -> tierId(1);
            case BASE -> UPGRADE_BASE.id();
            default -> io.github.fishgames.vectrum.Vectrum.id(type.id() + "_upgrade");
        };
    }

    /** Registry id of the performance upgrade of a tier (1 to 4). */
    public static net.minecraft.resources.ResourceLocation tierId(int tier) {
        return io.github.fishgames.vectrum.Vectrum.id(UpgradeType.TIER_NAMES[tier - 1] + "_upgrade");
    }

    /** Upgrade item of a type; for the performance upgrade the iron one, for the leftover base the upgrade base. */
    public static Item upgrade(UpgradeType type) {
        return switch (type) {
            case TIER -> tierItem(1);
            case BASE -> UPGRADE_BASE.get();
            default -> UPGRADES.get(type).get();
        };
    }

    /** Performance upgrade of a tier (1 to 4). */
    public static Item tierItem(int tier) {
        return TIERS.get(Math.max(1, Math.min(tier, UpgradeType.TIERS)) - 1).get();
    }

    /** Tier of a performance upgrade stack, or 0 when the stack is none. */
    public static int tierOf(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        for (int i = 0; i < TIERS.size(); i++) {
            if (stack.is(TIERS.get(i).get())) {
                return i + 1;
            }
        }
        return 0;
    }

    /**
     * Stack that holds what a side keeps of one upgrade type: for the performance upgrade the item of the tier
     * {@code count} (one), for the leftover bases that many upgrade bases, otherwise that many upgrades.
     */
    public static ItemStack stack(UpgradeType type, int count) {
        return switch (type) {
            case TIER -> new ItemStack(tierItem(count));
            case BASE -> new ItemStack(UPGRADE_BASE.get(), count);
            default -> new ItemStack(UPGRADES.get(type).get(), count);
        };
    }

    /** Registers an item without a block. */
    private static Registered<Item> plainItem(String name, Supplier<Item> factory) {
        Registered<Item> entry = Registration.register(Registries.ITEM, name, factory);
        ALL.add(entry);
        PLAIN.add(entry);
        return entry;
    }

    /** Registers the block item of a block. */
    private static Registered<Item> blockItem(Registered<Block> block) {
        Registered<Item> entry = Registration.register(Registries.ITEM, block.id().getPath(),
                () -> new BlockItem(block.get(), new Item.Properties()));
        ALL.add(entry);
        return entry;
    }

    /** All mod items. */
    public static List<Registered<Item>> all() {
        return List.copyOf(ALL);
    }

    /** Items without a block. */
    public static List<Registered<Item>> plainItems() {
        return List.copyOf(PLAIN);
    }

    public static void init() {
    }
}
