package com.computerworks.blueprint;

/**
 * Four-state digital value used by the drafting-table tester.
 */
public enum LogicState {
    ZERO,
    ONE,
    Z,
    X;

    public String symbol() {
        return switch (this) {
            case ZERO -> "0";
            case ONE -> "1";
            case Z -> "Z";
            case X -> "X";
        };
    }

    /** Pin click order: observe, drive low, drive high, observe. */
    public LogicState nextDrive() {
        return switch (this) {
            case Z -> ZERO;
            case ZERO -> ONE;
            case ONE, X -> Z;
        };
    }

    public static LogicState merge(LogicState left, LogicState right) {
        if (left == X || right == X) {
            return X;
        }
        if (left == Z) {
            return right;
        }
        if (right == Z) {
            return left;
        }
        return left == right ? left : X;
    }
}
