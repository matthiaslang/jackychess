package org.mattlang.jc.engine.evaluation.evaltables;

import org.mattlang.jc.board.Color;
import org.mattlang.jc.engine.evaluation.parameval.MgEgScore;

import java.util.Arrays;
import java.util.Objects;

import static org.mattlang.jc.board.Color.WHITE;

/**
 * A board pattern with evaluations per field.
 */
public final class Pattern {

    private final int[] data;
    private final int offsetBlack; // z. B. pieceType * 128
    private final int offsetWhite; // z. B. pieceType * 128 + 64

    /* The FLIP array is used to calculate the piece/square values for the oppiste pieces.
     The piece/square value of a LIGHT pawn is PAWN_PCSQ[FLIP[sq]] and the value of a
    DARK pawn is PAWN_PCSQ[sq]

     */
    private static final int[] FLIP = new int[]{
            56, 57, 58, 59, 60, 61, 62, 63,
            48, 49, 50, 51, 52, 53, 54, 55,
            40, 41, 42, 43, 44, 45, 46, 47,
            32, 33, 34, 35, 36, 37, 38, 39,
            24, 25, 26, 27, 28, 29, 30, 31,
            16, 17, 18, 19, 20, 21, 22, 23,
            8, 9, 10, 11, 12, 13, 14, 15,
            0, 1, 2, 3, 4, 5, 6, 7
    };

    // Bisheriger Konstruktor (für Standalone / Tuning / Tests)
    public Pattern(int[] boardPattern) {
        this.data = new int[128];
        this.offsetBlack = 0;
        this.offsetWhite = 64;
        for (int i = 0; i < 64; i++) {
            this.data[i] = boardPattern[i];
            this.data[64 + i] = boardPattern[i ^ 56];
        }
    }

    // Neuer Arena-Konstruktor
    public Pattern(int[] sharedArena, int offsetBlack, int offsetWhite) {
        Objects.checkFromIndexSize(offsetBlack, 64, sharedArena.length);
        Objects.checkFromIndexSize(offsetWhite, 64, sharedArena.length);
        this.data = sharedArena;
        this.offsetBlack = offsetBlack;
        this.offsetWhite = offsetWhite;
    }


    public final int getVal(int pos, Color color) {
        if (color == WHITE) {
            return data[offsetWhite + pos];
        } else {
            return data[offsetBlack + pos];
        }
    }

    public final int getValWhite(int pos) {
        return data[offsetWhite + pos];
    }

    public final int getValBlack(int pos) {
        return data[offsetBlack + pos];
    }


    /**
     * Return "raw" value, used during tuning process.
     *
     * @param pos
     * @return
     */
    public int getRawVal(int pos) {
        return data[offsetBlack + pos];
    }

    public int getRawVal(int x, int y) {
        int pos = y * 8 + x;
        return data[offsetBlack + pos];
    }

    public void setVal(int pos, int value) {
        data[offsetBlack + pos] = value;
        data[offsetWhite + FLIP[pos]] = value;
    }

    public int calcScore(long whiteFigures, long blackFigures) {
        final int[] d = this.data;
        final int offW = this.offsetWhite;
        final int offB = this.offsetBlack;
        if ((offW | offB) < 0 || offW + 64 > d.length || offB + 64 > d.length) {
            throw new IndexOutOfBoundsException();
        }
        return dotProduct(whiteFigures, d, offW) - dotProduct(blackFigures, d, offB);
    }

    private static int dotProduct(long bb, int[] weights, int offset) {
        int accu = 0;
        while (bb != 0) {
            final int pos = Long.numberOfTrailingZeros(bb);
            accu += weights[offset + (pos & 63)];
            bb &= bb - 1;
        }
        return accu;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o == null || getClass() != o.getClass())
            return false;
        Pattern pattern = (Pattern) o;
        return Arrays.equals(data, offsetBlack, offsetBlack + 64, pattern.data, pattern.offsetBlack, pattern.offsetBlack + 64);
    }

    @Override
    public int hashCode() {
        int hash = Arrays.stream(data, offsetBlack, offsetBlack + 64)
                .reduce(1, (result, element) -> 31 * result + element);
        return hash;
    }

    public String toPatternStr() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 64; i++) {
            int val = getValBlack(i);
            String formattedVal = String.format("%1$4s", val);
            b.append(formattedVal).append(";");
            if ((i + 1) % 8 == 0) {
                b.append(System.lineSeparator());
            }
        }
        return b.toString();
    }


    /**
     * Builds a combined pattern of a mid game and a end game pattern combining their scores into one matrix.
     *
     * @param mgPattern
     * @param egPattern
     */
    public static Pattern combine(Pattern mgPattern, Pattern egPattern) {
        int[] patternBlack = new int[64];
        for (int i = 0; i < 64; i++) {
            patternBlack[i] = MgEgScore.createMgEgScore(mgPattern.getValBlack(i), egPattern.getValBlack(i));
        }
        return new Pattern(patternBlack);
    }

    public int[] getRawDataArray() {
        return Arrays.copyOfRange(data, offsetBlack, offsetBlack + 64);
    }

    public Pattern copy() {
        return new Pattern(getRawDataArray());
    }
}
