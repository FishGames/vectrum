package io.github.fishgames.vectrum.client;

/** A screen that shows the panel at a known position (used by the recipe viewer integrations). */
public interface OriginScreen {
    /** Left edge of the screen's frame. */
    int left();

    /** Top edge of the screen's frame. */
    int top();

    /** Whether the slot is a filter slot (a target for entries dragged from a recipe viewer). */
    boolean filterSlot(net.minecraft.world.inventory.Slot slot);

    /** The menu of the screen. */
    net.minecraft.world.inventory.AbstractContainerMenu containerMenu();
}
