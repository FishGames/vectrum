package io.github.fishgames.vectrum.compat.emi;

import dev.emi.emi.api.EmiDragDropHandler;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import io.github.fishgames.vectrum.client.EndpointScreen;
import io.github.fishgames.vectrum.client.OriginScreen;
import io.github.fishgames.vectrum.client.PipeScreen;
import io.github.fishgames.vectrum.gui.EndpointMenu;
import io.github.fishgames.vectrum.net.VectrumNet;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.inventory.Slot;

/** EMI: stacks (items, fluids, gases) can be dragged into the filter slots of the endpoint and pipe screens. */
@EmiEntrypoint
public final class VectrumEmiPlugin implements EmiPlugin {
    private static final int HIGHLIGHT = 0x8822BB33;

    @Override
    public void register(EmiRegistry registry) {
        registry.addDragDropHandler(EndpointScreen.class, new FilterSlots<EndpointScreen>());
        registry.addDragDropHandler(PipeScreen.class, new FilterSlots<PipeScreen>());
    }

    private static final class FilterSlots<S extends net.minecraft.client.gui.screens.Screen & OriginScreen>
            implements EmiDragDropHandler<S> {
        @Override
        public boolean dropStack(S screen, EmiIngredient dragged, int mouseX, int mouseY) {
            if (dragged.getEmiStacks().isEmpty() || !overSlot(screen, mouseX, mouseY)) {
                return false;
            }
            EmiStack stack = dragged.getEmiStacks().get(0);
            if (stack.isEmpty()) {
                return false;
            }
            // An item stack carries its variant (potion, enchantments); the plain id would turn every potion into "minecraft:potion"
            net.minecraft.world.item.ItemStack item = stack.getItemStack();
            VectrumNet.sendFilterId(item.isEmpty() ? stack.getId().toString()
                    : io.github.fishgames.vectrum.transfer.ResourceIds.of(item));
            return true;
        }

        @Override
        public void render(S screen, EmiIngredient dragged, GuiGraphics graphics, int mouseX, int mouseY,
                           float delta) {
            for (Slot slot : screen.containerMenu().slots) {
                if (screen.filterSlot(slot) && slot.isActive()) {
                    int x = screen.left() + slot.x;
                    int y = screen.top() + slot.y;
                    graphics.fill(x, y, x + 16, y + 16, HIGHLIGHT);
                }
            }
        }

        private static boolean overSlot(OriginScreen screen, int mouseX, int mouseY) {
            for (Slot slot : screen.containerMenu().slots) {
                int x = screen.left() + slot.x;
                int y = screen.top() + slot.y;
                if (screen.filterSlot(slot) && slot.isActive()
                        && mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) {
                    return true;
                }
            }
            return false;
        }
    }
}
