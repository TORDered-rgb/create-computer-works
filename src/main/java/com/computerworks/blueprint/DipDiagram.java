package com.computerworks.blueprint;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Package drawing for the DIP window. Pins 1..N/2 run down the left and N/2+1..N run up the
 * right. Each mapped die pin gets a right-angle trace. Routing is cached.
 */
public final class DipDiagram {
    private static final int GRID = 2;
    private static final Map<Long, List<Route>> CACHE = Collections.synchronizedMap(new LinkedHashMap<>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, List<Route>> eldest) {
            return size() > 48;
        }
    });

    private DipDiagram() {
    }

    public record XY(int x, int y) {
    }

    public record PinBox(int packagePin, int x, int y, int w, int h, boolean left) {
    }

    public record Route(int packagePin, int pinIndex, List<XY> points) {
    }

    public record Scene(
            int bodyLeft,
            int bodyTop,
            int bodyRight,
            int bodyBottom,
            int dieLeft,
            int dieTop,
            int dieSide,
            List<PinBox> pins,
            List<Route> routes
    ) {
        public PinBox pin(int packagePin) {
            for (PinBox pin : pins) {
                if (pin.packagePin() == packagePin) {
                    return pin;
                }
            }
            return null;
        }
    }

    public static Scene build(ChipLayout layout, DipPinMap map, int pins, int x, int y, int width, int height) {
        int side = Math.max(1, pins / 2);
        int label = Math.min(52, Math.max(28, width / 5));
        int pinW = 7;
        int pinH = Math.max(3, Math.min(7, (height - 6) / side - 1));
        int bodyLeft = x + label + pinW;
        int bodyRight = x + width - label - pinW;
        int bodyTop = y + 2;
        int bodyBottom = y + height - 2;
        if (bodyRight - bodyLeft < 24) {
            bodyRight = bodyLeft + 24;
        }
        int pitch = Math.max(pinH + 1, (bodyBottom - bodyTop) / side);
        List<PinBox> boxes = new ArrayList<>(pins);
        for (int i = 0; i < side; i++) {
            int py = bodyTop + i * pitch + Math.max(0, (pitch - pinH) / 2);
            boxes.add(new PinBox(i + 1, bodyLeft - pinW, py, pinW, pinH, true));
            int rightPin = pins - i;
            boxes.add(new PinBox(rightPin, bodyRight, py, pinW, pinH, false));
        }
        int dieSide = Math.max(8, Math.min(bodyRight - bodyLeft - 16, bodyBottom - bodyTop - 16));
        int dieLeft = (bodyLeft + bodyRight - dieSide) / 2;
        int dieTop = (bodyTop + bodyBottom - dieSide) / 2;
        long key = cacheKey(layout, map, pins, dieLeft, dieTop, dieSide, bodyLeft, bodyTop, bodyRight, bodyBottom);
        List<Route> routes = CACHE.get(key);
        if (routes == null) {
            routes = route(layout, map, pins, boxes, dieLeft, dieTop, dieSide, bodyLeft, bodyTop, bodyRight, bodyBottom);
            CACHE.put(key, routes);
        }
        return new Scene(bodyLeft, bodyTop, bodyRight, bodyBottom, dieLeft, dieTop, dieSide, List.copyOf(boxes), routes);
    }

    static int cacheSize() {
        return CACHE.size();
    }

    private static long cacheKey(
            ChipLayout layout,
            DipPinMap map,
            int pins,
            int dieLeft,
            int dieTop,
            int dieSide,
            int bodyLeft,
            int bodyTop,
            int bodyRight,
            int bodyBottom
    ) {
        long key = layout.hashCode();
        key = key * 31 + map.hashCode();
        key = key * 31 + pins;
        key = key * 31 + dieLeft;
        key = key * 31 + dieTop;
        key = key * 31 + dieSide;
        key = key * 31 + bodyLeft;
        key = key * 31 + bodyTop;
        key = key * 31 + bodyRight;
        key = key * 31 + bodyBottom;
        for (Pin pin : layout.pins()) {
            key = key * 31 + pin.x();
            key = key * 31 + pin.y();
            key = key * 31 + pin.index();
        }
        return key;
    }

    private static List<Route> route(
            ChipLayout layout,
            DipPinMap map,
            int pins,
            List<PinBox> boxes,
            int dieLeft,
            int dieTop,
            int dieSide,
            int bodyLeft,
            int bodyTop,
            int bodyRight,
            int bodyBottom
    ) {
        int gridW = Math.max(1, (bodyRight - bodyLeft) / GRID + 1);
        int gridH = Math.max(1, (bodyBottom - bodyTop) / GRID + 1);
        boolean[] used = new boolean[gridW * gridH];
        boolean[] blocked = new boolean[gridW * gridH];
        int dieRight = dieLeft + dieSide;
        int dieBottom = dieTop + dieSide;
        for (int gy = 0; gy < gridH; gy++) {
            for (int gx = 0; gx < gridW; gx++) {
                int px = bodyLeft + gx * GRID;
                int py = bodyTop + gy * GRID;
                if (px >= dieLeft && px <= dieRight && py >= dieTop && py <= dieBottom) {
                    blocked[gy * gridW + gx] = true;
                }
            }
        }
        List<Route> routes = new ArrayList<>();
        List<Pin> ordered = new ArrayList<>(layout.pins());
        ordered.sort((a, b) -> Integer.compare(map.packagePin(a.index()), map.packagePin(b.index())));
        for (Pin pin : ordered) {
            int packagePin = map.packagePin(pin.index());
            if (!DipPackage.validPin(pins, packagePin)) {
                continue;
            }
            PinBox box = null;
            for (PinBox candidate : boxes) {
                if (candidate.packagePin() == packagePin) {
                    box = candidate;
                    break;
                }
            }
            if (box == null) {
                continue;
            }
            XY start = dieEdge(pin, layout.size(), dieLeft, dieTop, dieSide, box.left());
            XY exit = outsideDie(start, dieLeft, dieTop, dieSide, box.left());
            XY end = new XY(box.left() ? bodyLeft : bodyRight, box.y() + box.h() / 2);
            List<XY> path = search(exit, end, bodyLeft, bodyTop, gridW, gridH, blocked, used);
            if (path.isEmpty() || crossesDie(path, dieLeft, dieTop, dieSide)) {
                path = channel(exit, end, dieLeft, dieTop, dieSide, box.left());
            }
            if (!path.isEmpty() && (path.getFirst().x() != start.x() || path.getFirst().y() != start.y())) {
                List<XY> withStart = new ArrayList<>();
                withStart.add(start);
                withStart.addAll(path);
                path = withStart;
            }
            mark(path, bodyLeft, bodyTop, gridW, gridH, used);
            List<XY> full = new ArrayList<>(path);
            full.add(new XY(box.left() ? box.x() + box.w() : box.x(), box.y() + box.h() / 2));
            routes.add(new Route(packagePin, pin.index(), List.copyOf(full)));
        }
        return List.copyOf(routes);
    }

    private static XY dieEdge(Pin pin, int size, int dieLeft, int dieTop, int dieSide, boolean left) {
        int sx = dieLeft + Math.round((pin.x() + 0.5f) * dieSide / (float) size);
        int sy = dieTop + Math.round((pin.y() + 0.5f) * dieSide / (float) size);
        if (pin.x() == 0) {
            sx = dieLeft;
        } else if (pin.x() == size - 1) {
            sx = dieLeft + dieSide;
        } else if (pin.y() == 0) {
            sy = dieTop;
        } else if (pin.y() == size - 1) {
            sy = dieTop + dieSide;
        } else {
            sx = left ? dieLeft : dieLeft + dieSide;
        }
        return new XY(sx, sy);
    }

    private static List<XY> search(
            XY start,
            XY end,
            int originX,
            int originY,
            int gridW,
            int gridH,
            boolean[] blocked,
            boolean[] used
    ) {
        int sx = clamp((start.x() - originX) / GRID, 0, gridW - 1);
        int sy = clamp((start.y() - originY) / GRID, 0, gridH - 1);
        int ex = clamp((end.x() - originX) / GRID, 0, gridW - 1);
        int ey = clamp((end.y() - originY) / GRID, 0, gridH - 1);
        int startId = sy * gridW + sx;
        int endId = ey * gridW + ex;
        int[] prev = new int[gridW * gridH];
        int[] cost = new int[gridW * gridH];
        Arrays.fill(prev, -1);
        Arrays.fill(cost, Integer.MAX_VALUE);
        PriorityQueue<int[]> open = new PriorityQueue<>((a, b) -> Integer.compare(a[0], b[0]));
        cost[startId] = 0;
        open.add(new int[] {heuristic(sx, sy, ex, ey), startId});
        int[] dx = {1, -1, 0, 0};
        int[] dy = {0, 0, 1, -1};
        while (!open.isEmpty()) {
            int id = open.poll()[1];
            if (id == endId) {
                break;
            }
            int cx = id % gridW;
            int cy = id / gridW;
            for (int dir = 0; dir < 4; dir++) {
                int nx = cx + dx[dir];
                int ny = cy + dy[dir];
                if (nx < 0 || ny < 0 || nx >= gridW || ny >= gridH) {
                    continue;
                }
                int next = ny * gridW + nx;
                if (blocked[next] && next != endId && next != startId) {
                    continue;
                }
                int step = 1 + (used[next] ? 12 : 0);
                int nextCost = cost[id] + step;
                if (nextCost >= cost[next]) {
                    continue;
                }
                cost[next] = nextCost;
                prev[next] = id;
                open.add(new int[] {nextCost + heuristic(nx, ny, ex, ey), next});
            }
        }
        if (prev[endId] < 0 && startId != endId) {
            return List.of();
        }
        List<XY> cells = new ArrayList<>();
        int cursor = endId;
        cells.add(end);
        while (cursor != startId && cursor >= 0) {
            int cx = cursor % gridW;
            int cy = cursor / gridW;
            cells.add(new XY(originX + cx * GRID, originY + cy * GRID));
            cursor = prev[cursor];
            if (cells.size() > gridW * gridH) {
                return List.of();
            }
        }
        cells.add(start);
        Collections.reverse(cells);
        return simplify(cells);
    }

    private static XY outsideDie(XY start, int dieLeft, int dieTop, int dieSide, boolean left) {
        int dieRight = dieLeft + dieSide;
        int dieBottom = dieTop + dieSide;
        if (start.x() <= dieLeft + 1) {
            return new XY(dieLeft - GRID, start.y());
        }
        if (start.x() >= dieRight - 1) {
            return new XY(dieRight + GRID, start.y());
        }
        if (start.y() <= dieTop + 1) {
            return new XY(start.x(), dieTop - GRID);
        }
        if (start.y() >= dieBottom - 1) {
            return new XY(start.x(), dieBottom + GRID);
        }
        return new XY(left ? dieLeft - GRID : dieRight + GRID, start.y());
    }

    private static boolean crossesDie(List<XY> path, int dieLeft, int dieTop, int dieSide) {
        int dieRight = dieLeft + dieSide;
        int dieBottom = dieTop + dieSide;
        for (int i = 1; i < path.size(); i++) {
            XY a = path.get(i - 1);
            XY b = path.get(i);
            int x0 = Math.min(a.x(), b.x());
            int x1 = Math.max(a.x(), b.x());
            int y0 = Math.min(a.y(), b.y());
            int y1 = Math.max(a.y(), b.y());
            if (x1 > dieLeft && x0 < dieRight && y1 > dieTop && y0 < dieBottom) {
                return true;
            }
        }
        return false;
    }

    /** Right-angle route that stays in the channel between the die and the package wall. */
    private static List<XY> channel(XY start, XY end, int dieLeft, int dieTop, int dieSide, boolean left) {
        int lane = left ? dieLeft - GRID * 2 : dieLeft + dieSide + GRID * 2;
        return List.of(start, new XY(lane, start.y()), new XY(lane, end.y()), end);
    }

    private static List<XY> simplify(List<XY> points) {
        if (points.size() <= 2) {
            return points;
        }
        List<XY> out = new ArrayList<>();
        out.add(points.getFirst());
        for (int i = 1; i < points.size() - 1; i++) {
            XY a = out.getLast();
            XY b = points.get(i);
            XY c = points.get(i + 1);
            boolean straight = (a.x() == b.x() && b.x() == c.x()) || (a.y() == b.y() && b.y() == c.y());
            if (!straight) {
                out.add(b);
            }
        }
        out.add(points.getLast());
        return out;
    }

    private static void mark(List<XY> path, int originX, int originY, int gridW, int gridH, boolean[] used) {
        for (int i = 1; i < path.size(); i++) {
            XY a = path.get(i - 1);
            XY b = path.get(i);
            int x = a.x();
            int y = a.y();
            while (true) {
                int gx = clamp((x - originX) / GRID, 0, gridW - 1);
                int gy = clamp((y - originY) / GRID, 0, gridH - 1);
                used[gy * gridW + gx] = true;
                if (x == b.x() && y == b.y()) {
                    break;
                }
                if (x != b.x()) {
                    x += Integer.signum(b.x() - x) * Math.min(GRID, Math.abs(b.x() - x));
                } else {
                    y += Integer.signum(b.y() - y) * Math.min(GRID, Math.abs(b.y() - y));
                }
            }
        }
    }

    /**
     * Package pin under the cursor. The hit band covers the pin and its label, and
     * each row reaches halfway to the neighboring pin so a click on the text counts.
     *
     * @return package pin, or 0 when the cursor is not on a pin row
     */
    public static int pinAt(Scene scene, double mouseX, double mouseY, int left, int right) {
        int hit = 0;
        double best = Double.MAX_VALUE;
        for (PinBox box : scene.pins()) {
            int rowTop = rowEdge(scene, box, true);
            int rowBottom = rowEdge(scene, box, false);
            boolean vertical = mouseY >= rowTop && mouseY <= rowBottom;
            boolean horizontal = box.left()
                    ? mouseX >= left && mouseX <= box.x() + box.w() + 8
                    : mouseX >= box.x() - 8 && mouseX <= right;
            if (!vertical || !horizontal) {
                continue;
            }
            double center = box.y() + box.h() / 2.0;
            double distance = Math.abs(mouseY - center);
            if (distance < best) {
                best = distance;
                hit = box.packagePin();
            }
        }
        return hit;
    }

    private static int rowEdge(Scene scene, PinBox box, boolean top) {
        int edge = top ? box.y() - 4 : box.y() + box.h() + 4;
        for (PinBox other : scene.pins()) {
            if (other.left() != box.left() || other.packagePin() == box.packagePin()) {
                continue;
            }
            if (top && other.y() < box.y()) {
                int mid = (other.y() + other.h() + box.y()) / 2;
                edge = Math.max(edge, mid);
            } else if (!top && other.y() > box.y()) {
                int mid = (box.y() + box.h() + other.y()) / 2;
                edge = Math.min(edge, mid);
            }
        }
        return edge;
    }

    private static int heuristic(int x, int y, int ex, int ey) {
        return Math.abs(x - ex) + Math.abs(y - ey);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
