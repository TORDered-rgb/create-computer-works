package com.computerworks.blueprint;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Base64;

/** Binary form of a compiled DIP chip, stored on the item and on the placed board component. */
public final class CompiledChipCodec {
    private static final int MAGIC = 0x43574348;

    private CompiledChipCodec() {
    }

    public static byte[] write(CompiledChip chip) {
        try {
            ByteArrayOutputStream raw = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(raw);
            out.writeInt(MAGIC);
            out.writeUTF(chip.name());
            byte[] topology = chip.topology();
            out.writeInt(topology.length);
            out.write(topology);
            out.writeInt(chip.netCount());
            out.writeShort(chip.transistorCount());
            for (int i = 0; i < chip.transistorCount(); i++) {
                out.writeByte(chip.transistorType()[i]);
                out.writeInt(chip.terminalA()[i]);
                out.writeInt(chip.terminalB()[i]);
                out.writeInt(chip.gateNet()[i]);
            }
            out.writeShort(chip.pinCount());
            for (int i = 0; i < chip.pinCount(); i++) {
                out.writeShort(chip.pinIndex()[i]);
                out.writeInt(chip.pinNetRaw()[i]);
                out.writeByte(chip.pinTypeRaw()[i]);
                out.writeByte(chip.pinPackageRaw()[i]);
            }
            out.writeFloat(chip.switchingAmps());
            out.writeBoolean(chip.sequential());
            out.writeShort(chip.packagePins());
            byte[] markings = chip.markings().toBytes();
            if (markings.length > 0) {
                out.write(markings);
            }
            out.flush();
            return raw.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }

    public static CompiledChip read(byte[] data) {
        try {
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(data));
            if (in.readInt() != MAGIC) {
                throw new IllegalArgumentException("bad compiled chip");
            }
            String name = in.readUTF();
            int topologyLength = in.readInt();
            if (topologyLength < 0 || topologyLength > com.computerworks.blueprint.BlueprintLimits.MAX_BYTES) {
                throw new IllegalArgumentException("bad chip topology");
            }
            byte[] topology = in.readNBytes(topologyLength);
            int netCount = in.readInt();
            int transistors = in.readUnsignedShort();
            byte[] type = new byte[transistors];
            int[] terminalA = new int[transistors];
            int[] terminalB = new int[transistors];
            int[] gateNet = new int[transistors];
            for (int i = 0; i < transistors; i++) {
                type[i] = in.readByte();
                terminalA[i] = in.readInt();
                terminalB[i] = in.readInt();
                gateNet[i] = in.readInt();
            }
            int pins = in.readUnsignedShort();
            int[] pinIndex = new int[pins];
            int[] pinNet = new int[pins];
            byte[] pinType = new byte[pins];
            int[] pinPackage = new int[pins];
            for (int i = 0; i < pins; i++) {
                pinIndex[i] = in.readUnsignedShort();
                pinNet[i] = in.readInt();
                pinType[i] = in.readByte();
                pinPackage[i] = in.readUnsignedByte();
            }
            float switching = in.readFloat();
            boolean sequential = in.readBoolean();
            int packagePins = 28;
            if (in.available() >= 2) {
                packagePins = in.readUnsignedShort();
            }
            LidMarkings markings = LidMarkings.empty();
            if (in.available() > 0) {
                markings = LidMarkings.fromBytes(in.readAllBytes());
            }
            return new CompiledChip(
                    name, topology, netCount, type, terminalA, terminalB, gateNet,
                    pinIndex, pinNet, pinType, pinPackage, switching, sequential, packagePins, markings
            );
        } catch (IOException exception) {
            throw new IllegalArgumentException("truncated compiled chip", exception);
        }
    }

    public static String toBase64(CompiledChip chip) {
        return Base64.getEncoder().encodeToString(write(chip));
    }

    public static CompiledChip fromBase64(String encoded) {
        return read(Base64.getDecoder().decode(encoded));
    }
}
