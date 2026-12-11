package io.github.fishgames.vectrum.item;

import io.github.fishgames.vectrum.block.ConduitBlock;
import io.github.fishgames.vectrum.block.WirelessBlock;
import io.github.fishgames.vectrum.core.upgrade.UpgradeType;
import io.github.fishgames.vectrum.core.upgrade.Upgrades;
import io.github.fishgames.vectrum.registry.ModItems;
import io.github.fishgames.vectrum.world.LevelNetworks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
//? if fabric {

//?} else if neoforge {
/*import net.neoforged.neoforge.common.ItemAbility;
*///?} else {
/*import net.minecraftforge.common.ToolAction;
*///?}

/**
 * Wrench. Right click on a cable, endpoint or wireless transporter cycles the side role (pull, push, off); sneaking
 * dismantles a cable or endpoint at once (what it drops goes into the inventory) and takes the upgrades of a wireless transporter
 * face out.
 *
 * <p>On Forge and NeoForge this also declares the common {@code "wrench"} tool action ({@code canPerformAction}),
 * the de-facto cross-mod convention other wrenches (AE2, Create, EnderIO, Mekanism, ...) check for as well; that
 * makes this item work as a normal wrench on their blocks too. The reverse direction - letting their wrenches
 * operate Vectrum's own cables and ports - is handled by a Forge-side event listener
 * ({@code platform/forge/ForgeWrenchInterop}) that calls {@link #apply} for any held item declaring the same
 * action, since only that block's own item class receives {@link #useOn}.
 */
public class WrenchItem extends Item {
    //? if fabric {

    //?} else if neoforge {
    /*private static final ItemAbility WRENCH_ACTION = ItemAbility.get("wrench");
    *///?} else {
    /*private static final ToolAction WRENCH_ACTION = ToolAction.get("wrench");
    *///?}

    public WrenchItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        return apply(context.getLevel(), context.getClickedPos(), player, context.getClickLocation(),
                context.getClickedFace());
    }

    //? if fabric {

    //?} else if neoforge {
    /*@Override
    public boolean canPerformAction(ItemStack stack, ItemAbility itemAbility) {
        return itemAbility == WRENCH_ACTION;
    }
    *///?} else {
    /*@Override
    public boolean canPerformAction(ItemStack stack, ToolAction toolAction) {
        return toolAction == WRENCH_ACTION;
    }
    *///?}

    /**
     * Applies a wrench click to the block at {@code pos}: for a cable, endpoint or coder side this cycles its role
     * or severs/reconnects a link (sneaking dismantles the block instead); for a
     * wireless transporter sneaking takes the upgrades of the clicked face out. Shared between {@link #useOn} and, on
     * Forge/NeoForge, third-party wrenches handled by {@code ForgeWrenchInterop}.
     */
    public static InteractionResult apply(Level level, BlockPos pos, Player player, Vec3 clickLocation,
                                          Direction clickedFace) {
        BlockState state = level.getBlockState(pos);

        if (state.getBlock() instanceof ConduitBlock conduit) {
            if (!level.isClientSide) {
                if (player.isSecondaryUseActive()) {
                    // Sneaking dismantles the block at once; its upgrades drop with it (ConduitBlock.onRemove)
                    dismantle(level, pos, player);
                } else {
                    conduit.onWrench(level, pos, player,
                            conduit.wrenchSide(level, pos, state, clickLocation, clickedFace));
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (state.getBlock() instanceof WirelessBlock) {
            // The settings are in the screen; sneaking takes the upgrades of the clicked face out
            if (!level.isClientSide && player.isSecondaryUseActive()) {
                returnUpgrades(level, pos, null, player, clickedFace);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    /**
     * Breaks the block as if the player had mined it (drops, protection and break events included), without the
     * mining time, and hands what it drops to the player: whatever fits goes straight into the inventory, the rest
     * stays on the ground. Does nothing when the player may not break there.
     */
    private static void dismantle(Level level, BlockPos pos, Player player) {
        if (!(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel server)) {
            return;
        }
        if (!serverPlayer.gameMode.destroyBlock(pos)) {
            return;
        }
        // Everything the block dropped was spawned just now, in this very tick, around its position
        boolean pickedUp = false;
        for (ItemEntity drop : server.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(0.5),
                entity -> entity.isAlive() && entity.tickCount == 0)) {
            ItemStack stack = drop.getItem().copy();
            int before = stack.getCount();
            player.getInventory().add(stack);
            if (stack.getCount() < before) {
                pickedUp = true;
            }
            if (stack.isEmpty()) {
                drop.discard();
            } else {
                drop.setItem(stack);
            }
        }
        if (pickedUp) {
            server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ITEM_PICKUP,
                    SoundSource.PLAYERS, 0.2F, 1.0F);
        }
    }

    /** Gives all upgrades of the clicked port side to the player. */
    private static void returnUpgrades(Level level, BlockPos pos, ConduitBlock conduit, Player player,
                                       Direction side) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        LevelNetworks networks = LevelNetworks.get(server);
        Upgrades installed = networks.upgrades(pos, side);
        if (installed.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.vectrum.upgrades_none"), true);
            return;
        }
        networks.setUpgrades(pos, side, Upgrades.EMPTY);
        for (UpgradeType type : UpgradeType.VALUES) {
            int count = installed.count(type);
            if (count > 0) {
                ItemStack stack = ModItems.stack(type, count);
                if (!player.getInventory().add(stack) && !stack.isEmpty()) {
                    player.drop(stack, false);
                }
            }
        }
        player.displayClientMessage(Component.translatable("message.vectrum.upgrades_removed", installed.total()), true);
    }
}
