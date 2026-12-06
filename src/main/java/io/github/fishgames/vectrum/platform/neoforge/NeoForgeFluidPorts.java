package io.github.fishgames.vectrum.platform.neoforge;

import io.github.fishgames.vectrum.transfer.Port;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Fluid tank lookup on the block fluid handler capability; also vanilla cauldrons. */
final class NeoForgeFluidPorts {
    private NeoForgeFluidPorts() {
    }

    static Port find(Level level, BlockPos pos, Direction side) {
        IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side);
        if (handler != null) {
            return new NeoForgeFluidPort(handler);
        }
        // Cauldron (no block entity)
        CauldronFluidHandler cauldron = CauldronFluidHandler.find(level, pos);
        return cauldron == null ? null : new NeoForgeFluidPort(cauldron);
    }
}
