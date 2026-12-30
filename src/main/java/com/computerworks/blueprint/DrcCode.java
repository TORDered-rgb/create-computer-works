package com.computerworks.blueprint;

public enum DrcCode {
    SUPPLY_SHORT("supply_short"),
    INPUT_SUPPLY_SHORT("input_supply_short"),
    FLOATING_GATE("floating_gate"),
    SHORTED_CHANNEL("shorted_channel"),
    MISSING_TERMINAL("missing_terminal"),
    PIN_DISCONNECTED("pin_disconnected"),
    INEFFECTIVE_CONTACT("ineffective_contact"),
    AMBIGUOUS_CHANNEL("ambiguous_channel"),
    METAL_TOUCHES("metal_touches"),
    POLY_ON_DIFFUSION("poly_on_diffusion");

    private final String id;

    DrcCode(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }
}
