package org.mattlang.jc.board.bitboard;

import org.mattlang.jc.BuildConstants;
import org.mattlang.jc.board.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static java.lang.Character.isDigit;
import static java.lang.System.arraycopy;
import static java.util.stream.Collectors.joining;
import static org.mattlang.jc.board.Color.*;
import static org.mattlang.jc.board.FigureConstants.*;

/**
 * The chess board as bit board implementation.
 * <p>
 * Encapsulates a bit board representation via 64 field access (as in existing 64 byte representation).
 * Of course this needs then step-by-step been refactored to make real use of all the bitboard benefits.
 */
public final class BitChessBoard {

    public static final int INSERT_START_POS = (7 - 0) * 8 + 0;

    private final long[] colorBB = new long[2];
    private final long[] pieceBB = new long[FT_ALL];

    // 64 Bytes = passt exakt in EINE einzige L1-Cache-Line!
    private final byte[] mailbox = new byte[64];

    public BitChessBoard() {
        // mailbox ist in Java automatisch mit 0 (FT_EMPTY) initialisiert
    }

    /**
     * Copy-Konstruktor: kopiert Bitboards und Mailbox per schnellem System.arraycopy.
     */
    private BitChessBoard(BitChessBoard source) {
        System.arraycopy(source.colorBB, 0, this.colorBB, 0, 2);
        System.arraycopy(source.pieceBB, 0, this.pieceBB, 0, FT_ALL);
        System.arraycopy(source.mailbox, 0, this.mailbox, 0, 64);
    }

    /**
     * Falls du ein BitChessBoard aus rohen Bitboards erzeugst, wird die Mailbox einmalig daraus aufgebaut:
     */
    public BitChessBoard(long[] colorBB, long[] pieceBB) {
        System.arraycopy(colorBB, 0, this.colorBB, 0, 2);
        System.arraycopy(pieceBB, 0, this.pieceBB, 0, FT_ALL);
        rebuildMailboxFromBitboards();
    }

    private void rebuildMailboxFromBitboards() {
        Arrays.fill(mailbox, FT_EMPTY);
        for (int color = 0; color < 2; color++) {
            byte colorCode = (color == nWhite) ? Color.WHITE.code : Color.BLACK.code;
            long cMask = colorBB[color];
            for (int ft = FT_PAWN; ft < FT_ALL; ft++) {
                long bb = pieceBB[ft] & cMask;
                byte figCode = (byte) (colorCode + ft);
                while (bb != 0) {
                    int sq = Long.numberOfTrailingZeros(bb);
                    mailbox[sq & 63] = figCode;
                    bb &= bb - 1;
                }
            }
        }
    }

    public BitChessBoard copy() {
        return new BitChessBoard(this);
    }

    public long getPieceSet(int pt) {
        return pieceBB[pt];
    }

    public long getPieceSet(int pt, int color) {
        return pieceBB[pt] & colorBB[color];
    }


    public int getKnightsCount() {
        return Long.bitCount(pieceBB[FT_KNIGHT]);
    }

    public int getBishopsCount() {
        return Long.bitCount(pieceBB[FT_BISHOP]);
    }

    public int getRooksCount() {
        return Long.bitCount(pieceBB[FT_ROOK]);
    }

    public int getQueensCount() {
        return Long.bitCount(pieceBB[FT_QUEEN]);
    }

    public int getPawnsCount() {
        return Long.bitCount(pieceBB[FT_PAWN]);
    }

    public int getKnightsCount(int color) {
        return Long.bitCount(getPieceSet(FT_KNIGHT, color));
    }

    public int getPawnsCount(int color) {
        return Long.bitCount(getPieceSet(FT_PAWN, color));
    }

    public int getBishopsCount(int color) {
        return Long.bitCount(getPieceSet(FT_BISHOP, color));
    }

    public int getRooksCount(int color) {
        return Long.bitCount(getPieceSet(FT_ROOK, color));
    }

    public int getQueensCount(int color) {
        return Long.bitCount(getPieceSet(FT_QUEEN, color));
    }

    public long getPawns(int color) {
        return getPieceSet(FT_PAWN, color);
    }

    public long getPawns() {
        return getPieceSet(FT_PAWN);
    }

    public long getKnights(int color) {
        return getPieceSet(FT_KNIGHT, color);
    }

    public long getBishops(int color) {
        return getPieceSet(FT_BISHOP, color);
    }

    public long getRooks(int color) {
        return getPieceSet(FT_ROOK, color);
    }

    public long getQueens(int color) {
        return getPieceSet(FT_QUEEN, color);
    }

    public long getKings(int color) {
        return getPieceSet(FT_KING, color);
    }

    public long getColorMask(int color) {
        return colorBB[color];
    }

    public byte set(int i, byte figureCode) {
        final int sq = i & 63;
        final long posMask = 1L << sq;
        final long invPosMask = ~posMask;

        // 1. Alte Figur (falls vorhanden) gezielt ohne Schleife löschen:
        byte oldFig = mailbox[sq];
        if (oldFig != FT_EMPTY) {
            int oldColor = ((oldFig & BLACK.code) == BLACK.code) ? nBlack : nWhite;
            int oldType = oldFig & MASK_OUT_COLOR;
            colorBB[oldColor] &= invPosMask;
            pieceBB[oldType] &= invPosMask;
        }

        // 2. Neue Figur setzen:
        mailbox[sq] = figureCode;
        if (figureCode != FT_EMPTY) {
            int colorIdx = ((figureCode & BLACK.code) == BLACK.code) ? nBlack : nWhite;
            int figType = figureCode & MASK_OUT_COLOR;
            colorBB[colorIdx] |= posMask;
            pieceBB[figType] |= posMask;
        }

        return oldFig;
    }

    /**
     * Clears a field. equal to calling set(i, FigureConstants.FT_EMPTY), but maybe a bit faster.
     *
     * @param i
     */
    public byte setEmpty(int i) {
        final int sq = i & 63;
        byte oldFig = mailbox[sq];
        if (oldFig != FT_EMPTY) {
            long invPosMask = ~(1L << sq);
            int oldColor = ((oldFig & BLACK.code) == BLACK.code) ? nBlack : nWhite;
            int oldType = oldFig & MASK_OUT_COLOR;
            colorBB[oldColor] &= invPosMask;
            pieceBB[oldType] &= invPosMask;
            mailbox[sq] = FT_EMPTY;
        }
        return oldFig;
    }

    /**
     * Set a figure on an EMPTY field.
     * Note it does not take care to clear the field before, because it assumes it is empty.
     * the set(..) method on the other hand takes care for that (does a implicit remove of a figure that is on the field
     * before setting the new figure)
     *
     * @param i
     * @param figureCode
     */
    public void setOnEmptyField(int i, byte figureCode) {
        final int sq = i & 63;
        long posMask = 1L << sq;
        int colorIdx = ((figureCode & BLACK.code) == BLACK.code) ? nBlack : nWhite;
        int figType = figureCode & MASK_OUT_COLOR;
        colorBB[colorIdx] |= posMask;
        pieceBB[figType] |= posMask;
        mailbox[sq] = figureCode;
    }

    public byte get(int i) {
        return mailbox[i & 63];
    }

    public byte getOld(int i) {
        long posMask = 1L << i;
        byte colorOffset;
        if ((colorBB[nWhite] & posMask) != 0) {
            colorOffset = Color.WHITE.code;
        } else if ((colorBB[nBlack] & posMask) != 0) {
            colorOffset = BLACK.code;
        } else {
            return FigureConstants.FT_EMPTY;
        }

        for (int figType = FT_PAWN; figType < FT_ALL; figType++) {
            if ((pieceBB[figType] & posMask) != 0) {
                return (byte) (colorOffset + figType);
            }
        }
        throw new IllegalStateException("no valid bit mask code existing on pos " + IndexConversion.convert(i));
    }

    public byte getFigType(int i) {
        return (byte) (mailbox[i & 63] & MASK_OUT_COLOR);
    }

    public byte getFigTypeOld(int i) {
        long posMask = 1L << i;

        for (int figType = FT_PAWN; figType < FT_ALL; figType++) {
            if ((pieceBB[figType] & posMask) != 0) {
                return (byte) (figType);
            }
        }
        return FigureConstants.FT_EMPTY;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o == null || getClass() != o.getClass())
            return false;
        BitChessBoard that = (BitChessBoard) o;
        return Arrays.equals(colorBB, that.colorBB) && Arrays.equals(pieceBB, that.pieceBB);
    }

    @Override
    public int hashCode() {
        int result = Arrays.hashCode(colorBB);
        result = 31 * result + Arrays.hashCode(pieceBB);
        return result;
    }

    public static String toStrBoard(long bb) {
        return BB.toStrBoard(bb);
    }

    public static String toStr(long bb) {
        return BB.toStr(bb);
    }

    public void move(int from, int to, byte figType, int color, byte capturedPiece) {

        final int f = from & 63;
        final int t = to & 63;

        long fromToBB = (1L << f) ^ (1L << t);
        pieceBB[figType] ^= fromToBB;
        colorBB[color] ^= fromToBB;

        if (capturedPiece != 0) {
            byte cPiece = (byte) (capturedPiece & MASK_OUT_COLOR);
            pieceBB[cPiece] ^= (1L << t);
            colorBB[opponentColor(color)] ^= (1L << t);
        }

        // Mailbox aktualisieren (2 Bytes in derselben L1-Cache-Line):
        byte movedFig = mailbox[f];
        mailbox[f] = FT_EMPTY;
        mailbox[t] = movedFig;

        if (BuildConstants.ASSERTIONS) {
            doAssertions();
        }
    }

    public void move(int from, int to, byte figType, int color) {

        final int f = from & 63;
        final int t = to & 63;

        long fromToBB = (1L << f) ^ (1L << t);
        pieceBB[figType] ^= fromToBB;
        colorBB[color] ^= fromToBB;

        byte movedFig = mailbox[f];
        mailbox[f] = FT_EMPTY;
        mailbox[t] = movedFig;

        if (BuildConstants.ASSERTIONS) {
            doAssertions();
        }
    }

    private int opponentColor(int color) {
        return color ^ 1;
    }

    public long getPieces() {
        return colorBB[nWhite] | colorBB[nBlack];
    }

    public boolean isFigureType(int pos, byte figureType) {
        long posMask = 1L << pos;
        return (pieceBB[figureType] & posMask) != 0;
    }

    public boolean isEmpty(int pos) {
        long posMask = 1L << pos;
        return ((colorBB[nWhite] & posMask) == 0 && (colorBB[nBlack] & posMask) == 0);
    }

    public int getColorOfPos(int p1) {
        long posMask1 = 1L << p1;
        return (colorBB[nWhite] & posMask1) != 0 ? nWhite : nBlack;
    }

    /**
     * Do some consistency checks. useful for debugging.
     */
    public void doAssertions() {

        if ((colorBB[nWhite] & colorBB[nBlack]) != 0) {
            throw new AssertionError("Inconsistency: Overlap white/black bitmasks!");
        }
        for (FigureType t1 : FigureType.values()) {
            for (FigureType t2 : FigureType.values()) {
                if (t1 != t2 && t1 != FigureType.EMPTY && t2 != FigureType.EMPTY) {
                    long overlap = pieceBB[t1.figureCode] & pieceBB[t2.figureCode];
                    if (overlap != 0) {

                        throw new AssertionError(
                                "Inconsistency: Overlap piece bitmasks between ! \n" +
                                        formatAsTabs(Arrays.asList(createMask(overlap, "Overlap"),
                                                createMask(pieceBB[t1.figureCode], t1.name()),
                                                createMask(pieceBB[t2.figureCode], t2.name())), "          "));
                    }
                }

            }
        }

        if (getKings(nWhite) == 0L) {
            throw new AssertionError("Inconsistency: white king mask is 0!");
        }
        if (getKings(nBlack) == 0L) {
            throw new AssertionError("Inconsistency: black king mask is 0!");
        }

        // 2. Prüfen, dass jedes der 64 Mailbox-Felder exakt den Bitboards entspricht:
        for (int sq = 0; sq < 64; sq++) {
            long posMask = 1L << sq;
            byte mailFig = mailbox[sq];

            boolean isWhite = (colorBB[nWhite] & posMask) != 0L;
            boolean isBlack = (colorBB[nBlack] & posMask) != 0L;

            byte bbFig = FT_EMPTY;
            if (isWhite || isBlack) {
                byte colorCode = isWhite ? Color.WHITE.code : Color.BLACK.code;
                for (int ft = FT_PAWN; ft < FT_ALL; ft++) {
                    if ((pieceBB[ft] & posMask) != 0L) {
                        bbFig = (byte) (colorCode + ft);
                        break;
                    }
                }
            }

            if (mailFig != bbFig) {
                throw new AssertionError("Mailbox desync on square " + IndexConversion.convert(sq)
                        + ": mailbox=" + mailFig + ", bitboards=" + bbFig);
            }
        }
    }

    public String toLogStr() {
        List<String> masks = new ArrayList<>();
        for (Color color : Color.values()) {
            for (FigureType type : FigureType.values()) {
                if (type != FigureType.EMPTY) {
                    byte figureCode = type.figureCode;
                    long mask = getPieceSet(figureCode, color.ordinal());

                    masks.add(createMask(mask, color.name() + " " + type.figureChar));
                }
            }
        }
        masks.add(createMask(getColorMask(nWhite), "White"));
        masks.add(createMask(getColorMask(nBlack), "Black"));

        String fmt = formatAsTabs(masks, "    ");
        return fmt;
    }

    public static String formatAsTabs(List<String> masks, String tab) {

        List<StringBuilder> rows = new ArrayList<>();

        for (String mask : masks) {
            String[] maskRows = mask.split("\n");
            int maxLine = 0;
            for (int i = 0; i < maskRows.length; i++) {
                StringBuilder row = i < rows.size() ? rows.get(i) : null;
                if (row == null) {
                    row = new StringBuilder();
                    rows.add(row);
                }
                row.append(maskRows[i]);
                row.append(tab);
                maxLine = Math.max(maxLine, row.length());
            }
            for (StringBuilder row : rows) {
                while (row.length() < maxLine) {
                    row.append(" ");
                }

            }
        }

        return rows.stream()
                .map(b -> b.toString())
                .collect(joining("\n"));
    }

    public static String createMask(long mask, String title) {
        return title + "\n" + toStr(mask);
    }

    public void copyFrom(BitChessBoard bitChessBoard) {
        arraycopy(bitChessBoard.colorBB, 0, this.colorBB, 0, bitChessBoard.colorBB.length);
        arraycopy(bitChessBoard.pieceBB, 0, this.pieceBB, 0, bitChessBoard.pieceBB.length);
    }

    /**
     * Sets a fen position part like "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR"
     * The bit chess board must be clean before setting the figures.
     *
     * @param fenPosition
     */
    public void setFenPositionString(String fenPosition) {
        // start insert pos is "left top" (0,0):
        int insertPos = INSERT_START_POS;

        for (int i = 0; i < fenPosition.length(); i++) {
            char ch = fenPosition.charAt(i);
            if (isDigit(ch)) {
                int empties = ch - '0';
                insertPos += empties;
            } else if (ch == '/') {
                insertPos -= 16;
            } else {
                set(insertPos++, Figure.convertFigureChar(ch));
            }
        }
    }

    public void clearPosition() {
        Arrays.fill(colorBB, 0L);
        Arrays.fill(pieceBB, 0L);
    }
}
