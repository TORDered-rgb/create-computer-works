package com.computerworks.blueprint;

import java.util.ArrayList;
import java.util.List;

/**
 * Drives INPUT pins row by row, holds CONSTANT pins, and checks OUTPUT pins.
 * {@code S} keeps the previous output. Any {@code X} on an output fails the row.
 */
public final class ChipAutotest {
    private ChipAutotest() {
    }

    public static AutotestResult run(ChipLayout layout, TruthTable table) {
        ChipLogicSimulator simulator = new ChipLogicSimulator();
        simulator.load(layout);
        List<RowResult> rows = new ArrayList<>();
        LogicState[] previous = null;
        boolean allPassed = true;
        for (int row = 0; row < table.rowCount(); row++) {
            for (int col = 0; col < table.inputs().size(); col++) {
                Pin pin = pinNamed(layout, table.inputs().get(col));
                if (pin != null && pin.type() == PinType.INPUT) {
                    simulator.setDrive(pin.x(), pin.y(), table.input(row, col).logic());
                }
            }
            simulator.settle();
            LogicState[] observed = new LogicState[table.outputs().size()];
            boolean passed = true;
            String detail = "";
            for (int col = 0; col < table.outputs().size(); col++) {
                LogicState actual = simulator.pinState(table.outputs().get(col));
                observed[col] = actual;
                if (actual == LogicState.X) {
                    passed = false;
                    detail = "X";
                    continue;
                }
                TruthSymbol expected = table.output(row, col);
                if (expected == TruthSymbol.STAY) {
                    LogicState stay = previous == null ? LogicState.Z : previous[col];
                    if (actual != stay) {
                        passed = false;
                        detail = actual.symbol();
                    }
                } else if (actual != expected.logic()) {
                    passed = false;
                    detail = actual.symbol();
                }
            }
            rows.add(new RowResult(row, passed, detail));
            allPassed &= passed;
            previous = observed;
        }
        return new AutotestResult(allPassed, rows);
    }

    private static Pin pinNamed(ChipLayout layout, String name) {
        for (Pin pin : layout.pins()) {
            if (pin.name().equals(name)) {
                return pin;
            }
        }
        return null;
    }

    public record RowResult(int row, boolean passed, String detail) {
    }

    public record AutotestResult(boolean passed, List<RowResult> rows) {
        public AutotestResult {
            rows = List.copyOf(rows);
        }
    }
}
