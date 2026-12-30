package com.computerworks.blueprint;

/** Storage and packet ceilings for blueprints that can reach 128×128 with 8 metal layers. */
public final class BlueprintLimits {
    /** Hard cap for one layout, compiled chip, or reassembled upload. */
    public static final int MAX_BYTES = 2_000_000;
    /**
     * Serverbound custom payloads are capped at 32767 bytes. Stay below that so the
     * position, name, and framing still fit in one packet.
     */
    public static final int SERVERBOUND_DIRECT = 24_000;
    public static final int CHUNK_BYTES = 20_000;

    private BlueprintLimits() {
    }

    public static int chunkCount(int length) {
        if (length <= 0) {
            return 1;
        }
        return (length + CHUNK_BYTES - 1) / CHUNK_BYTES;
    }
}
