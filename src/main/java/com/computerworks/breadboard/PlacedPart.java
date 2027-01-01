package com.computerworks.breadboard;

import com.computerworks.registry.ModItems;

import net.minecraft.world.item.ItemStack;

/** A DIP switch or SPDT slide switch seated on the breadboard. */
public final class PlacedPart {
    public enum Kind {
        DIP4,
        DIP8,
        SLIDE
    }

    private final Kind kind;
    private final int hole;
    private int levers;

    public PlacedPart(Kind kind, int hole, int levers) {
        this.kind = kind;
        this.hole = hole;
        this.levers = levers;
    }

    public Kind kind() {
        return kind;
    }

    public int hole() {
        return hole;
    }

    public int levers() {
        return levers;
    }

    public int positions() {
        return switch (kind) {
            case DIP4 -> 4;
            case DIP8 -> 8;
            case SLIDE -> 1;
        };
    }

    public int packagePins() {
        return switch (kind) {
            case DIP4 -> 8;
            case DIP8 -> 16;
            case SLIDE -> 3;
        };
    }

    public int[] holes() {
        if (kind == Kind.SLIDE) {
            if (!BreadboardSpec.terminal(hole)) {
                return null;
            }
            int col = BreadboardSpec.col(hole);
            int row = BreadboardSpec.row(hole);
            if (col + 2 >= BreadboardSpec.COLS) {
                return null;
            }
            return new int[] {
                    BreadboardSpec.terminalHole(col, row),
                    BreadboardSpec.terminalHole(col + 1, row),
                    BreadboardSpec.terminalHole(col + 2, row)
            };
        }
        return BreadboardSpec.chipHoles(BreadboardSpec.col(hole), packagePins());
    }

    public boolean occupies(int candidate) {
        int[] holes = holes();
        if (holes == null) {
            return false;
        }
        for (int occupied : holes) {
            if (occupied == candidate) {
                return true;
            }
        }
        return false;
    }

    /** Toggle the lever under this hole. Returns false when the hole is not a lever. */
    public boolean toggleAt(int candidate) {
        int[] holes = holes();
        if (holes == null) {
            return false;
        }
        if (kind == Kind.SLIDE) {
            if (!occupies(candidate)) {
                return false;
            }
            levers ^= 1;
            return true;
        }
        int half = packagePins() / 2;
        for (int i = 0; i < half; i++) {
            if (holes[i] == candidate || holes[packagePins() - 1 - i] == candidate) {
                levers ^= 1 << i;
                return true;
            }
        }
        return false;
    }

    public boolean leverOn(int index) {
        return (levers & (1 << index)) != 0;
    }

    /** Hole pairs that this switch currently connects. */
    public int[][] links() {
        int[] holes = holes();
        if (holes == null) {
            return new int[0][];
        }
        if (kind == Kind.SLIDE) {
            int side = leverOn(0) ? 2 : 0;
            return new int[][] {{holes[1], holes[side]}};
        }
        int half = packagePins() / 2;
        int count = 0;
        for (int i = 0; i < half; i++) {
            if (leverOn(i)) {
                count++;
            }
        }
        int[][] links = new int[count][];
        int n = 0;
        for (int i = 0; i < half; i++) {
            if (leverOn(i)) {
                links[n++] = new int[] {holes[i], holes[packagePins() - 1 - i]};
            }
        }
        return links;
    }

    public ItemStack stack() {
        return new ItemStack(switch (kind) {
            case DIP4 -> ModItems.DIP_SWITCH_4.get();
            case DIP8 -> ModItems.DIP_SWITCH_8.get();
            case SLIDE -> ModItems.SLIDE_SWITCH.get();
        });
    }

    public static Kind kindOf(ItemStack stack) {
        if (stack.is(ModItems.DIP_SWITCH_4.get())) {
            return Kind.DIP4;
        }
        if (stack.is(ModItems.DIP_SWITCH_8.get())) {
            return Kind.DIP8;
        }
        if (stack.is(ModItems.SLIDE_SWITCH.get())) {
            return Kind.SLIDE;
        }
        return null;
    }

    public PlacedPart copy() {
        return new PlacedPart(kind, hole, levers);
    }
}
