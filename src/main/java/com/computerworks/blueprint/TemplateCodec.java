package com.computerworks.blueprint;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Binary codec for a player's template library. */
public final class TemplateCodec {
    private static final int MAGIC = 0x43575431;

    private TemplateCodec() {
    }

    public static byte[] write(List<ChipTemplate> templates) {
        try {
            ByteArrayOutputStream raw = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(raw);
            out.writeInt(MAGIC);
            out.writeShort(templates.size());
            for (ChipTemplate template : templates) {
                out.writeUTF(template.id());
                out.writeUTF(template.name());
                out.writeUTF(template.description());
                out.writeByte(template.width());
                out.writeByte(template.height());
                byte[] layout = template.layout().toBytes();
                out.writeInt(layout.length);
                out.write(layout);
                writeTruth(out, template.truthTable());
            }
            out.flush();
            return raw.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }

    public static List<ChipTemplate> read(byte[] data) {
        try {
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(data));
            if (in.readInt() != MAGIC) {
                throw new IllegalArgumentException("bad template library");
            }
            int count = in.readUnsignedShort();
            List<ChipTemplate> templates = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                String id = in.readUTF();
                String name = in.readUTF();
                String description = in.readUTF();
                int width = in.readUnsignedByte();
                int height = in.readUnsignedByte();
                int length = in.readInt();
                if (length < 0 || length > com.computerworks.blueprint.BlueprintLimits.MAX_BYTES) {
                    throw new IllegalArgumentException("template layout is too large");
                }
                byte[] layout = in.readNBytes(length);
                if (layout.length != length) {
                    throw new IllegalArgumentException("truncated template library");
                }
                templates.add(new ChipTemplate(id, name, description, width, height, ChipLayout.fromBytes(layout), readTruth(in)));
            }
            return templates;
        } catch (IOException exception) {
            throw new IllegalArgumentException("truncated template library", exception);
        }
    }

    private static void writeTruth(DataOutputStream out, TruthTable table) throws IOException {
        out.writeShort(table.inputs().size());
        for (String name : table.inputs()) {
            out.writeUTF(name);
        }
        out.writeShort(table.outputs().size());
        for (String name : table.outputs()) {
            out.writeUTF(name);
        }
        out.writeShort(table.rowCount());
        for (int row = 0; row < table.rowCount(); row++) {
            for (int col = 0; col < table.inputs().size(); col++) {
                out.writeByte(table.input(row, col).ordinal());
            }
            for (int col = 0; col < table.outputs().size(); col++) {
                out.writeByte(table.output(row, col).ordinal());
            }
        }
    }

    private static TruthTable readTruth(DataInputStream in) throws IOException {
        int inputs = in.readUnsignedShort();
        List<String> inputNames = new ArrayList<>();
        for (int i = 0; i < inputs; i++) {
            inputNames.add(in.readUTF());
        }
        int outputs = in.readUnsignedShort();
        List<String> outputNames = new ArrayList<>();
        for (int i = 0; i < outputs; i++) {
            outputNames.add(in.readUTF());
        }
        int rows = in.readUnsignedShort();
        List<TruthSymbol[]> inputRows = new ArrayList<>();
        List<TruthSymbol[]> outputRows = new ArrayList<>();
        for (int row = 0; row < rows; row++) {
            TruthSymbol[] inRow = new TruthSymbol[inputs];
            for (int col = 0; col < inputs; col++) {
                inRow[col] = TruthSymbol.values()[in.readUnsignedByte()];
            }
            TruthSymbol[] outRow = new TruthSymbol[outputs];
            for (int col = 0; col < outputs; col++) {
                outRow[col] = TruthSymbol.values()[in.readUnsignedByte()];
            }
            inputRows.add(inRow);
            outputRows.add(outRow);
        }
        return new TruthTable(inputNames, outputNames, inputRows, outputRows);
    }
}
