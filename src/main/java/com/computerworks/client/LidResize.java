package com.computerworks.client;

/**
 * Image resize math for the lid editor. Corners are NW, NE, SW, SE.
 * Shift keeps the starting aspect ratio. The opposite corner stays put.
 */
public final class LidResize {
    public static final int NW = 0;
    public static final int NE = 1;
    public static final int SW = 2;
    public static final int SE = 3;
    public static final int MIN = 40;

    private LidResize() {
    }

    public record Box(int x, int y, int width, int height) {
    }

    public static Box apply(Box start, int corner, int mouseX, int mouseY, boolean shift) {
        int left = start.x();
        int top = start.y();
        int right = start.x() + start.width();
        int bottom = start.y() + start.height();
        int x = left;
        int y = top;
        int w = start.width();
        int h = start.height();
        if (corner == SE || corner == NE) {
            w = mouseX - left;
        } else {
            x = mouseX;
            w = right - mouseX;
        }
        if (corner == SE || corner == SW) {
            h = mouseY - top;
        } else {
            y = mouseY;
            h = bottom - mouseY;
        }
        if (shift && start.width() > 0 && start.height() > 0) {
            float scaleX = w / (float) start.width();
            float scaleY = h / (float) start.height();
            float scale = Math.abs(scaleX - 1f) >= Math.abs(scaleY - 1f) ? scaleX : scaleY;
            w = Math.round(start.width() * scale);
            h = Math.round(start.height() * scale);
        }
        w = Math.max(MIN, w);
        h = Math.max(MIN, h);
        if (shift && start.width() > 0 && start.height() > 0) {
            h = Math.max(MIN, Math.round(w * (start.height() / (float) start.width())));
            w = Math.max(MIN, Math.round(h * (start.width() / (float) start.height())));
        }
        if (corner == NW || corner == SW) {
            x = right - w;
        } else {
            x = left;
        }
        if (corner == NW || corner == NE) {
            y = bottom - h;
        } else {
            y = top;
        }
        return new Box(x, y, w, h);
    }
}
