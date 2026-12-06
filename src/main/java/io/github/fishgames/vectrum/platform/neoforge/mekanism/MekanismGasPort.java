package io.github.fishgames.vectrum.platform.neoforge.mekanism;

import io.github.fishgames.vectrum.Vectrum;
import io.github.fishgames.vectrum.transfer.Port;
import mekanism.api.Action;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalHandler;

import java.util.function.Predicate;

/** {@link Port} for Mekanism gases. Unit: mB. */
final class MekanismGasPort implements Port {
    private final IChemicalHandler handler;

    MekanismGasPort(IChemicalHandler handler) {
        this.handler = handler;
    }

    @Override
    public long moveTo(Port target, long max, Predicate<String> filter) {
        if (max <= 0 || !(target instanceof MekanismGasPort other) || other.handler == handler) {
            return 0;
        }
        // 1. probe: source offer
        ChemicalStack offered = offer(max, filter);
        if (offered.isEmpty()) {
            return 0;
        }
        // 2. probe: target acceptance
        long accepted = offered.getAmount() - other.handler.insertChemical(offered, Action.SIMULATE).getAmount();
        if (accepted <= 0) {
            return 0;
        }
        // 3. transfer
        ChemicalStack taken = handler.extractChemical(offered.copyWithAmount(accepted), Action.EXECUTE);
        if (taken.isEmpty()) {
            return 0;
        }
        ChemicalStack leftover = other.handler.insertChemical(taken, Action.EXECUTE);
        if (!leftover.isEmpty()) {
            ChemicalStack lost = handler.insertChemical(leftover, Action.EXECUTE);
            if (!lost.isEmpty()) {
                Vectrum.LOGGER.warn("{} mB gas could be moved neither to the target nor back to the source", lost.getAmount());
            }
        }
        return taken.getAmount() - leftover.getAmount();
    }

    @Override
    public boolean canGive(Predicate<String> filter) {
        for (int tank = 0; tank < handler.getChemicalTanks(); tank++) {
            ChemicalStack inTank = handler.getChemicalInTank(tank);
            if (!inTank.isEmpty() && (filter == ALL || filter.test(inTank.getChemicalHolder().getRegisteredName()))) {
                return true;
            }
        }
        return filter == ALL && !handler.extractChemical(1, Action.SIMULATE).isEmpty();
    }

    private ChemicalStack offer(long max, Predicate<String> filter) {
        if (filter == ALL) {
            return handler.extractChemical(max, Action.SIMULATE);
        }
        for (int tank = 0; tank < handler.getChemicalTanks(); tank++) {
            ChemicalStack inTank = handler.getChemicalInTank(tank);
            if (inTank.isEmpty() || !filter.test(inTank.getChemicalHolder().getRegisteredName())) {
                continue;
            }
            ChemicalStack offered = handler.extractChemical(inTank.copyWithAmount(max), Action.SIMULATE);
            if (!offered.isEmpty()) {
                return offered;
            }
        }
        return ChemicalStack.EMPTY;
    }

    @Override
    public double fillLevel() {
        long stored = 0;
        long capacity = 0;
        for (int tank = 0; tank < handler.getChemicalTanks(); tank++) {
            stored += handler.getChemicalInTank(tank).getAmount();
            capacity += handler.getChemicalTankCapacity(tank);
        }
        return capacity <= 0 ? 1 : (double) stored / capacity;
    }
}
