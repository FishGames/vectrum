package io.github.fishgames.vectrum.client;

import io.github.fishgames.vectrum.Vectrum;
import io.github.fishgames.vectrum.core.upgrade.UpgradeType;
import io.github.fishgames.vectrum.gui.PipeMenu;
import io.github.fishgames.vectrum.net.VectrumNet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;


/**
 * Screen of the quantity cables (single-type cables and the universal pipe).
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

    private IconButton powerButton;
    private Button modeButton;
    private CycleButton accessButton;
    private CycleButton typeButton;
    private ClickField quantityField;
    private ClickField delayField;
    private CycleButton unitButton;
    private ClickField priorityField;
    private IconButton redstoneButton;
    private IconButton settingsButton;
    private IconButton copyButton;
    private IconButton pasteButton;
    private LightBox idBox;
    private Button distributionButton;
    private IconButton backButton;
    private Button networksButton;
    private NetworkPage networkPage;

    /** Client only: whether the advanced page is shown instead of the main page. */
    private boolean advanced;
    /** Client only: whether the field for a filter id is open (opened with the plus slot). */
    private boolean addingId;
    /** Unit of the delay field: index into {@link #UNIT_TICKS}. */
    private int unit;
    /** Values shown in the click fields; they follow the player's clicks at once and the server's answer later. */
    private int quantityValue;
    private int delayValue;
    private int priorityValue;
    /** Ticks left in which the fields keep what the player clicked, while the server's answer is on its way. */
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
        typeButton = addRenderableWidget(new CycleButton(x + 137, y + 22, 32, BUTTON,
                direction -> press(direction > 0 ? PipeMenu.BUTTON_TYPE : PipeMenu.BUTTON_TYPE_PREVIOUS)));
        accessButton = addRenderableWidget(new CycleButton(x + 137, y + 40, 32, BUTTON,
                direction -> press(direction > 0 ? PipeMenu.BUTTON_ACCESS : PipeMenu.BUTTON_ACCESS_PREVIOUS)));

        quantityField = addRenderableWidget(new ClickField(font, x + 53, y + 40, 38, BUTTON,
                Component.translatable("gui.vectrum.pipe.quantity"), this::quantityClicked));
        delayField = addRenderableWidget(new ClickField(font, x + 53, y + 58, 24, BUTTON,
                Component.translatable("gui.vectrum.pipe.delay"), this::delayClicked));
        unitButton = addRenderableWidget(new CycleButton(x + 78, y + 58, BUTTON, BUTTON, direction -> {
            unit = Math.floorMod(unit + direction, UNIT_TICKS.length);
        }));
        priorityField = addRenderableWidget(new ClickField(font, x + 130, y + 58, 39, BUTTON,
                Component.translatable("gui.vectrum.pipe.priority"), this::priorityClicked));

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
            networkPage.setActive(false);
            updateLayout();
        }));
        backButton.setX(x + 5);
        backButton.setY(y + 4);
        backButton.setTooltip(Tooltip.create(Component.translatable("gui.vectrum.pipe.back")));

        // Network page of the wireless transporter: the list comes from the server
        networkPage = new NetworkPage(font);
        networkPage.create(widget -> addRenderableWidget(widget));
        networkPage.place(x + 7, y + 20, 162, x + 131, y + 3);
        networksButton = addRenderableWidget(Button.builder(Component.translatable("gui.vectrum.networks.button"), pressed -> {
            networkPage.setActive(true);
            updateLayout();
        }).bounds(x + 142, y + 3, 27, BUTTON + 2).build());
        networksButton.setTooltip(Tooltip.create(Component.translatable("gui.vectrum.networks.tip.button")));

        powerButton.setTooltip(Tooltip.create(Component.translatable("gui.vectrum.pipe.tip.power")));
        accessButton.setTooltip(Tooltip.create(Component.translatable("gui.vectrum.pipe.tip.access")));
        priorityField.setTooltip(Tooltip.create(Component.translatable("gui.vectrum.tip.priority")));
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

    // Click fields

    private void quantityClicked(int direction, int amount) {
        quantityValue = (int) Mth.clamp((long) quantityValue + (long) direction * amount, 1, menu.maxQuantity());
        VectrumNet.sendPipeValue(PipeMenu.VALUE_QUANTITY, quantityValue);
        quantityHold = 10;
    }

    /** One click changes the delay by the amount in the shown unit. */
    private void delayClicked(int direction, int amount) {
        long ticks = (long) delayValue + (long) direction * amount * UNIT_TICKS[unit];
        delayValue = (int) Mth.clamp(ticks, menu.minDelay(), PipeMenu.MAX_DELAY);
        VectrumNet.sendPipeValue(PipeMenu.VALUE_DELAY, delayValue);
        delayHold = 10;
    }

    private void priorityClicked(int direction, int amount) {
        priorityValue = Mth.clamp(priorityValue + direction * amount, -PipeMenu.MAX_PRIORITY, PipeMenu.MAX_PRIORITY);
        VectrumNet.sendPipeValue(PipeMenu.VALUE_PRIORITY, priorityValue);
        priorityHold = 10;
    }

    /** Shows a delay in the unit, up to two decimals. */
    private String delayText() {
        double shown = (double) delayValue / UNIT_TICKS[unit];
        String text = String.format(java.util.Locale.ROOT, "%.2f", shown);
        if (text.contains(".")) {
            text = text.replaceAll("0+$", "").replaceAll("\\.$", "");
        }
        return text;
    }

    /** Takes the values of the menu where the player has not just clicked. */
    private void syncBoxes(boolean force) {
        if (force || quantityHold == 0) {
            quantityValue = menu.quantity();
        }
        if (force || delayHold == 0) {
            if (delayValue != menu.delay() || force) {
                int ticks = menu.delay();
                unit = ticks > 0 && ticks % UNIT_TICKS[2] == 0 ? 2 : ticks > 0 && ticks % UNIT_TICKS[1] == 0 ? 1 : 0;
                delayValue = ticks;
            }
        }
        if (force || priorityHold == 0) {
            priorityValue = menu.priority();
        }
        quantityField.text(menu.wireless() && quantityValue >= menu.maxQuantity() ? "Max" : ClickField.compact(quantityValue));
        delayField.text(delayText());
        priorityField.text(Integer.toString(priorityValue));
    }

    // Layout and state

    private void updateLayout() {
        boolean smart = menu.smart();
        if (!smart) {
            advanced = false;
        }
        boolean wireless = menu.wireless();
        if (!wireless) {
            networkPage.setActive(false);
        }
        boolean main = !advanced && !networkPage.active();
        networksButton.visible = main && wireless;
        powerButton.visible = main;
        modeButton.visible = main;
        accessButton.visible = main && smart;
        typeButton.visible = main && menu.hasTypeChoice();
        quantityField.visible = main;
        delayField.visible = main;
        unitButton.visible = main;
        priorityField.visible = main && smart;
        redstoneButton.visible = main && smart;
        settingsButton.visible = main && smart;
        copyButton.visible = main;
        pasteButton.visible = main;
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
        backButton.visible = advanced || networkPage.active();
        quantityField.active = quantityField.visible;
        delayField.active = delayField.visible;
        priorityField.active = priorityField.visible;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        idBox.tick();
        networkPage.tick();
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
        if (menu.wireless()) {
            modeButton.setMessage(Component.translatable(menu.push() ? "gui.vectrum.pipe.receive" : "gui.vectrum.pipe.send"));
            modeButton.setTooltip(Tooltip.create(Component.translatable(menu.push()
                    ? "gui.vectrum.pipe.tip.receive" : "gui.vectrum.pipe.tip.send")));
        } else {
            modeButton.setMessage(Component.translatable(menu.both() ? "gui.vectrum.pipe.both"
                    : menu.push() ? "gui.vectrum.pipe.push" : "gui.vectrum.pipe.pull"));
            modeButton.setTooltip(Tooltip.create(Component.translatable(menu.both() ? "mode.vectrum.both"
                    : menu.push() ? "mode.vectrum.in" : "mode.vectrum.out")));
        }
        Direction access = menu.access();
        accessButton.setMessage(Component.translatable("gui.vectrum.pipe.face."
                + (access == null ? "auto" : access.getName())));
        String typeName = menu.channelType().id().substring(menu.channelType().id().indexOf(':') + 1);
        typeButton.setMessage(Component.translatable("gui.vectrum.pipe.type." + (menu.typeAuto() ? "auto" : typeName)));
        typeButton.setTooltip(Tooltip.create(Component.translatable(menu.typeAuto()
                ? "gui.vectrum.pipe.tip.type_auto" : "gui.vectrum.pipe.tip.type",
                Component.translatable("gui.vectrum.pipe.type." + typeName))));
        quantityField.setTooltip(Tooltip.create(Component.translatable("gui.vectrum.pipe.tip.quantity",
                menu.maxQuantity(), quantityValue)));
        delayField.setTooltip(Tooltip.create(Component.translatable("gui.vectrum.pipe.tip.delay", menu.minDelay(),
                delayValue)));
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
        if (networkPage.active() && networkPage.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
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
        Boolean handled = networkPage.keyPressed(keyCode, scanCode, modifiers);
        if (handled != null) {
            return handled;
        }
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

    @Override
    public void removed() {
        networkPage.close();
        super.removed();
    }

    // Drawing

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        //? if <1.21 {
        renderBackground(graphics);
        //?}
        super.render(graphics, mouseX, mouseY, partialTick);
        networkPage.render(graphics, mouseX, mouseY);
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
        int upgradeSlots = 0;
        for (UpgradeType type : PipeMenu.UPGRADES) {
            upgradeSlots += menu.hasUpgradeSlot(type) ? 1 : 0;
        }
        // The wireless transporter takes channel, smart and dimension upgrades: its panel starts below the first slot
        GuiPanels.panel(graphics, x + 179, y + (menu.wireless() ? 18 : 0), 28, 9 + 18 * upgradeSlots);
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
            if (menu.hasUpgradeSlot(PipeMenu.UPGRADES[i])) {
                GuiPanels.slot(graphics, x + 185, y + 5 + 18 * i);
            }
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
        Component name = advanced ? Component.translatable("gui.vectrum.pipe.advanced")
                : networkPage.active() ? networkPage.title() : title;
        graphics.drawString(font, name, x + (176 - font.width(name)) / 2, y + 7, TEXT, false);
        if (networkPage.active()) {
            return;
        }
        if (advanced) {
            graphics.drawString(font, Component.translatable("gui.vectrum.pipe.distribution"), x + 7, y + 25, TEXT, false);
            return;
        }
        graphics.drawString(font, Component.translatable("gui.vectrum.pipe.mode"), x + 7, y + 25, TEXT, false);
        if (menu.hasTypeChoice()) {
            graphics.drawString(font, Component.translatable("gui.vectrum.pipe.type"), x + 96, y + 25, TEXT, false);
        }
        graphics.drawString(font, Component.translatable("gui.vectrum.pipe.quantity"), x + 7, y + 43, TEXT, false);
        graphics.drawString(font, Component.translatable("gui.vectrum.pipe.delay"), x + 7, y + 61, TEXT, false);
        if (smart) {
            graphics.drawString(font, Component.translatable("gui.vectrum.pipe.priority"), x + 96, y + 61, TEXT, false);
            graphics.drawString(font, Component.translatable("gui.vectrum.pipe.side"), x + 96, y + 43, TEXT, false);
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
