package com.computerworks.client;

import java.util.List;

import com.computerworks.blueprint.ChipTemplate;
import com.computerworks.blueprint.TemplateCodec;

/** Client cache of the local player's template library. */
public final class ClientTemplateLibrary {
    private static List<ChipTemplate> templates = List.of();

    private ClientTemplateLibrary() {
    }

    public static void accept(byte[] data) {
        try {
            templates = List.copyOf(TemplateCodec.read(data));
        } catch (RuntimeException exception) {
            templates = List.of();
        }
    }

    public static List<ChipTemplate> templates() {
        return templates;
    }
}
