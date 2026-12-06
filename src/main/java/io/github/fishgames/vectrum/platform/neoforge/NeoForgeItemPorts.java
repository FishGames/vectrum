package io.github.fishgames.vectrum.platform.neoforge;

import io.github.fishgames.vectrum.transfer.ItemPort;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/** Inventory lookup on the block item handler capability. */
final class NeoForgeItemPorts {
    private NeoForgeItemPorts() {
    }

    static ItemPort find(Level level, BlockPos pos, Direction side) {
        IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, side);
        return handler == null ? null : new NeoForgeItemPort(handler);
    }
}
