package io.github.fishgames.vectrum.client;

import io.github.fishgames.vectrum.core.wireless.WirelessTable;
import io.github.fishgames.vectrum.net.NetworkPages;
import io.github.fishgames.vectrum.net.VectrumNet;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The network page that the screen of a wireless transporter and the screen of a coder share.
 * <ul>
 *   <li>List: a search field, a button for a new network, and the networks as rows (selected ones on top). A left
 *   click on a row joins or leaves the network, a right click on an own network (or its "..." button) opens it for
 *   editing. The pager sits in the title row of the screen.</li>
 *   <li>Create and edit: a name field (the only text field besides the search), a switch for public and private,
 *   and the buttons to save, delete (asks once more) and cancel.</li>
 *   <li>The server holds the data: every query and change is answered with the page that is shown
 *   ({@link NetworkPages}), so nothing is cached between openings.</li>
 * </ul>
 */
public final class NetworkPage {
    private static final int TEXT = 0xFF404040;
    private static final int MUTED = 0xFF707070;
    private static final int SELECTED = 0xFFB9DDB9;
    private static final int HOVER = 0xFFD6E4F5;
    private static final int PRIVATE = 0xFF9A6A1A;
    private static final int PUBLIC = 0xFF1E7A2E;
    private static final int ROW_HEIGHT = 13;
    private static final int BUTTON = 13;
    private static final int ROWS = NetworkPages.ROWS;

    private enum Mode { LIST, CREATE, EDIT }

    private record Row(int id, String name, String owner, boolean isPublic, boolean mine, boolean selected, int members) {
        String shownName() {
            return name.isEmpty() ? "#" + id : name;
        }
    }

    /** The page that gets the next answer of the server: the one that is open. */
    private static NetworkPage current;

    private final Font font;
    private LightBox searchBox;
    private LightBox nameBox;
    private Button newButton;
    private Button previousButton;
    private Button nextButton;
    private final Button[] editButtons = new Button[ROWS];
    private Button visibilityButton;
    private Button saveButton;
    private Button deleteButton;
    private Button cancelButton;

    private boolean active;
    private Mode mode = Mode.LIST;
    private final List<Row> rows = new ArrayList<>();
    private int page;
    private int pages = 1;
    private String sentSearch = "";
    private int editId;
    private boolean editPublic = true;
    private boolean confirmDelete;
    private int left;
    private int top;
    private int width;

    public NetworkPage(Font font) {
        this.font = font;
    }

    /** Called by the client message handler when the server sends a page. */
    public static void receive(FriendlyByteBuf payload) {
        NetworkPage open = current;
        if (open != null) {
            open.accept(payload);
        }
    }

    // Widgets

    /** Creates the widgets; {@code adder} registers each with the screen. */
    public void create(Consumer<AbstractWidget> adder) {
        searchBox = new LightBox(font, 0, 0, 10, BUTTON, Component.translatable("gui.vectrum.networks.search"));
        searchBox.setMaxLength(NetworkPages.MAX_SEARCH);
        searchBox.setResponder(text -> {
            if (active && mode == Mode.LIST && !text.equals(sentSearch)) {
                page = 0;
                query();
            }
        });
        nameBox = new LightBox(font, 0, 0, 10, BUTTON, Component.translatable("gui.vectrum.networks.name"));
        nameBox.setMaxLength(WirelessTable.MAX_NAME_LENGTH);
        newButton = Button.builder(Component.translatable("gui.vectrum.networks.new"), pressed -> startCreate())
                .bounds(0, 0, 10, BUTTON).build();
        newButton.setTooltip(Tooltip.create(Component.translatable("gui.vectrum.networks.tip.new")));
        previousButton = Button.builder(Component.literal("<"), pressed -> turn(-1)).bounds(0, 0, 14, BUTTON).build();
        nextButton = Button.builder(Component.literal(">"), pressed -> turn(1)).bounds(0, 0, 14, BUTTON).build();
        for (int row = 0; row < ROWS; row++) {
            int index = row;
            editButtons[row] = Button.builder(Component.literal("..."), pressed -> startEdit(index))
                    .bounds(0, 0, 15, ROW_HEIGHT).build();
            editButtons[row].setTooltip(Tooltip.create(Component.translatable("gui.vectrum.networks.tip.edit")));
            adder.accept(editButtons[row]);
        }
        visibilityButton = Button.builder(Component.empty(), pressed -> {
            editPublic = !editPublic;
            updateVisibilityLabel();
        }).bounds(0, 0, 10, BUTTON).build();
        saveButton = Button.builder(Component.translatable("gui.vectrum.networks.save"), pressed -> save())
                .bounds(0, 0, 10, BUTTON).build();
        deleteButton = Button.builder(Component.translatable("gui.vectrum.networks.delete"), pressed -> delete())
                .bounds(0, 0, 10, BUTTON).build();
        cancelButton = Button.builder(Component.translatable("gui.vectrum.networks.cancel"), pressed -> {
            mode = Mode.LIST;
            confirmDelete = false;
            layout();
        }).bounds(0, 0, 10, BUTTON).build();
        for (AbstractWidget widget : List.of(searchBox, nameBox, newButton, previousButton, nextButton,
                visibilityButton, saveButton, deleteButton, cancelButton)) {
            adder.accept(widget);
        }
        layout();
    }

    /**
     * Sets the area of the page.
     *
     * @param left   left edge of the list
     * @param top    top edge of the search row
     * @param width  width of the list
     * @param pagerX left edge of the pager (the two page buttons) in the title row
     * @param pagerY top edge of the pager
     */
    public void place(int left, int top, int width, int pagerX, int pagerY) {
        this.left = left;
        this.top = top;
        this.width = width;
        previousButton.setX(pagerX);
        previousButton.setY(pagerY);
        nextButton.setX(pagerX + 16);
        nextButton.setY(pagerY);
        layout();
    }

    /** Whether the page is shown (it replaces the main page of the screen). */
    public boolean active() {
        return active;
    }

    /** Shows or hides the page; showing it asks the server for the first page. */
    public void setActive(boolean show) {
        if (show == active) {
            return;
        }
        active = show;
        if (show) {
            current = this;
            mode = Mode.LIST;
            page = 0;
            sentSearch = "";
            searchBox.setValue("");
            rows.clear();
            query();
        } else if (current == this) {
            current = null;
        }
        layout();
    }

    /** Called when the screen closes. */
    public void close() {
        if (current == this) {
            current = null;
        }
        active = false;
    }

    public void tick() {
        if (searchBox != null) {
            searchBox.tick();
            nameBox.tick();
        }
    }

    /** Whether a text field of the page has the keyboard. */
    public boolean canConsumeInput() {
        return active && (searchBox.canConsumeInput() || nameBox.canConsumeInput());
    }

    /** Title of the page for the title row. */
    public Component title() {
        return Component.translatable(mode == Mode.LIST ? "gui.vectrum.networks"
                : mode == Mode.CREATE ? "gui.vectrum.networks.create" : "gui.vectrum.networks.edit");
    }

    // Layout

    private void layout() {
        if (searchBox == null) {
            return;
        }
        boolean list = active && mode == Mode.LIST;
        boolean form = active && mode != Mode.LIST;
        int newWidth = Math.max(40, font.width(Component.translatable("gui.vectrum.networks.new")) + 10);
        searchBox.setX(left);
        searchBox.setY(top);
        searchBox.setWidth(width - newWidth - 2);
        newButton.setX(left + width - newWidth);
        newButton.setY(top);
        newButton.setWidth(newWidth);
        searchBox.visible = list;
        searchBox.active = list;
        newButton.visible = list;
        previousButton.visible = list;
        nextButton.visible = list;
        previousButton.active = page > 0;
        nextButton.active = page + 1 < pages;
        for (int row = 0; row < ROWS; row++) {
            editButtons[row].setX(left + width - 15);
            editButtons[row].setY(listTop() + row * ROW_HEIGHT);
            editButtons[row].visible = list && row < rows.size() && rows.get(row).mine();
        }
        nameBox.setX(left);
        nameBox.setY(top + 14);
        nameBox.setWidth(width);
        visibilityButton.setX(left);
        visibilityButton.setY(top + 34);
        visibilityButton.setWidth(width);
        int third = (width - 4) / 3;
        saveButton.setX(left);
        saveButton.setY(top + 54);
        saveButton.setWidth(mode == Mode.EDIT ? third : width / 2 - 1);
        deleteButton.setX(left + third + 2);
        deleteButton.setY(top + 54);
        deleteButton.setWidth(third);
        cancelButton.setX(mode == Mode.EDIT ? left + 2 * (third + 2) : left + width / 2 + 1);
        cancelButton.setY(top + 54);
        cancelButton.setWidth(mode == Mode.EDIT ? width - 2 * (third + 2) : width - width / 2 - 1);
        nameBox.visible = form;
        nameBox.active = form;
        visibilityButton.visible = form;
        saveButton.visible = form;
        deleteButton.visible = active && mode == Mode.EDIT;
        cancelButton.visible = form;
        if (!list) {
            searchBox.setFocused(false);
        }
        if (!form) {
            nameBox.setFocused(false);
        }
        deleteButton.setMessage(Component.translatable(confirmDelete ? "gui.vectrum.networks.delete_sure"
                : "gui.vectrum.networks.delete"));
        saveButton.setMessage(Component.translatable(mode == Mode.CREATE ? "gui.vectrum.networks.make"
                : "gui.vectrum.networks.save"));
        updateVisibilityLabel();
    }

    private int listTop() {
        return top + 17;
    }

    private void updateVisibilityLabel() {
        visibilityButton.setMessage(Component.translatable(editPublic ? "gui.vectrum.networks.is_public"
                : "gui.vectrum.networks.is_private"));
        visibilityButton.setTooltip(Tooltip.create(Component.translatable(editPublic
                ? "gui.vectrum.networks.tip.public" : "gui.vectrum.networks.tip.private")));
    }

    // Client to server

    private void query() {
        sentSearch = searchBox.getValue();
        VectrumNet.sendNetQuery(page, sentSearch);
    }

    private void turn(int step) {
        page = Math.max(0, page + step);
        query();
    }

    private void act(int action, int id, String text, boolean flag) {
        VectrumNet.sendNetAction(action, id, text, flag, page, sentSearch);
    }

    private void startCreate() {
        mode = Mode.CREATE;
        editPublic = true;
        confirmDelete = false;
        nameBox.setValue("");
        layout();
        nameBox.setFocused(true);
    }

    private void startEdit(int row) {
        if (row >= rows.size() || !rows.get(row).mine()) {
            return;
        }
        Row network = rows.get(row);
        mode = Mode.EDIT;
        editId = network.id();
        editPublic = network.isPublic();
        confirmDelete = false;
        nameBox.setValue(network.name());
        layout();
        nameBox.setFocused(true);
    }

    private void save() {
        String name = nameBox.getValue();
        if (mode == Mode.CREATE) {
            act(NetworkPages.CREATE, 0, name, editPublic);
        } else {
            act(NetworkPages.RENAME, editId, name, false);
            Row row = find(editId);
            if (row != null && row.isPublic() != editPublic) {
                act(NetworkPages.VISIBILITY, editId, "", editPublic);
            }
        }
        mode = Mode.LIST;
        layout();
    }

    private void delete() {
        if (!confirmDelete) {
            confirmDelete = true;
            layout();
            return;
        }
        act(NetworkPages.DELETE, editId, "", false);
        confirmDelete = false;
        mode = Mode.LIST;
        layout();
    }

    private Row find(int id) {
        for (Row row : rows) {
            if (row.id() == id) {
                return row;
            }
        }
        return null;
    }

    // Server to client

    private void accept(FriendlyByteBuf payload) {
        page = payload.readVarInt();
        pages = payload.readVarInt();
        int count = payload.readVarInt();
        rows.clear();
        for (int i = 0; i < count; i++) {
            int id = payload.readVarInt();
            String name = payload.readUtf(WirelessTable.MAX_NAME_LENGTH);
            String owner = payload.readUtf(64);
            boolean isPublic = payload.readBoolean();
            boolean mine = payload.readBoolean();
            boolean selected = payload.readBoolean();
            int members = payload.readVarInt();
            rows.add(new Row(id, name, owner, isPublic, mine, selected, members));
        }
        layout();
    }

    // Input

    private int rowAt(double mouseX, double mouseY) {
        if (!active || mode != Mode.LIST || mouseX < left || mouseX >= left + width - 17) {
            return -1;
        }
        int row = (int) Math.floor((mouseY - listTop()) / ROW_HEIGHT);
        return row >= 0 && row < rows.size() ? row : -1;
    }

    /** Click on a row; the widgets handle their own clicks. @return whether the click was used */
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int row = rowAt(mouseX, mouseY);
        if (row < 0) {
            return false;
        }
        Row network = rows.get(row);
        if (button == 0) {
            click();
            act(NetworkPages.TOGGLE, network.id(), "", false);
            return true;
        }
        if (button == 1 && network.mine()) {
            click();
            startEdit(row);
            return true;
        }
        return false;
    }

    private static void click() {
        net.minecraft.client.Minecraft.getInstance().getSoundManager()
                .play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    /**
     * Keys for a focused text field.
     *
     * @return {@code null} when the page does not use the key, otherwise whether it was consumed
     */
    public Boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!canConsumeInput()) {
            return null;
        }
        if (keyCode == 256 && mode != Mode.LIST) {
            mode = Mode.LIST;
            confirmDelete = false;
            layout();
            return true;
        }
        if (keyCode == 256) {
            searchBox.setFocused(false);
            return null;
        }
        if ((keyCode == 257 || keyCode == 335) && nameBox.canConsumeInput()) {
            save();
            return true;
        }
        LightBox box = nameBox.canConsumeInput() ? nameBox : searchBox;
        return box.keyPressed(keyCode, scanCode, modifiers) || box.canConsumeInput();
    }

    // Drawing

    /** Draws the list; call after the widgets. */
    public void render(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!active) {
            return;
        }
        if (mode == Mode.LIST) {
            renderList(graphics, mouseX, mouseY);
        } else {
            graphics.drawString(font, Component.translatable("gui.vectrum.networks.name"), left, top + 4, TEXT, false);
        }
        if (nameBox.visible && nameBox.getValue().isEmpty() && !nameBox.isFocused()) {
            graphics.drawString(font, Component.translatable("gui.vectrum.networks.name_hint"), nameBox.getX() + 3,
                    nameBox.getY() + 3, MUTED, false);
        }
        if (searchBox.visible && searchBox.getValue().isEmpty() && !searchBox.isFocused()) {
            graphics.drawString(font, Component.translatable("gui.vectrum.networks.search"), searchBox.getX() + 3,
                    searchBox.getY() + 3, MUTED, false);
        }
    }

    private void renderList(GuiGraphics graphics, int mouseX, int mouseY) {
        int listTop = listTop();
        int listWidth = width;
        GuiPanels.field(graphics, left, listTop - 1, listWidth, ROWS * ROW_HEIGHT + 2, false);
        if (rows.isEmpty()) {
            graphics.drawString(font, Component.translatable("gui.vectrum.networks.none"), left + 4, listTop + 3, MUTED,
                    false);
        }
        int hovered = rowAt(mouseX, mouseY);
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            int y = listTop + i * ROW_HEIGHT;
            int right = left + listWidth - (row.mine() ? 17 : 1);
            if (row.selected()) {
                graphics.fill(left + 1, y, right, y + ROW_HEIGHT, SELECTED);
            } else if (i == hovered) {
                graphics.fill(left + 1, y, right, y + ROW_HEIGHT, HOVER);
            }
            String count = Integer.toString(row.members());
            int countWidth = font.width(count);
            String tag = Component.translatable(row.isPublic() ? "gui.vectrum.networks.tag_public"
                    : "gui.vectrum.networks.tag_private").getString();
            int tagWidth = font.width(tag);
            int nameRoom = right - left - 6 - countWidth - tagWidth - 8;
            graphics.drawString(font, (row.selected() ? "✓ " : "") + font.plainSubstrByWidth(row.shownName(), nameRoom),
                    left + 3, y + 3, TEXT, false);
            graphics.drawString(font, tag, right - 3 - countWidth - 4 - tagWidth, y + 3,
                    row.isPublic() ? PUBLIC : PRIVATE, false);
            graphics.drawString(font, count, right - 3 - countWidth, y + 3, MUTED, false);
        }
        String pager = (page + 1) + "/" + pages;
        graphics.drawString(font, pager, previousButton.getX() - 3 - font.width(pager), previousButton.getY() + 3,
                MUTED, false);
        if (hovered >= 0) {
            Row row = rows.get(hovered);
            List<Component> tip = new ArrayList<>();
            tip.add(Component.literal(row.shownName() + " (#" + row.id() + ")"));
            tip.add(Component.translatable(row.isPublic() ? "gui.vectrum.networks.tip.row_public"
                    : "gui.vectrum.networks.tip.row_private").withStyle(net.minecraft.ChatFormatting.GRAY));
            if (!row.owner().isEmpty()) {
                tip.add(Component.translatable("gui.vectrum.networks.tip.owner", row.owner())
                        .withStyle(net.minecraft.ChatFormatting.GRAY));
            }
            tip.add(Component.translatable("gui.vectrum.networks.tip.members", row.members())
                    .withStyle(net.minecraft.ChatFormatting.GRAY));
            tip.add(Component.translatable(row.selected() ? "gui.vectrum.networks.tip.leave"
                    : "gui.vectrum.networks.tip.join").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
            if (row.mine()) {
                tip.add(Component.translatable("gui.vectrum.networks.tip.right_click")
                        .withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
            }
            graphics.renderComponentTooltip(font, tip, mouseX, mouseY);
        }
    }
}
