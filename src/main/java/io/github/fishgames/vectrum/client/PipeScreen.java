package io.github.fishgames.vectrum.client;

import io.github.fishgames.vectrum.Vectrum;
import io.github.fishgames.vectrum.gui.PipeMenu;
import io.github.fishgames.vectrum.net.VectrumNet;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Screen of the single-type cables.
 * <ul>
 *   <li>Main panel: power switch, mode, access side, quantity, delay, priority, redstone and the settings page.</li>
 *   <li>Tabs above the panel select the channel; the filter panel hangs left, the upgrade column right.</li>
 *   <li>Without the smart upgrade the controls for side, redstone, settings and the filter panel are not shown.</li>
 *   <li>Panels and slots come from Minecraft's container texture; the text fields draw their own light background.</li>
 * </ul>
 */
public final class PipeScreen extends AbstractContainerScreen<PipeMenu> implements OriginScreen {
    private static final int WIDTH = 314;
    private static final int HEIGHT = 203;
    private static final int OX = PipeMenu.ORIGIN_X;
    private static final int OY = PipeMenu.ORIGIN_Y;

    private static final int TEXT = 0xFF404040;
    private static final int MUTED = 0xFF707070;
    private static final int ON = 0xFF1E7A2E;

    private static final int TAB_X = 1;
    private static final int TAB_STEP = 19;
    private static final int TAB_WIDTH = 22;
    private static final int TAB_TOP = -12;
    private static final int BUTTON = 13;

    private static final ResourceLocation POWER_ON = Vectrum.id("textures/gui/power_on.png");
    private static final ResourceLocation POWER_OFF = Vectrum.id("textures/gui/power_off.png");
    private static final ResourceLocation TORCH_ON = Vectrum.id("textures/gui/torch_on.png");
    private static final ResourceLocation TORCH_OFF = Vectrum.id("textures/gui/torch_off.png");
    private static final ResourceLocation TORCH_IGNORE = Vectrum.id("textures/gui/torch_ignore.png");
    private static final ResourceLocation GEAR = Vectrum.id("textures/gui/gear_small.png");
    private static final ResourceLocation BACK = Vectrum.id("textures/gui/back.png");
    private static final ResourceLocation PLUS = Vectrum.id("textures/gui/plus.png");
    private static final ResourceLocation COPY = Vectrum.id("textures/gui/copy_small.png");
    private static final ResourceLocation PASTE = Vectrum.id("textures/gui/paste_small.png");

    private static final int[] UNIT_TICKS = {1, 20, 1200};
    private static final String UNIT_LETTERS = "tsm";

    /** Button with an 11x11 picture instead of a label. */
    private static final class IconButton extends Button {
        private ResourceLocation icon;

        IconButton(ResourceLocation icon, int size, OnPress onPress) {
            super(0, 0, size, size, Component.empty(), onPress, DEFAULT_NARRATION);
            this.icon = icon;
        }

        void icon(ResourceLocation icon) {
            this.icon = icon;
        }

        @Override
        public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            super.renderWidget(graphics, mouseX, mouseY, partialTick);
            graphics.setColor(1, 1, 1, active ? 1 : 0.4F);
            graphics.blit(icon, getX() + (getWidth() - 11) / 2, getY() + (getHeight() - 11) / 2, 0, 0, 11, 11, 11, 11);
            graphics.setColor(1, 1, 1, 1);
        }
    }

    /**
     * Light text field with its own drawing: dark text without shadow on a light sunken background, selection with
     * shift, select all, copy, paste and cut. Enter and tab end the input.
     */
    private static final class LightBox extends AbstractWidget {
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

        @Override
        public boolean charTyped(char codePoint, int modifiers) {
            if (!canConsumeInput() || !SharedConstants.isAllowedChatCharacter(codePoint)) {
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
                insert(SharedConstants.filterText(Minecraft.getInstance().keyboardHandler.getClipboard()));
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

    private IconButton powerButton;
    private Button modeButton;
    private Button accessButton;
    private LightBox quantityBox;
    private LightBox delayBox;
    private Button unitButton;
    private LightBox priorityBox;
    private IconButton redstoneButton;
    private IconButton settingsButton;
    private IconButton copyButton;
    private IconButton pasteButton;
    private LightBox idBox;
    private Button distributionButton;
    private IconButton backButton;

    /** Client only: whether the advanced page is shown instead of the main page. */
    private boolean advanced;
    /** Client only: whether the field for a filter id is open (opened with the plus slot). */
    private boolean addingId;
    /** Unit of the delay field: index into {@link #UNIT_TICKS}. */
    private int unit;
    /** Set while the screen itself writes into a field, so that this is not sent as an edit by the player. */
    private boolean updatingBoxes;
    /** Ticks left in which the fields keep what the player typed, while the server's answer is on its way. */
    private int quantityHold;
    private int delayHold;
    private int priorityHold;
    private int hoveredTab = -1;

    public PipeScreen(PipeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = WIDTH;
        this.imageHeight = HEIGHT;
        this.titleLabelY = -1000;
        this.inventoryLabelY = -1000;
    }

    @Override
    public int left() {
        return leftPos;
    }

    @Override
    public int top() {
        return topPos;
    }

    @Override
    public boolean filterSlot(net.minecraft.world.inventory.Slot slot) {
        return slot.index < PipeMenu.FILTER_CELLS;
    }

    @Override
    public net.minecraft.world.inventory.AbstractContainerMenu containerMenu() {
        return menu;
    }

    private int ox() {
        return leftPos + OX;
    }

    private int oy() {
        return topPos + OY;
    }

    @Override
    protected void init() {
        super.init();
        // The main panel sits in the middle of the screen; the filter panel on its left comes and goes
        leftPos = (width - 176) / 2 - OX;
        int x = ox();
        int y = oy();
        powerButton = addRenderableWidget(new IconButton(POWER_OFF, BUTTON + 2, pressed -> press(PipeMenu.BUTTON_POWER)));
        powerButton.setX(x + 5);
        powerButton.setY(y + 4);

        modeButton = addRenderableWidget(Button.builder(Component.empty(), pressed -> press(PipeMenu.BUTTON_MODE))
                .bounds(x + 53, y + 22, 38, BUTTON).build());
        accessButton = addRenderableWidget(Button.builder(Component.empty(), pressed -> press(PipeMenu.BUTTON_ACCESS))
                .bounds(x + 137, y + 22, 32, BUTTON).build());

        quantityBox = addRenderableWidget(new LightBox(font, x + 53, y + 40, 38, BUTTON,
                Component.translatable("gui.vectrum.pipe.quantity")));
        quantityBox.setMaxLength(9);
        quantityBox.setFilter(value -> value.matches("\\d{0,9}"));
        quantityBox.setResponder(value -> {
            if (!updatingBoxes && !value.isEmpty()) {
                try {
                    VectrumNet.sendPipeValue(PipeMenu.VALUE_QUANTITY, Integer.parseInt(value));
                    quantityHold = 10;
                } catch (NumberFormatException ignored) {
                    // too large for a number: the box keeps its text until it is left
                }
            }
        });

        delayBox = addRenderableWidget(new LightBox(font, x + 53, y + 58, 24, BUTTON,
                Component.translatable("gui.vectrum.pipe.delay")));
        delayBox.setMaxLength(8);
        delayBox.setFilter(value -> value.matches("\\d{0,6}(\\.\\d{0,2})?[tsmTSM]?"));
        delayBox.setResponder(this::delayTyped);
        unitButton = addRenderableWidget(Button.builder(Component.empty(), pressed -> {
            unit = (unit + 1) % UNIT_TICKS.length;
            sendDelay();
        }).bounds(x + 78, y + 58, BUTTON, BUTTON).build());

        priorityBox = addRenderableWidget(new LightBox(font, x + 137, y + 58, 32, BUTTON,
                Component.translatable("gui.vectrum.pipe.priority")));
        priorityBox.setMaxLength(5);
        priorityBox.setFilter(value -> value.matches("-?\\d{0,4}"));
        priorityBox.setResponder(value -> {
            if (updatingBoxes) {
                return;
            }
            try {
                VectrumNet.sendPipeValue(PipeMenu.VALUE_PRIORITY, Integer.parseInt(value));
                priorityHold = 10;
            } catch (NumberFormatException ignored) {
                // empty or just a minus sign: nothing to send yet
            }
        });

        redstoneButton = addRenderableWidget(new IconButton(TORCH_IGNORE, BUTTON, pressed -> press(PipeMenu.BUTTON_REDSTONE)));
        redstoneButton.setX(x + 7);
        redstoneButton.setY(y + 76);
        settingsButton = addRenderableWidget(new IconButton(GEAR, BUTTON, pressed -> {
            advanced = true;
            updateLayout();
        }));
        settingsButton.setX(x + 156);
        settingsButton.setY(y + 76);
        pasteButton = addRenderableWidget(new IconButton(PASTE, BUTTON, pressed -> press(PipeMenu.BUTTON_PASTE)));
        pasteButton.setX(x + 141);
        pasteButton.setY(y + 76);
        copyButton = addRenderableWidget(new IconButton(COPY, BUTTON, pressed -> press(PipeMenu.BUTTON_COPY)));
        copyButton.setX(x + 126);
        copyButton.setY(y + 76);

        idBox = addRenderableWidget(new LightBox(font, x - 100, y + 61, 90, BUTTON,
                Component.translatable("gui.vectrum.pipe.tip.filter_id")));
        idBox.setMaxLength(64);
        idBox.setFilter(value -> value.matches("[A-Za-z0-9_.:/\\-]*"));
        idBox.visible = false;
        idBox.active = false;

        distributionButton = addRenderableWidget(Button.builder(Component.empty(), pressed -> press(PipeMenu.BUTTON_DISTRIBUTION))
                .bounds(x + 70, y + 22, 99, BUTTON).build());
        backButton = addRenderableWidget(new IconButton(BACK, BUTTON + 2, pressed -> {
            advanced = false;
            updateLayout();
        }));
        backButton.setX(x + 5);
        backButton.setY(y + 4);
        backButton.setTooltip(Tooltip.create(Component.translatable("gui.vectrum.pipe.back")));

        powerButton.setTooltip(Tooltip.create(Component.translatable("gui.vectrum.pipe.tip.power")));
        accessButton.setTooltip(Tooltip.create(Component.translatable("gui.vectrum.pipe.tip.access")));
        priorityBox.setTooltip(Tooltip.create(Component.translatable("gui.vectrum.tip.priority")));
        unitButton.setTooltip(Tooltip.create(Component.translatable("gui.vectrum.pipe.tip.unit")));
        settingsButton.setTooltip(Tooltip.create(Component.translatable("gui.vectrum.pipe.settings")));
        copyButton.setTooltip(Tooltip.create(Component.translatable("gui.vectrum.tip.copy")));
        pasteButton.setTooltip(Tooltip.create(Component.translatable("gui.vectrum.tip.paste")));
        idBox.setTooltip(Tooltip.create(Component.translatable("gui.vectrum.pipe.tip.filter_id")));
        redstoneButton.setTooltip(Tooltip.create(Component.translatable("gui.vectrum.tip.redstone")));
        distributionButton.setTooltip(Tooltip.create(Component.translatable("gui.vectrum.tip.distribution")));
        updateLayout();
        syncBoxes(true);
    }

    private void press(int id) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    // Delay field: number and unit

    private void delayTyped(String value) {
        if (updatingBoxes) {
            return;
        }
        if (!value.isEmpty() && UNIT_LETTERS.indexOf(Character.toLowerCase(value.charAt(value.length() - 1))) >= 0) {
            // A unit letter typed behind the number selects the unit and leaves the box
            unit = UNIT_LETTERS.indexOf(Character.toLowerCase(value.charAt(value.length() - 1)));
            updatingBoxes = true;
            delayBox.setValue(value.substring(0, value.length() - 1));
            updatingBoxes = false;
        }
        sendDelay();
    }

    /** Ticks of the delay field, or -1 when it holds no number. */
    private int delayTicks() {
        String text = delayBox.getValue();
        if (text.isEmpty() || text.equals(".")) {
            return -1;
        }
        try {
            double ticks = Double.parseDouble(text) * UNIT_TICKS[unit];
            return (int) Math.max(0, Math.min(PipeMenu.MAX_DELAY, Math.round(ticks)));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void sendDelay() {
        int ticks = delayTicks();
        if (ticks >= 0) {
            VectrumNet.sendPipeValue(PipeMenu.VALUE_DELAY, ticks);
            delayHold = 10;
        }
    }

    /** Writes the values of the menu into the fields that the player is not editing. */
    private void syncBoxes(boolean force) {
        updatingBoxes = true;
        try {
            if (force || !quantityBox.isFocused() && quantityHold == 0) {
                String shown = Integer.toString(menu.quantity());
                if (!quantityBox.getValue().equals(shown)) {
                    quantityBox.setValue(shown);
                }
            }
            if (force || !delayBox.isFocused() && delayHold == 0) {
                if (delayTicks() != menu.delay() || delayBox.getValue().isEmpty()) {
                    int ticks = menu.delay();
                    unit = ticks > 0 && ticks % UNIT_TICKS[2] == 0 ? 2 : ticks > 0 && ticks % UNIT_TICKS[1] == 0 ? 1 : 0;
                    delayBox.setValue(Integer.toString(ticks / UNIT_TICKS[unit]));
                }
            }
            if (force || !priorityBox.isFocused() && priorityHold == 0) {
                String shown = Integer.toString(menu.priority());
                if (!priorityBox.getValue().equals(shown)) {
                    priorityBox.setValue(shown);
                }
            }
        } finally {
            updatingBoxes = false;
        }
    }

    // Layout and state

    private void updateLayout() {
        boolean smart = menu.smart();
        if (!smart) {
            advanced = false;
        }
        boolean main = !advanced;
        powerButton.visible = main;
        modeButton.visible = main;
        accessButton.visible = main && smart;
        quantityBox.visible = main;
        delayBox.visible = main;
        unitButton.visible = main;
        priorityBox.visible = main && smart;
        redstoneButton.visible = main && smart;
        settingsButton.visible = main && smart;
        copyButton.visible = main && smart;
        pasteButton.visible = main && smart;
        pasteButton.active = menu.hasClipboard();
        if (!smart || advanced) {
            addingId = false;
        }
        idBox.visible = smart && addingId;
        idBox.active = idBox.visible;
        if (!idBox.visible) {
            idBox.setFocused(false);
        }
        int rows = (menu.filterCells() + PipeMenu.FILTER_COLUMNS - 1) / PipeMenu.FILTER_COLUMNS;
        int belowGrid = oy() + 17 + 18 * rows + 3;
        idBox.setY(belowGrid);
        distributionButton.visible = advanced;
        backButton.visible = advanced;
        for (LightBox box : new LightBox[]{quantityBox, delayBox, priorityBox}) {
            box.active = box.visible;
            if (!box.visible) {
                box.setFocused(false);
            }
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        quantityBox.tick();
        delayBox.tick();
        priorityBox.tick();
        idBox.tick();
        if (addingId && !idBox.isFocused()) {
            // Clicking elsewhere closes the field
            addingId = false;
        }
        quantityHold = Math.max(0, quantityHold - 1);
        delayHold = Math.max(0, delayHold - 1);
        priorityHold = Math.max(0, priorityHold - 1);
        updateLayout();
        syncBoxes(false);

        powerButton.icon(menu.enabled() ? POWER_ON : POWER_OFF);
        modeButton.setMessage(Component.translatable(menu.both() ? "gui.vectrum.pipe.both"
                : menu.push() ? "gui.vectrum.pipe.push" : "gui.vectrum.pipe.pull"));
        modeButton.setTooltip(Tooltip.create(Component.translatable(menu.both() ? "mode.vectrum.both"
                : menu.push() ? "mode.vectrum.in" : "mode.vectrum.out")));
        Direction access = menu.access();
        accessButton.setMessage(Component.translatable("gui.vectrum.pipe.face."
                + (access == null ? "auto" : access.getName())));
        quantityBox.setTooltip(Tooltip.create(Component.translatable("gui.vectrum.pipe.tip.quantity",
                menu.maxQuantity())));
        delayBox.setTooltip(Tooltip.create(Component.translatable("gui.vectrum.pipe.tip.delay", menu.minDelay())));
        unitButton.setMessage(Component.literal(String.valueOf(UNIT_LETTERS.charAt(unit))));
        redstoneButton.icon(switch (menu.redstone()) {
            case IGNORE -> TORCH_IGNORE;
            case HIGH -> TORCH_ON;
            case LOW -> TORCH_OFF;
        });
        distributionButton.setMessage(Component.translatable("gui.vectrum.distribution."
                + menu.distribution().id()));
    }

    // Input

    /** Whether the slot is the plus slot of the filter panel. */
    private boolean isPlusSlot(net.minecraft.world.inventory.Slot slot) {
        return slot != null && slot.index < PipeMenu.FILTER_CELLS && slot.isActive()
                && menu.filterSize() < PipeMenu.FILTER_MAX && slot.index == menu.filterSize() + 1;
    }

    /** Opens the field for a filter id. */
    private void openIdBox() {
        addingId = true;
        idBox.setValue("");
        updateLayout();
        setFocused(idBox);
        idBox.setFocused(true);
    }

    /** Sends the typed id as a filter entry and closes the field. */
    private void submitId() {
        String text = idBox.getValue().trim().toLowerCase(java.util.Locale.ROOT);
        if (!text.isEmpty()) {
            VectrumNet.sendFilterId(text.contains(":") ? text : "minecraft:" + text);
        }
        addingId = false;
        idBox.setValue("");
        updateLayout();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && isPlusSlot(hoveredSlot) && menu.getCarried().isEmpty()) {
            openIdBox();
            return true;
        }
        int tab = tabAt(mouseX, mouseY);
        if (tab >= 0 && button == 0) {
            if (minecraft != null) {
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            }
            if (tab != menu.channel()) {
                press(PipeMenu.BUTTON_CHANNEL + tab);
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // A focused edit box gets the keys first; otherwise the inventory key would close the screen while typing
        if (idBox.canConsumeInput()) {
            if (keyCode == 257 || keyCode == 335) {
                submitId();
                return true;
            }
            if (keyCode == 256) {
                addingId = false;
                updateLayout();
                return true;
            }
            return idBox.keyPressed(keyCode, scanCode, modifiers) || idBox.canConsumeInput();
        }
        LightBox focused = quantityBox.isFocused() ? quantityBox : delayBox.isFocused() ? delayBox
                : priorityBox.isFocused() ? priorityBox : null;
        if (focused != null && keyCode != 256) {
            return focused.keyPressed(keyCode, scanCode, modifiers) || focused.canConsumeInput()
                    || super.keyPressed(keyCode, scanCode, modifiers);
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    /** Index of the tab at the position, or -1. */
    private int tabAt(double mouseX, double mouseY) {
        int x = ox();
        int y = oy();
        if (mouseY < y + TAB_TOP || mouseY >= y) {
            return -1;
        }
        for (int i = menu.channels() - 1; i >= 0; i--) {
            int left = x + TAB_X + TAB_STEP * i;
            if (mouseX >= left && mouseX < left + (i == menu.channels() - 1 ? TAB_WIDTH : TAB_STEP)) {
                return i;
            }
        }
        return -1;
    }

    // Drawing

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        hoveredTab = tabAt(mouseX, mouseY);
        if (hoveredTab >= 0) {
            graphics.renderTooltip(font, Component.translatable("gui.vectrum.pipe.channel", hoveredTab + 1)
                    .append(Component.literal(": ")).append(Component.translatable(menu.enabled(hoveredTab)
                            ? "gui.vectrum.pipe.on" : "gui.vectrum.pipe.off")), mouseX, mouseY);
        }
        renderTooltip(graphics, mouseX, mouseY);
        if (isPlusSlot(hoveredSlot) && menu.getCarried().isEmpty()) {
            graphics.renderTooltip(font, Component.translatable("gui.vectrum.pipe.tip.filter_add"), mouseX, mouseY);
        }
    }

    @Override
    protected java.util.List<Component> getTooltipFromContainerItem(net.minecraft.world.item.ItemStack stack) {
        java.util.List<Component> lines = new java.util.ArrayList<>(super.getTooltipFromContainerItem(stack));
        if (hoveredSlot != null && hoveredSlot.index < menu.filterSize()) {
            boolean black = menu.blacklisted(hoveredSlot.index);
            lines.add(Component.translatable(black ? "gui.vectrum.pipe.entry.black" : "gui.vectrum.pipe.entry.white")
                    .withStyle(black ? net.minecraft.ChatFormatting.RED : net.minecraft.ChatFormatting.GREEN));
            lines.add(Component.translatable("gui.vectrum.pipe.entry.hint").withStyle(net.minecraft.ChatFormatting.GRAY));
        }
        return lines;
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        // All text is drawn with the background
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = ox();
        int y = oy();
        boolean smart = menu.smart();
        int selected = menu.channel();

        // Tabs of the other channels sit behind the panel
        for (int i = 0; i < menu.channels(); i++) {
            if (i != selected) {
                GuiPanels.panel(graphics, x + TAB_X + TAB_STEP * i, y + TAB_TOP, TAB_WIDTH, 32);
            }
        }
        int cells = menu.filterCells();
        int rows = (cells + PipeMenu.FILTER_COLUMNS - 1) / PipeMenu.FILTER_COLUMNS;
        if (smart) {
            GuiPanels.panel(graphics, x - 107, y, 104, 17 + 18 * rows + 7 + (addingId ? BUTTON + 3 : 0));
        }
        GuiPanels.panel(graphics, x + 179, y, 28, 99);
        GuiPanels.panel(graphics, x, y, 176, 189);
        drawSelectedTab(graphics, x + TAB_X + TAB_STEP * selected, y);
        for (int i = 0; i < menu.channels(); i++) {
            String number = Integer.toString(i + 1);
            int left = x + TAB_X + TAB_STEP * i;
            graphics.drawString(font, number, left + (TAB_WIDTH - font.width(number)) / 2, y - 8,
                    menu.enabled(i) ? ON : MUTED, false);
        }

        // Slots
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                GuiPanels.slot(graphics, x + 8 + 18 * column, y + 107 + 18 * row);
            }
        }
        for (int column = 0; column < 9; column++) {
            GuiPanels.slot(graphics, x + 8 + 18 * column, y + 165);
        }
        for (int i = 0; i < PipeMenu.UPGRADES.length; i++) {
            GuiPanels.slot(graphics, x + 185, y + 5 + 18 * i);
        }
        if (smart) {
            for (int i = 0; i < cells; i++) {
                int slotX = x - 100 + 18 * (i % PipeMenu.FILTER_COLUMNS);
                int slotY = y + 17 + 18 * (i / PipeMenu.FILTER_COLUMNS);
                GuiPanels.slot(graphics, slotX, slotY);
                if (i < menu.filterSize() && menu.blacklisted(i)) {
                    // A blacklist entry is tinted red
                    graphics.fill(slotX, slotY, slotX + 16, slotY + 16, 0x99D03030);
                }
            }
            if (menu.filterSize() < PipeMenu.FILTER_MAX) {
                int plus = menu.filterSize() + 1;
                graphics.blit(PLUS, x - 100 + 18 * (plus % PipeMenu.FILTER_COLUMNS) + 2,
                        y + 17 + 18 * (plus / PipeMenu.FILTER_COLUMNS) + 2, 0, 0, 11, 11, 11, 11);
            }
            graphics.drawString(font, Component.translatable("gui.vectrum.filter"), x - 100, y + 7, TEXT, false);
        }

        // Title and labels
        Component name = advanced ? Component.translatable("gui.vectrum.pipe.advanced") : title;
        graphics.drawString(font, name, x + (176 - font.width(name)) / 2, y + 7, TEXT, false);
        if (advanced) {
            graphics.drawString(font, Component.translatable("gui.vectrum.pipe.distribution"), x + 7, y + 25, TEXT, false);
            return;
        }
        graphics.drawString(font, Component.translatable("gui.vectrum.pipe.mode"), x + 7, y + 25, TEXT, false);
        graphics.drawString(font, Component.translatable("gui.vectrum.pipe.quantity"), x + 7, y + 43, TEXT, false);
        graphics.drawString(font, Component.translatable("gui.vectrum.pipe.delay"), x + 7, y + 61, TEXT, false);
        if (smart) {
            graphics.drawString(font, Component.translatable("gui.vectrum.pipe.priority"), x + 96, y + 61, TEXT, false);
            graphics.drawString(font, Component.translatable("gui.vectrum.pipe.side"), x + 96, y + 25, TEXT, false);
            graphics.drawString(font, Component.translatable("gui.vectrum.redstone."
                    + menu.redstone().id()), x + 24, y + 79, MUTED, false);
        }
    }

    /** Draws the tab of the selected channel on top of the panel and joins it with the panel's top edge. */
    private void drawSelectedTab(GuiGraphics graphics, int left, int y) {
        GuiPanels.panel(graphics, left, y + TAB_TOP - 1, TAB_WIDTH, 17);
        // Remove the bottom border of the tab and the panel's top border below it
        graphics.fill(left + 3, y - 1, left + TAB_WIDTH - 3, y + 4, GuiPanels.PANEL);
        // The side borders run on into the panel's top border
        graphics.fill(left + 1, y - 1, left + 3, y + 3, GuiPanels.WHITE);
        graphics.fill(left, y - 1, left + 1, y + 1, 0xFF000000);
        graphics.fill(left + TAB_WIDTH - 3, y - 1, left + TAB_WIDTH - 1, y + 2, GuiPanels.SHADE);
        graphics.fill(left + TAB_WIDTH - 1, y - 1, left + TAB_WIDTH, y + 1, 0xFF000000);
    }
}
