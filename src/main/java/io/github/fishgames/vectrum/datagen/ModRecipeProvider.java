package io.github.fishgames.vectrum.datagen;

import io.github.fishgames.vectrum.core.upgrade.UpgradeType;
import io.github.fishgames.vectrum.registry.ModItems;
import net.minecraft.data.PackOutput;
//? if >=1.21 {
/*import net.minecraft.data.recipes.RecipeOutput;
*///?} else {
import net.minecraft.data.recipes.FinishedRecipe;
//?}
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.Items;

import java.util.function.Consumer;

/** Crafting recipes. */
public final class ModRecipeProvider extends RecipeProvider {
    //? if >=1.21 {
    /*public ModRecipeProvider(PackOutput output, java.util.concurrent.CompletableFuture<net.minecraft.core.HolderLookup.Provider> registries) {
        super(output, registries);
    }

    @Override
    public void buildRecipes(RecipeOutput writer) {
    *///?} else {
    public ModRecipeProvider(PackOutput output) {
        super(output);
    }

    @Override
    public void buildRecipes(Consumer<FinishedRecipe> writer) {
    //?}
        // Cables: iron and glass pane on the outside, what the cable carries in the middle; 16 per craft
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModItems.ITEM_PIPE.get(), 16)
                .pattern("IGI")
                .pattern("CRC")
                .pattern("IGI")
                .define('I', Items.IRON_INGOT)
                .define('G', Items.GLASS_PANE)
                .define('C', Ingredient.of(Items.CHEST, Items.BARREL))
                .define('R', Items.REDSTONE)
                .unlockedBy(getHasName(Items.GLASS_PANE), has(Items.GLASS_PANE))
                .save(writer);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModItems.FLUID_PIPE.get(), 16)
                .pattern("IGI")
                .pattern("BRB")
                .pattern("IGI")
                .define('I', Items.IRON_INGOT)
                .define('G', Items.GLASS_PANE)
                .define('B', Items.BUCKET)
                .define('R', Items.REDSTONE)
                .unlockedBy(getHasName(Items.GLASS_PANE), has(Items.GLASS_PANE))
                .save(writer);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModItems.ENERGY_CABLE.get(), 16)
                .pattern("IGI")
                .pattern("BRB")
                .pattern("IGI")
                .define('I', Items.IRON_INGOT)
                .define('G', Items.GLASS_PANE)
                .define('B', Items.REDSTONE_BLOCK)
                .define('R', Items.REDSTONE)
                .unlockedBy(getHasName(Items.GLASS_PANE), has(Items.GLASS_PANE))
                .save(writer);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModItems.REDSTONE_CABLE.get(), 16)
                .pattern("RRR")
                .pattern("GGG")
                .pattern("RRR")
                .define('R', Items.REDSTONE)
                .define('G', Items.GLASS_PANE)
                .unlockedBy(getHasName(Items.GLASS_PANE), has(Items.GLASS_PANE))
                .save(writer);
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModItems.NETWORK_CABLE.get(), 16)
                .pattern("QQQ")
                .pattern("GRG")
                .pattern("QQQ")
                .define('Q', Items.QUARTZ)
                .define('G', Items.GLASS_PANE)
                .define('R', Items.REDSTONE)
                .unlockedBy(getHasName(Items.GLASS_PANE), has(Items.GLASS_PANE))
                .save(writer);

        // Coder
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModItems.CODER.get(), 1)
                .pattern("GDG")
                .pattern("EUE")
                .pattern("GDG")
                .define('G', Items.GOLD_INGOT)
                .define('D', Items.DIAMOND)
                .define('E', Items.ENDER_PEARL)
                .define('U', ModItems.UNIVERSAL_PIPE.get())
                .unlockedBy(getHasName(ModItems.UNIVERSAL_PIPE.get()), has(ModItems.UNIVERSAL_PIPE.get()))
                .save(writer);

        // Wireless transporter
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModItems.WIRELESS_TRANSPORTER.get(), 2)
                .pattern("GEG")
                .pattern("DND")
                .pattern("GEG")
                .define('G', Items.GOLD_INGOT)
                .define('E', Items.ENDER_EYE)
                .define('D', Items.DIAMOND)
                .define('N', Items.NETHER_STAR)
                .unlockedBy(getHasName(Items.NETHER_STAR), has(Items.NETHER_STAR))
                .save(writer);

        // Universal pipe
        ShapelessRecipeBuilder.shapeless(RecipeCategory.REDSTONE, ModItems.UNIVERSAL_PIPE.get())
                .requires(ModItems.ITEM_PIPE.get())
                .requires(ModItems.FLUID_PIPE.get())
                .requires(ModItems.ENERGY_CABLE.get())
                .requires(Items.GOLD_INGOT)
                .unlockedBy(getHasName(ModItems.ITEM_PIPE.get()), has(ModItems.ITEM_PIPE.get()))
                .save(writer);

        // Item endpoint
        ShapelessRecipeBuilder.shapeless(RecipeCategory.REDSTONE, ModItems.ITEM_ENDPOINT.get())
                .requires(Items.HOPPER)
                .requires(ModItems.ITEM_PIPE.get())
                .requires(Items.IRON_INGOT)
                .unlockedBy(getHasName(ModItems.ITEM_PIPE.get()), has(ModItems.ITEM_PIPE.get()))
                .save(writer);

        // Diagnostic tool
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.DIAGNOSTIC_TOOL.get())
                .pattern("G")
                .pattern("C")
                .pattern("I")
                .define('G', Items.GLASS_PANE)
                .define('C', Items.COPPER_INGOT)
                .define('I', Items.IRON_INGOT)
                .unlockedBy(getHasName(Items.COPPER_INGOT), has(Items.COPPER_INGOT))
                .save(writer);

        // Wrench
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.WRENCH.get())
                .pattern("I I")
                .pattern(" C ")
                .pattern(" I ")
                .define('I', Items.IRON_INGOT)
                .define('C', Items.COPPER_INGOT)
                .unlockedBy(getHasName(Items.COPPER_INGOT), has(Items.COPPER_INGOT))
                .save(writer);

        // Upgrade base and the upgrades made from it
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.UPGRADE_BASE.get(), 1)
                .pattern("IRI")
                .pattern("IQI")
                .pattern("IRI")
                .define('I', Items.IRON_INGOT)
                .define('R', Items.REDSTONE)
                .define('Q', Items.QUARTZ)
                .unlockedBy(getHasName(Items.QUARTZ), has(Items.QUARTZ))
                .save(writer);
        // Performance upgrades: redstone in the corners, the ingot of the tier on the four sides, in the centre the
        // upgrade base (iron) or the upgrade of the tier before (E185)
        tier(writer, 1, Items.IRON_INGOT);
        tier(writer, 2, Items.GOLD_INGOT);
        tier(writer, 3, Items.DIAMOND);
        tier(writer, 4, Items.NETHERITE_INGOT);
        // The retired upgrades turn back into an upgrade base
        for (var retired : ModItems.RETIRED) {
            ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.UPGRADE_BASE.get())
                    .requires(retired.get())
                    .unlockedBy(getHasName(retired.get()), has(retired.get()))
                    .save(writer, io.github.fishgames.vectrum.Vectrum.id(retired.id().getPath() + "_to_base"));
        }
        upgrade(writer, UpgradeType.SMART, Ingredient.of(Items.PAPER));
        upgrade(writer, UpgradeType.CHANNEL, Ingredient.of(Items.ENDER_EYE));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.upgrade(UpgradeType.DIMENSION))
                .requires(ModItems.UPGRADE_BASE.get())
                .requires(Items.ENDER_EYE)
                .requires(Items.DIAMOND)
                .unlockedBy(getHasName(Items.ENDER_EYE), has(Items.ENDER_EYE))
                .save(writer);
    }

    /**
     * Performance upgrade of a tier: redstone dust in the corners, {@code side} (the ingot or gem of the tier) on the
     * four sides, and in the centre the upgrade base for the first tier and the upgrade of the tier before for the rest.
     */
    //? if >=1.21 {
    /*private void tier(RecipeOutput writer, int tier, net.minecraft.world.level.ItemLike side) {
    *///?} else {
    private void tier(Consumer<FinishedRecipe> writer, int tier, net.minecraft.world.level.ItemLike side) {
    //?}
        net.minecraft.world.level.ItemLike centre = tier == 1 ? ModItems.UPGRADE_BASE.get() : ModItems.tierItem(tier - 1);
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.tierItem(tier))
                .pattern("RSR")
                .pattern("SCS")
                .pattern("RSR")
                .define('R', Items.REDSTONE)
                .define('S', side)
                .define('C', centre)
                .unlockedBy(getHasName(centre), has(centre))
                .save(writer);
    }

    /** Upgrade: glass panes in the corners, the marker item at the sides, the upgrade base in the middle. */
    //? if >=1.21 {
    /*private void upgrade(RecipeOutput writer, UpgradeType type, Ingredient marker) {
    *///?} else {
    private void upgrade(Consumer<FinishedRecipe> writer, UpgradeType type, Ingredient marker) {
    //?}
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.upgrade(type))
                .pattern("GMG")
                .pattern("MBM")
                .pattern("GMG")
                .define('G', Items.GLASS_PANE)
                .define('M', marker)
                .define('B', ModItems.UPGRADE_BASE.get())
                .unlockedBy(getHasName(ModItems.UPGRADE_BASE.get()), has(ModItems.UPGRADE_BASE.get()))
                .save(writer);
    }
}
