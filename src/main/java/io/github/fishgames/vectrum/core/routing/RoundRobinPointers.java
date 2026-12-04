package io.github.fishgames.vectrum.core.routing;

import io.github.fishgames.vectrum.core.network.BlockCoord;
import io.github.fishgames.vectrum.core.network.Direction;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Round-robin pointer per source port, indexed by block; only non-zero pointers are stored. */
public final class RoundRobinPointers {
    private final Map<BlockCoord, int[]> byBlock = new HashMap<>();

    public int get(PortKey key) {
        int[] sides = byBlock.get(key.pos());
        return sides == null ? 0 : sides[key.index()];
    }

    public void set(PortKey key, int value) {
        int[] sides = byBlock.get(key.pos());
        if (value == 0) {
            if (sides != null) {
                sides[key.index()] = 0;
                if (isEmpty(sides)) {
                    byBlock.remove(key.pos());
                }
            }
            return;
        }
        if (sides == null) {
            sides = new int[PortKey.PER_BLOCK];
            byBlock.put(key.pos(), sides);
        }
        sides[key.index()] = value;
    }

    /** Removes the pointers of all sides of the block at {@code pos}. */
    public boolean clear(BlockCoord pos) {
        return byBlock.remove(pos) != null;
    }

    public Map<PortKey, Integer> entries() {
        Map<PortKey, Integer> result = new LinkedHashMap<>();
        for (Map.Entry<BlockCoord, int[]> block : byBlock.entrySet()) {
            for (int side = 0; side < block.getValue().length; side++) {
                if (block.getValue()[side] != 0) {
                    result.put(new PortKey(block.getKey(), Direction.VALUES[side / PortKey.CHANNELS], side % PortKey.CHANNELS), block.getValue()[side]);
                }
            }
        }
        return Collections.unmodifiableMap(result);
    }

    private static boolean isEmpty(int[] sides) {
        for (int value : sides) {
            if (value != 0) {
                return false;
            }
        }
        return true;
    }
}
