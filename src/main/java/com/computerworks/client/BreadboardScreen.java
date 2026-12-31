package com.computerworks.client;

import java.util.ArrayList;
import java.util.List;

import org.lwjgl.glfw.GLFW;

import com.computerworks.blockentity.BreadboardBlockEntity;
import com.computerworks.breadboard.BreadboardJumper;
import com.computerworks.breadboard.BreadboardNetlist;
import com.computerworks.breadboard.BreadboardSpec;
import com.computerworks.breadboard.BreadboardState;
import com.computerworks.breadboard.PlacedChip;
import com.computerworks.component.CompiledChipComponent;
import com.computerworks.menu.BreadboardMenu;
import com.computerworks.network.BreadboardActionPayload;
import com.computerworks.registry.ModDataComponents;
import com.computerworks.registry.ModItems;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

public class BreadboardScreen extends AbstractContainerScreen<BreadboardMenu> {
    private enum Tool { CHIP, JUMPER, ERASER }

    private BreadboardLayout.Metrics metrics = BreadboardLayout.fit(1920, 1080);
    private Tool tool = Tool.JUMPER;
    private int jumperColor;
    private int jumperStart = -1;
    private boolean pickerOpen;
    private int pendingCol = -1;
    private String statusKey;
    private Button chipButton;
    private Button jumperButton;
    private Button eraserButton;

    public BreadboardScreen(BreadboardMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = BreadboardLayout.PREFERRED_WIDTH;
        this.imageHeight = BreadboardLayout.PREFERRED_HEIGHT;
        this.titleLabelX = 8;
        this.titleLabelY = 6;
    }

    public void acceptStatus(String key) {
        this.statusKey = key;
    }

    @Override
    protected void init() {
        metrics = BreadboardLayout.fit(width, height);
        imageWidth = metrics.imageWidth();
        imageHeight = metrics.imageHeight();
        super.init();
        leftPos = (width - imageWidth) / 2;
        topPos = metrics.top();
        int panel = leftPos + metrics.panelX();
        int y = topPos + 24;
        chipButton = addButton(panel, y, 120, "screen.computerworks.breadboard.chip", () -> select(Tool.CHIP));
        y += 18;
        jumperButton = addButton(panel, y, 120, "screen.computerworks.breadboard.jumper", () -> select(Tool.JUMPER));
        y += 18;
        eraserButton = addButton(panel, y, 120, "screen.computerworks.breadboard.eraser", () -> select(Tool.ERASER));
        y += 22;
        for (int i = 0; i < BreadboardJumper.COLORS.length; i++) {
            int color = i;
            addRenderableWidget(Button.builder(Component.literal(" "), button -> jumperColor = color)
                    .bounds(panel + (i % 3) * 40, y + (i / 3) * 18, 36, 16)
                    .build());
        }
        y += 40;
        addButton(panel, y, 58, "screen.computerworks.undo", this::undo);
        addButton(panel + 62, y, 58, "screen.computerworks.redo", this::redo);
        refreshTools();
    }

    private Button addButton(int x, int y, int width, String key, Runnable press) {
        return addRenderableWidget(Button.builder(Component.translatable(key), button -> press.run())
                .bounds(x, y, width, 16)
                .build());
    }

    private void select(Tool next) {
        tool = tool == next ? null : next;
        jumperStart = -1;
        pickerOpen = false;
        refreshTools();
    }

    private void refreshTools() {
        mark(chipButton, Tool.CHIP, "screen.computerworks.breadboard.chip");
        mark(jumperButton, Tool.JUMPER, "screen.computerworks.breadboard.jumper");
        mark(eraserButton, Tool.ERASER, "screen.computerworks.breadboard.eraser");
    }

    private void mark(Button button, Tool value, String key) {
        if (button == null) {
            return;
        }
        Component label = Component.translatable(key);
        if (tool == value) {
            label = Component.literal("● ").append(label);
        }
        button.setMessage(label);
    }

    private void undo() {
        PacketDistributor.sendToServer(new BreadboardActionPayload(menu.getBlockPos(), BreadboardActionPayload.UNDO, 0, 0, 0));
    }

    private void redo() {
        PacketDistributor.sendToServer(new BreadboardActionPayload(menu.getBlockPos(), BreadboardActionPayload.REDO, 0, 0, 0));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        if (pickerOpen) {
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 400);
            drawPicker(graphics, mouseX, mouseY);
            graphics.pose().popPose();
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xFF24180F);
        graphics.fill(leftPos + 2, topPos + 2, leftPos + imageWidth - 2, topPos + imageHeight - 2, 0xFF3C2C1E);
        graphics.fill(leftPos + metrics.panelX() - 4, topPos + 16, leftPos + imageWidth - 6, topPos + imageHeight - 8, 0xFF2A2118);
        drawBoard(graphics, mouseX, mouseY);
        drawColorSwatches(graphics);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, 0xFFE8D7B0, false);
        int hover = holeAt(mouseX, mouseY);
        String line = statusKey == null ? "" : Component.translatable(statusKey).getString();
        if (hover >= 0) {
            line = hoverText(hover);
        }
        graphics.drawString(font, line, 8, imageHeight - 14, 0xFFE7E0D0, false);
    }

    private void drawBoard(GuiGraphics graphics, int mouseX, int mouseY) {
        BreadboardState state = boardState();
        int pitch = metrics.pitch();
        int originX = leftPos + metrics.boardX();
        int originY = topPos + metrics.boardY();
        graphics.fill(originX - 4, originY - 14, originX + metrics.boardWidth() + 4, originY + metrics.boardHeight() + 4, 0xFFE8E0C8);
        int hover = holeAt(mouseX, mouseY);
        boolean[] lit = new boolean[BreadboardSpec.HOLE_COUNT];
        if (hover >= 0) {
            for (int hole : BreadboardNetlist.connected(state, hover)) {
                lit[hole] = true;
            }
        }
        for (int col = 0; col < BreadboardSpec.COLS; col++) {
            if (col % 5 == 0 || col == BreadboardSpec.COLS - 1) {
                graphics.drawString(font, Integer.toString(col + 1), originX + col * pitch, originY - 12, 0xFF3C2C1E, false);
            }
        }
        for (int hole = 0; hole < BreadboardSpec.HOLE_COUNT; hole++) {
            int x = holeX(hole);
            int y = holeY(hole);
            int color = holeColor(hole);
            if (lit[hole]) {
                graphics.fill(x - 1, y - 1, x + Math.max(2, pitch - 1), y + Math.max(2, pitch - 1), 0x88FFE08A);
            }
            graphics.fill(x, y, x + Math.max(1, pitch - 2), y + Math.max(1, pitch - 2), color);
        }
        for (int row = 0; row < BreadboardSpec.TERMINAL_ROWS; row++) {
            graphics.drawString(font, String.valueOf(BreadboardSpec.ROW_LETTERS[row]), originX - 12, holeY(BreadboardSpec.terminalHole(0, row)), 0xFF3C2C1E, false);
        }
        graphics.drawString(font, "+", originX - 12, holeY(BreadboardSpec.railHole(BreadboardSpec.RAIL_TOP_PLUS, 0)), 0xFFB02020, false);
        graphics.drawString(font, "-", originX - 12, holeY(BreadboardSpec.railHole(BreadboardSpec.RAIL_TOP_MINUS, 0)), 0xFF2040A0, false);
        graphics.drawString(font, "+", originX - 12, holeY(BreadboardSpec.railHole(BreadboardSpec.RAIL_BOTTOM_PLUS, 0)), 0xFFB02020, false);
        graphics.drawString(font, "-", originX - 12, holeY(BreadboardSpec.railHole(BreadboardSpec.RAIL_BOTTOM_MINUS, 0)), 0xFF2040A0, false);

        for (PlacedChip chip : state.chips()) {
            int[] holes = chip.holes();
            if (holes == null || holes.length == 0) {
                continue;
            }
            int x0 = holeX(holes[0]) - 1;
            int x1 = holeX(holes[chip.packagePins() / 2 - 1]) + pitch;
            int y0 = holeY(holes[0]) - 1;
            int y1 = holeY(holes[holes.length - 1]) + pitch;
            graphics.fill(x0, y0, x1, y1, 0xCC2A2A2A);
            if (pitch >= 5) {
                graphics.drawString(font, "DIP-" + chip.packagePins(), x0 + 2, (y0 + y1) / 2 - 4, 0xFFE8E0C8, false);
            }
        }
        for (BreadboardJumper jumper : state.jumpers()) {
            drawJumper(graphics, jumper);
        }
        if (tool == Tool.JUMPER && jumperStart >= 0) {
            int x = holeX(jumperStart);
            int y = holeY(jumperStart);
            graphics.fill(x - 1, y - 1, x + pitch - 1, y + pitch - 1, 0xAAFFFFFF);
        }
    }

    private void drawJumper(GuiGraphics graphics, BreadboardJumper jumper) {
        int x0 = holeX(jumper.from()) + metrics.pitch() / 2;
        int y0 = holeY(jumper.from()) + metrics.pitch() / 2;
        int x1 = holeX(jumper.to()) + metrics.pitch() / 2;
        int y1 = holeY(jumper.to()) + metrics.pitch() / 2;
        int color = BreadboardJumper.COLORS[jumper.color()];
        int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        for (int i = 0; i <= steps; i++) {
            int x = x0 + (x1 - x0) * i / Math.max(1, steps);
            int y = y0 + (y1 - y0) * i / Math.max(1, steps);
            graphics.fill(x, y, x + 2, y + 2, color);
        }
    }

    private void drawColorSwatches(GuiGraphics graphics) {
        int panel = leftPos + metrics.panelX();
        int y = topPos + 24 + 18 * 3 + 22;
        for (int i = 0; i < BreadboardJumper.COLORS.length; i++) {
            int x = panel + (i % 3) * 40;
            int sy = y + (i / 3) * 18;
            graphics.fill(x + 2, sy + 2, x + 34, sy + 14, BreadboardJumper.COLORS[i]);
            if (i == jumperColor) {
                graphics.fill(x, sy, x + 36, sy + 1, 0xFFFFE08A);
                graphics.fill(x, sy + 15, x + 36, sy + 16, 0xFFFFE08A);
            }
        }
    }

    private int holeColor(int hole) {
        if (!BreadboardSpec.terminal(hole)) {
            return BreadboardSpec.rail(hole) == BreadboardSpec.RAIL_TOP_PLUS || BreadboardSpec.rail(hole) == BreadboardSpec.RAIL_BOTTOM_PLUS
                    ? 0xFFC04040 : 0xFF3050B0;
        }
        return 0xFF5A5348;
    }

    private int holeX(int hole) {
        return leftPos + metrics.boardX() + BreadboardSpec.col(hole) * metrics.pitch();
    }

    private int holeY(int hole) {
        int pitch = metrics.pitch();
        int origin = topPos + metrics.boardY();
        if (!BreadboardSpec.terminal(hole)) {
            int rail = BreadboardSpec.rail(hole);
            int row = switch (rail) {
                case BreadboardSpec.RAIL_TOP_PLUS -> 0;
                case BreadboardSpec.RAIL_TOP_MINUS -> 1;
                case BreadboardSpec.RAIL_BOTTOM_PLUS -> 15;
                default -> 16;
            };
            return origin + row * pitch;
        }
        int row = BreadboardSpec.row(hole);
        int visual = row <= BreadboardSpec.ROW_E ? 3 + row : 4 + row;
        return origin + visual * pitch;
    }

    private int holeAt(double mouseX, double mouseY) {
        int pitch = metrics.pitch();
        for (int hole = 0; hole < BreadboardSpec.HOLE_COUNT; hole++) {
            int x = holeX(hole);
            int y = holeY(hole);
            if (mouseX >= x && mouseX < x + pitch && mouseY >= y && mouseY < y + pitch) {
                return hole;
            }
        }
        return -1;
    }

    private String hoverText(int hole) {
        BreadboardState state = boardState();
        PlacedChip chip = state.chipAt(hole);
        String text = BreadboardSpec.holeName(hole);
        if (chip != null) {
            int pin = chip.packagePinAt(hole);
            String pinName = chip.pinName(pin);
            text = text + "  DIP-" + chip.packagePins() + " pin " + pin;
            if (!pinName.isEmpty()) {
                text = text + " " + pinName;
            } else if (!chip.chipName().isEmpty()) {
                text = text + " " + chip.chipName();
            }
        }
        return text;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (pickerOpen) {
            handlePickerClick(mouseX, mouseY);
            return true;
        }
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button != 0 || tool == null) {
            return false;
        }
        int hole = holeAt(mouseX, mouseY);
        if (hole < 0) {
            return false;
        }
        statusKey = null;
        if (tool == Tool.ERASER) {
            PacketDistributor.sendToServer(new BreadboardActionPayload(menu.getBlockPos(), BreadboardActionPayload.REMOVE_HOLE, hole, 0, 0));
            return true;
        }
        if (tool == Tool.JUMPER) {
            if (jumperStart < 0) {
                jumperStart = hole;
            } else {
                PacketDistributor.sendToServer(new BreadboardActionPayload(menu.getBlockPos(), BreadboardActionPayload.ADD_JUMPER, jumperStart, hole, jumperColor));
                jumperStart = -1;
            }
            return true;
        }
        if (tool == Tool.CHIP) {
            if (!BreadboardSpec.trenchSide(hole)) {
                statusKey = "message.computerworks.breadboard_trench";
                return true;
            }
            pendingCol = BreadboardSpec.col(hole);
            pickerOpen = true;
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && pickerOpen) {
            pickerOpen = false;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_Z && hasControlDown()) {
            undo();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_Y && hasControlDown()) {
            redo();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void drawPicker(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = leftPos + 16;
        int y = topPos + 28;
        int w = Math.min(220, imageWidth - 32);
        int h = Math.min(160, imageHeight - 48);
        graphics.fill(x, y, x + w, y + h, 0xF2141C22);
        graphics.drawString(font, Component.translatable("screen.computerworks.breadboard.picker"), x + 6, y + 6, 0xFFE7E0D0, false);
        List<ChipChoice> choices = chipChoices();
        if (choices.isEmpty()) {
            graphics.drawString(font, Component.translatable("screen.computerworks.breadboard.picker_empty"), x + 6, y + 24, 0xFFC8BBA4, false);
            return;
        }
        for (int i = 0; i < choices.size() && i < 8; i++) {
            int row = y + 22 + i * 16;
            int color = mouseY >= row && mouseY < row + 16 ? 0xFF9AD7FF : 0xFFE7E0D0;
            graphics.drawString(font, font.plainSubstrByWidth(choices.get(i).label, w - 12), x + 6, row + 3, color, false);
        }
    }

    private void handlePickerClick(double mouseX, double mouseY) {
        int x = leftPos + 16;
        int y = topPos + 28;
        int w = Math.min(220, imageWidth - 32);
        int h = Math.min(160, imageHeight - 48);
        if (mouseX < x || mouseY < y || mouseX > x + w || mouseY > y + h) {
            pickerOpen = false;
            return;
        }
        List<ChipChoice> choices = chipChoices();
        for (int i = 0; i < choices.size() && i < 8; i++) {
            int row = y + 22 + i * 16;
            if (mouseY >= row && mouseY < row + 16) {
                PacketDistributor.sendToServer(new BreadboardActionPayload(
                        menu.getBlockPos(), BreadboardActionPayload.PLACE_CHIP, choices.get(i).slot, pendingCol, 0));
                pickerOpen = false;
                return;
            }
        }
    }

    private List<ChipChoice> chipChoices() {
        List<ChipChoice> choices = new ArrayList<>();
        if (minecraft == null || minecraft.player == null) {
            return choices;
        }
        Inventory inventory = minecraft.player.getInventory();
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!BreadboardState.isDip(stack)) {
                continue;
            }
            CompiledChipComponent data = stack.get(ModDataComponents.COMPILED_CHIP.get());
            if (data == null) {
                continue;
            }
            String name = data.name().isEmpty() ? Component.translatable("screen.computerworks.untitled").getString() : data.name();
            choices.add(new ChipChoice(slot, name + "  DIP-" + data.chip().packagePins()));
        }
        return choices;
    }

    private BreadboardState boardState() {
        if (minecraft == null || minecraft.level == null) {
            return new BreadboardState();
        }
        if (minecraft.level.getBlockEntity(menu.getBlockPos()) instanceof BreadboardBlockEntity board) {
            return board.state();
        }
        return new BreadboardState();
    }

    private record ChipChoice(int slot, String label) {
    }
}
