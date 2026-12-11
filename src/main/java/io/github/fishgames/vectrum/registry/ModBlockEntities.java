package io.github.fishgames.vectrum.registry;

import io.github.fishgames.vectrum.block.entity.RelayEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Block entity types; the only one is the relay storage of the cables (E180). */
public final class ModBlockEntities {
    /** Creates relay entities; Forge replaces it with a subclass that exposes the capability. */
    @FunctionalInterface
    public interface RelayFactory {
        RelayEntity create(BlockPos pos, BlockState state);
    }

    private static volatile RelayFactory relayFactory = RelayEntity::new;

    public static final Registered<BlockEntityType<RelayEntity>> RELAY = Registration.register(
            Registries.BLOCK_ENTITY_TYPE, "relay",
            () -> BlockEntityType.Builder.of((pos, state) -> relayFactory.create(pos, state),
                    ModBlocks.ENERGY_CABLE.get(), ModBlocks.UNIVERSAL_PIPE.get()).build(null));

    private ModBlockEntities() {
    }

    public static void setRelayFactory(RelayFactory factory) {
        relayFactory = factory;
    }

    /** Touches the class so the registration is queued. */
    public static void init() {
    }
}
