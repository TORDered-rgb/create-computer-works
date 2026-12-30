package com.computerworks.blueprint;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Ordered stimulus for the drafting-table autotest. Rows run in order and state carries forward.
 */
public final class TruthTable {
    private final List<String> inputs;
    private final List<String> outputs;
    private final List<TruthSymbol[]> inputRows;
    private final List<TruthSymbol[]> outputRows;

    public TruthTable(List<String> inputs, List<String> outputs, List<TruthSymbol[]> inputRows, List<TruthSymbol[]> outputRows) {
        this.inputs = List.copyOf(inputs);
        this.outputs = List.copyOf(outputs);
        if (inputRows.size() != outputRows.size()) {
            throw new IllegalArgumentException("truth table row count");
        }
        this.inputRows = copyRows(inputRows, inputs.size());
        this.outputRows = copyRows(outputRows, outputs.size());
    }

    public static TruthTable empty() {
        return new TruthTable(List.of(), List.of(), List.of(), List.of());
    }

    public boolean isEmpty() {
        return inputRows.isEmpty();
    }

    public List<String> inputs() {
        return inputs;
    }

    public List<String> outputs() {
        return outputs;
    }

    public int rowCount() {
        return inputRows.size();
    }

    public TruthSymbol input(int row, int column) {
        return inputRows.get(row)[column];
    }

    public TruthSymbol output(int row, int column) {
        return outputRows.get(row)[column];
    }

    public TruthTable copy() {
        return new TruthTable(inputs, outputs, inputRows, outputRows);
    }

    private static List<TruthSymbol[]> copyRows(List<TruthSymbol[]> rows, int width) {
        List<TruthSymbol[]> copy = new ArrayList<>();
        for (TruthSymbol[] row : rows) {
            if (row.length != width) {
                throw new IllegalArgumentException("truth table width");
            }
            copy.add(row.clone());
        }
        return List.copyOf(copy);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof TruthTable other)) {
            return false;
        }
        if (!inputs.equals(other.inputs) || !outputs.equals(other.outputs) || rowCount() != other.rowCount()) {
            return false;
        }
        for (int row = 0; row < rowCount(); row++) {
            if (!java.util.Arrays.equals(inputRows.get(row), other.inputRows.get(row))
                    || !java.util.Arrays.equals(outputRows.get(row), other.outputRows.get(row))) {
                return false;
            }
        }
        return true;
    }

    @Override
    public int hashCode() {
        return Objects.hash(inputs, outputs, rowCount());
    }
}
