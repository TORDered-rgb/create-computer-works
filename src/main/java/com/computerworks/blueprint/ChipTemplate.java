package com.computerworks.blueprint;

import java.util.Objects;

/** One player-saved selection. The mod ships no premade templates. */
public final class ChipTemplate {
    private final String id;
    private final String name;
    private final String description;
    private final int width;
    private final int height;
    private final ChipLayout layout;
    private final TruthTable truthTable;

    public ChipTemplate(String id, String name, String description, int width, int height, ChipLayout layout, TruthTable truthTable) {
        this.id = Objects.requireNonNull(id, "id");
        this.name = name == null ? "" : name;
        this.description = description == null ? "" : description;
        this.width = width;
        this.height = height;
        this.layout = Objects.requireNonNull(layout, "layout").copy();
        this.truthTable = truthTable == null ? TruthTable.empty() : truthTable.copy();
    }

    public String id() {
        return id;
    }

    public String name() {
        return name;
    }

    public String description() {
        return description;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public ChipLayout layout() {
        return layout.copy();
    }

    public TruthTable truthTable() {
        return truthTable.copy();
    }

    public ChipTemplate renamed(String name, String description) {
        return new ChipTemplate(id, name, description, width, height, layout, truthTable);
    }

    public ChipClipboard clipboard() {
        int right = Math.max(0, width - 1);
        int bottom = Math.max(0, height - 1);
        return ChipClipboard.copy(layout, 0, 0, right, bottom);
    }
}
