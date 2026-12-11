package io.github.fishgames.vectrum.gui;

import io.github.fishgames.vectrum.transfer.ResourceIds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;

import java.util.HashMap;
import java.util.Map;

/** Conversion between filter ids and the stacks shown in filter slots. */
public final class FilterIds {
    private static Map<Item, Fluid> buckets;

    private FilterIds() {
    }

    /** Fluid held by a full bucket item, or {@code null}. */
    public static Fluid fluidOf(ItemStack stack) {
        if (buckets == null) {
            Map<Item, Fluid> found = new HashMap<>();
            for (Fluid fluid : BuiltInRegistries.FLUID) {
                Item bucket = fluid.getBucket();
                if (bucket != Items.AIR && fluid.isSource(fluid.defaultFluidState())) {
                    found.putIfAbsent(bucket, fluid);
                }
            }
            buckets = found;
        }
        return buckets.get(stack.getItem());
    }

    /**
     * Filter id of a stack: the fluid id for a full bucket when {@code asFluid}, otherwise the item id, followed by
     * the variant for potions, tipped arrows and enchanted books ({@link ResourceIds#of(ItemStack)}).
     *
     * @return the id, or {@code null} for an empty stack
     */
    public static String idOf(ItemStack stack, boolean asFluid) {
        if (stack.isEmpty()) {
            return null;
        }
        if (asFluid) {
            Fluid fluid = fluidOf(stack);
            if (fluid != null) {
                return ResourceIds.of(fluid);
            }
        }
        return ResourceIds.of(stack);
    }

    /**
     * Stack shown for an id with a variant: the item with the potion or the enchantments of the variant, so that a
     * filter slot shows "Potion of Healing" and not the plain potion. Unknown variants show the plain item.
     *
     * @param access registries for the enchantments (1.21: data driven); {@code null} shows no enchantments
     */
    public static ItemStack stackOf(String id, net.minecraft.core.RegistryAccess access) {
        ItemStack stack = stackOf(ResourceIds.baseOf(id));
        String variant = ResourceIds.variantOf(id);
        if (variant == null || stack.isEmpty() || stack.is(Items.BARRIER)) {
            return stack;
        }
        if (variant.indexOf('=') >= 0) {
            for (String part : variant.split(",")) {
                int equals = part.lastIndexOf('=');
                ResourceLocation enchantment = equals > 0 ? ResourceLocation.tryParse(part.substring(0, equals)) : null;
                if (enchantment == null) {
                    continue;
                }
                int level;
                try {
                    level = Integer.parseInt(part.substring(equals + 1));
                } catch (NumberFormatException exception) {
                    continue;
                }
                //? if >=1.21 {
                /*if (access != null) {
                    var holder = access.lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                            .get(net.minecraft.resources.ResourceKey.create(
                                    net.minecraft.core.registries.Registries.ENCHANTMENT, enchantment));
                    if (holder.isPresent()) {
                        var enchantments = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(
                                stack.getOrDefault(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS,
                                        net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY));
                        enchantments.set(holder.get(), level);
                        stack.set(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS,
                                enchantments.toImmutable());
                    }
                }
                *///?} else {
                final int shownLevel = level;
                BuiltInRegistries.ENCHANTMENT.getOptional(enchantment).ifPresent(found ->
                        net.minecraft.world.item.EnchantedBookItem.addEnchantment(stack,
                                new net.minecraft.world.item.enchantment.EnchantmentInstance(found, shownLevel)));
                //?}
            }
            return stack;
        }
        ResourceLocation potion = ResourceLocation.tryParse(variant);
        if (potion != null && BuiltInRegistries.POTION.containsKey(potion)) {
            //? if >=1.21 {
            /*stack.set(net.minecraft.core.component.DataComponents.POTION_CONTENTS,
                    new net.minecraft.world.item.alchemy.PotionContents(BuiltInRegistries.POTION.getHolder(potion).get()));
            *///?} else {
            net.minecraft.world.item.alchemy.PotionUtils.setPotion(stack, BuiltInRegistries.POTION.get(potion));
            //?}
        }
        return stack;
    }

    /** Stack shown for an id: the item, a bucket of the fluid, or a named barrier for other ids. */
    public static ItemStack stackOf(String id) {
        ResourceLocation location = ResourceLocation.tryParse(id);
        if (location != null && BuiltInRegistries.ITEM.containsKey(location)) {
            Item item = BuiltInRegistries.ITEM.get(location);
            if (item != Items.AIR) {
                return new ItemStack(item);
            }
        }
        ItemStack stack = new ItemStack(Items.BARRIER);
        if (location != null && BuiltInRegistries.FLUID.containsKey(location)) {
            Item bucket = BuiltInRegistries.FLUID.get(location).getBucket();
            if (bucket != Items.AIR) {
                stack = new ItemStack(bucket);
            }
        }
        //? if >=1.21 {
        /*stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                Component.literal(id).withStyle(style -> style.withItalic(false)));
        return stack;
        *///?} else {
        return stack.setHoverName(Component.literal(id).withStyle(style -> style.withItalic(false)));
        //?}
    }
}
