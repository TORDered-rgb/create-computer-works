package com.computerworks.blueprint;

/** One truth-table cell. {@code S} means the output must keep its previous value. */
public enum TruthSymbol {
    ZERO,
    ONE,
    Z,
    STAY;

    public String symbol() {
        return switch (this) {
            case ZERO -> "0";
            case ONE -> "1";
            case Z -> "Z";
            case STAY -> "S";
        };
    }

    public LogicState logic() {
        return switch (this) {
            case ZERO -> LogicState.ZERO;
            case ONE -> LogicState.ONE;
            case Z, STAY -> LogicState.Z;
        };
    }

    public static TruthSymbol parse(String text) {
        return switch (text) {
            case "0" -> ZERO;
            case "1" -> ONE;
            case "Z", "z" -> Z;
            case "S", "s" -> STAY;
            default -> throw new IllegalArgumentException("bad truth symbol " + text);
        };
    }
}
