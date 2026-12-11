package io.github.fishgames.vectrum.transfer;

import io.github.fishgames.vectrum.core.transport.TransportType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/** Item and fluid ids as they appear in a filter ({@code namespace:path}). */
public final class ResourceIds {
    /**
     * Separator between an item id and the variant of a stack: {@code minecraft:potion@minecraft:healing}. The
     * character cannot occur in a resource location, so a plain id never contains it.
     */
    public static final char VARIANT = '@';

    private static final Map<Item, String> ITEM_IDS = new ConcurrentHashMap<>();
    private static Predicate<String> gasIds = id -> false;

    private ResourceIds() {
    }

    /** Whether the id names a resource of this transport type (registry lookup; gas via check; otherwise false). */
    public static boolean belongsTo(TransportType type, String id) {
        ResourceLocation location = ResourceLocation.tryParse(baseOf(id));
        if (location == null) {
            return false;
        }
        if (TransportType.ITEM.equals(type)) {
            return BuiltInRegistries.ITEM.containsKey(location);
        }
        if (TransportType.FLUID.equals(type)) {
            return BuiltInRegistries.FLUID.containsKey(location);
        }
        if (TransportType.GAS.equals(type)) {
            return gasIds.test(id);
        }
        return false;
    }

    /** Sets the check for known gas ids. */
    public static void setGasIds(Predicate<String> check) {
        gasIds = check;
    }

    /** Id of an item (memoised). */
    public static String of(Item item) {
        String id = ITEM_IDS.get(item);
        if (id == null) {
            id = BuiltInRegistries.ITEM.getKey(item).toString();
            ITEM_IDS.put(item, id);
        }
        return id;
    }

    /** The id without its variant: {@code minecraft:potion} for {@code minecraft:potion@minecraft:healing}. */
    public static String baseOf(String id) {
        int at = id.indexOf(VARIANT);
        return at < 0 ? id : id.substring(0, at);
    }

    /** The variant of an id, or {@code null} for a plain id. */
    public static String variantOf(String id) {
        int at = id.indexOf(VARIANT);
        return at < 0 ? null : id.substring(at + 1);
    }

    /**
     * Id of a stack as a filter sees it: the item id, followed by {@link #VARIANT} and the variant for stacks that
     * differ by more than their item (potions and tipped arrows by potion, enchanted books by enchantments).
     */
    public static String of(ItemStack stack) {
        String variant = variantOf(stack);
        String id = of(stack.getItem());
        return variant == null ? id : id + VARIANT + variant;
    }

    /** Variant of a stack (potion type or stored enchantments), or {@code null} when the item id tells it all. */
    public static String variantOf(ItemStack stack) {
        //? if >=1.21 {
        /*var contents = stack.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
        if (contents != null && contents.potion().isPresent()) {
            var key = contents.potion().get().unwrapKey();
            if (key.isPresent()) {
                return key.get().location().toString();
            }
        }
        var stored = stack.get(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS);
        if (stored != null && !stored.isEmpty()) {
            List<String> parts = new ArrayList<>();
            for (var entry : stored.entrySet()) {
                var key = entry.getKey().unwrapKey();
                if (key.isPresent()) {
                    parts.add(key.get().location() + "=" + entry.getIntValue());
                }
            }
            Collections.sort(parts);
            return parts.isEmpty() ? null : String.join(",", parts);
        }
        return null;
        *///?} else {
        net.minecraft.nbt.CompoundTag tag = stack.getTag();
        if (tag == null) {
            return null;
        }
        if (tag.contains("Potion", net.minecraft.nbt.Tag.TAG_STRING)) {
            return tag.getString("Potion");
        }
        if (stack.getItem() instanceof net.minecraft.world.item.EnchantedBookItem) {
            List<String> parts = new ArrayList<>();
            net.minecraft.nbt.ListTag stored = net.minecraft.world.item.EnchantedBookItem.getEnchantments(stack);
            for (int i = 0; i < stored.size(); i++) {
                net.minecraft.nbt.CompoundTag entry = stored.getCompound(i);
                parts.add(entry.getString("id") + "=" + entry.getShort("lvl"));
            }
            Collections.sort(parts);
            return parts.isEmpty() ? null : String.join(",", parts);
        }
        return null;
        //?}
    }

    /** Id of a fluid. */
    public static String of(Fluid fluid) {
        return BuiltInRegistries.FLUID.getKey(fluid).toString();
    }
}
