package io.github.fishgames.vectrum.platform.neoforge.mekanism;

import io.github.fishgames.vectrum.Vectrum;
import io.github.fishgames.vectrum.core.transport.TransportType;
import io.github.fishgames.vectrum.transfer.Port;
import io.github.fishgames.vectrum.transfer.Ports;
import io.github.fishgames.vectrum.transfer.ResourceIds;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.IChemicalHandler;
import mekanism.api.heat.IHeatHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.BlockCapability;

/** Mekanism integration: gas and heat port finders and the gas id check. */
public final class MekanismCompat {
    /** Chemical handler capability (since 10.7 one capability for gases, infusions, pigments and slurries). */
    private static final BlockCapability<IChemicalHandler, Direction> CHEMICAL_HANDLER = BlockCapability.createSided(
            ResourceLocation.fromNamespaceAndPath("mekanism", "chemical_handler"), IChemicalHandler.class);

    private static final BlockCapability<IHeatHandler, Direction> HEAT_HANDLER = BlockCapability.createSided(
            ResourceLocation.fromNamespaceAndPath("mekanism", "heat_handler"), IHeatHandler.class);

    private MekanismCompat() {
    }

    /** @return {@code true} if the gas module could be set up */
    public static boolean initGas() {
        try {
            Ports.setFinder(TransportType.GAS, MekanismCompat::find);
            ResourceIds.setGasIds(MekanismCompat::isGas);
            Vectrum.LOGGER.info("Mekanism found: gas module enabled");
            return true;
        } catch (LinkageError | RuntimeException e) {
            Vectrum.LOGGER.warn("Gas module disabled: unexpected Mekanism API ({})", e.toString());
            return false;
        }
    }

    /** @return {@code true} if the heat module could be set up */
    public static boolean initHeat() {
        try {
            Ports.setFinder(TransportType.HEAT, MekanismCompat::findHeat);
            Vectrum.LOGGER.info("Mekanism found: heat module enabled");
            return true;
        } catch (LinkageError | RuntimeException e) {
            Vectrum.LOGGER.warn("Heat module disabled: unexpected Mekanism API ({})", e.toString());
            return false;
        }
    }

    private static Port findHeat(Level level, BlockPos pos, Direction side) {
        IHeatHandler handler = level.getCapability(HEAT_HANDLER, pos, side);
        return handler == null ? null : new MekanismHeatPort(handler);
    }

    private static Port find(Level level, BlockPos pos, Direction side) {
        IChemicalHandler handler = level.getCapability(CHEMICAL_HANDLER, pos, side);
        return handler == null ? null : new MekanismGasPort(handler);
    }

    private static boolean isGas(String id) {
        ResourceLocation location = ResourceLocation.tryParse(id);
        return location != null && MekanismAPI.CHEMICAL_REGISTRY.containsKey(location);
    }
}
