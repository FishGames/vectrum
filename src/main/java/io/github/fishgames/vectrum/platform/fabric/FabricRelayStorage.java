package io.github.fishgames.vectrum.platform.fabric;

import io.github.fishgames.vectrum.block.entity.RelayEntity;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.minecraft.core.Direction;
import team.reborn.energy.api.EnergyStorage;

/** The relay storage of one side as Team Reborn energy storage: holds nothing and passes on what it receives. */
final class FabricRelayStorage implements EnergyStorage {
    private final RelayEntity relay;
    private final Direction side;

    FabricRelayStorage(RelayEntity relay, Direction side) {
        this.relay = relay;
        this.side = side;
    }

    @Override
    public long insert(long maxAmount, TransactionContext transaction) {
        long amount = relay.receive(side, maxAmount, true);
        if (amount > 0) {
            // Passed on only when the transaction is committed
            transaction.addCloseCallback((context, result) -> {
                if (result.wasCommitted()) {
                    relay.receive(side, amount, false);
                }
            });
        }
        return amount;
    }

    @Override
    public long extract(long maxAmount, TransactionContext transaction) {
        return 0;
    }

    @Override
    public long getAmount() {
        return 0;
    }

    @Override
    public long getCapacity() {
        return 0;
    }

    @Override
    public boolean supportsInsertion() {
        return relay.covers(side);
    }

    @Override
    public boolean supportsExtraction() {
        return false;
    }
}
