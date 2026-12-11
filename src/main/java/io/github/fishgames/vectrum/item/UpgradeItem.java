package io.github.fishgames.vectrum.item;

import io.github.fishgames.vectrum.block.ConduitBlock;
import io.github.fishgames.vectrum.block.WirelessBlock;
import io.github.fishgames.vectrum.core.upgrade.UpgradeType;
import io.github.fishgames.vectrum.core.upgrade.Upgrades;
import io.github.fishgames.vectrum.world.LevelNetworks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Upgrade item. Right click on a cable, endpoint or wireless transporter installs one upgrade (stored in {@link LevelNetworks}).
 */
public class UpgradeItem extends Item {
    private final UpgradeType type;
    /** For the performance upgrade its tier (1 to 4), otherwise 0. */
    private final int tier;

    public UpgradeItem(UpgradeType type, int tier, Properties properties) {
        super(properties);
        this.type = type;
        this.tier = tier;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        Player player = context.getPlayer();
        boolean wirelessPort = state.getBlock() instanceof WirelessBlock;
        if (!wirelessPort && !(state.getBlock() instanceof ConduitBlock)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide || !(level instanceof ServerLevel server)) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (wirelessPort) {
            return useOnWirelessTransporter(context, server, pos);
        }
        ConduitBlock conduit = (ConduitBlock) state.getBlock();

        Component name = Component.translatable(getDescriptionId());
        if (type.wireless()) {
            tell(player, Component.translatable("message.vectrum.upgrade_wireless_only", name));
            return InteractionResult.CONSUME;
        }
        if (!conduit.takesUpgrade(type)) {
            tell(player, Component.translatable("message.vectrum.upgrade_not_supported"));
            return InteractionResult.CONSUME;
        }
        if (!conduit.hasPort(state)) {
            tell(player, Component.translatable("message.vectrum.upgrade_needs_port"));
            return InteractionResult.CONSUME;
        }
        LevelNetworks networks = LevelNetworks.get(server);
        // The upgrade goes to the port side the click points at
        Direction side = conduit.pickSide(level, pos, state, context.getClickLocation(), context.getClickedFace());
        Upgrades installed = networks.upgrades(pos, side);
        if (type == UpgradeType.TIER) {
            // One performance upgrade per side: the one in place has to come out first
            if (installed.has(UpgradeType.TIER) || installed.has(UpgradeType.BASE)) {
                tell(player, Component.translatable("message.vectrum.upgrade_tier_taken"));
                return InteractionResult.CONSUME;
            }
            networks.setUpgrades(pos, side, installed.with(UpgradeType.TIER, tier));
            if (player == null || !player.getAbilities().instabuild) {
                context.getItemInHand().shrink(1);
            }
            tell(player, Component.translatable("message.vectrum.upgrade_tier_added", name));
            return InteractionResult.CONSUME;
        }
        if (installed.freeSlots(type) <= 0) {
            tell(player, Component.translatable("message.vectrum.upgrade_full", name, type.maxCount()));
            return InteractionResult.CONSUME;
        }
        Upgrades updated = installed.with(type, installed.count(type) + 1);
        networks.setUpgrades(pos, side, updated);
        if (player == null || !player.getAbilities().instabuild) {
            context.getItemInHand().shrink(1);
        }
        tell(player, Component.translatable("message.vectrum.upgrade_added", name, updated.count(type),
                type.maxCount()));
        return InteractionResult.CONSUME;
    }

    /** Installs, or with sneaking removes, a wireless upgrade. */
    private InteractionResult useOnWirelessTransporter(UseOnContext context, ServerLevel server, BlockPos pos) {
        Player player = context.getPlayer();
        Component name = Component.translatable(getDescriptionId());
        if (!type.fits(UpgradeType.Kind.WIRELESS)) {
            tell(player, Component.translatable("message.vectrum.upgrade_not_supported"));
            return InteractionResult.CONSUME;
        }
        LevelNetworks networks = LevelNetworks.get(server);
        // The dimension upgrade belongs to the block, smart and channel to the clicked face
        boolean blockLevel = type == UpgradeType.DIMENSION;
        Direction face = context.getClickedFace();
        Upgrades installed = blockLevel ? networks.blockUpgrades(pos) : networks.upgrades(pos, face);
        if (player != null && player.isSecondaryUseActive()) {
            if (installed.count(type) == 0) {
                tell(player, Component.translatable("message.vectrum.upgrades_none"));
                return InteractionResult.CONSUME;
            }
            setUpgrades(networks, pos, face, blockLevel, installed.with(type, installed.count(type) - 1));
            ItemStack returned = new ItemStack(this);
            if (!player.getInventory().add(returned) && !returned.isEmpty()) {
                player.drop(returned, false);
            }
            tell(player, Component.translatable("message.vectrum.upgrades_removed", 1));
            return InteractionResult.CONSUME;
        }
        if (installed.freeSlots(type) <= 0) {
            tell(player, Component.translatable("message.vectrum.upgrade_full", name, type.maxCount()));
            return InteractionResult.CONSUME;
        }
        Upgrades updated = installed.with(type, installed.count(type) + 1);
        setUpgrades(networks, pos, face, blockLevel, updated);
        if (player == null || !player.getAbilities().instabuild) {
            context.getItemInHand().shrink(1);
        }
        tell(player, Component.translatable("message.vectrum.upgrade_added", name, updated.count(type),
                type.maxCount()));
        return InteractionResult.CONSUME;
    }

    private static void setUpgrades(LevelNetworks networks, BlockPos pos, Direction face, boolean blockLevel,
                                    Upgrades upgrades) {
        if (blockLevel) {
            networks.setBlockUpgrades(pos, upgrades);
        } else {
            networks.setUpgrades(pos, face, upgrades);
        }
    }

    private static void tell(@Nullable Player player, Component message) {
        if (player != null) {
            player.displayClientMessage(message, true);
        }
    }

    @Override
    //? if >=1.21 {
    /*public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
    *///?} else {
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
    //?}
        tooltip.add(Component.translatable(getDescriptionId() + ".tooltip")
                .withStyle(net.minecraft.ChatFormatting.GRAY));
        tooltip.add(type == UpgradeType.TIER
                ? Component.translatable("item.vectrum.upgrade.tier").withStyle(net.minecraft.ChatFormatting.DARK_GRAY)
                : Component.translatable("item.vectrum.upgrade.max", type.maxCount())
                .withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
    }
}
