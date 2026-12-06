package io.github.fishgames.vectrum.block;

import io.github.fishgames.vectrum.Modules;
import io.github.fishgames.vectrum.core.transport.TransportType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/**
 * Coder: bridge between transport networks and the digital network.
 * <ul>
 *   <li>Full block; connects to transport cables (all quantity types) and network cables.</li>
 *   <li>Coders only couple with coders of the same digital network (joined by network cables). Two such coders
 *   share their transport networks when they belong to a common wireless network, chosen in the coder screen.</li>
 * </ul>
 */
public class CoderBlock extends ConduitBlock {
    public CoderBlock(Properties properties) {
        super(types(), properties,
                new ShapeSpec(0, 16, 0, 16),
                new ShapeSpec(0, 16, 0, 16));
    }

    /** All quantity types plus the digital layer. */
    private static List<TransportType> types() {
        List<TransportType> types = new ArrayList<>(Modules.quantityTypes());
        types.add(TransportType.DIGITAL);
        return List.copyOf(types);
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    protected boolean alwaysActive() {
        return true;
    }

    @Override
    protected boolean portless() {
        return true;
    }

    /** The coder has no side settings; its wireless networks are chosen in its screen. */
    @Override
    public void onWrench(Level level, BlockPos pos, Player player, Direction side) {
    }

    @Override
    public void onWrenchSneak(Level level, BlockPos pos, Player player) {
    }
}
