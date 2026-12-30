package com.computerworks.blueprint;

import com.computerworks.component.ChipBlueprintComponent;

/** When an uncompiled blueprint should show the inventory warning mark. */
public final class BlueprintMarks {
    private BlueprintMarks() {
    }

    public static boolean uncompiledDesign(ChipBlueprintComponent data, boolean compiled) {
        return !compiled && data != null && data.layout().hasDesign();
    }
}
