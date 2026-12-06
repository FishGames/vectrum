package io.github.fishgames.vectrum.client;

import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Light text field with its own drawing: dark text without shadow on a light sunken background, selection with
 * shift, select all, copy, paste and cut. Enter and tab end the input.
 */
final class LightBox extends AbstractWidget {
    private final Font font;
    private String value = "";
    private int cursor;
    private int anchor;
    private int scroll;
    private int maxLength = 32;
    private int blink;
    private Predicate<String> filter = text -> true;
    private Consumer<String> responder = text -> {
    };

    LightBox(Font font, int x, int y, int width, int height, Component name) {
        super(x, y, width, height, name);
        this.font = font;
    }

    void setMaxLength(int length) {
        this.maxLength = length;
    }

    void setFilter(Predicate<String> filter) {
        this.filter = filter;
    }

    void setResponder(Consumer<String> responder) {
        this.responder = responder;
    }

    String getValue() {
        return value;
    }

    void setValue(String text) {
        String shown = text.length() > maxLength ? text.substring(0, maxLength) : text;
        if (filter.test(shown)) {
            value = shown;
            cursor = anchor = value.length();
            scroll = 0;
            responder.accept(value);
        }
    }

    void tick() {
        blink++;
    }

    boolean canConsumeInput() {
        return visible && active && isFocused();
    }

    private int innerWidth() {
        return width - 6;
    }

    private void select(int newCursor, boolean extend) {
        cursor = Mth.clamp(newCursor, 0, value.length());
        if (!extend) {
            anchor = cursor;
        }
        blink = 0;
    }

    private boolean insert(String text) {
        int from = Math.min(cursor, anchor);
        int to = Math.max(cursor, anchor);
        String next = value.substring(0, from) + text + value.substring(to);
        if (next.length() > maxLength || !filter.test(next)) {
            return false;
        }
        value = next;
        cursor = anchor = from + text.length();
        blink = 0;
        responder.accept(value);
        return true;
    }

    private void deleteSelectionOr(int direction) {
        if (cursor != anchor) {
            insert("");
        } else {
            int target = cursor + direction;
            if (target >= 0 && target <= value.length()) {
                anchor = target;
                insert("");
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean over = visible && active && clicked(mouseX, mouseY);
        if (!over) {
            setFocused(false);
            return false;
        }
        if (button == 0) {
            setFocused(true);
            String shown = font.plainSubstrByWidth(value.substring(scroll), (int) mouseX - (getX() + 3));
            select(scroll + shown.length(), Screen.hasShiftDown());
        }
        return true;
    }

    @Override
    public void playDownSound(SoundManager manager) {
        // A text field makes no click sound
    }

    private static boolean allowed(char codePoint) {
        //? if >=1.21 {
        /*return net.minecraft.util.StringUtil.isAllowedChatCharacter(codePoint);
        *///?} else {
        return SharedConstants.isAllowedChatCharacter(codePoint);
        //?}
    }

    private static String filter(String text) {
        //? if >=1.21 {
        /*return net.minecraft.util.StringUtil.filterText(text);
        *///?} else {
        return SharedConstants.filterText(text);
        //?}
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (!canConsumeInput() || !allowed(codePoint)) {
            return false;
        }
        insert(Character.toString(codePoint));
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!canConsumeInput()) {
            return false;
        }
        boolean shift = Screen.hasShiftDown();
        if (Screen.isSelectAll(keyCode)) {
            anchor = 0;
            cursor = value.length();
            return true;
        }
        if (Screen.isCopy(keyCode) || Screen.isCut(keyCode)) {
            if (cursor != anchor) {
                Minecraft.getInstance().keyboardHandler.setClipboard(
                        value.substring(Math.min(cursor, anchor), Math.max(cursor, anchor)));
                if (Screen.isCut(keyCode)) {
                    insert("");
                }
            }
            return true;
        }
        if (Screen.isPaste(keyCode)) {
            insert(filter(Minecraft.getInstance().keyboardHandler.getClipboard()));
            return true;
        }
        switch (keyCode) {
            case 259 -> deleteSelectionOr(-1);
            case 261 -> deleteSelectionOr(1);
            case 263 -> select(cursor != anchor && !shift ? Math.min(cursor, anchor) : cursor - 1, shift);
            case 262 -> select(cursor != anchor && !shift ? Math.max(cursor, anchor) : cursor + 1, shift);
            case 268 -> select(0, shift);
            case 269 -> select(value.length(), shift);
            case 257, 335, 258 -> setFocused(false);
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        GuiPanels.field(graphics, getX(), getY(), width, height, isFocused());
        // Keep the cursor inside the visible part
        scroll = Math.min(scroll, cursor);
        while (scroll < cursor && font.width(value.substring(scroll, cursor)) > innerWidth() - 1) {
            scroll++;
        }
        String shown = font.plainSubstrByWidth(value.substring(scroll), innerWidth());
        int textX = getX() + 3;
        int textY = getY() + (height - 8) / 2;
        int from = Mth.clamp(Math.min(cursor, anchor) - scroll, 0, shown.length());
        int to = Mth.clamp(Math.max(cursor, anchor) - scroll, 0, shown.length());
        if (from < to) {
            graphics.fill(textX + font.width(shown.substring(0, from)), getY() + 2,
                    textX + font.width(shown.substring(0, to)), getY() + height - 2, 0xFFA9C8EC);
        }
        graphics.drawString(font, shown, textX, textY, active ? 0xFF303030 : 0xFF707070, false);
        if (isFocused() && blink / 10 % 2 == 0 && cursor >= scroll) {
            int cursorX = textX + font.width(shown.substring(0, Math.min(cursor - scroll, shown.length())));
            graphics.fill(cursorX, getY() + 2, cursorX + 1, getY() + height - 2, 0xFF303030);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, getMessage());
    }
}
