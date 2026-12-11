package io.github.fishgames.vectrum.platform.neoforge;

import io.github.fishgames.vectrum.Vectrum;
import io.github.fishgames.vectrum.core.util.SaturatedMath;
import io.github.fishgames.vectrum.transfer.ItemPort;
import io.github.fishgames.vectrum.transfer.TypeLog;
import io.github.fishgames.vectrum.transfer.Port;
import io.github.fishgames.vectrum.transfer.ResourceIds;
import io.github.fishgames.vectrum.transfer.RunLimit;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/** {@link ItemPort} on the Forge item handler capability. */
final class NeoForgeItemPort implements ItemPort {
    /** Refused stacks remembered per move. */
    private static final int MAX_REMEMBERED_REFUSALS = 8;

    private final IItemHandler handler;
    /** Slots that held an item when first looked at; the port lives for one round of one source side. */
    private int[] occupied;

    NeoForgeItemPort(IItemHandler handler) {
        this.handler = handler;
    }

    @Override
    public boolean canGive(Predicate<String> filter) {
        for (int slot : occupiedSlots()) {
            ItemStack stack = handler.getStackInSlot(slot);
            if (!stack.isEmpty() && (filter == ALL || filter.test(ResourceIds.of(stack)))) {
                return true;
            }
        }
        if (occupiedSlots().length > 0) {
            return false;
        }
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack probe = handler.extractItem(slot, 1, true);
            if (!probe.isEmpty() && (filter == ALL || filter.test(ResourceIds.of(probe)))) {
                return true;
            }
        }
        return false;
    }

    @Override
    public long moveTo(Port target, long requested, Predicate<String> filter, int maxTypes, TypeLog log) {
        if (requested <= 0 || !(target instanceof NeoForgeItemPort other) || other.handler == handler) {
            return 0;
        }
        int max = SaturatedMath.clampToNonNegativeInt(requested);
        IItemHandler from = handler;
        IItemHandler to = other.handler;

        int moved = 0;
        List<ItemStack> movedTypes = new ArrayList<>(); // item types moved so far
        int heldBefore = log == null ? 0 : log.size();
        List<ItemStack> refused = null;                  // stacks the target took none of
        Map<String, Boolean> verdicts = filter == ALL ? null : new HashMap<>();
        int[] slots = occupiedSlots();
        if (slots.length == 0) {
            slots = allSlots();
        }
        for (int slot : slots) {
            // A slot is taken from until it is empty, the target refuses or the amount is reached: storages with
            // large stacks hand out one stack size per extraction
            while (moved < max && !RunLimit.expired()) {
                RunLimit.progress();
                // 1. probe: slot offer
                ItemStack probe = from.extractItem(slot, max - moved, true);
                if (probe.isEmpty() || (verdicts != null && !allowed(verdicts, filter, probe))) {
                    break;
                }
                if (log != null && containsType(log.held(), probe)) {
                    break;
                }
                if (movedTypes.size() >= maxTypes && !containsType(movedTypes, probe)) {
                    // Held back by the type limit only: lower priority targets must not take this type this round
                    if (log != null && ItemHandlerHelper.insertItem(to, probe, true).getCount() < probe.getCount()) {
                        log.<ItemStack>held().add(probe);
                    }
                    break;
                }
                if (refused != null && containsType(refused, probe)) {
                    break;
                }
                // 2. probe: target acceptance
                ItemStack rest = ItemHandlerHelper.insertItem(to, probe, true);
                int accepted = probe.getCount() - rest.getCount();
                if (accepted <= 0) {
                    if (refused == null) {
                        refused = new ArrayList<>(2);
                    }
                    if (refused.size() < MAX_REMEMBERED_REFUSALS) {
                        refused.add(probe);
                    }
                    break;
                }
                // 3. transfer
                ItemStack taken = from.extractItem(slot, accepted, false);
                if (taken.isEmpty()) {
                    break;
                }
                ItemStack leftover = ItemHandlerHelper.insertItem(to, taken, false);
                int delivered = taken.getCount() - leftover.getCount();
                moved += delivered;
                if (delivered > 0) {
                    refused = null;
                    if (!containsType(movedTypes, taken)) {
                        movedTypes.add(taken);
                    }
                }
                if (!leftover.isEmpty()) {
                    // 4. return remainder to the source
                    ItemStack lost = ItemHandlerHelper.insertItem(from, leftover, false);
                    if (!lost.isEmpty()) {
                        Vectrum.LOGGER.warn("{}x {} could be moved neither to the target nor back to the source",
                                lost.getCount(), lost.getItem());
                    }
                    break;
                }
            }
            if (moved >= max || RunLimit.expired()) {
                break;
            }
        }
        return moved;
    }

    private int[] occupiedSlots() {
        int[] slots = occupied;
        if (slots == null) {
            int count = handler.getSlots();
            int[] found = new int[count];
            int size = 0;
            for (int slot = 0; slot < count; slot++) {
                if (!handler.getStackInSlot(slot).isEmpty()) {
                    found[size++] = slot;
                }
            }
            slots = size == count ? found : java.util.Arrays.copyOf(found, size);
            occupied = slots;
        }
        return slots;
    }

    private int[] allSlots() {
        int[] all = new int[handler.getSlots()];
        for (int slot = 0; slot < all.length; slot++) {
            all[slot] = slot;
        }
        return all;
    }

    private static boolean allowed(Map<String, Boolean> verdicts, Predicate<String> filter, ItemStack stack) {
        String id = ResourceIds.of(stack);
        Boolean known = verdicts.get(id);
        if (known == null) {
            known = filter.test(id);
            verdicts.put(id, known);
        }
        return known;
    }

    private static boolean containsType(List<ItemStack> types, ItemStack stack) {
        for (ItemStack type : types) {
            if (ItemStack.isSameItemSameComponents(type, stack)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public long storedUnits() {
        long stored = 0;
        for (int slot : occupiedSlots()) {
            stored += handler.getStackInSlot(slot).getCount();
        }
        return stored;
    }

    @Override
    public double fillLevel() {
        long stored = 0;
        long capacity = 0;
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack stack = handler.getStackInSlot(slot);
            int perStack = stack.isEmpty() ? 64 : stack.getMaxStackSize();
            capacity += Math.min(handler.getSlotLimit(slot), perStack);
            stored += stack.getCount();
        }
        return capacity <= 0 ? 1 : (double) stored / capacity;
    }
}
