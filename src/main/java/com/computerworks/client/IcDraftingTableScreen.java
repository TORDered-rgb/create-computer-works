package com.computerworks.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.lwjgl.glfw.GLFW;

import com.computerworks.blueprint.BlueprintMessages;
import com.computerworks.blueprint.BlueprintSync;
import com.computerworks.blueprint.BlueprintText;
import com.computerworks.blueprint.ChipAutotest;
import com.computerworks.blueprint.ChipClipboard;
import com.computerworks.blueprint.ChipEditor;
import com.computerworks.blueprint.ChipLayout;
import com.computerworks.blueprint.ChipLogicSimulator;
import com.computerworks.blueprint.ChipNetlist;
import com.computerworks.blueprint.ChipNetlistAnalyzer;
import com.computerworks.blueprint.ChipTemplate;
import com.computerworks.blueprint.DipDiagram;
import com.computerworks.blueprint.DipPackage;
import com.computerworks.blueprint.DipPinEdit;
import com.computerworks.blueprint.DipPinMap;
import com.computerworks.blueprint.Diffusion;
import com.computerworks.blueprint.DrcWarning;
import com.computerworks.blueprint.EditResult;
import com.computerworks.blueprint.LayerVisibility;
import com.computerworks.blueprint.LogicState;
import com.computerworks.blueprint.MosfetGeometry;
import com.computerworks.blueprint.MosfetType;
import com.computerworks.blueprint.Pin;
import com.computerworks.blueprint.PinMarker;
import com.computerworks.blueprint.PinType;
import com.computerworks.blueprint.Point;
import com.computerworks.blueprint.Rotation;
import com.computerworks.blueprint.TemplateCodec;
import com.computerworks.blueprint.Tool;
import com.computerworks.blueprint.TruthSymbol;
import com.computerworks.blueprint.TruthTable;
import com.computerworks.component.ChipBlueprintComponent;
import com.computerworks.menu.IcDraftingTableMenu;
import com.computerworks.network.BlueprintSlotPayload;
import com.computerworks.network.CompileBlueprintPayload;
import com.computerworks.network.CompileResultPayload;
import com.computerworks.network.TemplateActionPayload;
import com.computerworks.registry.ModItems;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

public class IcDraftingTableScreen extends AbstractContainerScreen<IcDraftingTableMenu> {
    private static final ResourceLocation SLOT_SPRITE = ResourceLocation.withDefaultNamespace("container/slot");
    private static final int N_COLOR = 0xFF3DDC6A;
    private static final int P_COLOR = 0xFFE56AD8;
    private static final int GATE_COLOR = 0xFFE23B3B;
    private static final int POLY_COLOR = 0xFFD08030;
    private static final int VIA_COLOR = 0xFFFFF2B0;
    private static final int PIN_COLOR = 0xFFFFC857;
    private static final int MARKER_COLOR = 0xFFFFFFFF;
    private static final int[] METAL_COLORS = {
            0xFF4C8DFF, 0xFF3DDCFF, 0xFF2BB8A0, 0xFFE0A030,
            0xFFE07A30, 0xFFE070C0, 0xFF9A70E0, 0xFFB0C4FF
    };
    private static final String[] HELP_KEYS = {
            "screen.computerworks.help.tools",
            "screen.computerworks.help.layers",
            "screen.computerworks.help.conductor",
            "screen.computerworks.help.mosfet",
            "screen.computerworks.help.via",
            "screen.computerworks.help.pass",
            "screen.computerworks.help.select",
            "screen.computerworks.help.library",
            "screen.computerworks.help.test",
            "screen.computerworks.help.drc",
            "screen.computerworks.help.dip",
            "screen.computerworks.help.die",
            "screen.computerworks.help.production",
            "screen.computerworks.help.keys"
    };

    private final Map<Tool, Button> toolButtons = new EnumMap<>(Tool.class);
    private final Deque<Snapshot> undo = new ArrayDeque<>();
    private final Deque<Snapshot> redo = new ArrayDeque<>();
    private final ChipLogicSimulator simulator = new ChipLogicSimulator();
    private final List<Button> metalButtons = new ArrayList<>();
    private final List<Button> dieButtons = new ArrayList<>();
    private final CanvasView view = new CanvasView();
    private DraftingTableLayout.Metrics metrics = DraftingTableLayout.fit(1920, 1080);

    private EditBox titleBox;
    private EditBox pinBox;
    private EditBox templateNameBox;
    private EditBox templateDescBox;
    private EditBox pinNameBox;
    private EditBox lidTextBox;
    private final LidEditor lidEditor = new LidEditor();
    private Button rotationButton;
    private Button diffusionToggle;
    private Button gateToggle;
    private Button polyToggle;
    private Button metalVisibleToggle;
    private Button undoButton;
    private Button redoButton;
    private Button clearButton;
    private Button testButton;
    private Button stepButton;
    private Button helpButton;
    private Button pinTypeButton;
    private Button libraryButton;
    private Button saveTemplateButton;
    private Button autotestButton;
    private Button truthButton;
    private Button dipButton;
    private Button compileButton;

    private ChipLayout layout = ChipLayout.empty();
    private ChipNetlist stats = ChipNetlistAnalyzer.analyze(layout);
    private final BlueprintSync sync = new BlueprintSync();
    private String committedName = "";
    private Tool tool;
    private boolean libraryPaste;
    private Rotation rotation = Rotation.HORIZONTAL;
    private PinType pinType = PinType.INPUT;
    private int activeMetal;
    private boolean showDiffusion = true;
    private boolean showGate = true;
    private boolean showPoly = true;
    private boolean showVia = true;
    private final boolean[] showMetal = new boolean[ChipLayout.MAX_METAL_LAYERS];
    private boolean editable;
    private boolean painting;
    private boolean strokeUndo;
    private boolean stamped;
    private boolean testMode;
    private boolean helpOpen;
    private boolean libraryOpen;
    private boolean pickerOpen;
    private boolean templateDialog;
    private boolean truthOpen;
    private boolean dipOpen;
    private int dipSelectedPin;
    private int helpScroll;
    private boolean pinDialog;
    private boolean shrinkConfirm;
    private boolean removeArmed;
    private String libraryRenameId;
    private int pinEditX = -1;
    private int pinEditY = -1;
    private PinType pinEditType = PinType.INPUT;
    private int testTicks;
    private int paintButton;
    private int lastX = -1;
    private int lastY = -1;
    private int selX0 = -1;
    private int selY0 = -1;
    private int selX1 = -1;
    private int selY1 = -1;
    private ChipClipboard clipboard;
    private boolean pasting;
    private int pasteX;
    private int pasteY;
    private ChipTemplate pendingTemplate;
    private TruthTable draftTable = TruthTable.empty();
    private ChipAutotest.AutotestResult autotestResult;
    private String statusKey;
    private int statusArg;
    private boolean statusOk;
    private long statusUntil;
    private int builtLayers = -1;
    private int pendingDieSize = -1;
    private boolean panning;
    private double panX;
    private double panY;

    public IcDraftingTableScreen(IcDraftingTableMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = IcDraftingTableMenu.IMAGE_WIDTH;
        this.imageHeight = IcDraftingTableMenu.IMAGE_HEIGHT;
        this.titleLabelX = 8;
        this.titleLabelY = 4;
        for (int i = 0; i < showMetal.length; i++) {
            showMetal[i] = true;
        }
    }

    @Override
    protected void init() {
        metrics = DraftingTableLayout.fit(width, height);
        imageWidth = metrics.imageWidth();
        imageHeight = metrics.imageHeight();
        view.setViewport(metrics.canvas());
        super.init();
        leftPos = (width - imageWidth) / 2;
        topPos = metrics.top();
        metalButtons.clear();
        dieButtons.clear();
        int panel = leftPos + metrics.panelX();
        titleBox = field(panel, topPos + metrics.titleBoxY(), 136, "screen.computerworks.title_label", BlueprintText.NAME_LIMIT);
        titleBox.setHint(Component.translatable("screen.computerworks.untitled"));
        titleBox.setValue(committedName);
        addRenderableWidget(titleBox);

        int y = topPos + metrics.toolY();
        int row = metrics.row();
        addTool(Tool.NMOS, "screen.computerworks.tool.nmos", "screen.computerworks.tip.nmos", panel, y, 44);
        addTool(Tool.PMOS, "screen.computerworks.tool.pmos", "screen.computerworks.tip.pmos", panel + 46, y, 44);
        rotationButton = addButton(rotationLabel(), "screen.computerworks.tip.rotate", panel + 92, y, 44, button -> toggleRotation());
        y += row;
        addTool(Tool.CONDUCTOR, "screen.computerworks.tool.conductor", "screen.computerworks.tip.conductor", panel, y, 44);
        addTool(Tool.POLY, "screen.computerworks.tool.poly", "screen.computerworks.tip.poly", panel + 46, y, 44);
        addTool(Tool.VIA, "screen.computerworks.tool.via", "screen.computerworks.tip.via", panel + 92, y, 44);
        y += row;
        addTool(Tool.PIN, "screen.computerworks.tool.pin", "screen.computerworks.tip.pin", panel, y, 44);
        addTool(Tool.ERASER, "screen.computerworks.tool.eraser", "screen.computerworks.tip.eraser", panel + 46, y, 44);
        addTool(Tool.SELECT, "screen.computerworks.tool.select", "screen.computerworks.tip.select", panel + 92, y, 44);
        y += row;
        addTool(Tool.MARKER, "screen.computerworks.tool.marker", "screen.computerworks.tip.marker", panel, y, 136);
        y += row;
        testButton = addButton(Component.translatable("screen.computerworks.test"), "screen.computerworks.tip.test", panel, y, 44, button -> toggleTest());
        stepButton = addButton(Component.translatable("screen.computerworks.step"), "screen.computerworks.tip.step", panel + 46, y, 44, button -> stepTest());
        helpButton = addButton(Component.translatable("screen.computerworks.help"), "screen.computerworks.tip.help", panel + 92, y, 44, button -> {
            boolean open = !helpOpen;
            closeOverlays();
            helpOpen = open;
            helpScroll = 0;
        });
        y += row;
        undoButton = addButton(Component.translatable("screen.computerworks.undo"), "screen.computerworks.tip.undo", panel, y, 44, button -> undo());
        redoButton = addButton(Component.translatable("screen.computerworks.redo"), "screen.computerworks.tip.redo", panel + 46, y, 44, button -> redo());
        clearButton = addButton(Component.translatable("screen.computerworks.clear"), "screen.computerworks.tip.clear", panel + 92, y, 44, button -> clear());
        y += row;
        diffusionToggle = addButton(layerLabel("screen.computerworks.layer.diffusion", showDiffusion), "screen.computerworks.tip.layer_diffusion", panel, y, 22, button -> {
            showDiffusion = !showDiffusion;
            refreshLayers();
        });
        gateToggle = addButton(layerLabel("screen.computerworks.layer.gate", showGate), "screen.computerworks.tip.layer_gate", panel + 23, y, 22, button -> {
            showGate = !showGate;
            refreshLayers();
        });
        polyToggle = addButton(layerLabel("screen.computerworks.layer.poly", showPoly), "screen.computerworks.tip.layer_poly", panel + 46, y, 22, button -> {
            showPoly = !showPoly;
            refreshLayers();
        });
        metalVisibleToggle = addButton(Component.literal(showMetal[activeMetal] ? "●M" : "○M"), "screen.computerworks.tip.layer_metal", panel + 69, y, 28, button -> {
            showMetal[activeMetal] = !showMetal[activeMetal];
            refreshLayers();
        });
        addButton(Component.translatable("screen.computerworks.layer.add"), "screen.computerworks.tip.layer_add", panel + 98, y, 18, button -> addLayer());
        addButton(Component.translatable("screen.computerworks.layer.remove"), "screen.computerworks.tip.layer_remove", panel + 117, y, 19, button -> removeLayer());
        y += row;
        int layers = Math.max(1, layout.metalLayers());
        builtLayers = layers;
        int metalWidth = Math.max(14, 136 / layers);
        for (int layer = 0; layer < layers; layer++) {
            int index = layer;
            Button button = addButton(metalLabel(index), "screen.computerworks.tip.layer_metal", panel + layer * metalWidth, y, metalWidth - 1, pressed -> {
                activeMetal = index;
                tool = Tool.CONDUCTOR;
                refreshTools();
                refreshLayers();
            });
            metalButtons.add(button);
        }
        y += row;
        pinBox = field(panel, topPos + metrics.pinY(), 88, "screen.computerworks.pin_label", BlueprintText.PIN_NAME_LIMIT);
        pinBox.setHint(Component.literal("P1"));
        addRenderableWidget(pinBox);
        pinTypeButton = addButton(pinTypeLabel(), "screen.computerworks.tip.pin_type", panel + 90, topPos + metrics.pinY(), 46, button -> cyclePinType());
        y = topPos + metrics.libraryY();
        libraryButton = addButton(Component.translatable("screen.computerworks.library"), "screen.computerworks.tip.library", panel, y, 32, button -> {
            boolean open = !libraryOpen;
            closeOverlays();
            libraryOpen = open;
        });
        saveTemplateButton = addButton(Component.translatable("screen.computerworks.save_template"), "screen.computerworks.tip.save_template", panel + 34, y, 34, button -> openTemplateDialog());
        autotestButton = addButton(Component.translatable("screen.computerworks.autotest"), "screen.computerworks.tip.autotest", panel + 70, y, 32, button -> runBlueprintAutotest());
        truthButton = addButton(Component.translatable("screen.computerworks.truth"), "screen.computerworks.tip.truth", panel + 104, y, 32, button -> openTruth());
        dipButton = addButton(Component.translatable("screen.computerworks.dip"), "screen.computerworks.tip.dip", panel, topPos + metrics.dipY(), 40, button -> {
            boolean open = !dipOpen;
            closeOverlays();
            dipOpen = open;
            if (dipOpen) {
                dipSelectedPin = 0;
                repairDipMap();
                lidEditor.setLidTab(false);
            } else {
                lidEditor.setLidTab(false);
            }
        });
        compileButton = addButton(
                Component.translatable("screen.computerworks.compile"),
                "screen.computerworks.tip.compile",
                leftPos + IcDraftingTableMenu.COMPILE_X,
                topPos + metrics.dipY(),
                IcDraftingTableMenu.COMPILE_WIDTH,
                button -> compileInTable()
        );
        int dieX = panel;
        for (int size : ChipLayout.DIE_SIZES) {
            int chosen = size;
            Button button = addButton(Component.literal(Integer.toString(size)), "screen.computerworks.tip.die", dieX, topPos + metrics.dieY(), 22, pressed -> chooseDie(chosen));
            dieButtons.add(button);
            dieX += 23;
        }
        addButton(Component.literal("1:1"), "screen.computerworks.tip.fit", panel + 115, topPos + metrics.dieY(), 21, pressed -> view.fit(layout.size()));

        templateNameBox = field(leftPos + 28, topPos + 48, 160, "screen.computerworks.template_name", BlueprintText.NAME_LIMIT);
        templateDescBox = field(leftPos + 28, topPos + 78, 160, "screen.computerworks.template_desc", 160);
        templateNameBox.visible = false;
        templateDescBox.visible = false;
        addRenderableWidget(templateNameBox);
        addRenderableWidget(templateDescBox);
        pinNameBox = field(leftPos + 40, topPos + 70, 140, "screen.computerworks.pin_label", BlueprintText.PIN_NAME_LIMIT);
        pinNameBox.visible = false;
        addRenderableWidget(pinNameBox);
        lidTextBox = field(leftPos + IcDraftingTableMenu.CANVAS_X + 6, topPos + IcDraftingTableMenu.CANVAS_Y + metrics.canvas() - 36, 100, "screen.computerworks.lid.text", 32);
        lidTextBox.visible = false;
        addRenderableWidget(lidTextBox);
        lidEditor.attach(lidTextBox);
        restoreOverlayFields();

        refreshTools();
        refreshEnabled();
        syncFromServer();
        PacketDistributor.sendToServer(new TemplateActionPayload(TemplateActionPayload.REQUEST, "", "", "", new byte[0]));
    }

    private EditBox field(int x, int y, int width, String key, int limit) {
        EditBox box = new EditBox(font, x, y, width, 16, Component.translatable(key));
        box.setMaxLength(limit);
        return box;
    }

    private void addTool(Tool value, String key, String tip, int x, int y, int width) {
        Button button = addButton(Component.translatable(key), tip, x, y, width, pressed -> {
            if (testMode || !editable) {
                return;
            }
            tool = tool == value ? null : value;
            pasting = false;
            libraryPaste = false;
            refreshTools();
        });
        toolButtons.put(value, button);
    }

    private Button addButton(Component label, String tip, int x, int y, int width, Button.OnPress press) {
        return addRenderableWidget(Button.builder(label, press)
                .bounds(x, y, width, 16)
                .tooltip(Tooltip.create(Component.translatable(tip)))
                .build());
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (testMode && editable) {
            testTicks++;
            if (testTicks % 4 == 0) {
                simulator.step();
            }
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        syncFromServer();
        if (builtLayers != layout.metalLayers()) {
            rebuildWidgets();
            return;
        }
        super.render(graphics, mouseX, mouseY, partialTick);
        if (!overlayOpen()) {
            return;
        }
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 400.0F);
        if (shrinkConfirm) {
            drawShrinkConfirm(graphics);
        } else if (pinDialog) {
            drawPinDialog(graphics);
        } else if (helpOpen) {
            drawHelp(graphics);
        } else if (libraryOpen) {
            drawLibrary(graphics, mouseX, mouseY);
        } else if (pickerOpen) {
            drawPicker(graphics, mouseX, mouseY);
        } else if (templateDialog) {
            drawTemplateDialog(graphics);
        } else if (truthOpen) {
            drawTruth(graphics);
        } else if (dipOpen) {
            if (lidEditor.lidTab()) {
                drawLid(graphics, mouseX, mouseY);
            } else {
                drawDip(graphics);
                lidEditor.draw(graphics, font, layout, leftPos + IcDraftingTableMenu.CANVAS_X, topPos + IcDraftingTableMenu.CANVAS_Y, metrics.canvas(), mouseX, mouseY);
            }
        }
        renderOverlayFields(graphics, mouseX, mouseY, partialTick);
        graphics.pose().popPose();
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xFF24180F);
        graphics.fill(leftPos + 2, topPos + 2, leftPos + imageWidth - 2, topPos + imageHeight - 2, 0xFF3C2C1E);
        graphics.fill(leftPos + 242, topPos + metrics.panelTop(), leftPos + imageWidth - 6, topPos + metrics.panelBottom(), 0xFF2A2118);

        int canvasX = leftPos + IcDraftingTableMenu.CANVAS_X;
        int canvasY = topPos + IcDraftingTableMenu.CANVAS_Y;
        int canvas = metrics.canvas();
        graphics.fill(canvasX - 2, canvasY - 2, canvasX + canvas + 2, canvasY + canvas + 2, 0xFF8C7340);
        graphics.fill(canvasX, canvasY, canvasX + canvas, canvasY + canvas, 0xFF1E2C34);

        if (view.dieSize() != layout.size()) {
            view.fit(layout.size());
        }
        graphics.enableScissor(canvasX, canvasY, canvasX + canvas, canvasY + canvas);
        drawGrid(graphics, canvasX, canvasY);
        int x0 = view.visibleMin(view.originX());
        int x1 = view.visibleMax(view.originX());
        int y0 = view.visibleMin(view.originY());
        int y1 = view.visibleMax(view.originY());
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                drawCell(graphics, x, y, layout);
            }
        }
        drawSelection(graphics);
        if (testMode && !overlayOpen()) {
            drawTestOverlay(graphics);
        }
        if (!overlayOpen()) {
            drawGhost(graphics, mouseX, mouseY);
        }
        graphics.disableScissor();
        graphics.blitSprite(SLOT_SPRITE, leftPos + metrics.slotX() - 1, topPos + metrics.slotY() - 1, 18, 18);
        ItemStack slotted = menu.blueprintStack();
        if (!slotted.isEmpty()) {
            graphics.renderItem(slotted, leftPos + metrics.slotX(), topPos + metrics.slotY());
            graphics.renderItemDecorations(font, slotted, leftPos + metrics.slotX(), topPos + metrics.slotY());
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, 0xFFE8D7B0, false);
        graphics.drawString(font, Component.translatable("screen.computerworks.title_label"), 246, 4, 0xFFD0C4AE, false);
        graphics.drawString(font, Component.translatable("screen.computerworks.blueprint_slot"), metrics.slotX() + 22, metrics.slotY() + 5, 0xFFD0C4AE, false);
        graphics.drawString(font, Component.translatable(
                "screen.computerworks.stats",
                stats.nmosCount(),
                stats.pmosCount(),
                stats.pinCount(),
                stats.netCount()
        ), 8, metrics.statsY(), 0xFFE7E0D0, false);
        graphics.drawString(font, statusLine(), 8, metrics.statusY(), statusColor(), false);
        Point hover = cellAt(mouseX, mouseY);
        if (hover != null && !overlayOpen()) {
            graphics.drawString(font, cellSummary(hover.x(), hover.y()), 8, metrics.hoverY(), 0xFFC8BBA4, false);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (overlayOpen() && !clickedOverlayToggle(mouseX, mouseY)) {
            if (clickOverlayField(mouseX, mouseY, button)) {
                return true;
            }
            if (shrinkConfirm) {
                handleShrinkClick(mouseX, mouseY);
            } else if (pinDialog) {
                handlePinDialogClick(mouseX, mouseY);
            } else if (libraryOpen) {
                handleLibraryClick(mouseX, mouseY);
            } else if (pickerOpen) {
                handlePickerClick(mouseX, mouseY);
            } else if (templateDialog) {
                handleTemplateClick(mouseX, mouseY);
            } else if (truthOpen) {
                handleTruthClick(mouseX, mouseY);
            } else if (dipOpen) {
                handleDipClick(mouseX, mouseY);
            }
            return true;
        }
        if (overBlueprintSlot(mouseX, mouseY) && button == 0) {
            closeOverlays();
            pickerOpen = true;
            return true;
        }
        boolean widget = getChildAt(mouseX, mouseY).isPresent();
        if (!widget && button == 2 && overCanvas(mouseX, mouseY)) {
            panning = true;
            panX = mouseX;
            panY = mouseY;
            return true;
        }
        Point cell = cellAt(mouseX, mouseY);
        if (!CanvasPointer.startsStroke(widget, cell, button)) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        blurFields();
        syncFromServer();
        if (!editable) {
            show(BlueprintMessages.NO_BLUEPRINT);
            return true;
        }
        if (testMode) {
            Pin pin = layout.pin(cell.x(), cell.y());
            if (button == 0 && pin != null && pin.type() == PinType.INPUT) {
                simulator.cyclePin(cell.x(), cell.y());
            }
            return true;
        }
        if (pasting && button == 0) {
            placePaste(cell.x(), cell.y());
            return true;
        }
        if (pasting && button == 1) {
            pasting = false;
            libraryPaste = false;
            return true;
        }
        if (tool == null || (button == 1 && layout.isEmpty(cell.x(), cell.y()))) {
            clearSelection();
            return true;
        }
        commitName();
        painting = true;
        strokeUndo = false;
        stamped = false;
        paintButton = button;
        lastX = cell.x();
        lastY = cell.y();
        if (tool == Tool.SELECT && button == 0) {
            selX0 = selX1 = cell.x();
            selY0 = selY1 = cell.y();
            return true;
        }
        applyAt(cell.x(), cell.y(), button);
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (panning && button == 2) {
            view.pan(mouseX - panX, mouseY - panY);
            panX = mouseX;
            panY = mouseY;
            return true;
        }
        if (dipOpen && lidEditor.lidTab()) {
            // hasShiftDown reads the current GLFW key state, so Shift pressed during the drag counts.
            lidEditor.drag(layout, leftPos + IcDraftingTableMenu.CANVAS_X, topPos + IcDraftingTableMenu.CANVAS_Y, metrics.canvas(), mouseX, mouseY, hasShiftDown());
            return true;
        }
        if (!painting || testMode || overlayOpen()) {
            return painting || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }
        Point cell = cellAt(mouseX, mouseY);
        if (cell == null) {
            return true;
        }
        if (tool == Tool.SELECT && paintButton == 0) {
            selX1 = cell.x();
            selY1 = cell.y();
            return true;
        }
        if (tool == null) {
            return true;
        }
        boolean erase = paintButton == 1 || tool == Tool.ERASER;
        if (!erase && tool == Tool.CONDUCTOR) {
            applyEdit(ChipEditor.traceConductor(layout, activeMetal, lastX, lastY, cell.x(), cell.y()));
            lastX = cell.x();
            lastY = cell.y();
            return true;
        }
        if (!erase && tool == Tool.POLY) {
            applyEdit(ChipEditor.tracePoly(layout, lastX, lastY, cell.x(), cell.y()));
            lastX = cell.x();
            lastY = cell.y();
            return true;
        }
        if (erase || tool.drags()) {
            for (Point point : ChipEditor.orthogonalLine(lastX, lastY, cell.x(), cell.y())) {
                applyAt(point.x(), point.y(), paintButton);
            }
            lastX = cell.x();
            lastY = cell.y();
        }
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (panning && button == 2) {
            panning = false;
            return true;
        }
        if (dipOpen && lidEditor.lidTab()) {
            lidEditor.release(layout, this::publishLid);
            return true;
        }
        if (painting) {
            painting = false;
            if (sync.dirty()) {
                publish();
            }
            super.mouseReleased(mouseX, mouseY, button);
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (helpOpen && overCanvas(mouseX, mouseY)) {
            helpScroll = Math.max(0, helpScroll - (int) Math.signum(scrollY) * 12);
            return true;
        }
        if (overCanvas(mouseX, mouseY) && !overlayOpen()) {
            view.zoomAt(mouseX - (leftPos + IcDraftingTableMenu.CANVAS_X), mouseY - (topPos + IcDraftingTableMenu.CANVAS_Y), scrollY);
            return true;
        }
        if (pickerOpen) {
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (dipOpen && lidEditor.escape()) {
                blurFields();
                return true;
            }
            if (overlayOpen()) {
                closeOverlays();
                return true;
            }
            if (pasting) {
                pasting = false;
                libraryPaste = false;
                return true;
            }
            if (hasSelection()) {
                clearSelection();
                return true;
            }
            if (focusedBox() != null) {
                blurFields();
                return true;
            }
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        if (dipOpen && lidEditor.lidTab() && keyCode == GLFW.GLFW_KEY_DELETE && lidEditor.key(layout, keyCode, this::publishLid)) {
            blurFields();
            return true;
        }
        EditBox focused = focusedBox();
        if (focused != null) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                if (templateDialog) {
                    saveTemplate();
                    return true;
                }
                if (libraryRenameId != null) {
                    commitLibraryRename();
                    return true;
                }
                if (pinDialog) {
                    savePinDialog();
                    return true;
                }
                blurFields();
                commitName();
                return true;
            }
            focused.keyPressed(keyCode, scanCode, modifiers);
            return true;
        }
        if (pasting && keyCode == GLFW.GLFW_KEY_R) {
            clipboard = clipboard.rotateClockwise();
            return true;
        }
        if (testMode) {
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        if (hasControlDown() && keyCode == GLFW.GLFW_KEY_C) {
            copySelection(false);
            return true;
        }
        if (hasControlDown() && keyCode == GLFW.GLFW_KEY_X) {
            copySelection(true);
            return true;
        }
        if (hasControlDown() && keyCode == GLFW.GLFW_KEY_V) {
            beginPaste();
            return true;
        }
        if (dipOpen && lidEditor.key(layout, keyCode, this::publishLid)) {
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_DELETE) {
            deleteSelection();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_HOME) {
            view.fit(layout.size());
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_R) {
            toggleRotation();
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

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        EditBox focused = focusedBox();
        if (focused != null) {
            return focused.charTyped(codePoint, modifiers);
        }
        return super.charTyped(codePoint, modifiers);
    }

    @Override
    public void removed() {
        if (editable && sync.dirty()) {
            commitName();
            publish();
        }
        super.removed();
    }

    private void applyAt(int x, int y, int button) {
        if (tool == null) {
            return;
        }
        boolean erase = button == 1 || tool == Tool.ERASER;
        if (!erase && !tool.drags() && stamped) {
            return;
        }
        EditResult result;
        if (erase) {
            result = ChipEditor.eraseTop(layout, x, y, visibility());
        } else if (tool == Tool.PIN && layout.pin(x, y) != null) {
            openPinDialog(layout.pin(x, y));
            return;
        } else {
            result = ChipEditor.apply(layout, tool, x, y, rotation, pinBox == null ? "" : pinBox.getValue(), activeMetal, pinType);
        }
        if (result.applied()) {
            applyEdit(result);
            if (!erase && !tool.drags()) {
                stamped = true;
                publish();
            }
        } else if (result.messageKey() != null) {
            show(result.messageKey());
        }
    }

    private void applyEdit(EditResult result) {
        if (!result.applied()) {
            if (result.messageKey() != null) {
                show(result.messageKey());
            }
            return;
        }
        if (!strokeUndo) {
            pushUndo();
            strokeUndo = true;
        }
        layout = result.layout();
        repairDipMap();
        stats = ChipNetlistAnalyzer.analyze(layout);
        sync.markEdited(committedName, layout.toBytes());
        if (activeMetal >= layout.metalLayers()) {
            activeMetal = layout.metalLayers() - 1;
        }
    }

    private void syncFromServer() {
        ItemStack stack = menu.blueprintStack();
        boolean present = !stack.isEmpty() && stack.is(ModItems.CHIP_BLUEPRINT.get());
        if (!present) {
            if (editable || layout.hasDesign() || !committedName.isEmpty() || tool != null) {
                editable = false;
                testMode = false;
                tool = null;
                pasting = false;
                libraryPaste = false;
                painting = false;
                layout = ChipLayout.empty();
                stats = ChipNetlistAnalyzer.analyze(layout);
                committedName = "";
                sync.acceptSlot("", layout.toBytes());
                undo.clear();
                redo.clear();
                clearSelection();
                if (titleBox != null && !titleBox.isFocused()) {
                    titleBox.setValue("");
                }
                refreshEnabled();
                refreshTools();
            }
            return;
        }
        ChipBlueprintComponent remote = ChipBlueprintComponent.fromStack(stack);
        byte[] remoteBytes = remote.layoutBytes();
        if (!editable) {
            editable = true;
            load(remote.name(), remote.layout());
            refreshEnabled();
            refreshTools();
            return;
        }
        if (sync.dirty()) {
            sync.slotShouldReplaceLocal(remote.name(), remoteBytes);
            return;
        }
        if (sync.slotShouldReplaceLocal(remote.name(), remoteBytes)) {
            load(remote.name(), remote.layout());
        }
    }

    private void load(String name, ChipLayout loaded) {
        boolean resized = layout.size() != loaded.size();
        layout = loaded.copy();
        boolean repaired = repairDipMap();
        if (resized || view.dieSize() != layout.size()) {
            view.fit(layout.size());
        }
        committedName = name;
        sync.acceptSlot(name, layout.toBytes());
        undo.clear();
        redo.clear();
        stats = ChipNetlistAnalyzer.analyze(layout);
        draftTable = layout.truthTable();
        if (activeMetal >= layout.metalLayers()) {
            activeMetal = 0;
        }
        if (testMode) {
            simulator.load(layout);
        }
        if (titleBox != null && !titleBox.isFocused()) {
            titleBox.setValue(name);
        }
        if (repaired) {
            publish();
        }
    }

    private void publish() {
        if (!editable) {
            return;
        }
        byte[] bytes = layout.toBytes();
        sync.markEdited(committedName, bytes);
        BlueprintUploads.sendBlueprint(menu.getBlockPos(), committedName, bytes);
    }

    private void commitName() {
        if (!editable || titleBox == null || testMode) {
            return;
        }
        String now = BlueprintText.sanitize(titleBox.getValue(), BlueprintText.NAME_LIMIT);
        if (!now.equals(titleBox.getValue())) {
            titleBox.setValue(now);
        }
        if (now.equals(committedName)) {
            return;
        }
        pushUndo();
        committedName = now;
        publish();
    }

    private void pushUndo() {
        undo.push(new Snapshot(committedName, layout.toBytes()));
        while (undo.size() > 100) {
            undo.removeLast();
        }
        redo.clear();
    }

    private void undo() {
        if (!editable || testMode || undo.isEmpty()) {
            return;
        }
        redo.push(new Snapshot(committedName, layout.toBytes()));
        restore(undo.pop());
    }

    private void redo() {
        if (!editable || testMode || redo.isEmpty()) {
            return;
        }
        undo.push(new Snapshot(committedName, layout.toBytes()));
        restore(redo.pop());
    }

    private void restore(Snapshot snapshot) {
        layout = ChipLayout.fromBytes(snapshot.layout());
        view.fit(layout.size());
        committedName = snapshot.name();
        if (titleBox != null) {
            titleBox.setValue(committedName);
        }
        stats = ChipNetlistAnalyzer.analyze(layout);
        publish();
    }

    private void clear() {
        if (!editable || testMode || layout.equals(ChipLayout.empty(layout.size()))) {
            return;
        }
        pushUndo();
        layout = ChipLayout.empty(layout.size());
        stats = ChipNetlistAnalyzer.analyze(layout);
        publish();
    }

    private void toggleRotation() {
        if (testMode) {
            return;
        }
        if (pasting && clipboard != null) {
            clipboard = clipboard.rotateClockwise();
            return;
        }
        rotation = rotation.toggle();
        if (rotationButton != null) {
            rotationButton.setMessage(rotationLabel());
        }
    }

    private void toggleTest() {
        if (!editable) {
            return;
        }
        testMode = !testMode;
        painting = false;
        pasting = false;
        if (testMode) {
            simulator.load(layout);
            testTicks = 0;
        }
        refreshEnabled();
        refreshTools();
    }

    private void stepTest() {
        if (testMode && editable) {
            simulator.step();
        }
    }

    private void cyclePinType() {
        pinType = pinType.next();
        if (pinTypeButton != null) {
            pinTypeButton.setMessage(pinTypeLabel());
        }
    }

    private void addLayer() {
        if (!editable || testMode) {
            return;
        }
        EditResult result = ChipEditor.addMetalLayer(layout);
        if (result.applied()) {
            strokeUndo = false;
            applyEdit(result);
            publish();
            rebuildWidgets();
        }
    }

    private void removeLayer() {
        if (!editable || testMode) {
            return;
        }
        EditResult result = ChipEditor.removeMetalLayer(layout, removeArmed);
        if (!result.applied()) {
            removeArmed = true;
            show(result.messageKey() == null ? BlueprintMessages.LAYER_NOT_EMPTY : result.messageKey());
            return;
        }
        removeArmed = false;
        strokeUndo = false;
        applyEdit(result);
        publish();
        rebuildWidgets();
    }

    private void copySelection(boolean cut) {
        if (!hasSelection()) {
            show("message.computerworks.need_selection");
            return;
        }
        clipboard = ChipClipboard.copy(layout, selX0, selY0, selX1, selY1);
        if (cut) {
            strokeUndo = false;
            applyEdit(ChipEditor.clearRegion(layout, selX0, selY0, selX1, selY1));
            publish();
        }
    }

    private void deleteSelection() {
        if (!editable || testMode || !hasSelection()) {
            return;
        }
        strokeUndo = false;
        applyEdit(ChipEditor.clearRegion(layout, selX0, selY0, selX1, selY1));
        publish();
    }

    private void beginPaste() {
        if (clipboard == null || !editable || testMode) {
            return;
        }
        if (clipboard.width() > layout.size() || clipboard.height() > layout.size()) {
            show("message.computerworks.paste_too_large");
            return;
        }
        pasting = true;
        tool = Tool.SELECT;
    }

    private void placePaste(int x, int y) {
        if (clipboard == null) {
            return;
        }
        EditResult result = libraryPaste ? clipboard.pasteLibrary(layout, x, y) : clipboard.paste(layout, x, y);
        if (!result.applied()) {
            show(result.messageKey() == null ? BlueprintMessages.PASTE_BLOCKED : result.messageKey());
            return;
        }
        strokeUndo = false;
        applyEdit(result);
        publish();
        pasting = false;
        libraryPaste = false;
    }

    private void openTemplateDialog() {
        if (!hasSelection()) {
            show("message.computerworks.need_selection");
            return;
        }
        pendingTemplate = null;
        closeOverlays();
        templateDialog = true;
        templateNameBox.setX(leftPos + 28);
        templateNameBox.setY(topPos + 46);
        templateNameBox.setWidth(160);
        templateDescBox.setX(leftPos + 28);
        templateDescBox.setY(topPos + 76);
        templateDescBox.setWidth(160);
        templateNameBox.visible = true;
        templateDescBox.visible = true;
        templateNameBox.setValue("");
        templateDescBox.setValue("");
        templateNameBox.setFocused(true);
        setFocused(templateNameBox);
    }

    private void saveTemplate() {
        ChipClipboard clip = ChipClipboard.copy(layout, selX0, selY0, selX1, selY1);
        ChipLayout stored = clip.stampLayout();
        String name = BlueprintText.sanitize(templateNameBox.getValue(), BlueprintText.NAME_LIMIT);
        if (name.isEmpty()) {
            name = "T" + (ClientTemplateLibrary.templates().size() + 1);
        }
        String description = BlueprintText.sanitize(templateDescBox.getValue(), 160);
        TruthTable table = draftTable.isEmpty() ? layout.truthTable() : draftTable;
        ChipTemplate template = new ChipTemplate(UUID.randomUUID().toString(), name, description, clip.width(), clip.height(), stored, table);
        BlueprintUploads.sendTemplate(menu.getBlockPos(), template.id(), name, description, TemplateCodec.write(List.of(template)));
        templateDialog = false;
        hideTemplateFields();
    }

    private void openTruth() {
        closeOverlays();
        truthOpen = true;
        draftTable = layout.truthTable().isEmpty() ? tableFromPins(layout) : layout.truthTable();
        autotestResult = null;
    }

    private void runBlueprintAutotest() {
        TruthTable table = layout.truthTable().isEmpty() ? draftTable : layout.truthTable();
        if (table.isEmpty()) {
            openTruth();
            return;
        }
        autotestResult = ChipAutotest.run(layout, table);
        truthOpen = true;
    }

    private void saveTruth() {
        if (!editable || testMode) {
            return;
        }
        pushUndo();
        layout.setTruthTable(draftTable);
        stats = ChipNetlistAnalyzer.analyze(layout);
        publish();
    }

    private void blurFields() {
        if (titleBox != null) {
            titleBox.setFocused(false);
        }
        if (pinBox != null) {
            pinBox.setFocused(false);
        }
        if (templateNameBox != null) {
            templateNameBox.setFocused(false);
        }
        if (templateDescBox != null) {
            templateDescBox.setFocused(false);
        }
        if (pinNameBox != null) {
            pinNameBox.setFocused(false);
        }
        if (lidTextBox != null) {
            lidTextBox.setFocused(false);
        }
        setFocused(null);
    }

    private void hideTemplateFields() {
        if (templateNameBox != null) {
            templateNameBox.visible = false;
            templateDescBox.visible = false;
        }
        if (pinNameBox != null) {
            pinNameBox.visible = false;
        }
        if (lidTextBox != null) {
            lidTextBox.visible = false;
        }
    }

    private EditBox focusedBox() {
        if (titleBox != null && titleBox.isFocused()) {
            return titleBox;
        }
        if (pinBox != null && pinBox.isFocused()) {
            return pinBox;
        }
        if (templateNameBox != null && templateNameBox.visible && templateNameBox.isFocused()) {
            return templateNameBox;
        }
        if (templateDescBox != null && templateDescBox.visible && templateDescBox.isFocused()) {
            return templateDescBox;
        }
        if (pinNameBox != null && pinNameBox.visible && pinNameBox.isFocused()) {
            return pinNameBox;
        }
        if (lidTextBox != null && lidTextBox.visible && lidTextBox.isFocused()) {
            return lidTextBox;
        }
        return null;
    }

    private void refreshTools() {
        for (Map.Entry<Tool, Button> entry : toolButtons.entrySet()) {
            String key = "screen.computerworks.tool." + entry.getKey().name().toLowerCase();
            Component label = Component.translatable(key);
            if (entry.getKey() == tool && !testMode) {
                label = Component.literal("● ").append(label);
            }
            entry.getValue().setMessage(label);
        }
        if (testButton != null) {
            testButton.setMessage(Component.translatable(testMode ? "screen.computerworks.test_on" : "screen.computerworks.test"));
        }
    }

    private void refreshLayers() {
        if (diffusionToggle == null) {
            return;
        }
        diffusionToggle.setMessage(layerLabel("screen.computerworks.layer.diffusion", showDiffusion));
        gateToggle.setMessage(layerLabel("screen.computerworks.layer.gate", showGate));
        polyToggle.setMessage(layerLabel("screen.computerworks.layer.poly", showPoly));
        metalVisibleToggle.setMessage(Component.literal(showMetal[activeMetal] ? "●M" : "○M"));
        for (int i = 0; i < metalButtons.size(); i++) {
            metalButtons.get(i).setMessage(metalLabel(i));
        }
    }

    private void refreshEnabled() {
        boolean editing = editable && !testMode;
        for (Button button : toolButtons.values()) {
            button.active = editing;
        }
        if (rotationButton != null) {
            rotationButton.active = editing;
            undoButton.active = editing;
            redoButton.active = editing;
            clearButton.active = editing;
        }
        if (testButton != null) {
            testButton.active = editable;
            stepButton.active = editable && testMode;
            helpButton.active = true;
        }
        if (compileButton != null) {
            compileButton.active = editable;
        }
        if (titleBox != null) {
            titleBox.setEditable(editing);
            pinBox.setEditable(editing);
        }
    }

    private void drawHelp(GuiGraphics graphics) {
        int canvasX = leftPos + IcDraftingTableMenu.CANVAS_X;
        int canvasY = topPos + IcDraftingTableMenu.CANVAS_Y;
        int canvas = metrics.canvas();
        graphics.fill(canvasX, canvasY, canvasX + canvas, canvasY + canvas, 0xF2141C22);
        int textY = canvasY + 6 - helpScroll;
        int width = canvas - 12;
        int contentBottom = canvasY + 6;
        for (String key : HELP_KEYS) {
            for (FormattedCharSequence line : font.split(Component.translatable(key), width)) {
                if (textY + 9 >= canvasY + 4 && textY <= canvasY + canvas - 12) {
                    graphics.drawString(font, line, canvasX + 6, textY, 0xFFE7E0D0, false);
                }
                textY += 9;
                contentBottom += 9;
            }
            textY += 2;
            contentBottom += 2;
        }
        int maxScroll = Math.max(0, contentBottom - (canvasY + canvas - 8));
        if (helpScroll > maxScroll) {
            helpScroll = maxScroll;
        }
    }

    private void drawLibrary(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = leftPos + IcDraftingTableMenu.CANVAS_X;
        int y = topPos + IcDraftingTableMenu.CANVAS_Y;
        graphics.fill(x, y, x + metrics.canvas(), y + metrics.canvas(), 0xF2141C22);
        graphics.drawString(font, Component.translatable("screen.computerworks.library"), x + 6, y + 6, 0xFFE7E0D0, false);
        List<ChipTemplate> templates = ClientTemplateLibrary.templates();
        for (int i = 0; i < templates.size() && i < 8; i++) {
            ChipTemplate template = templates.get(i);
            int row = y + 22 + i * 22;
            int[] actions = libraryActionX(x);
            int nameWidth = Math.max(24, actions[0] - (x + 10));
            if (!template.id().equals(libraryRenameId)) {
                graphics.drawString(font, font.plainSubstrByWidth(template.name(), nameWidth), x + 6, row + 4, 0xFFE7E0D0, false);
            }
            graphics.drawString(font, Component.translatable("screen.computerworks.template_paste"), actions[0], row + 4, 0xFF9AD7FF, false);
            graphics.drawString(font, Component.translatable("screen.computerworks.template_rename"), actions[1], row + 4, 0xFFFFE08A, false);
            graphics.drawString(font, Component.translatable("screen.computerworks.template_delete"), actions[2], row + 4, 0xFFFF8A7A, false);
            graphics.drawString(font, Component.translatable("screen.computerworks.template_test"), actions[3], row + 4, 0xFF8FDB8A, false);
        }
    }

    private boolean handleLibraryClick(double mouseX, double mouseY) {
        int x = leftPos + IcDraftingTableMenu.CANVAS_X;
        int y = topPos + IcDraftingTableMenu.CANVAS_Y;
        if (mouseX < x || mouseY < y || mouseX > x + metrics.canvas() || mouseY > y + metrics.canvas()) {
            return false;
        }
        List<ChipTemplate> templates = ClientTemplateLibrary.templates();
        for (int i = 0; i < templates.size() && i < 8; i++) {
            int row = y + 22 + i * 22;
            if (mouseY < row || mouseY > row + 18) {
                continue;
            }
            ChipTemplate template = templates.get(i);
            int[] actions = libraryActionX(x);
            if (mouseX >= actions[0] && mouseX < actions[1] - 2) {
                clipboard = template.clipboard();
                beginPaste();
                libraryPaste = true;
                libraryOpen = false;
            } else if (mouseX >= actions[1] && mouseX < actions[2] - 2) {
                if (template.id().equals(libraryRenameId)) {
                    commitLibraryRename();
                } else {
                    beginLibraryRename(template, x, row);
                }
            } else if (mouseX >= actions[2] && mouseX < actions[3] - 2) {
                PacketDistributor.sendToServer(new TemplateActionPayload(TemplateActionPayload.DELETE, template.id(), "", "", new byte[0]));
            } else if (mouseX >= actions[3]) {
                autotestResult = ChipAutotest.run(template.layout(), template.truthTable());
                truthOpen = true;
                libraryOpen = false;
                draftTable = template.truthTable();
            }
            return true;
        }
        return true;
    }

    private void drawTemplateDialog(GuiGraphics graphics) {
        int x = leftPos + 16;
        int y = topPos + 28;
        graphics.fill(x, y, x + 200, y + 150, 0xF2141C22);
        graphics.drawString(font, Component.translatable("screen.computerworks.template_name"), x + 12, y + 8, 0xFFD0C4AE, false);
        graphics.drawString(font, Component.translatable("screen.computerworks.template_desc"), x + 12, y + 38, 0xFFD0C4AE, false);
        int pinY = y + 100;
        if (hasSelection()) {
            for (Pin pin : layout.pins()) {
                if (pin.x() >= Math.min(selX0, selX1) && pin.x() <= Math.max(selX0, selX1)
                        && pin.y() >= Math.min(selY0, selY1) && pin.y() <= Math.max(selY0, selY1)) {
                    graphics.drawString(font, pin.name() + " " + pinTypeLabel(pin.type()), x + 12, pinY, 0xFFE7E0D0, false);
                    pinY += 9;
                    if (pinY > y + 128) {
                        break;
                    }
                }
            }
        }
        graphics.drawString(font, Component.translatable("screen.computerworks.template_save"), x + 12, y + 134, 0xFF8FDB8A, false);
        graphics.drawString(font, Component.translatable("screen.computerworks.template_cancel"), x + 80, y + 134, 0xFFFF8A7A, false);
    }

    private boolean handleTemplateClick(double mouseX, double mouseY) {
        int x = leftPos + 16;
        int y = topPos + 28;
        if (mouseY >= y + 130 && mouseY <= y + 146) {
            if (mouseX >= x + 12 && mouseX < x + 70) {
                saveTemplate();
                return true;
            }
            if (mouseX >= x + 80 && mouseX < x + 140) {
                templateDialog = false;
                hideTemplateFields();
                return true;
            }
        }
        return mouseX >= x && mouseX <= x + 200 && mouseY >= y && mouseY <= y + 150;
    }

    private void drawTruth(GuiGraphics graphics) {
        int x = leftPos + IcDraftingTableMenu.CANVAS_X;
        int y = topPos + IcDraftingTableMenu.CANVAS_Y;
        graphics.fill(x, y, x + metrics.canvas(), y + metrics.canvas(), 0xF2141C22);
        graphics.drawString(font, Component.translatable("screen.computerworks.truth"), x + 6, y + 4, 0xFFE7E0D0, false);
        int col = 0;
        for (String name : draftTable.inputs()) {
            graphics.drawString(font, font.plainSubstrByWidth(name, 26), x + 6 + col * 28, y + 16, 0xFF9AD7FF, false);
            col++;
        }
        for (String name : draftTable.outputs()) {
            graphics.drawString(font, font.plainSubstrByWidth(name, 26), x + 6 + col * 28, y + 16, 0xFFFFE08A, false);
            col++;
        }
        for (int row = 0; row < draftTable.rowCount() && row < 10; row++) {
            int cx = 0;
            for (int i = 0; i < draftTable.inputs().size(); i++) {
                graphics.drawString(font, draftTable.input(row, i).symbol(), x + 8 + cx * 28, y + 28 + row * 12, 0xFFE7E0D0, false);
                cx++;
            }
            for (int i = 0; i < draftTable.outputs().size(); i++) {
                graphics.drawString(font, draftTable.output(row, i).symbol(), x + 8 + cx * 28, y + 28 + row * 12, 0xFFE7E0D0, false);
                cx++;
            }
            int columns = draftTable.inputs().size() + draftTable.outputs().size();
            if (autotestResult != null && row < autotestResult.rows().size() && 6 + columns * 28 < metrics.canvas() - 32) {
                boolean pass = autotestResult.rows().get(row).passed();
                graphics.drawString(font, Component.translatable(pass ? "screen.computerworks.autotest_pass" : "screen.computerworks.autotest_fail"),
                        x + metrics.canvas() - 28, y + 28 + row * 12, pass ? 0xFF8FDB8A : 0xFFFF8A7A, false);
            }
        }
        graphics.drawString(font, Component.translatable("screen.computerworks.truth_add"), x + 6, y + 200, 0xFF9AD7FF, false);
        graphics.drawString(font, Component.translatable("screen.computerworks.truth_run"), x + 50, y + 200, 0xFF8FDB8A, false);
        graphics.drawString(font, Component.translatable("screen.computerworks.truth_save"), x + 90, y + 200, 0xFFFFE08A, false);
    }

    private boolean handleTruthClick(double mouseX, double mouseY) {
        int x = leftPos + IcDraftingTableMenu.CANVAS_X;
        int y = topPos + IcDraftingTableMenu.CANVAS_Y;
        if (mouseX < x || mouseY < y || mouseX > x + metrics.canvas() || mouseY > y + metrics.canvas()) {
            return false;
        }
        if (mouseY >= y + 196 && mouseY <= y + 212) {
            if (mouseX < x + 46) {
                addTruthRow();
            } else if (mouseX < x + 86) {
                autotestResult = ChipAutotest.run(layout, draftTable);
            } else if (mouseX < x + 130) {
                saveTruth();
            }
            return true;
        }
        int row = (int) ((mouseY - (y + 28)) / 12);
        int col = (int) ((mouseX - (x + 6)) / 28);
        if (row >= 0 && row < draftTable.rowCount() && col >= 0 && col < draftTable.inputs().size() + draftTable.outputs().size()) {
            cycleTruthCell(row, col);
        }
        return true;
    }

    private void addTruthRow() {
        List<TruthSymbol[]> inputs = new ArrayList<>();
        List<TruthSymbol[]> outputs = new ArrayList<>();
        for (int row = 0; row < draftTable.rowCount(); row++) {
            TruthSymbol[] in = new TruthSymbol[draftTable.inputs().size()];
            TruthSymbol[] out = new TruthSymbol[draftTable.outputs().size()];
            for (int i = 0; i < in.length; i++) {
                in[i] = draftTable.input(row, i);
            }
            for (int i = 0; i < out.length; i++) {
                out[i] = draftTable.output(row, i);
            }
            inputs.add(in);
            outputs.add(out);
        }
        TruthSymbol[] in = new TruthSymbol[draftTable.inputs().size()];
        TruthSymbol[] out = new TruthSymbol[draftTable.outputs().size()];
        java.util.Arrays.fill(in, TruthSymbol.ZERO);
        java.util.Arrays.fill(out, TruthSymbol.ZERO);
        inputs.add(in);
        outputs.add(out);
        draftTable = new TruthTable(draftTable.inputs(), draftTable.outputs(), inputs, outputs);
    }

    private void cycleTruthCell(int row, int col) {
        List<TruthSymbol[]> inputs = new ArrayList<>();
        List<TruthSymbol[]> outputs = new ArrayList<>();
        for (int r = 0; r < draftTable.rowCount(); r++) {
            TruthSymbol[] in = new TruthSymbol[draftTable.inputs().size()];
            TruthSymbol[] out = new TruthSymbol[draftTable.outputs().size()];
            for (int i = 0; i < in.length; i++) {
                in[i] = draftTable.input(r, i);
            }
            for (int i = 0; i < out.length; i++) {
                out[i] = draftTable.output(r, i);
            }
            inputs.add(in);
            outputs.add(out);
        }
        if (col < draftTable.inputs().size()) {
            inputs.get(row)[col] = nextInput(inputs.get(row)[col]);
        } else {
            int outCol = col - draftTable.inputs().size();
            outputs.get(row)[outCol] = nextOutput(outputs.get(row)[outCol]);
        }
        draftTable = new TruthTable(draftTable.inputs(), draftTable.outputs(), inputs, outputs);
    }

    private void drawGrid(GuiGraphics graphics, int canvasX, int canvasY) {
        int step = view.cellSize() >= 3.0 ? 1 : 8;
        for (int i = 0; i <= layout.size(); i += step) {
            int x = canvasX + view.cellLeft(i);
            int y = canvasY + view.cellTop(i);
            int color = (i % 8 == 0) ? 0xFF8AA0AE : 0xFF4E6472;
            graphics.fill(x, canvasY + view.cellTop(0), x + 1, canvasY + view.cellTop(layout.size()), color);
            graphics.fill(canvasX + view.cellLeft(0), y, canvasX + view.cellLeft(layout.size()), y + 1, color);
        }
    }

    private void drawGhost(GuiGraphics graphics, int mouseX, int mouseY) {
        Point hover = cellAt(mouseX, mouseY);
        if (hover == null || !editable) {
            return;
        }
        pasteX = hover.x();
        pasteY = hover.y();
        if (pasting && clipboard != null) {
            ChipLayout preview = clipboard.preview(libraryPaste);
            for (int y = 0; y < clipboard.height(); y++) {
                for (int x = 0; x < clipboard.width(); x++) {
                    int tx = hover.x() + x;
                    int ty = hover.y() + y;
                    if (!layout.inBounds(tx, ty) || !preview.inBounds(x, y)) {
                        continue;
                    }
                    fillCell(graphics, tx, ty, 0x33FFE08A);
                    drawCell(graphics, tx, ty, preview, x, y, 0x99);
                }
            }
        } else if (tool == null) {
            return;
        } else if (!testMode && (tool == Tool.NMOS || tool == Tool.PMOS)) {
            MosfetType type = tool == Tool.NMOS ? MosfetType.NMOS : MosfetType.PMOS;
            boolean valid = previewValid(hover.x(), hover.y(), type);
            int tint = valid ? 0xAAFFFFFF : 0xCCFF3030;
            for (Point point : MosfetGeometry.diffusionCells(hover.x(), hover.y(), rotation)) {
                if (!layout.inBounds(point.x(), point.y())) {
                    continue;
                }
                fillCell(graphics, point.x(), point.y(), valid ? (type == MosfetType.NMOS ? 0xCC3DDC6A : 0xCCE56AD8) : tint);
            }
            for (Point point : MosfetGeometry.gateCells(hover.x(), hover.y(), rotation)) {
                if (!layout.inBounds(point.x(), point.y())) {
                    continue;
                }
                fillInset(graphics, point.x(), point.y(), valid ? 0xCCE23B3B : tint, true);
            }
        } else if (!testMode) {
            fillCell(graphics, hover.x(), hover.y(), ghostColor());
        }
        outlineCell(graphics, hover.x(), hover.y(), 0xFFFFE08A);
    }

    private void drawSelection(GuiGraphics graphics) {
        if (!hasSelection()) {
            return;
        }
        int x0 = cellScreenX(Math.min(selX0, selX1));
        int y0 = cellScreenY(Math.min(selY0, selY1));
        int x1 = cellScreenX(Math.max(selX0, selX1) + 1);
        int y1 = cellScreenY(Math.max(selY0, selY1) + 1);
        graphics.fill(x0, y0, x1, y0 + 1, 0xFFFFE08A);
        graphics.fill(x0, y1 - 1, x1, y1, 0xFFFFE08A);
        graphics.fill(x0, y0, x0 + 1, y1, 0xFFFFE08A);
        graphics.fill(x1 - 1, y0, x1, y1, 0xFFFFE08A);
    }

    private boolean previewValid(int cx, int cy, MosfetType type) {
        EditResult result = ChipEditor.placeMosfet(layout, cx, cy, type, rotation);
        return result.messageKey() == null;
    }

    private void drawCell(GuiGraphics graphics, int x, int y, ChipLayout source) {
        drawCell(graphics, x, y, source, x, y, 0xFF);
    }

    private void drawCell(GuiGraphics graphics, int screenX, int screenY, ChipLayout source, int x, int y, int alpha) {
        int px = cellScreenX(screenX);
        int py = cellScreenY(screenY);
        int right = cellScreenX(screenX + 1);
        int bottom = cellScreenY(screenY + 1);
        int cell = Math.max(1, right - px);
        int inset = cell >= 6 ? 2 : cell >= 4 ? 1 : 0;
        if (showDiffusion && source.diffusion(x, y) != Diffusion.NONE) {
            graphics.fill(px, py, right, bottom, fade(source.diffusion(x, y) == Diffusion.N ? N_COLOR : P_COLOR, alpha));
        }
        if (showGate && source.gate(x, y)) {
            boolean vertical = neighborGate(source, x, y - 1) || neighborGate(source, x, y + 1);
            boolean horizontal = neighborGate(source, x - 1, y) || neighborGate(source, x + 1, y);
            int gate = fade(GATE_COLOR, alpha);
            if (!vertical && !horizontal) {
                graphics.fill(px + inset, py + inset, right - inset, bottom - inset, gate);
            }
            if (vertical) {
                graphics.fill(px + inset, py, right - inset, bottom, gate);
            }
            if (horizontal) {
                graphics.fill(px, py + inset, right, bottom - inset, gate);
            }
        }
        if (showPoly && source.poly(x, y)) {
            drawRouted(graphics, source, x, y, px, py, right, bottom, fade(POLY_COLOR, alpha), true, 0);
        }
        for (int layer = 0; layer < source.metalLayers(); layer++) {
            if (showMetal[layer] && source.metal(layer, x, y)) {
                drawRouted(graphics, source, x, y, px, py, right, bottom, fade(METAL_COLORS[layer], alpha), false, layer);
            }
            if (showVia && source.via(layer, x, y)) {
                graphics.fill(px + inset, py + inset, Math.max(px + inset + 1, right - inset), Math.max(py + inset + 1, bottom - inset), fade(VIA_COLOR, alpha));
            }
        }
        if (source.pin(x, y) != null) {
            outlineScreen(graphics, px, py, right, bottom, fade(PIN_COLOR, alpha));
        } else if (source.marker(x, y) != null) {
            outlineScreen(graphics, px, py, right, bottom, fade(MARKER_COLOR, alpha));
            if (right - px >= 6) {
                graphics.pose().pushPose();
                graphics.pose().translate(px + 1, py + 1, 200);
                graphics.pose().scale(0.5F, 0.5F, 1.0F);
                graphics.drawString(font, source.marker(x, y).name(), 1, 1, fade(MARKER_COLOR, alpha), false);
                graphics.pose().popPose();
            }
        }
    }

    private static int fade(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    private void outlineScreen(GuiGraphics graphics, int px, int py, int right, int bottom, int color) {
        graphics.fill(px, py, right, py + 1, color);
        graphics.fill(px, bottom - 1, right, bottom, color);
        graphics.fill(px, py, px + 1, bottom, color);
        graphics.fill(right - 1, py, right, bottom, color);
    }

    private void drawRouted(GuiGraphics graphics, ChipLayout source, int x, int y, int px, int py, int right, int bottom, int color, boolean poly, int layer) {
        int cell = Math.max(1, right - px);
        int inset = cell >= 6 ? 2 : cell >= 4 ? 1 : 0;
        int left = px + inset;
        int innerRight = Math.max(left + 1, right - inset);
        int top = py + inset;
        int innerBottom = Math.max(top + 1, bottom - inset);
        graphics.fill(left, top, innerRight, innerBottom, color);
        boolean west = poly ? source.polyLinked(x, y, x - 1, y) : source.metalLinked(layer, x, y, x - 1, y);
        boolean east = poly ? source.polyLinked(x, y, x + 1, y) : source.metalLinked(layer, x, y, x + 1, y);
        boolean north = poly ? source.polyLinked(x, y, x, y - 1) : source.metalLinked(layer, x, y, x, y - 1);
        boolean south = poly ? source.polyLinked(x, y, x, y + 1) : source.metalLinked(layer, x, y, x, y + 1);
        if (west) {
            graphics.fill(px, top, left, innerBottom, color);
        }
        if (east) {
            graphics.fill(innerRight, top, right, innerBottom, color);
        }
        if (north) {
            graphics.fill(left, py, innerRight, top, color);
        }
        if (south) {
            graphics.fill(left, innerBottom, innerRight, bottom, color);
        }
    }

    private void drawTestOverlay(GuiGraphics graphics) {
        boolean flash = (System.currentTimeMillis() / 280L) % 2L == 0L;
        int x0 = view.visibleMin(view.originX());
        int x1 = view.visibleMax(view.originX());
        int y0 = view.visibleMin(view.originY());
        int y1 = view.visibleMax(view.originY());
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                if (layout.isEmpty(x, y)) {
                    continue;
                }
                LogicState state = simulator.stateAt(x, y);
                int color = overlayColor(state, flash);
                int px = cellScreenX(x);
                int py = cellScreenY(y);
                int right = cellScreenX(x + 1);
                int bottom = cellScreenY(y + 1);
                graphics.fill(px, py, right, bottom, color);
                if (layout.pin(x, y) != null && right - px >= 6) {
                    String badge = state.symbol();
                    graphics.pose().pushPose();
                    graphics.pose().translate(px + 1, py + 1, 200);
                    graphics.pose().scale(0.5F, 0.5F, 1.0F);
                    graphics.drawString(font, badge, 1, 1, 0xFFFFFFFF, false);
                    graphics.pose().popPose();
                }
            }
        }
    }

    private static int overlayColor(LogicState state, boolean flash) {
        return switch (state) {
            case ONE -> 0xAA7CFF4A;
            case ZERO -> 0xAA2E6BFF;
            case Z -> 0x665E6A72;
            case X -> flash ? 0xCCFF3030 : 0x66FF3030;
        };
    }

    private static boolean neighborGate(ChipLayout layout, int x, int y) {
        return layout.inBounds(x, y) && layout.gate(x, y);
    }

    private Point cellAt(double mouseX, double mouseY) {
        return CanvasPointer.cellAt(
                mouseX,
                mouseY,
                leftPos + IcDraftingTableMenu.CANVAS_X + view.originX(),
                topPos + IcDraftingTableMenu.CANVAS_Y + view.originY(),
                view.cellSize(),
                layout.size()
        );
    }

    private boolean overCanvas(double mouseX, double mouseY) {
        int canvasX = leftPos + IcDraftingTableMenu.CANVAS_X;
        int canvasY = topPos + IcDraftingTableMenu.CANVAS_Y;
        return mouseX >= canvasX && mouseY >= canvasY
                && mouseX < canvasX + metrics.canvas()
                && mouseY < canvasY + metrics.canvas();
    }

    private int cellScreenX(int cell) {
        return leftPos + IcDraftingTableMenu.CANVAS_X + view.cellLeft(cell);
    }

    private int cellScreenY(int cell) {
        return topPos + IcDraftingTableMenu.CANVAS_Y + view.cellTop(cell);
    }

    private void fillCell(GuiGraphics graphics, int x, int y, int color) {
        graphics.fill(cellScreenX(x), cellScreenY(y), cellScreenX(x + 1), cellScreenY(y + 1), color);
    }

    private void fillInset(GuiGraphics graphics, int x, int y, int color, boolean verticalBar) {
        int px = cellScreenX(x);
        int py = cellScreenY(y);
        int right = cellScreenX(x + 1);
        int bottom = cellScreenY(y + 1);
        int inset = (right - px) >= 6 ? 2 : (right - px) >= 4 ? 1 : 0;
        if (verticalBar) {
            graphics.fill(px + inset, py, right - inset, bottom, color);
        } else {
            graphics.fill(px + inset, py + inset, right - inset, bottom - inset, color);
        }
    }

    private void outlineCell(GuiGraphics graphics, int x, int y, int color) {
        int px = cellScreenX(x);
        int py = cellScreenY(y);
        int right = Math.max(px + 1, cellScreenX(x + 1));
        int bottom = Math.max(py + 1, cellScreenY(y + 1));
        graphics.fill(px, py, right, py + 1, color);
        graphics.fill(px, bottom - 1, right, bottom, color);
        graphics.fill(px, py, px + 1, bottom, color);
        graphics.fill(right - 1, py, right, bottom, color);
    }

    private void chooseDie(int size) {
        if (!editable || testMode || size == layout.size()) {
            pendingDieSize = -1;
            shrinkConfirm = false;
            return;
        }
        boolean cut = layout.resizeWouldCut(size);
        if (cut) {
            pendingDieSize = size;
            shrinkConfirm = true;
            return;
        }
        applyDieSize(size, false);
    }

    private void applyDieSize(int size, boolean discard) {
        pushUndo();
        layout = layout.resized(size, discard);
        pendingDieSize = -1;
        shrinkConfirm = false;
        selX0 = selY0 = selX1 = selY1 = -1;
        pasting = false;
        view.fit(layout.size());
        stats = ChipNetlistAnalyzer.analyze(layout);
        if (testMode) {
            simulator.load(layout);
        }
        publish();
    }

    private int ghostColor() {
        return switch (tool) {
            case CONDUCTOR -> METAL_COLORS[Math.min(activeMetal, METAL_COLORS.length - 1)] & 0xAAFFFFFF;
            case POLY -> 0xAAD08030;
            case VIA -> 0xCCFFF2B0;
            case PIN -> 0xCCFFC857;
            case ERASER -> 0xAAFF6A6A;
            case SELECT -> 0x66FFE08A;
            case null, default -> 0x88FFFFFF;
        };
    }

    private Component cellSummary(int x, int y) {
        StringBuilder builder = new StringBuilder();
        builder.append(x).append(',').append(y);
        if (layout.diffusion(x, y) == Diffusion.N) {
            builder.append(" N");
        } else if (layout.diffusion(x, y) == Diffusion.P) {
            builder.append(" P");
        }
        if (layout.gate(x, y)) {
            builder.append(" G");
        }
        if (layout.poly(x, y)) {
            builder.append(" P");
        }
        for (int layer = 0; layer < layout.metalLayers(); layer++) {
            if (layout.metal(layer, x, y)) {
                builder.append(" M").append(layer + 1);
            }
        }
        Pin pin = layout.pin(x, y);
        if (pin != null) {
            builder.append(' ').append(pin.name()).append(' ').append(pinTypeLabel(pin.type()));
        } else if (layout.marker(x, y) != null) {
            builder.append(' ').append(layout.marker(x, y).name());
        }
        if (testMode) {
            builder.append(' ').append(simulator.stateAt(x, y).symbol());
            String note = simulator.noteAt(x, y);
            if (note != null) {
                return Component.literal(builder.toString()).append(" ").append(Component.translatable(note));
            }
        }
        return Component.literal(builder.toString());
    }

    private Component statusLine() {
        if (!editable) {
            return Component.translatable(BlueprintMessages.NO_BLUEPRINT);
        }
        if (statusKey != null && System.currentTimeMillis() < statusUntil) {
            return statusArg > 0 ? Component.translatable(statusKey, statusArg) : Component.translatable(statusKey);
        }
        if (pasting) {
            return Component.translatable("screen.computerworks.paste_hint");
        }
        if (testMode) {
            Point hover = null;
            return Component.translatable("screen.computerworks.test_hint");
        }
        List<DrcWarning> warnings = stats.warnings();
        if (warnings.isEmpty()) {
            return Component.translatable("screen.computerworks.drc_clean");
        }
        DrcWarning warning = warnings.getFirst();
        Component text = Component.translatable("message.computerworks.drc." + warning.code().id(), warning.x(), warning.y());
        if (warnings.size() > 1) {
            text = text.copy().append(Component.translatable("screen.computerworks.drc_more", warnings.size() - 1));
        }
        return text;
    }

    private int statusColor() {
        if (statusKey != null && System.currentTimeMillis() < statusUntil) {
            return statusOk ? 0xFF8FDB8A : 0xFFFF8A7A;
        }
        if (!editable) {
            return 0xFFFF8A7A;
        }
        if (testMode || pasting) {
            return 0xFF9AD7FF;
        }
        if (!stats.warnings().isEmpty() && stats.warnings().getFirst().code() == com.computerworks.blueprint.DrcCode.SUPPLY_SHORT) {
            return 0xFFFF8A7A;
        }
        return stats.warnings().isEmpty() ? 0xFF8FDB8A : 0xFFFFD27A;
    }

    private int[] libraryActionX(int x) {
        String[] keys = {
                "screen.computerworks.template_paste",
                "screen.computerworks.template_rename",
                "screen.computerworks.template_delete",
                "screen.computerworks.template_test"
        };
        int[] xs = new int[4];
        int right = x + metrics.canvas() - 4;
        for (int i = 3; i >= 0; i--) {
            int width = font.width(Component.translatable(keys[i]));
            right -= width;
            xs[i] = right;
            right -= 6;
        }
        return xs;
    }

    private static String pinTypeLabel(PinType type) {
        return Component.translatable("screen.computerworks.pin." + type.id()).getString();
    }

    private void show(String key) {
        show(key, 0, false);
    }

    private void show(String key, int arg, boolean ok) {
        statusKey = key;
        statusArg = arg;
        statusOk = ok;
        statusUntil = System.currentTimeMillis() + 2500L;
    }

    private void compileInTable() {
        if (!editable) {
            show(BlueprintMessages.NO_BLUEPRINT);
            return;
        }
        commitName();
        publish();
        show("message.computerworks.compile_working", 0, true);
        PacketDistributor.sendToServer(new CompileBlueprintPayload(menu.getBlockPos()));
    }

    public void acceptCompile(CompileResultPayload payload) {
        show(payload.messageKey(), payload.packagePins(), payload.ok());
    }

    private Component rotationLabel() {
        return Component.translatable(rotation == Rotation.HORIZONTAL
                ? "screen.computerworks.rotation.horizontal"
                : "screen.computerworks.rotation.vertical");
    }

    private Component pinTypeLabel() {
        return Component.translatable("screen.computerworks.pin." + pinType.id());
    }

    private Component metalLabel(int layer) {
        String mark = layer == activeMetal ? "●" : (showMetal[layer] ? "" : "○");
        return Component.literal(mark).append(Component.translatable("screen.computerworks.layer.metal", layer + 1));
    }

    private static Component layerLabel(String key, boolean shown) {
        return Component.literal(shown ? "●" : "○").append(Component.translatable(key));
    }

    private LayerVisibility visibility() {
        boolean[] metal = new boolean[layout.metalLayers()];
        System.arraycopy(showMetal, 0, metal, 0, metal.length);
        return new LayerVisibility(showDiffusion, showGate, showPoly, showVia, metal);
    }

    private boolean hasSelection() {
        return selX0 >= 0 && selY0 >= 0 && selX1 >= 0 && selY1 >= 0;
    }

    private void clearSelection() {
        selX0 = selY0 = selX1 = selY1 = -1;
    }

    private boolean overBlueprintSlot(double mouseX, double mouseY) {
        int x = leftPos + metrics.slotX();
        int y = topPos + metrics.slotY();
        return mouseX >= x - 1 && mouseX < x + 17 && mouseY >= y - 1 && mouseY < y + 17;
    }

    private List<BlueprintChoice> blueprintChoices() {
        List<BlueprintChoice> choices = new ArrayList<>();
        if (minecraft == null || minecraft.player == null) {
            return choices;
        }
        Inventory inventory = minecraft.player.getInventory();
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(ModItems.CHIP_BLUEPRINT.get())) {
                ChipBlueprintComponent data = ChipBlueprintComponent.fromStack(stack);
                String name = data == null || data.name().isBlank()
                        ? Component.translatable("screen.computerworks.untitled").getString()
                        : data.name();
                choices.add(new BlueprintChoice(slot, name));
            }
        }
        return choices;
    }

    private void drawPicker(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = leftPos + IcDraftingTableMenu.CANVAS_X;
        int y = topPos + IcDraftingTableMenu.CANVAS_Y;
        int canvas = metrics.canvas();
        graphics.fill(x, y, x + canvas, y + canvas, 0xF2141C22);
        graphics.drawString(font, Component.translatable("screen.computerworks.blueprint_picker"), x + 6, y + 6, 0xFFE7E0D0, false);
        graphics.drawString(font, Component.translatable("screen.computerworks.blueprint_extract"), x + 6, y + 24, 0xFFFFE08A, false);
        List<BlueprintChoice> choices = blueprintChoices();
        if (choices.isEmpty()) {
            graphics.drawString(font, Component.translatable("screen.computerworks.blueprint_picker_empty"), x + 6, y + 46, 0xFFC8BBA4, false);
            return;
        }
        int rows = Math.max(1, (canvas - 50) / 16);
        for (int i = 0; i < choices.size() && i < rows; i++) {
            int row = y + 44 + i * 16;
            int color = mouseY >= row && mouseY < row + 16 ? 0xFF9AD7FF : 0xFFE7E0D0;
            graphics.drawString(font, font.plainSubstrByWidth(choices.get(i).name(), canvas - 16), x + 6, row + 3, color, false);
        }
    }

    private void handlePickerClick(double mouseX, double mouseY) {
        int x = leftPos + IcDraftingTableMenu.CANVAS_X;
        int y = topPos + IcDraftingTableMenu.CANVAS_Y;
        int canvas = metrics.canvas();
        if (mouseX < x || mouseY < y || mouseX > x + canvas || mouseY > y + canvas) {
            pickerOpen = false;
            return;
        }
        if (mouseY >= y + 22 && mouseY < y + 40) {
            PacketDistributor.sendToServer(new BlueprintSlotPayload(menu.getBlockPos(), BlueprintSlotPayload.EXTRACT));
            pickerOpen = false;
            return;
        }
        List<BlueprintChoice> choices = blueprintChoices();
        int rows = Math.max(1, (canvas - 50) / 16);
        for (int i = 0; i < choices.size() && i < rows; i++) {
            int row = y + 44 + i * 16;
            if (mouseY >= row && mouseY < row + 16) {
                PacketDistributor.sendToServer(new BlueprintSlotPayload(menu.getBlockPos(), choices.get(i).slot()));
                pickerOpen = false;
                return;
            }
        }
    }

    private record BlueprintChoice(int slot, String name) {
    }

    private static TruthTable tableFromPins(ChipLayout layout) {
        List<String> inputs = new ArrayList<>();
        List<String> outputs = new ArrayList<>();
        for (Pin pin : layout.pins()) {
            if (pin.type() == PinType.INPUT) {
                inputs.add(pin.name());
            } else if (pin.type() == PinType.OUTPUT) {
                outputs.add(pin.name());
            }
        }
        return new TruthTable(inputs, outputs, List.of(), List.of());
    }

    private static TruthSymbol nextInput(TruthSymbol symbol) {
        return switch (symbol) {
            case ZERO -> TruthSymbol.ONE;
            case ONE -> TruthSymbol.Z;
            case Z, STAY -> TruthSymbol.ZERO;
        };
    }

    private static TruthSymbol nextOutput(TruthSymbol symbol) {
        return switch (symbol) {
            case ZERO -> TruthSymbol.ONE;
            case ONE -> TruthSymbol.Z;
            case Z -> TruthSymbol.STAY;
            case STAY -> TruthSymbol.ZERO;
        };
    }

    private void drawLid(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = leftPos + IcDraftingTableMenu.CANVAS_X;
        int y = topPos + IcDraftingTableMenu.CANVAS_Y;
        graphics.fill(x, y, x + metrics.canvas(), y + metrics.canvas(), 0xF2141C22);
        lidEditor.draw(graphics, font, layout, x, y, metrics.canvas(), mouseX, mouseY);
        if (lidTextBox != null) {
            lidTextBox.visible = true;
        }
    }

    private void publishLid() {
        if (lidTextBox != null && lidTextBox.isFocused()) {
            lidEditor.applyText(layout, () -> {
            });
        }
        publish();
    }

    private void drawDip(GuiGraphics graphics) {
        int x = leftPos + IcDraftingTableMenu.CANVAS_X;
        int y = topPos + IcDraftingTableMenu.CANVAS_Y;
        graphics.fill(x, y, x + metrics.canvas(), y + metrics.canvas(), 0xF2141C22);
        int pins = DipPackage.resolvedSize(layout);
        int titleX = x + 6
                + font.width(Component.translatable("screen.computerworks.lid.tab_pins"))
                + 10
                + font.width(Component.translatable("screen.computerworks.lid.tab_lid"))
                + 8;
        graphics.drawString(font, font.plainSubstrByWidth(Component.translatable("screen.computerworks.dip_title", pins, DipPackage.vccPin(pins), DipPackage.gndPin(pins)).getString(), x + metrics.canvas() - titleX - 4), titleX, y + 6, 0xFFE7E0D0, false);
        graphics.drawString(font, "−", x + 6, y + 18, 0xFF9AD7FF, false);
        graphics.drawString(font, Component.translatable("screen.computerworks.dip_size", pins), x + 18, y + 18, 0xFFE7E0D0, false);
        graphics.drawString(font, "+", x + 62, y + 18, 0xFF9AD7FF, false);
        graphics.drawString(font, Component.translatable("screen.computerworks.dip_auto"), x + 150, y + 18, 0xFF9AD7FF, false);
        DipPinMap map = DipPackage.resolved(layout);
        DipDiagram.Scene scene = DipDiagram.build(layout, map, pins, x + 2, y + 30, metrics.canvas() - 4, metrics.canvas() - 34);
        drawDipBody(graphics, scene);
        for (DipDiagram.Route route : scene.routes()) {
            drawRoute(graphics, route.points());
        }
        drawDieMiniature(graphics, scene);
        for (DipDiagram.PinBox box : scene.pins()) {
            boolean selected = box.packagePin() == dipSelectedPin;
            graphics.fill(box.x(), box.y(), box.x() + box.w(), box.y() + box.h(), selected ? 0xFFFFC857 : 0xFFD0D6DC);
            graphics.fill(box.x(), box.y(), box.x() + box.w(), box.y() + 1, 0xFFF4F7FA);
            String name = dipPinName(map, box.packagePin());
            String label = name.isEmpty() ? Integer.toString(box.packagePin()) : box.packagePin() + " " + name;
            int labelY = box.y() + Math.max(0, (box.h() - 8) / 2);
            int color = selected ? 0xFFFFC857 : 0xFFE7E0D0;
            if (box.left()) {
                int width = font.width(label);
                int labelX = Math.max(x + 2, box.x() - 2 - width);
                if (selected) {
                    graphics.fill(labelX - 1, labelY - 1, box.x(), labelY + 9, 0x664C3A10);
                }
                graphics.drawString(font, font.plainSubstrByWidth(label, box.x() - (x + 2)), labelX, labelY, color, false);
            } else {
                int labelX = box.x() + box.w() + 2;
                if (selected) {
                    graphics.fill(box.x() + box.w(), labelY - 1, labelX + font.width(label) + 1, labelY + 9, 0x664C3A10);
                }
                graphics.drawString(font, font.plainSubstrByWidth(label, x + metrics.canvas() - (box.x() + box.w() + 3)), labelX, labelY, color, false);
            }
        }
    }

    private void drawDipBody(GuiGraphics graphics, DipDiagram.Scene scene) {
        int left = scene.bodyLeft();
        int top = scene.bodyTop();
        int right = scene.bodyRight();
        int bottom = scene.bodyBottom();
        graphics.fill(left, top, right, bottom, 0xFF1A242C);
        graphics.fill(left, top, right, top + 1, 0xFFE7E0D0);
        graphics.fill(left, bottom - 1, right, bottom, 0xFFE7E0D0);
        graphics.fill(left, top, left + 1, bottom, 0xFFE7E0D0);
        graphics.fill(right - 1, top, right, bottom, 0xFFE7E0D0);
        int notch = Math.min(8, (right - left) / 6);
        int mid = (left + right) / 2;
        graphics.fill(mid - notch, top, mid + notch, top + 3, 0xFF1A242C);
        graphics.fill(mid - notch, top + 2, mid + notch, top + 3, 0xFFE7E0D0);
    }

    private void drawDieMiniature(GuiGraphics graphics, DipDiagram.Scene scene) {
        int side = scene.dieSide();
        graphics.fill(scene.dieLeft() - 1, scene.dieTop() - 1, scene.dieLeft() + side + 1, scene.dieTop() + side + 1, 0xFF8C7340);
        graphics.fill(scene.dieLeft(), scene.dieTop(), scene.dieLeft() + side, scene.dieTop() + side, 0xFF1E2C34);
        int size = layout.size();
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int color = miniatureColor(x, y);
                if (color == 0) {
                    continue;
                }
                int x0 = scene.dieLeft() + x * side / size;
                int y0 = scene.dieTop() + y * side / size;
                int x1 = scene.dieLeft() + (x + 1) * side / size;
                int y1 = scene.dieTop() + (y + 1) * side / size;
                graphics.fill(x0, y0, Math.max(x0 + 1, x1), Math.max(y0 + 1, y1), color);
            }
        }
    }

    private int miniatureColor(int x, int y) {
        if (layout.pin(x, y) != null) {
            return PIN_COLOR;
        }
        for (int layer = layout.metalLayers() - 1; layer >= 0; layer--) {
            if (layout.metal(layer, x, y)) {
                return METAL_COLORS[layer];
            }
        }
        if (layout.poly(x, y)) {
            return POLY_COLOR;
        }
        if (layout.gate(x, y)) {
            return GATE_COLOR;
        }
        if (layout.diffusion(x, y) == Diffusion.N) {
            return N_COLOR;
        }
        if (layout.diffusion(x, y) == Diffusion.P) {
            return P_COLOR;
        }
        return 0;
    }

    private void drawRoute(GuiGraphics graphics, List<DipDiagram.XY> points) {
        for (int i = 1; i < points.size(); i++) {
            DipDiagram.XY a = points.get(i - 1);
            DipDiagram.XY b = points.get(i);
            int x0 = Math.min(a.x(), b.x());
            int x1 = Math.max(a.x(), b.x());
            int y0 = Math.min(a.y(), b.y());
            int y1 = Math.max(a.y(), b.y());
            graphics.fill(x0, y0, x1 + 1, y1 + 1, 0xFF4C8DFF);
        }
    }

    private String dipPinName(DipPinMap map, int packagePin) {
        for (Pin pin : layout.pins()) {
            if (map.packagePin(pin.index()) == packagePin) {
                return pin.name();
            }
        }
        return "";
    }

    private boolean handleDipClick(double mouseX, double mouseY) {
        int x = leftPos + IcDraftingTableMenu.CANVAS_X;
        int y = topPos + IcDraftingTableMenu.CANVAS_Y;
        if (mouseX < x || mouseY < y || mouseX > x + metrics.canvas() || mouseY > y + metrics.canvas()) {
            return false;
        }
        if (lidEditor.click(layout, x, y, metrics.canvas(), mouseX, mouseY, this::publishLid)) {
            if (lidEditor.consumeUnfocus()) {
                if (lidTextBox != null && lidTextBox.isFocused()) {
                    lidEditor.applyText(layout, () -> {
                    });
                }
                blurFields();
            }
            return true;
        }
        if (!editable) {
            return true;
        }
        int pins = DipPackage.resolvedSize(layout);
        if (!testMode && mouseY >= y + 16 && mouseY <= y + 28) {
            if (mouseX >= x + 4 && mouseX <= x + 16) {
                changePackageSize(pins - 2);
                return true;
            }
            if (mouseX >= x + 58 && mouseX <= x + 72) {
                changePackageSize(pins + 2);
                return true;
            }
            if (mouseX >= x + 146) {
                pushUndo();
                layout.setDipPinMap(DipPackage.autoAssign(layout, pins));
                publish();
                return true;
            }
        }
        DipPinMap map = DipPackage.resolved(layout);
        DipDiagram.Scene scene = DipDiagram.build(layout, map, pins, x + 2, y + 30, metrics.canvas() - 4, metrics.canvas() - 34);
        int packagePin = DipDiagram.pinAt(scene, mouseX, mouseY, x + 2, x + metrics.canvas() - 2);
        if (packagePin == 0) {
            dipSelectedPin = 0;
            return true;
        }
        DipPinEdit.Outcome outcome = DipPinEdit.click(layout, map, dipSelectedPin, packagePin, pins);
        dipSelectedPin = outcome.selectedPackagePin();
        if (outcome.changed()) {
            pushUndo();
            layout.setDipPinMap(DipPackage.repair(layoutWithMap(outcome.map())));
            publish();
        }
        return true;
    }

    private ChipLayout layoutWithMap(DipPinMap map) {
        ChipLayout copy = layout.copy();
        copy.setDipPinMap(map);
        return copy;
    }

    private void changePackageSize(int pins) {
        int smallest = DipPackage.smallestFit(layout);
        if (pins < smallest || pins > DipPackage.MAX_PINS || !DipPackage.validSize(pins)) {
            return;
        }
        pushUndo();
        layout.setPackagePins(pins);
        layout.setDipPinMap(DipPackage.autoAssign(layout, pins));
        publish();
    }

    private static List<Pin> dipRows(ChipLayout layout, DipPinMap map) {
        List<Pin> rows = new ArrayList<>(layout.pins());
        rows.sort(java.util.Comparator.comparingInt((Pin pin) -> map.packagePin(pin.index())).thenComparingInt(Pin::index));
        return rows;
    }

    private static int nextFreeSignalPin(ChipLayout layout, DipPinMap map, int pinIndex, int current, int pins) {
        int next = current;
        for (int step = 0; step < pins; step++) {
            next++;
            if (next > pins) {
                next = 1;
            }
            if (DipPackage.isSupplyPin(pins, next)) {
                continue;
            }
            boolean taken = false;
            for (Pin other : layout.pins()) {
                if (other.index() != pinIndex
                        && other.type() != PinType.CONSTANT_0
                        && other.type() != PinType.CONSTANT_1
                        && map.packagePin(other.index()) == next) {
                    taken = true;
                    break;
                }
            }
            if (!taken) {
                return next;
            }
        }
        return current;
    }

    private boolean clickedOverlayToggle(double mouseX, double mouseY) {
        return overButton(dipButton, mouseX, mouseY)
                || overButton(libraryButton, mouseX, mouseY)
                || overButton(helpButton, mouseX, mouseY)
                || overButton(truthButton, mouseX, mouseY);
    }

    private static boolean overButton(Button button, double mouseX, double mouseY) {
        return button != null && button.visible && mouseX >= button.getX() && mouseX < button.getX() + button.getWidth()
                && mouseY >= button.getY() && mouseY < button.getY() + button.getHeight();
    }

    private boolean overlayOpen() {
        return helpOpen || libraryOpen || pickerOpen || templateDialog || truthOpen || dipOpen || pinDialog || shrinkConfirm;
    }

    private void closeOverlays() {
        helpOpen = false;
        libraryOpen = false;
        pickerOpen = false;
        templateDialog = false;
        truthOpen = false;
        dipOpen = false;
        dipSelectedPin = 0;
        lidEditor.setLidTab(false);
        helpScroll = 0;
        pinDialog = false;
        shrinkConfirm = false;
        libraryRenameId = null;
        pendingDieSize = -1;
        hideTemplateFields();
        blurFields();
    }

    private void restoreOverlayFields() {
        if (templateDialog && templateNameBox != null) {
            templateNameBox.visible = true;
            templateDescBox.visible = true;
        }
        if (pinDialog && pinNameBox != null) {
            pinNameBox.visible = true;
        }
        if (libraryRenameId != null && templateNameBox != null) {
            templateNameBox.visible = true;
        }
    }

    private void renderOverlayFields(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (templateNameBox != null && templateNameBox.visible) {
            templateNameBox.render(graphics, mouseX, mouseY, partialTick);
        }
        if (templateDescBox != null && templateDescBox.visible) {
            templateDescBox.render(graphics, mouseX, mouseY, partialTick);
        }
        if (pinNameBox != null && pinNameBox.visible) {
            pinNameBox.render(graphics, mouseX, mouseY, partialTick);
        }
        if (lidTextBox != null && lidTextBox.visible) {
            lidTextBox.render(graphics, mouseX, mouseY, partialTick);
        }
    }

    private boolean clickOverlayField(double mouseX, double mouseY, int button) {
        EditBox[] boxes = {templateNameBox, templateDescBox, pinNameBox, lidTextBox};
        for (EditBox box : boxes) {
            if (box == null || !box.visible) {
                continue;
            }
            if (mouseX >= box.getX() && mouseX < box.getX() + box.getWidth() && mouseY >= box.getY() && mouseY < box.getY() + box.getHeight()) {
                blurFields();
                box.setFocused(true);
                setFocused(box);
                box.mouseClicked(mouseX, mouseY, button);
                return true;
            }
        }
        return false;
    }

    private boolean repairDipMap() {
        DipPinMap repaired = DipPackage.repair(layout);
        for (Pin pin : layout.pins()) {
            if (repaired.packagePin(pin.index()) != layout.dipPinMap().packagePin(pin.index())) {
                layout.setDipPinMap(repaired);
                return true;
            }
        }
        return false;
    }

    private void beginLibraryRename(ChipTemplate template, int x, int row) {
        libraryRenameId = template.id();
        int[] actions = libraryActionX(x);
        templateNameBox.setX(x + 6);
        templateNameBox.setY(row);
        templateNameBox.setWidth(Math.max(40, actions[0] - (x + 10)));
        templateNameBox.visible = true;
        templateDescBox.visible = false;
        templateNameBox.setValue(template.name());
        templateNameBox.setFocused(true);
        setFocused(templateNameBox);
    }

    private void commitLibraryRename() {
        if (libraryRenameId == null) {
            return;
        }
        String name = BlueprintText.sanitize(templateNameBox.getValue(), BlueprintText.NAME_LIMIT);
        for (ChipTemplate template : ClientTemplateLibrary.templates()) {
            if (template.id().equals(libraryRenameId)) {
                if (name.isEmpty()) {
                    name = template.name();
                }
                PacketDistributor.sendToServer(new TemplateActionPayload(TemplateActionPayload.RENAME, template.id(), name, template.description(), new byte[0]));
                break;
            }
        }
        libraryRenameId = null;
        templateNameBox.visible = false;
        blurFields();
    }

    private void openPinDialog(Pin pin) {
        closeOverlays();
        pinDialog = true;
        pinEditX = pin.x();
        pinEditY = pin.y();
        pinEditType = pin.type();
        pinNameBox.setX(leftPos + 40);
        pinNameBox.setY(topPos + 70);
        pinNameBox.setWidth(140);
        pinNameBox.visible = true;
        pinNameBox.setValue(pin.name());
        pinNameBox.setFocused(true);
        setFocused(pinNameBox);
    }

    private void drawPinDialog(GuiGraphics graphics) {
        int x = leftPos + 28;
        int y = topPos + 40;
        graphics.fill(x, y, x + 176, y + 92, 0xF2141C22);
        graphics.drawString(font, Component.translatable("screen.computerworks.pin_edit"), x + 12, y + 8, 0xFFE7E0D0, false);
        graphics.drawString(font, Component.translatable("screen.computerworks.pin_label"), x + 12, y + 20, 0xFFD0C4AE, false);
        graphics.drawString(font, pinTypeLabel(pinEditType), x + 12, y + 52, 0xFF9AD7FF, false);
        graphics.drawString(font, Component.translatable("screen.computerworks.pin_save"), x + 12, y + 74, 0xFF8FDB8A, false);
        graphics.drawString(font, Component.translatable("screen.computerworks.pin_cancel"), x + 70, y + 74, 0xFFFF8A7A, false);
    }

    private void handlePinDialogClick(double mouseX, double mouseY) {
        int x = leftPos + 28;
        int y = topPos + 40;
        if (mouseY >= y + 48 && mouseY <= y + 64 && mouseX >= x + 12 && mouseX <= x + 80) {
            pinEditType = pinEditType.next();
            return;
        }
        if (mouseY >= y + 70 && mouseY <= y + 86) {
            if (mouseX >= x + 12 && mouseX < x + 60) {
                savePinDialog();
            } else if (mouseX >= x + 70 && mouseX < x + 140) {
                closeOverlays();
            }
        }
    }

    private void savePinDialog() {
        Pin pin = layout.pin(pinEditX, pinEditY);
        if (pin == null || !editable || testMode) {
            closeOverlays();
            return;
        }
        String name = BlueprintText.sanitize(pinNameBox.getValue(), BlueprintText.PIN_NAME_LIMIT);
        if (name.isEmpty()) {
            name = pin.name();
        }
        Pin updated = pin.withName(name).withType(pinEditType);
        if (!updated.equals(pin)) {
            pushUndo();
            layout.setPin(updated);
            repairDipMap();
            stats = ChipNetlistAnalyzer.analyze(layout);
            publish();
        }
        closeOverlays();
    }

    private void drawShrinkConfirm(GuiGraphics graphics) {
        int x = leftPos + IcDraftingTableMenu.CANVAS_X + 16;
        int y = topPos + IcDraftingTableMenu.CANVAS_Y + 80;
        graphics.fill(x, y, x + 192, y + 64, 0xF2141C22);
        graphics.drawWordWrap(font, Component.translatable("screen.computerworks.shrink_confirm"), x + 8, y + 8, 176, 0xFFE7E0D0);
        graphics.drawString(font, Component.translatable("screen.computerworks.yes"), x + 16, y + 44, 0xFF8FDB8A, false);
        graphics.drawString(font, Component.translatable("screen.computerworks.no"), x + 80, y + 44, 0xFFFF8A7A, false);
    }

    private void handleShrinkClick(double mouseX, double mouseY) {
        int x = leftPos + IcDraftingTableMenu.CANVAS_X + 16;
        int y = topPos + IcDraftingTableMenu.CANVAS_Y + 80;
        if (mouseY < y + 40 || mouseY > y + 58) {
            return;
        }
        if (mouseX >= x + 16 && mouseX < x + 60) {
            if (pendingDieSize > 0) {
                applyDieSize(pendingDieSize, true);
            } else {
                shrinkConfirm = false;
            }
        } else if (mouseX >= x + 80 && mouseX < x + 130) {
            shrinkConfirm = false;
            pendingDieSize = -1;
        }
    }

    private record Snapshot(String name, byte[] layout) {
    }
}
