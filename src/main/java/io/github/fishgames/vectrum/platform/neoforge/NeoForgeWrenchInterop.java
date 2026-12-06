package io.github.fishgames.vectrum.platform.neoforge;

import io.github.fishgames.vectrum.block.ConduitBlock;
import io.github.fishgames.vectrum.block.WirelessBlock;
import io.github.fishgames.vectrum.item.WrenchItem;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbility;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Lets third-party wrenches (AE2, Create, EnderIO, Mekanism, ...) operate Vectrum's cables, endpoints and wireless
 * transporters, the same way Vectrum's own wrench works on their blocks via {@link WrenchItem#canPerformAction}. Only
 * the clicked item's own class normally receives the interaction, so a foreign wrench never learns about
 * {@link ConduitBlock}/{@link WirelessBlock} on its own; this listens for the common {@code "wrench"} item ability
 * on any right-clicked item instead and, for Vectrum's own blocks, runs the same {@link WrenchItem#apply} logic.
 * Vectrum's own wrench is excluded here since {@link WrenchItem#useOn} already handles it.
 */
final class NeoForgeWrenchInterop {
    private static final ItemAbility WRENCH_ACTION = ItemAbility.get("wrench");

    private NeoForgeWrenchInterop() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(NeoForgeWrenchInterop::onRightClickBlock);
    }

    private static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        if (stack.getItem() instanceof WrenchItem || !stack.canPerformAction(WRENCH_ACTION)) {
            return;
        }
        Level level = event.getLevel();
        BlockState state = level.getBlockState(event.getPos());
        if (!(state.getBlock() instanceof ConduitBlock) && !(state.getBlock() instanceof WirelessBlock)) {
            return;
        }
        Player player = event.getEntity();
        InteractionResult result = WrenchItem.apply(level, event.getPos(), player,
                event.getHitVec().getLocation(), event.getFace());
        if (result != InteractionResult.PASS) {
            event.setCanceled(true);
            event.setCancellationResult(result);
        }
    }
}
