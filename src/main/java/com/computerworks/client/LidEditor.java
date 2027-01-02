package com.computerworks.client;

import java.util.List;

import org.lwjgl.glfw.GLFW;

import com.computerworks.blueprint.ChipLayout;
import com.computerworks.blueprint.DipPackage;
import com.computerworks.blueprint.LidImages;
import com.computerworks.blueprint.LidMarkings;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.neoforged.fml.loading.FMLPaths;

/**
 * Lid tab of the DIP window. The outline is the 3D body top face, pin-1 end at the top.
 */
public final class LidEditor {
    private static final int[] COLORS = {
            0xFFF4F0E4, 0xFFFFE08A, 0xFF9AD7FF, 0xFFFF8A7A, 0xFF8FDB8A, 0xFF1A1A1A, 0xFFE0A030, 0xFFE070C0
    };

    private boolean lidTab;
    private int tool;
    private int selected = -1;
    private int color = COLORS[0];
    private int size = 1;
    private boolean bold;
    private boolean italic;
    private boolean underline;
    private boolean strike;
    private int imageIndex;
    private boolean dragging;
    private boolean resizing;
    private int resizeCorner = LidResize.SE;
    private LidResize.Box resizeStart;
    private int dragOffX;
    private int dragOffY;
    private static final int HANDLE = 4;
    private boolean unfocus;
    private EditBox textBox;
    private Font font;
    private List<LidImages.Sprite> library = List.of();
    private int pinsTabRight = 40;
    private int lidTabLeft = 48;
    private int lidTabRight = 80;

    public void attach(EditBox textBox) {
        this.textBox = textBox;
        reloadLibrary();
    }

    public boolean lidTab() {
        return lidTab;
    }

    public boolean consumeUnfocus() {
        boolean value = unfocus;
        unfocus = false;
        return value;
    }

    public boolean hasSelection() {
        return selected >= 0;
    }

    public void setLidTab(boolean lidTab) {
        this.lidTab = lidTab;
        if (textBox != null) {
            textBox.visible = lidTab;
        }
        if (lidTab) {
            reloadLibrary();
        } else {
            selected = -1;
            dragging = false;
        }
    }

    public void reloadLibrary() {
        library = LidImages.library(FMLPaths.CONFIGDIR.get());
        if (imageIndex >= library.size()) {
            imageIndex = 0;
        }
    }

    public void draw(GuiGraphics graphics, Font font, ChipLayout layout, int x, int y, int canvas, int mouseX, int mouseY) {
        this.font = font;
        String pinsLabel = Component.translatable("screen.computerworks.lid.tab_pins").getString();
        String lidLabel = Component.translatable("screen.computerworks.lid.tab_lid").getString();
        pinsTabRight = x + 6 + font.width(pinsLabel);
        lidTabLeft = pinsTabRight + 10;
        lidTabRight = lidTabLeft + font.width(lidLabel);
        graphics.drawString(font, pinsLabel, x + 6, y + 6, lidTab ? 0xFFC8BBA4 : 0xFFFFE08A, false);
        graphics.drawString(font, lidLabel, lidTabLeft, y + 6, lidTab ? 0xFFFFE08A : 0xFFC8BBA4, false);
        if (!lidTab) {
            return;
        }
        int pins = DipPackage.resolvedSize(layout);
        int[] lid = lidRect(layout, x, y, canvas);
        graphics.fill(lid[0], lid[1], lid[2], lid[3], 0xFF1A242C);
        graphics.fill(lid[0], lid[1], lid[2], lid[1] + 1, 0xFFE7E0D0);
        graphics.fill(lid[0], lid[3] - 1, lid[2], lid[3], 0xFFE7E0D0);
        graphics.fill(lid[0], lid[1], lid[0] + 1, lid[3], 0xFFE7E0D0);
        graphics.fill(lid[2] - 1, lid[1], lid[2], lid[3], 0xFFE7E0D0);
        LidPainter.draw(graphics, font, layout.markings(), lid[0], lid[1], lid[2], lid[3], FMLPaths.CONFIGDIR.get());
        int notch = Math.max(4, Math.min(10, (lid[2] - lid[0]) / 6));
        int mid = (lid[0] + lid[2]) / 2;
        graphics.fill(mid - notch, lid[1], mid + notch, lid[1] + 4, 0xFF1A242C);
        graphics.fill(mid - notch, lid[1] + 3, mid + notch, lid[1] + 4, 0xFFE7E0D0);
        if (selected >= 0 && selected < layout.markings().elements().size()) {
            LidMarkings.Element chosen = layout.markings().elements().get(selected);
            outline(graphics, font, chosen, lid);
            if (chosen instanceof LidMarkings.Image image) {
                drawHandles(graphics, image, lid, mouseX, mouseY);
            }
        }
        drawControls(graphics, font, x, y, canvas);
    }

    public int tabEnd() {
        return lidTabRight;
    }

    public boolean click(ChipLayout layout, int x, int y, int canvas, double mouseX, double mouseY, Runnable changed) {
        if (mouseY >= y + 4 && mouseY <= y + 16 && mouseX >= x + 4 && mouseX <= pinsTabRight + 2) {
            setLidTab(false);
            return true;
        }
        if (mouseY >= y + 4 && mouseY <= y + 16 && mouseX >= lidTabLeft - 2 && mouseX <= lidTabRight + 2) {
            setLidTab(true);
            return true;
        }
        if (!lidTab) {
            return false;
        }
        if (clickControls(layout, x, y, canvas, mouseX, mouseY, changed)) {
            unfocus = true;
            return true;
        }
        int[] lid = lidRect(layout, x, y, canvas);
        if (selected >= 0 && selected < layout.markings().elements().size()
                && layout.markings().elements().get(selected) instanceof LidMarkings.Image selectedImage) {
            int corner = handleAt(selectedImage, lid, mouseX, mouseY);
            if (corner >= 0) {
                unfocus = true;
                dragging = true;
                resizing = true;
                resizeCorner = corner;
                resizeStart = new LidResize.Box(selectedImage.x(), selectedImage.y(), selectedImage.width(), selectedImage.height());
                return true;
            }
        }
        if (mouseX < lid[0] || mouseX > lid[2] || mouseY < lid[1] || mouseY > lid[3]) {
            unfocus = true;
            return true;
        }
        unfocus = true;
        int hit = hit(layout.markings(), lid, mouseX, mouseY);
        if (hit >= 0) {
            selected = hit;
            LidMarkings.Element element = layout.markings().elements().get(hit);
            dragging = true;
            resizing = false;
            if (element instanceof LidMarkings.Image image) {
                int corner = handleAt(image, lid, mouseX, mouseY);
                if (corner >= 0) {
                    resizing = true;
                    resizeCorner = corner;
                    resizeStart = new LidResize.Box(image.x(), image.y(), image.width(), image.height());
                }
            }
            dragOffX = LidPainter.toUnit((int) mouseX, lid[0], lid[2] - lid[0]) - element.x();
            dragOffY = LidPainter.toUnit((int) mouseY, lid[1], lid[3] - lid[1]) - element.y();
            syncTextBox(element);
            return true;
        }
        int ux = LidPainter.toUnit((int) mouseX, lid[0], lid[2] - lid[0]);
        int uy = LidPainter.toUnit((int) mouseY, lid[1], lid[3] - lid[1]);
        if (tool == 1) {
            String text = textBox == null || textBox.getValue().isBlank() ? "IC" : textBox.getValue();
            layout.setMarkings(layout.markings().with(new LidMarkings.Text(ux, uy, text, color, size, bold, italic, underline, strike)));
            selected = layout.markings().elements().size() - 1;
            tool = 0;
            changed.run();
        } else if (tool == 2 && !library.isEmpty()) {
            LidImages.Sprite sprite = library.get(Math.floorMod(imageIndex, library.size()));
            layout.setMarkings(layout.markings().with(new LidMarkings.Image(ux, uy, 180, 180, sprite.id(), color, sprite.png())));
            selected = layout.markings().elements().size() - 1;
            tool = 0;
            changed.run();
        } else {
            selected = -1;
        }
        return true;
    }

    public boolean drag(ChipLayout layout, int x, int y, int canvas, double mouseX, double mouseY, boolean shift) {
        if (!lidTab || !dragging || selected < 0 || selected >= layout.markings().elements().size()) {
            return lidTab;
        }
        int[] lid = lidRect(layout, x, y, canvas);
        LidMarkings.Element element = layout.markings().elements().get(selected);
        int ux = LidPainter.toUnit((int) mouseX, lid[0], lid[2] - lid[0]);
        int uy = LidPainter.toUnit((int) mouseY, lid[1], lid[3] - lid[1]);
        if (resizing && element instanceof LidMarkings.Image image && resizeStart != null) {
            // Poll the live Shift key on every drag sample, including a Shift press that starts mid-drag.
            boolean proportional = shift || net.minecraft.client.gui.screens.Screen.hasShiftDown();
            LidResize.Box box = LidResize.apply(resizeStart, resizeCorner, ux, uy, proportional);
            layout.setMarkings(layout.markings().replace(selected, new LidMarkings.Image(
                    box.x(), box.y(), box.width(), box.height(), image.imageId(), image.tint(), image.png()
            )));
        } else {
            layout.setMarkings(layout.markings().replace(selected, element.moved(ux - dragOffX, uy - dragOffY)));
        }
        return true;
    }

    public void release(ChipLayout layout, Runnable changed) {
        if (dragging) {
            dragging = false;
            resizing = false;
            changed.run();
        }
    }

    public boolean key(ChipLayout layout, int key, Runnable changed) {
        if (!lidTab) {
            return false;
        }
        if (key == GLFW.GLFW_KEY_DELETE && selected >= 0) {
            deleteSelected(layout, changed);
            return true;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE && selected >= 0 && (textBox == null || !textBox.isFocused())) {
            deleteSelected(layout, changed);
            return true;
        }
        return false;
    }

    public boolean escape() {
        if (!lidTab) {
            return false;
        }
        if (selected < 0 && (textBox == null || !textBox.isFocused())) {
            return false;
        }
        selected = -1;
        dragging = false;
        unfocus = true;
        return true;
    }

    public void applyText(ChipLayout layout, Runnable changed) {
        if (textBox == null || selected < 0 || selected >= layout.markings().elements().size()) {
            return;
        }
        LidMarkings.Element element = layout.markings().elements().get(selected);
        if (element instanceof LidMarkings.Text text) {
            layout.setMarkings(layout.markings().replace(selected, new LidMarkings.Text(
                    text.x(), text.y(), textBox.getValue(), color, size, bold, italic, underline, strike
            )));
            changed.run();
        }
    }

    private void deleteSelected(ChipLayout layout, Runnable changed) {
        if (selected < 0 || selected >= layout.markings().elements().size()) {
            return;
        }
        layout.setMarkings(layout.markings().remove(selected));
        selected = -1;
        unfocus = true;
        changed.run();
    }

    private void drawControls(GuiGraphics graphics, Font font, int x, int y, int canvas) {
        int row = y + canvas - 52;
        String[] tools = {"screen.computerworks.lid.select", "screen.computerworks.lid.text", "screen.computerworks.lid.image"};
        for (int i = 0; i < tools.length; i++) {
            int bx = x + 6 + i * 36;
            graphics.fill(bx, row, bx + 34, row + 12, tool == i ? 0xFF4C3A10 : 0xFF2A2118);
            graphics.drawString(font, Component.translatable(tools[i]), bx + 2, row + 2, 0xFFE7E0D0, false);
        }
        graphics.drawString(font, "B", x + 118, row + 2, bold ? 0xFFFFE08A : 0xFFC8BBA4, false);
        graphics.drawString(font, "I", x + 130, row + 2, italic ? 0xFFFFE08A : 0xFFC8BBA4, false);
        graphics.drawString(font, "U", x + 142, row + 2, underline ? 0xFFFFE08A : 0xFFC8BBA4, false);
        graphics.drawString(font, "S", x + 154, row + 2, strike ? 0xFFFFE08A : 0xFFC8BBA4, false);
        graphics.drawString(font, "-", x + 168, row + 2, 0xFF9AD7FF, false);
        graphics.drawString(font, Integer.toString(size), x + 176, row + 2, 0xFFE7E0D0, false);
        graphics.drawString(font, "+", x + 184, row + 2, 0xFF9AD7FF, false);
        String del = Component.translatable("screen.computerworks.lid.delete").getString();
        int delX = x + canvas - 6 - font.width(del);
        graphics.drawString(font, del, delX, row + 2, selected >= 0 ? 0xFFFF8A7A : 0xFFC8BBA4, false);
        int colorY = row + 16;
        for (int i = 0; i < COLORS.length; i++) {
            int cx = x + 6 + i * 12;
            graphics.fill(cx, colorY, cx + 10, colorY + 10, COLORS[i]);
            if (COLORS[i] == color) {
                graphics.fill(cx, colorY + 10, cx + 10, colorY + 11, 0xFFFFE08A);
            }
        }
        if (!library.isEmpty()) {
            LidImages.Sprite sprite = library.get(Math.floorMod(imageIndex, library.size()));
            String title = sprite.titleKey().startsWith("screen.")
                    ? Component.translatable(sprite.titleKey()).getString()
                    : sprite.id();
            graphics.drawString(font, font.plainSubstrByWidth("< " + title + " >", Math.max(20, canvas - 116)), x + 110, colorY + 1, 0xFFE7E0D0, false);
        }
        java.util.List<net.minecraft.util.FormattedCharSequence> hint = font.split(Component.translatable("screen.computerworks.lid.hint"), canvas - 12);
        int hintY = y + canvas - 12 - Math.max(0, Math.min(2, hint.size()) - 1) * 10;
        for (int i = 0; i < hint.size() && i < 2; i++) {
            graphics.drawString(font, hint.get(i), x + 6, hintY + i * 10, 0xFFC8BBA4, false);
        }
    }

    private boolean clickControls(ChipLayout layout, int x, int y, int canvas, double mouseX, double mouseY, Runnable changed) {
        int row = y + canvas - 52;
        if (mouseY >= row && mouseY <= row + 12) {
            for (int i = 0; i < 3; i++) {
                int bx = x + 6 + i * 36;
                if (mouseX >= bx && mouseX <= bx + 34) {
                    tool = i;
                    return true;
                }
            }
            if (mouseX >= x + 116 && mouseX <= x + 126) {
                bold = !bold;
                restyle(layout, changed);
                return true;
            }
            if (mouseX >= x + 128 && mouseX <= x + 138) {
                italic = !italic;
                restyle(layout, changed);
                return true;
            }
            if (mouseX >= x + 140 && mouseX <= x + 150) {
                underline = !underline;
                restyle(layout, changed);
                return true;
            }
            if (mouseX >= x + 152 && mouseX <= x + 162) {
                strike = !strike;
                restyle(layout, changed);
                return true;
            }
            if (mouseX >= x + 166 && mouseX <= x + 174) {
                size = Math.max(1, size - 1);
                restyle(layout, changed);
                return true;
            }
            if (mouseX >= x + 182 && mouseX <= x + 192) {
                size = Math.min(4, size + 1);
                restyle(layout, changed);
                return true;
            }
            String del = Component.translatable("screen.computerworks.lid.delete").getString();
            int delX = font == null ? x + canvas - 28 : x + canvas - 6 - font.width(del);
            if (mouseX >= delX - 2 && mouseX <= x + canvas - 4) {
                deleteSelected(layout, changed);
                return true;
            }
        }
        int colorY = row + 16;
        if (mouseY >= colorY && mouseY <= colorY + 10) {
            for (int i = 0; i < COLORS.length; i++) {
                int cx = x + 6 + i * 12;
                if (mouseX >= cx && mouseX <= cx + 10) {
                    color = COLORS[i];
                    restyle(layout, changed);
                    return true;
                }
            }
            if (!library.isEmpty() && mouseX >= x + 110) {
                imageIndex = mouseX < x + 130 ? imageIndex - 1 : imageIndex + 1;
                tool = 2;
                return true;
            }
        }
        return false;
    }

    private void restyle(ChipLayout layout, Runnable changed) {
        if (selected < 0 || selected >= layout.markings().elements().size()) {
            return;
        }
        LidMarkings.Element element = layout.markings().elements().get(selected);
        if (element instanceof LidMarkings.Text text) {
            String value = textBox == null ? text.text() : textBox.getValue();
            layout.setMarkings(layout.markings().replace(selected, new LidMarkings.Text(
                    text.x(), text.y(), value, color, size, bold, italic, underline, strike
            )));
            changed.run();
        } else if (element instanceof LidMarkings.Image image) {
            layout.setMarkings(layout.markings().replace(selected, new LidMarkings.Image(
                    image.x(), image.y(), image.width(), image.height(), image.imageId(), color, image.png()
            )));
            changed.run();
        }
    }

    private void syncTextBox(LidMarkings.Element element) {
        if (textBox == null) {
            return;
        }
        if (element instanceof LidMarkings.Text text) {
            textBox.setValue(text.text());
            color = text.color();
            size = text.size();
            bold = text.bold();
            italic = text.italic();
            underline = text.underline();
            strike = text.strikethrough();
        } else if (element instanceof LidMarkings.Image image) {
            color = image.tint();
        }
    }

    static int[] lidRect(ChipLayout layout, int x, int y, int canvas) {
        int pins = DipPackage.resolvedSize(layout);
        return LidAspect.preview(x + 8, y + 20, x + canvas - 8, y + canvas - 58, pins);
    }

    private int hit(LidMarkings markings, int[] lid, double mouseX, double mouseY) {
        int width = lid[2] - lid[0];
        int height = lid[3] - lid[1];
        for (int i = markings.elements().size() - 1; i >= 0; i--) {
            LidMarkings.Element element = markings.elements().get(i);
            int x0 = LidPainter.toScreen(element.x(), lid[0], width);
            int y0 = LidPainter.toScreen(element.y(), lid[1], height);
            int x1 = x0 + 8;
            int y1 = y0 + 8;
            if (element instanceof LidMarkings.Text text) {
                int textW = font == null ? 24 : font.width(Component.literal(text.text()).withStyle(Style.EMPTY
                        .withBold(text.bold()).withItalic(text.italic())));
                x1 = x0 + Math.max(8, textW * text.size());
                y1 = y0 + Math.max(8, 8 * text.size());
            } else if (element instanceof LidMarkings.Image image) {
                x1 = LidPainter.toScreen(image.x() + image.width(), lid[0], width);
                y1 = LidPainter.toScreen(image.y() + image.height(), lid[1], height);
            }
            if (mouseX >= x0 && mouseX <= x1 && mouseY >= y0 && mouseY <= y1) {
                return i;
            }
        }
        return -1;
    }

    private static void drawHandles(GuiGraphics graphics, LidMarkings.Image image, int[] lid, int mouseX, int mouseY) {
        int[][] corners = handleCenters(image, lid);
        int hover = handleAt(image, lid, mouseX, mouseY);
        for (int i = 0; i < corners.length; i++) {
            int cx = corners[i][0];
            int cy = corners[i][1];
            int half = HANDLE / 2;
            int fill = i == hover ? 0xFFFFFFFF : 0xFFFFC400;
            graphics.fill(cx - half - 1, cy - half - 1, cx - half + HANDLE + 1, cy - half + HANDLE + 1, 0xFF1A1208);
            graphics.fill(cx - half, cy - half, cx - half + HANDLE, cy - half + HANDLE, fill);
        }
    }

    private static int handleAt(LidMarkings.Image image, int[] lid, double mouseX, double mouseY) {
        int[][] corners = handleCenters(image, lid);
        int half = HANDLE / 2;
        for (int i = 0; i < corners.length; i++) {
            int cx = corners[i][0];
            int cy = corners[i][1];
            if (mouseX >= cx - half - 1 && mouseX < cx - half + HANDLE + 1 && mouseY >= cy - half - 1 && mouseY < cy - half + HANDLE + 1) {
                return i;
            }
        }
        return -1;
    }

    private static int[][] handleCenters(LidMarkings.Image image, int[] lid) {
        int width = lid[2] - lid[0];
        int height = lid[3] - lid[1];
        int x0 = LidPainter.toScreen(image.x(), lid[0], width);
        int y0 = LidPainter.toScreen(image.y(), lid[1], height);
        int x1 = LidPainter.toScreen(image.x() + image.width(), lid[0], width);
        int y1 = LidPainter.toScreen(image.y() + image.height(), lid[1], height);
        int mx = (x0 + x1) / 2;
        int my = (y0 + y1) / 2;
        return new int[][] {{x0, y0}, {x1, y0}, {x0, y1}, {x1, y1}, {mx, y0}, {x1, my}, {mx, y1}, {x0, my}};
    }

    private static void outline(GuiGraphics graphics, Font font, LidMarkings.Element element, int[] lid) {
        int width = lid[2] - lid[0];
        int height = lid[3] - lid[1];
        int x0 = LidPainter.toScreen(element.x(), lid[0], width);
        int y0 = LidPainter.toScreen(element.y(), lid[1], height);
        int x1 = x0 + 8;
        int y1 = y0 + 8;
        if (element instanceof LidMarkings.Text text) {
            int textW = font.width(Component.literal(text.text()).withStyle(Style.EMPTY.withBold(text.bold()).withItalic(text.italic())));
            x1 = x0 + Math.max(8, textW * text.size());
            y1 = y0 + Math.max(8, 8 * text.size());
        } else if (element instanceof LidMarkings.Image image) {
            x1 = LidPainter.toScreen(image.x() + image.width(), lid[0], width);
            y1 = LidPainter.toScreen(image.y() + image.height(), lid[1], height);
        }
        x1 = Math.min(x1, lid[2]);
        y1 = Math.min(y1, lid[3]);
        graphics.fill(x0, y0, x1, y0 + 1, 0xFFFFE08A);
        graphics.fill(x0, y1, x1, y1 + 1, 0xFFFFE08A);
        graphics.fill(x0, y0, x0 + 1, y1, 0xFFFFE08A);
        graphics.fill(x1, y0, x1 + 1, y1 + 1, 0xFFFFE08A);
    }
}
