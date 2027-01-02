package com.computerworks.client;

import java.util.List;

import org.lwjgl.glfw.GLFW;

import com.computerworks.blueprint.ChipLayout;
import com.computerworks.blueprint.LidImages;
import com.computerworks.blueprint.LidMarkings;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.loading.FMLPaths;

/**
 * Lid tab of the DIP window. Text and images are placed in lid units and clipped to the body.
 */
public final class LidEditor {
    private static final int[] COLORS = {
            0xFFF4F0E4, 0xFFFFE08A, 0xFF9AD7FF, 0xFFFF8A7A, 0xFF8FDB8A, 0xFF1A1A1A, 0xFFE0A030, 0xFFE070C0
    };

    private boolean lidTab;
    private int tool; // 0 select, 1 text, 2 image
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
    private int dragOffX;
    private int dragOffY;
    private EditBox textBox;
    private List<LidImages.Sprite> library = List.of();

    public void attach(EditBox textBox) {
        this.textBox = textBox;
        reloadLibrary();
    }

    public boolean lidTab() {
        return lidTab;
    }

    public void setLidTab(boolean lidTab) {
        this.lidTab = lidTab;
        if (textBox != null) {
            textBox.visible = lidTab;
        }
        if (lidTab) {
            reloadLibrary();
        }
    }

    public void reloadLibrary() {
        library = LidImages.library(FMLPaths.CONFIGDIR.get());
        if (imageIndex >= library.size()) {
            imageIndex = 0;
        }
    }

    public void draw(GuiGraphics graphics, Font font, ChipLayout layout, int x, int y, int canvas, int mouseX, int mouseY) {
        graphics.drawString(font, Component.translatable("screen.computerworks.lid.tab_pins"), x + 6, y + 6, lidTab ? 0xFFC8BBA4 : 0xFFFFE08A, false);
        graphics.drawString(font, Component.translatable("screen.computerworks.lid.tab_lid"), x + 48, y + 6, lidTab ? 0xFFFFE08A : 0xFFC8BBA4, false);
        if (!lidTab) {
            return;
        }
        int[] lid = lidRect(x, y, canvas);
        graphics.fill(lid[0], lid[1], lid[2], lid[3], 0xFF1A242C);
        graphics.fill(lid[0], lid[1], lid[2], lid[1] + 1, 0xFFE7E0D0);
        graphics.fill(lid[0], lid[3] - 1, lid[2], lid[3], 0xFFE7E0D0);
        graphics.fill(lid[0], lid[1], lid[0] + 1, lid[3], 0xFFE7E0D0);
        graphics.fill(lid[2] - 1, lid[1], lid[2], lid[3], 0xFFE7E0D0);
        LidPainter.draw(graphics, font, layout.markings(), lid[0] + 2, lid[1] + 4, lid[2] - 2, lid[3] - 2, FMLPaths.CONFIGDIR.get());
        int notch = Math.min(10, (lid[2] - lid[0]) / 6);
        int mid = (lid[0] + lid[2]) / 2;
        graphics.fill(mid - notch, lid[1], mid + notch, lid[1] + 4, 0xFF1A242C);
        graphics.fill(mid - notch, lid[1] + 3, mid + notch, lid[1] + 4, 0xFFE7E0D0);
        if (selected >= 0 && selected < layout.markings().elements().size()) {
            outline(graphics, layout.markings().elements().get(selected), lid);
        }
        drawControls(graphics, font, x, y, canvas, mouseX, mouseY);
    }

    public boolean click(ChipLayout layout, int x, int y, int canvas, double mouseX, double mouseY, Runnable changed) {
        if (mouseX >= x + 4 && mouseX <= x + 40 && mouseY >= y + 4 && mouseY <= y + 16) {
            setLidTab(false);
            return true;
        }
        if (mouseX >= x + 44 && mouseX <= x + 80 && mouseY >= y + 4 && mouseY <= y + 16) {
            setLidTab(true);
            return true;
        }
        if (!lidTab) {
            return false;
        }
        if (clickControls(layout, x, y, canvas, mouseX, mouseY, changed)) {
            return true;
        }
        int[] lid = lidRect(x, y, canvas);
        if (mouseX < lid[0] || mouseX > lid[2] || mouseY < lid[1] || mouseY > lid[3]) {
            return true;
        }
        int hit = hit(layout.markings(), lid, mouseX, mouseY);
        if (hit >= 0) {
            selected = hit;
            LidMarkings.Element element = layout.markings().elements().get(hit);
            dragging = true;
            resizing = element instanceof LidMarkings.Image image && nearCorner(image, lid, mouseX, mouseY);
            dragOffX = LidPainter.toUnit((int) mouseX, lid[0] + 2, lid[2] - lid[0] - 4) - element.x();
            dragOffY = LidPainter.toUnit((int) mouseY, lid[1] + 4, lid[3] - lid[1] - 6) - element.y();
            syncTextBox(element);
            return true;
        }
        int ux = LidPainter.toUnit((int) mouseX, lid[0] + 2, lid[2] - lid[0] - 4);
        int uy = LidPainter.toUnit((int) mouseY, lid[1] + 4, lid[3] - lid[1] - 6);
        if (tool == 1) {
            String text = textBox == null || textBox.getValue().isBlank() ? "IC" : textBox.getValue();
            layout.setMarkings(layout.markings().with(new LidMarkings.Text(ux, uy, text, color, size, bold, italic, underline, strike)));
            selected = layout.markings().elements().size() - 1;
            changed.run();
        } else if (tool == 2 && !library.isEmpty()) {
            LidImages.Sprite sprite = library.get(Math.floorMod(imageIndex, library.size()));
            layout.setMarkings(layout.markings().with(new LidMarkings.Image(ux, uy, 180, 180, sprite.id(), color, sprite.png())));
            selected = layout.markings().elements().size() - 1;
            changed.run();
        } else {
            selected = -1;
        }
        return true;
    }

    public boolean drag(ChipLayout layout, int x, int y, int canvas, double mouseX, double mouseY) {
        if (!lidTab || !dragging || selected < 0 || selected >= layout.markings().elements().size()) {
            return lidTab;
        }
        int[] lid = lidRect(x, y, canvas);
        LidMarkings.Element element = layout.markings().elements().get(selected);
        int ux = LidPainter.toUnit((int) mouseX, lid[0] + 2, lid[2] - lid[0] - 4);
        int uy = LidPainter.toUnit((int) mouseY, lid[1] + 4, lid[3] - lid[1] - 6);
        if (resizing && element instanceof LidMarkings.Image image) {
            layout.setMarkings(layout.markings().replace(selected, image.resized(Math.max(40, ux - image.x()), Math.max(40, uy - image.y()))));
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
        if ((key == GLFW.GLFW_KEY_DELETE || key == GLFW.GLFW_KEY_BACKSPACE) && selected >= 0 && (textBox == null || !textBox.isFocused())) {
            layout.setMarkings(layout.markings().remove(selected));
            selected = -1;
            changed.run();
            return true;
        }
        return false;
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

    private void drawControls(GuiGraphics graphics, Font font, int x, int y, int canvas, int mouseX, int mouseY) {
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
        graphics.drawString(font, "-", x + 170, row + 2, 0xFF9AD7FF, false);
        graphics.drawString(font, Integer.toString(size), x + 180, row + 2, 0xFFE7E0D0, false);
        graphics.drawString(font, "+", x + 190, row + 2, 0xFF9AD7FF, false);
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
            graphics.drawString(font, font.plainSubstrByWidth("< " + title + " >", canvas - 120), x + 110, colorY + 1, 0xFFE7E0D0, false);
        }
        graphics.drawString(font, Component.translatable("screen.computerworks.lid.hint"), x + 6, y + canvas - 12, 0xFFC8BBA4, false);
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
            if (mouseX >= x + 168 && mouseX <= x + 178) {
                size = Math.max(1, size - 1);
                restyle(layout, changed);
                return true;
            }
            if (mouseX >= x + 188 && mouseX <= x + 200) {
                size = Math.min(4, size + 1);
                restyle(layout, changed);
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

    private static int[] lidRect(int x, int y, int canvas) {
        return new int[] {x + 28, y + 22, x + canvas - 28, y + canvas - 58};
    }

    private static int hit(LidMarkings markings, int[] lid, double mouseX, double mouseY) {
        int left = lid[0] + 2;
        int top = lid[1] + 4;
        int width = lid[2] - lid[0] - 4;
        int height = lid[3] - lid[1] - 6;
        for (int i = markings.elements().size() - 1; i >= 0; i--) {
            LidMarkings.Element element = markings.elements().get(i);
            int x0 = LidPainter.toScreen(element.x(), left, width);
            int y0 = LidPainter.toScreen(element.y(), top, height);
            int x1 = x0 + 24;
            int y1 = y0 + 12;
            if (element instanceof LidMarkings.Image image) {
                x1 = LidPainter.toScreen(image.x() + image.width(), left, width);
                y1 = LidPainter.toScreen(image.y() + image.height(), top, height);
            }
            if (mouseX >= x0 && mouseX <= x1 && mouseY >= y0 && mouseY <= y1) {
                return i;
            }
        }
        return -1;
    }

    private static boolean nearCorner(LidMarkings.Image image, int[] lid, double mouseX, double mouseY) {
        int left = lid[0] + 2;
        int top = lid[1] + 4;
        int width = lid[2] - lid[0] - 4;
        int height = lid[3] - lid[1] - 6;
        int x1 = LidPainter.toScreen(image.x() + image.width(), left, width);
        int y1 = LidPainter.toScreen(image.y() + image.height(), top, height);
        return Math.abs(mouseX - x1) <= 4 && Math.abs(mouseY - y1) <= 4;
    }

    private static void outline(GuiGraphics graphics, LidMarkings.Element element, int[] lid) {
        int left = lid[0] + 2;
        int top = lid[1] + 4;
        int width = lid[2] - lid[0] - 4;
        int height = lid[3] - lid[1] - 6;
        int x0 = LidPainter.toScreen(element.x(), left, width);
        int y0 = LidPainter.toScreen(element.y(), top, height);
        int x1 = x0 + 24;
        int y1 = y0 + 10;
        if (element instanceof LidMarkings.Image image) {
            x1 = LidPainter.toScreen(image.x() + image.width(), left, width);
            y1 = LidPainter.toScreen(image.y() + image.height(), top, height);
        }
        graphics.fill(x0, y0, x1, y0 + 1, 0xFFFFE08A);
        graphics.fill(x0, y1, x1, y1 + 1, 0xFFFFE08A);
        graphics.fill(x0, y0, x0 + 1, y1, 0xFFFFE08A);
        graphics.fill(x1, y0, x1 + 1, y1 + 1, 0xFFFFE08A);
    }
}
