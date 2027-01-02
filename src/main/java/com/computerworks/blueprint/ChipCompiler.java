package com.computerworks.blueprint;

import java.util.ArrayList;
import java.util.List;

/** Turns a drafted layout into a {@link CompiledChip}. */
public final class ChipCompiler {
    private ChipCompiler() {
    }

    public static Result compile(String name, ChipLayout layout) {
        if (layout == null) {
            return Result.fail("message.computerworks.compile_invalid");
        }
        int packagePins = DipPackage.resolvedSize(layout);
        DipPinMap map = DipPackage.resolved(layout);
        String problem = DipPackage.validate(layout, map, packagePins);
        if (problem != null) {
            return Result.fail(problem);
        }
        ChipNetlist netlist = ChipNetlistAnalyzer.analyze(layout);
        if (netlist.transistors().isEmpty() && netlist.pinCount() == 0) {
            return Result.fail("message.computerworks.compile_invalid");
        }
        for (DrcWarning warning : netlist.warnings()) {
            if (warning.code() == DrcCode.SUPPLY_SHORT) {
                return Result.fail("message.computerworks.compile_supply_short");
            }
        }

        List<ConnectedPin> pins = netlist.pins();
        int[] pinIndex = new int[pins.size()];
        int[] pinNet = new int[pins.size()];
        byte[] pinType = new byte[pins.size()];
        int[] pinPackage = new int[pins.size()];
        for (int i = 0; i < pins.size(); i++) {
            Pin pin = pins.get(i).pin();
            pinIndex[i] = pin.index();
            pinNet[i] = pins.get(i).netId();
            pinType[i] = (byte) pin.type().ordinal();
            pinPackage[i] = map.packagePin(pin.index());
        }

        List<Transistor> transistors = netlist.transistors();
        byte[] type = new byte[transistors.size()];
        int[] terminalA = new int[transistors.size()];
        int[] terminalB = new int[transistors.size()];
        int[] gateNet = new int[transistors.size()];
        for (int i = 0; i < transistors.size(); i++) {
            Transistor transistor = transistors.get(i);
            type[i] = (byte) (transistor.type() == MosfetType.NMOS ? 0 : 1);
            terminalA[i] = transistor.terminalA();
            terminalB[i] = transistor.terminalB();
            gateNet[i] = transistor.gateNet();
        }

        int outputs = 0;
        for (Pin pin : layout.pins()) {
            if (pin.type() == PinType.OUTPUT) {
                outputs++;
            }
        }
        float switching = 0.00005f * transistors.size() + 0.0002f * outputs;
        boolean sequential = hasCycle(netlist.netCount(), terminalA, terminalB, gateNet);

        CompiledChip chip = new CompiledChip(
                name,
                layout.toBytes(),
                netlist.netCount(),
                type,
                terminalA,
                terminalB,
                gateNet,
                pinIndex,
                pinNet,
                pinType,
                pinPackage,
                switching,
                sequential,
                packagePins,
                layout.markings()
        );
        return Result.ok(chip);
    }

    /** A gate net that can reach one of its own channel nets is treated as stored state. */
    private static boolean hasCycle(int netCount, int[] terminalA, int[] terminalB, int[] gateNet) {
        List<List<Integer>> edges = new ArrayList<>();
        for (int i = 0; i < netCount; i++) {
            edges.add(new ArrayList<>());
        }
        for (int t = 0; t < gateNet.length; t++) {
            int gate = gateNet[t];
            if (gate < 0 || gate >= netCount) {
                continue;
            }
            if (terminalA[t] >= 0 && terminalA[t] < netCount) {
                edges.get(gate).add(terminalA[t]);
            }
            if (terminalB[t] >= 0 && terminalB[t] < netCount) {
                edges.get(gate).add(terminalB[t]);
            }
        }
        int[] state = new int[netCount];
        for (int net = 0; net < netCount; net++) {
            if (cycleFrom(net, edges, state)) {
                return true;
            }
        }
        return false;
    }

    private static boolean cycleFrom(int net, List<List<Integer>> edges, int[] state) {
        if (state[net] == 1) {
            return true;
        }
        if (state[net] == 2) {
            return false;
        }
        state[net] = 1;
        for (int next : edges.get(net)) {
            if (cycleFrom(next, edges, state)) {
                return true;
            }
        }
        state[net] = 2;
        return false;
    }

    public record Result(CompiledChip chip, String errorKey) {
        static Result ok(CompiledChip chip) {
            return new Result(chip, null);
        }

        static Result fail(String errorKey) {
            return new Result(null, errorKey);
        }

        public boolean ok() {
            return chip != null;
        }
    }
}
