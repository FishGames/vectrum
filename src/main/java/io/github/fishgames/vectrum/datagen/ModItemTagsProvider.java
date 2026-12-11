package io.github.fishgames.vectrum.datagen;

import io.github.fishgames.vectrum.Vectrum;
import io.github.fishgames.vectrum.core.upgrade.UpgradeType;
import io.github.fishgames.vectrum.registry.ModItems;
import io.github.fishgames.vectrum.registry.Registered;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.TagsProvider;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Item tags {@code vectrum:cables} and {@code vectrum:upgrades}. */
public final class ModItemTagsProvider extends TagsProvider<Item> {
    public static final TagKey<Item> CABLES = TagKey.create(Registries.ITEM, Vectrum.id("cables"));
    public static final TagKey<Item> UPGRADES = TagKey.create(Registries.ITEM, Vectrum.id("upgrades"));

    public ModItemTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, Registries.ITEM, registries);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        for (Registered<Item> cable : List.of(ModItems.ITEM_PIPE, ModItems.FLUID_PIPE, ModItems.ENERGY_CABLE,
                ModItems.REDSTONE_CABLE, ModItems.UNIVERSAL_PIPE, ModItems.NETWORK_CABLE)) {
            tag(CABLES).add(ResourceKey.create(Registries.ITEM, cable.id()));
        }
        tag(CABLES).addOptional(Vectrum.id("gas_pipe"));
        tag(CABLES).addOptional(Vectrum.id("source_pipe"));
        tag(CABLES).addOptional(Vectrum.id("heat_pipe"));
        // Other mods treat every item in these tags as a wrench
        ResourceKey<Item> wrench = ResourceKey.create(Registries.ITEM, ModItems.WRENCH.id());
        for (TagKey<Item> tag : wrenchTags()) {
            tag(tag).add(wrench);
        }
        for (UpgradeType type : UpgradeType.VALUES) {
            if (type == UpgradeType.BASE) {
                continue;
            }
            if (type == UpgradeType.TIER) {
                for (int tier = 1; tier <= UpgradeType.TIERS; tier++) {
                    tag(UPGRADES).add(ResourceKey.create(Registries.ITEM, ModItems.tierId(tier)));
                }
                continue;
            }
            tag(UPGRADES).add(ResourceKey.create(Registries.ITEM, ModItems.upgradeId(type)));
        }
    }

    /** Item tags of the common wrench conventions of this Minecraft version. */
    private static List<TagKey<Item>> wrenchTags() {
        //? if >=1.21 {
        /*return List.of(TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "tools/wrench")));
        *///?} else {
        return List.of(TagKey.create(Registries.ITEM, new ResourceLocation("forge", "tools/wrench")),
                TagKey.create(Registries.ITEM, new ResourceLocation("c", "tools/wrench")),
                TagKey.create(Registries.ITEM, new ResourceLocation("c", "wrenches")));
        //?}
    }
}
