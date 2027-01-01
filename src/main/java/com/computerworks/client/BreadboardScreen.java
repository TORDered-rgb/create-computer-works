package com.computerworks.client;

import org.lwjgl.glfw.GLFW;

import com.computerworks.blockentity.BreadboardBlockEntity;
import com.computerworks.breadboard.BreadboardJumper;
import com.computerworks.breadboard.BreadboardNetlist;
import com.computerworks.breadboard.BreadboardSpec;
import com.computerworks.breadboard.BreadboardState;
import com.computerworks.breadboard.PlacedChip;
import com.computerworks.breadboard.PlacedPart;
import com.computerworks.component.CompiledChipComponent;
import com.computerworks.menu.BreadboardMenu;
import com.computerworks.network.BreadboardActionPayload;
import com.computerworks.registry.ModDataComponents;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

public class BreadboardScreen extends AbstractContainerScreen<BreadboardMenu> {
    private enum Tool { JUMPER, ERASER }

    private final BreadboardLayout.Metrics metrics = BreadboardLayout.preferred();
    private Tool tool = Tool.JUMPER;
    private int jumperColor;
    private int jumperStart = -1;
    private int jumperStartBoard = -1;
    private int viewBoard = -1;
    private String statusKey;
    private Button jumperButton;
    private Button eraserButton;

    public BreadboardScreen(BreadboardMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = metrics.imageWidth();
        this.imageHeight = metrics.imageHeight();
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = metrics.invLeft();
        this.inventoryLabelY = metrics.invTop() - 11;
    }

    public void acceptStatus(String key) {
        this.statusKey = key;
    }

    @Override
    protected void init() {
        imageWidth = metrics.imageWidth();
        imageHeight = metrics.imageHeight();
        super.init();
        leftPos = (width - imageWidth) / 2;
        BreadboardLayout.Metrics fitted = BreadboardLayout.fit(width, height);
        topPos = fitted.top();
        int panel = leftPos + metrics.panelX();
        int y = topPos + 22;
        jumperButton = addButton(panel, y, 108, "screen.computerworks.breadboard.jumper", () -> select(Tool.JUMPER));
        y += 18;
        eraserButton = addButton(panel, y, 108, "screen.computerworks.breadboard.eraser", () -> select(Tool.ERASER));
        y += 22;
        y += 44;
        addButton(panel, y, 52, "screen.computerworks.undo", this::undo);
        addButton(panel + 56, y, 52, "screen.computerworks.redo", this::redo);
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
        refreshTools();
    }

    private void refreshTools() {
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
        PacketDistributor.sendToServer(new BreadboardActionPayload(menu.getBlockPos(), viewIndex(), BreadboardActionPayload.UNDO, 0, 0, 0));
    }

    private void redo() {
        PacketDistributor.sendToServer(new BreadboardActionPayload(menu.getBlockPos(), viewIndex(), BreadboardActionPayload.REDO, 0, 0, 0));
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xFF24180F);
        graphics.fill(leftPos + 2, topPos + 2, leftPos + imageWidth - 2, topPos + imageHeight - 2, 0xFF3C2C1E);
        graphics.fill(leftPos + metrics.panelX() - 4, topPos + 16, leftPos + imageWidth - 6, topPos + metrics.invTop() - 4, 0xFF2A2118);
        drawBoard(graphics, mouseX, mouseY);
        drawColorSwatches(graphics);
        for (int slotIndex = 0; slotIndex < menu.slots.size(); slotIndex++) {
            var slot = menu.slots.get(slotIndex);
            graphics.blitSprite(net.minecraft.resources.ResourceLocation.withDefaultNamespace("container/slot"),
                    leftPos + slot.x - 1, topPos + slot.y - 1, 18, 18);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, 0xFFE8D7B0, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xFFD0C4AE, false);
        int hover = holeAt(mouseX, mouseY);
        String line = statusKey == null ? "" : Component.translatable(statusKey).getString();
        if (hover >= 0) {
            line = hoverText(hover);
        }
        graphics.drawString(font, line, 8, metrics.invTop() - 12, 0xFFE7E0D0, false);
    }

    private void drawBoard(GuiGraphics graphics, int mouseX, int mouseY) {
        BreadboardState state = boardState();
        int pitch = metrics.pitch();
        int originX = leftPos + metrics.boardX();
        int originY = topPos + metrics.boardY();
        int boardW = metrics.boardWidth();
        int boardH = metrics.boardHeight();
        graphics.fill(originX - 10, originY, originX + boardW + 2, originY + boardH, 0xFFE6D7B0);
        graphics.fill(originX - 2, originY, originX + boardW + 2, originY + 1, 0xFFC03030);
        int blueTop = BreadboardLayout.holeTop(pitch, BreadboardSpec.railHole(BreadboardSpec.RAIL_TOP_MINUS, 0)) + pitch;
        graphics.fill(originX - 2, originY + blueTop, originX + boardW + 2, originY + blueTop + 1, 0xFF3050C0);
        graphics.fill(originX - 2, originY + blueTop + 1, originX + boardW + 2, originY + blueTop + 3, 0xFF8A8478);
        int bottomRed = BreadboardLayout.bottomRailTop(pitch) - 1;
        graphics.fill(originX - 2, originY + bottomRed - 2, originX + boardW + 2, originY + bottomRed, 0xFF8A8478);
        graphics.fill(originX - 2, originY + bottomRed, originX + boardW + 2, originY + bottomRed + 1, 0xFFC03030);
        graphics.fill(originX - 2, originY + boardH - 1, originX + boardW + 2, originY + boardH, 0xFF3050C0);
        int trench = BreadboardLayout.trenchTop(pitch);
        graphics.fill(originX, originY + trench, originX + boardW, originY + trench + BreadboardLayout.trenchHeight(pitch), 0xFF8A8478);

        int hover = holeAt(mouseX, mouseY);
        boolean[] lit = new boolean[BreadboardSpec.HOLE_COUNT];
        if (hover >= 0) {
            for (int hole : BreadboardNetlist.connected(state, hover)) {
                lit[hole] = true;
            }
        }
        for (int col = 0; col < BreadboardSpec.COLS; col++) {
            if (col % 5 == 0) {
                graphics.drawString(font, Integer.toString(col + 1), originX + col * pitch, originY + blueTop + 3, 0xFF3C2C1E, false);
            }
        }
        float letterScale = Math.min(1.0F, pitch / 9.0F);
        for (int row = 0; row < BreadboardSpec.TERMINAL_ROWS; row++) {
            int y = originY + BreadboardLayout.holeTop(pitch, BreadboardSpec.terminalHole(0, row));
            graphics.pose().pushPose();
            graphics.pose().translate(originX - 8, y, 0);
            graphics.pose().scale(letterScale, letterScale, 1.0F);
            graphics.drawString(font, String.valueOf(BreadboardSpec.ROW_LETTERS[row]), 0, 0, 0xFF3C2C1E, false);
            graphics.pose().popPose();
        }
        graphics.drawString(font, "+", originX - 8, originY + BreadboardLayout.holeTop(pitch, BreadboardSpec.railHole(BreadboardSpec.RAIL_TOP_PLUS, 0)), 0xFFB02020, false);
        graphics.drawString(font, "-", originX - 8, originY + BreadboardLayout.holeTop(pitch, BreadboardSpec.railHole(BreadboardSpec.RAIL_TOP_MINUS, 0)), 0xFF2040A0, false);
        graphics.drawString(font, "+", originX - 8, originY + BreadboardLayout.holeTop(pitch, BreadboardSpec.railHole(BreadboardSpec.RAIL_BOTTOM_PLUS, 0)), 0xFFB02020, false);
        graphics.drawString(font, "-", originX - 8, originY + BreadboardLayout.holeTop(pitch, BreadboardSpec.railHole(BreadboardSpec.RAIL_BOTTOM_MINUS, 0)), 0xFF2040A0, false);

        int size = BreadboardLayout.holeSize(pitch);
        for (int hole = 0; hole < BreadboardSpec.HOLE_COUNT; hole++) {
            int x = originX + BreadboardLayout.holeLeft(pitch, hole);
            int y = originY + BreadboardLayout.holeTop(pitch, hole);
            if (lit[hole]) {
                graphics.fill(x - 1, y - 1, x + size + 1, y + size + 1, 0x88FFE08A);
            }
            graphics.fill(x, y, x + size, y + size, 0xFF3A3A3A);
        }
        for (PlacedChip chip : state.chips()) {
            drawChip(graphics, chip, 0xFF1A1A1A);
        }
        for (PlacedPart part : state.parts()) {
            drawPart(graphics, part);
        }
        drawBoardTabs(graphics);
        drawGhost(graphics, hover);
        for (BreadboardJumper jumper : state.jumpers()) {
            drawJumper(graphics, state, jumper);
        }
        if (tool == Tool.JUMPER && jumperStart >= 0) {
            int x = originX + BreadboardLayout.holeLeft(pitch, jumperStart);
            int y = originY + BreadboardLayout.holeTop(pitch, jumperStart);
            graphics.fill(x - 1, y - 1, x + size + 1, y + size + 1, 0xAAFFFFFF);
        }
    }

    private void drawChip(GuiGraphics graphics, PlacedChip chip, int color) {
        int[] holes = chip.holes();
        if (holes == null) {
            return;
        }
        int pitch = metrics.pitch();
        int x0 = leftPos + metrics.boardX() + BreadboardLayout.holeLeft(pitch, holes[0]);
        int x1 = leftPos + metrics.boardX() + BreadboardLayout.holeLeft(pitch, holes[chip.packagePins() / 2 - 1]) + BreadboardLayout.holeSize(pitch);
        int y0 = topPos + metrics.boardY() + BreadboardLayout.holeTop(pitch, holes[0]);
        int y1 = topPos + metrics.boardY() + BreadboardLayout.holeTop(pitch, holes[holes.length - 1]) + BreadboardLayout.holeSize(pitch);
        graphics.fill(x0, y0, x1, y1, color);
    }

    private void drawGhost(GuiGraphics graphics, int hover) {
        ItemStack carried = menu.getCarried();
        if (hover >= 0 && PlacedPart.kindOf(carried) != null) {
            return;
        }
        if (hover < 0 || !BreadboardState.isDip(carried) || carried.get(ModDataComponents.COMPILED_CHIP.get()) == null) {
            return;
        }
        CompiledChipComponent data = carried.get(ModDataComponents.COMPILED_CHIP.get());
        int col = BreadboardSpec.col(hover);
        boolean ok = boardState().placeFailure(col, carried) == null;
        int[] holes = BreadboardSpec.chipHoles(col, data.chip().packagePins());
        if (holes == null) {
            return;
        }
        PlacedChip ghost = new PlacedChip(col, carried);
        drawChip(graphics, ghost, ok ? 0x883DDC6A : 0x88E23B3B);
    }

    private void drawJumper(GuiGraphics graphics, BreadboardState state, BreadboardJumper jumper) {
        int pitch = metrics.pitch();
        int x0 = leftPos + metrics.boardX() + BreadboardLayout.holeLeft(pitch, jumper.from()) + 1;
        int y0 = topPos + metrics.boardY() + BreadboardLayout.holeTop(pitch, jumper.from()) + 1;
        int x1 = leftPos + metrics.boardX() + BreadboardLayout.holeLeft(pitch, jumper.to()) + 1;
        int y1 = topPos + metrics.boardY() + BreadboardLayout.holeTop(pitch, jumper.to()) + 1;
        int color = BreadboardJumper.COLORS[jumper.color()];
        int level = com.computerworks.breadboard.JumperCrossing.overlapLevel(state.jumpers(), jumper);
        if (level <= 0) {
            line(graphics, x0, y0, x1, y1, color);
            return;
        }
        int mx = (x0 + x1) / 2;
        int my = (y0 + y1) / 2 - 4 * level;
        line(graphics, x0, y0, mx, my, color);
        line(graphics, mx, my, x1, y1, color);
    }

    private static void line(GuiGraphics graphics, int x0, int y0, int x1, int y1, int color) {
        int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        for (int i = 0; i <= steps; i++) {
            int x = x0 + (x1 - x0) * i / Math.max(1, steps);
            int y = y0 + (y1 - y0) * i / Math.max(1, steps);
            graphics.fill(x, y, x + 2, y + 2, color);
        }
    }

    private void drawColorSwatches(GuiGraphics graphics) {
        int panel = leftPos + metrics.panelX();
        int y = topPos + 22 + 18 + 22;
        for (int i = 0; i < BreadboardJumper.COLORS.length; i++) {
            int x = panel + (i % 3) * 36;
            int sy = y + (i / 3) * 18;
            graphics.fill(x + 2, sy + 2, x + 30, sy + 14, BreadboardJumper.COLORS[i]);
            if (i == jumperColor) {
                graphics.fill(x, sy, x + 32, sy + 1, 0xFFFFE08A);
            }
        }
    }

    private int holeAt(double mouseX, double mouseY) {
        return BreadboardLayout.holeAt(
                metrics.pitch(),
                mouseX - (leftPos + metrics.boardX()),
                mouseY - (topPos + metrics.boardY())
        );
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
            }
        }
        return text;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int hole = holeAt(mouseX, mouseY);
        if (button == 0 && hole >= 0 && getChildAt(mouseX, mouseY).isEmpty()) {
            statusKey = null;
            ItemStack carried = menu.getCarried();
            if (!carried.isEmpty() && PlacedPart.kindOf(carried) != null) {
                int seat = PlacedPart.kindOf(carried) == PlacedPart.Kind.SLIDE ? hole : BreadboardSpec.col(hole);
                PacketDistributor.sendToServer(new BreadboardActionPayload(
                        menu.getBlockPos(), viewIndex(), BreadboardActionPayload.PLACE_CHIP, seat, 0, 0));
                return true;
            }
            if (!carried.isEmpty() && BreadboardState.isDip(carried)) {
                PacketDistributor.sendToServer(new BreadboardActionPayload(
                        menu.getBlockPos(), viewIndex(), BreadboardActionPayload.PLACE_CHIP, BreadboardSpec.col(hole), 0, 0));
                return true;
            }
            if (carried.isEmpty() && boardState().partAt(hole) != null && tool != Tool.ERASER) {
                PacketDistributor.sendToServer(new BreadboardActionPayload(
                        menu.getBlockPos(), viewIndex(), BreadboardActionPayload.TOGGLE, hole, 0, 0));
                return true;
            }
            if (carried.isEmpty() && (boardState().chipAt(hole) != null || boardState().partAt(hole) != null) && tool != Tool.ERASER && tool != Tool.JUMPER) {
                PacketDistributor.sendToServer(new BreadboardActionPayload(
                        menu.getBlockPos(), viewIndex(), BreadboardActionPayload.PICKUP_CHIP, hole, 0, 0));
                return true;
            }
            if (tool == Tool.ERASER) {
                PacketDistributor.sendToServer(new BreadboardActionPayload(
                        menu.getBlockPos(), viewIndex(), BreadboardActionPayload.REMOVE_HOLE, hole, 0, 0));
                return true;
            }
            if (tool == Tool.JUMPER && carried.isEmpty()) {
                if (jumperStart < 0) {
                    jumperStart = hole;
                    jumperStartBoard = viewIndex();
                } else if (jumperStartBoard == viewIndex()) {
                    PacketDistributor.sendToServer(new BreadboardActionPayload(
                            menu.getBlockPos(), viewIndex(), BreadboardActionPayload.ADD_JUMPER, jumperStart, hole, jumperColor));
                    jumperStart = -1;
                    jumperStartBoard = -1;
                } else {
                    PacketDistributor.sendToServer(new BreadboardActionPayload(
                            menu.getBlockPos(), jumperStartBoard, BreadboardActionPayload.ADD_CROSS, jumperStart, hole, viewIndex() | (jumperColor << 8)));
                    jumperStart = -1;
                    jumperStartBoard = -1;
                }
                return true;
            }
        }
        if (button == 0 && clickSwatch(mouseX, mouseY)) {
            return true;
        }
        if (button == 0 && clickTab(mouseX, mouseY)) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean clickSwatch(double mouseX, double mouseY) {
        int panel = leftPos + metrics.panelX();
        int y = topPos + 22 + 18 + 22;
        for (int i = 0; i < BreadboardJumper.COLORS.length; i++) {
            int x = panel + (i % 3) * 36;
            int sy = y + (i / 3) * 18;
            if (mouseX >= x && mouseX < x + 32 && mouseY >= sy && mouseY < sy + 16) {
                jumperColor = i;
                return true;
            }
        }
        return false;
    }

    private boolean clickTab(double mouseX, double mouseY) {
        int count = boardCount();
        if (count <= 1) {
            return false;
        }
        int y = topPos + metrics.invTop() - 28;
        for (int i = 0; i < count; i++) {
            int x = leftPos + 8 + i * 36;
            if (mouseX >= x && mouseX < x + 32 && mouseY >= y && mouseY < y + 12) {
                viewBoard = i;
                return true;
            }
        }
        return false;
    }

    private void drawBoardTabs(GuiGraphics graphics) {
        int count = boardCount();
        if (count <= 1) {
            return;
        }
        int y = topPos + metrics.invTop() - 28;
        for (int i = 0; i < count; i++) {
            int x = leftPos + 8 + i * 36;
            graphics.fill(x, y, x + 32, y + 12, i == viewIndex() ? 0xFF5A4632 : 0xFF2A2118);
            graphics.drawString(font, Integer.toString(i + 1), x + 12, y + 2, 0xFFE8D7B0, false);
        }
    }

    private void drawPart(GuiGraphics graphics, PlacedPart part) {
        int[] holes = part.holes();
        if (holes == null) {
            return;
        }
        int pitch = metrics.pitch();
        int color = part.kind() == PlacedPart.Kind.SLIDE ? 0xFFB0B4BA : 0xFFB02020;
        int x0 = leftPos + metrics.boardX() + BreadboardLayout.holeLeft(pitch, holes[0]);
        int y0 = topPos + metrics.boardY() + BreadboardLayout.holeTop(pitch, holes[0]);
        int x1 = leftPos + metrics.boardX() + BreadboardLayout.holeLeft(pitch, holes[holes.length - 1]) + BreadboardLayout.holeSize(pitch);
        int y1 = topPos + metrics.boardY() + BreadboardLayout.holeTop(pitch, holes[holes.length - 1]) + BreadboardLayout.holeSize(pitch);
        graphics.fill(Math.min(x0, x1), Math.min(y0, y1), Math.max(x0, x1), Math.max(y0, y1), color);
        if (part.kind() != PlacedPart.Kind.SLIDE) {
            int half = part.packagePins() / 2;
            for (int i = 0; i < half; i++) {
                int hx = leftPos + metrics.boardX() + BreadboardLayout.holeLeft(pitch, holes[i]);
                int hy = topPos + metrics.boardY() + BreadboardLayout.holeTop(pitch, holes[i]) + (part.leverOn(i) ? 0 : pitch / 2);
                graphics.fill(hx, hy, hx + 3, hy + 3, 0xFFF2F2F2);
            }
        }
    }

    private int viewIndex() {
        return viewBoard < 0 ? menu.boardIndex() : viewBoard;
    }

    private int boardCount() {
        if (minecraft == null || minecraft.level == null) {
            return 1;
        }
        if (minecraft.level.getBlockEntity(menu.getBlockPos()) instanceof BreadboardBlockEntity board) {
            return Math.max(1, board.boardCount());
        }
        return 1;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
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

    private BreadboardState boardState() {
        if (minecraft == null || minecraft.level == null) {
            return new BreadboardState();
        }
        if (minecraft.level.getBlockEntity(menu.getBlockPos()) instanceof BreadboardBlockEntity board) {
            return board.state(viewIndex());
        }
        return new BreadboardState();
    }
}
