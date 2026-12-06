package io.github.fishgames.vectrum.client;

import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

import java.util.function.IntConsumer;

/** Button that cycles through values: left click forward, right click backward. */
final class CycleButton extends Button {
    private final IntConsumer onCycle;
    private int clickedButton;

    CycleButton(int x, int y, int width, int height, IntConsumer onCycle) {
        super(x, y, width, height, Component.empty(), pressed -> {
        }, DEFAULT_NARRATION);
        this.onCycle = onCycle;
    }

    @Override
    protected boolean isValidClickButton(int button) {
        return button == 0 || button == 1;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        clickedButton = button;
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void onPress() {
        onCycle.accept(clickedButton == 1 ? -1 : 1);
    }
}
