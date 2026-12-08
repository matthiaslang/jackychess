package org.mattlang.jc.board.bitboard;

public final class MagicBitboards {

    private static final long[] ROOK_MASK = new long[64];
    private static final long[] ROOK_MAGIC = new long[64];
    private static final int[] ROOK_SHIFT = new int[64];
    private static final int[] ROOK_OFFSET = new int[64];
    private static final long[] ROOK_ATTACKS;

    private static final long[] BISHOP_MASK = new long[64];
    private static final long[] BISHOP_MAGIC = new long[64];
    private static final int[] BISHOP_SHIFT = new int[64];
    private static final int[] BISHOP_OFFSET = new int[64];
    private static final long[] BISHOP_ATTACKS;

    static {
        int totalRookSize = 0;
        int totalBishopSize = 0;

        for (int i = 0; i < 64; i++) {
            Magix r = MagicValues.RMagic[i];
            r.calcHashAttacks();
            ROOK_MASK[i] = r.mask;
            ROOK_MAGIC[i] = r.magic;
            ROOK_SHIFT[i] = 64 - r.bits;
            ROOK_OFFSET[i] = totalRookSize;
            totalRookSize += r.hash.length;

            Magix b = MagicValues.BMagic[i];
            b.calcHashAttacks();
            BISHOP_MASK[i] = b.mask;
            BISHOP_MAGIC[i] = b.magic;
            BISHOP_SHIFT[i] = 64 - b.bits;
            BISHOP_OFFSET[i] = totalBishopSize;
            totalBishopSize += b.hash.length;
        }

        ROOK_ATTACKS = new long[totalRookSize];
        BISHOP_ATTACKS = new long[totalBishopSize];

        for (int i = 0; i < 64; i++) {
            Magix r = MagicValues.RMagic[i];
            System.arraycopy(r.hash, 0, ROOK_ATTACKS, ROOK_OFFSET[i], r.hash.length);
            r.hash = null; // gibt die 64 Einzel-Arrays sofort wieder für den GC frei!

            Magix b = MagicValues.BMagic[i];
            System.arraycopy(b.hash, 0, BISHOP_ATTACKS, BISHOP_OFFSET[i], b.hash.length);
            b.hash = null;
        }
    }

    public static long genRookAttacs(int rook, long opponentMask) {
        final int sq = rook & 63;
        long b = opponentMask & ROOK_MASK[sq];
        int idx = (int) ((b * ROOK_MAGIC[sq]) >>> ROOK_SHIFT[sq]);
        return ROOK_ATTACKS[ROOK_OFFSET[sq] + idx];
    }

    public static long genBishopAttacs(int bishop, long opponentMask) {
        final int sq = bishop & 63;
        long b = opponentMask & BISHOP_MASK[sq];
        int idx = (int) ((b * BISHOP_MAGIC[sq]) >>> BISHOP_SHIFT[sq]);
        return BISHOP_ATTACKS[BISHOP_OFFSET[sq] + idx];
    }

    public static long genQueenAttacs(int queen, long opponentMask) {
        return genRookAttacs(queen, opponentMask) | genBishopAttacs(queen, opponentMask);
    }
}