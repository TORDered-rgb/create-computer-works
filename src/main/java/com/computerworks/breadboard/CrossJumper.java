package com.computerworks.breadboard;

/** A jumper from a hole on one board to a hole on another board in the same block. */
public record CrossJumper(int boardA, int holeA, int boardB, int holeB, int color) {
    public CrossJumper {
        if (boardA == boardB || !BreadboardSpec.validHole(holeA) || !BreadboardSpec.validHole(holeB)) {
            throw new IllegalArgumentException("cross jumper");
        }
        if (color < 0 || color >= BreadboardJumper.COLORS.length) {
            color = 0;
        }
    }

    public boolean touches(int board, int hole) {
        return (boardA == board && holeA == hole) || (boardB == board && holeB == hole);
    }
}
