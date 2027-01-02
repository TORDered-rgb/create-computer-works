package com.computerworks.client;

/**
 * Image resize math for the lid editor.
 * Corners are NW, NE, SW, SE. Sides are N, E, S, W.
 * A side drag moves only that edge. Shift keeps the starting aspect ratio.
 */
public final class LidResize {
    public static final int NW = 0;
    public static final int NE = 1;
    public static final int SW = 2;
    public static final int SE = 3;
    public static final int N = 4;
    public static final int E = 5;
    public static final int S = 6;
    public static final int W = 7;
    public static final int MIN = 40;

    private LidResize() {
    }

    public record Box(int x, int y, int width, int height) {
    }

    public static Box apply(Box start, int handle, int mouseX, int mouseY, boolean shift) {
        if (handle >= N && handle <= W) {
            return side(start, handle, mouseX, mouseY, shift);
        }
        return corner(start, handle, mouseX, mouseY, shift);
    }

    private static Box corner(Box start, int corner, int mouseX, int mouseY, boolean shift) {
        int left = start.x();
        int top = start.y();
        int right = start.x() + start.width();
        int bottom = start.y() + start.height();
        int w = (corner == SE || corner == NE) ? mouseX - left : right - mouseX;
        int h = (corner == SE || corner == SW) ? mouseY - top : bottom - mouseY;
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
        int x = (corner == NW || corner == SW) ? right - w : left;
        int y = (corner == NW || corner == NE) ? bottom - h : top;
        return new Box(x, y, w, h);
    }

    private static Box side(Box start, int handle, int mouseX, int mouseY, boolean shift) {
        int left = start.x();
        int top = start.y();
        int right = start.x() + start.width();
        int bottom = start.y() + start.height();
        int x = left;
        int y = top;
        int w = start.width();
        int h = start.height();
        if (handle == E) {
            w = mouseX - left;
        } else if (handle == W) {
            x = mouseX;
            w = right - mouseX;
        } else if (handle == S) {
            h = mouseY - top;
        } else if (handle == N) {
            y = mouseY;
            h = bottom - mouseY;
        }
        w = Math.max(MIN, w);
        h = Math.max(MIN, h);
        if (handle == W) {
            x = right - w;
        }
        if (handle == N) {
            y = bottom - h;
        }
        if (shift && start.width() > 0 && start.height() > 0) {
            if (handle == E || handle == W) {
                int nextH = Math.max(MIN, Math.round(w * (start.height() / (float) start.width())));
                y = start.y() + start.height() / 2 - nextH / 2;
                h = nextH;
            } else {
                int nextW = Math.max(MIN, Math.round(h * (start.width() / (float) start.height())));
                x = start.x() + start.width() / 2 - nextW / 2;
                w = nextW;
            }
        }
        return new Box(x, y, w, h);
    }
}
