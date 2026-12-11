package io.github.fishgames.vectrum.platform.neoforge;

import io.github.fishgames.vectrum.block.entity.RelayEntity;
import io.github.fishgames.vectrum.transfer.Port;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/** Energy storage lookup on the block energy capability. */
final class NeoForgeEnergyPorts {
    private NeoForgeEnergyPorts() {
    }

    static Port find(Level level, BlockPos pos, Direction side) {
        if (level.getBlockEntity(pos) instanceof RelayEntity) {
            return null;
        }
        IEnergyStorage storage = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, side);
        return storage == null ? null : new NeoForgeEnergyPort(storage);
    }
}
