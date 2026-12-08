package org.mattlang.jc.engine;

import org.mattlang.jc.BuildConstants;
import org.mattlang.jc.board.FigureConstants;
import org.mattlang.jc.moves.CastlingMove;
import org.mattlang.jc.moves.MoveImpl;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static org.mattlang.jc.Constants.MAX_MOVES;
import static org.mattlang.jc.board.Color.nWhite;
import static org.mattlang.jc.board.FigureConstants.B_PAWN;
import static org.mattlang.jc.board.FigureConstants.W_PAWN;
import static org.mattlang.jc.moves.MoveImpl.*;
import static org.mattlang.util.Assertions.assertFieldNum;
import static org.mattlang.util.Assertions.assertFigureCodeOrEmpty;

public final class MoveList  {

    private static final int MOVES_MASK = MAX_MOVES - 1; // 255


    public final int[] moves = new int[MAX_MOVES];

    private int size = 0;

    /**
     * The side to move of the moves in this move list.
     */
    private int sideToMove;

    public MoveList() {
    }

    public void genMove(byte figureType, int from, int to, byte capturedFigure) {
        addMove(createNormalMove(figureType, from, to, capturedFigure));
    }

    public void genQuietMoves(byte figType, int from, long quietTargets) {
        final int[] m = this.moves;
        int s = this.size;
        while (quietTargets != 0) {
            final int toIndex = Long.numberOfTrailingZeros(quietTargets);
            m[s & MOVES_MASK] = createNormalMove(figType, from, toIndex, (byte) 0);
            s++;
            quietTargets &= quietTargets - 1;
        }
        this.size = s;
    }

    public static boolean isOnLastLine(int to) {
        return to >= 56 || to <= 7;
    }

    public void genPawnMove(int from, int to, byte capturedFigure) {
        if (BuildConstants.ASSERTIONS) {
            assertFieldNum(from);
            assertFieldNum(to);
            assertFigureCodeOrEmpty(capturedFigure);
        }

        if (isOnLastLine(to)) {
            addMove(createPromotionMove(from, to, capturedFigure,
                    sideToMove == nWhite ? PAWN_PROMOTION_W_QUEEN_TYPE : PAWN_PROMOTION_B_QUEEN_TYPE));
            addMove(createPromotionMove(from, to, capturedFigure,
                    sideToMove == nWhite ? PAWN_PROMOTION_W_ROOK_TYPE : PAWN_PROMOTION_B_ROOK_TYPE));
            addMove(createPromotionMove(from, to, capturedFigure,
                    sideToMove == nWhite ? PAWN_PROMOTION_W_BISHOP_TYPE : PAWN_PROMOTION_B_BISHOP_TYPE));
            addMove(createPromotionMove(from, to, capturedFigure,
                    sideToMove == nWhite ? PAWN_PROMOTION_W_KNIGHT_TYPE : PAWN_PROMOTION_B_KNIGHT_TYPE));
        } else {
            addMove(createNormalMove(FigureConstants.FT_PAWN, from, to, capturedFigure));

        }
    }

    public void genPawnQuiets(long targets, int fromOffset) {
        while (targets != 0) {
            final int toIndex = Long.numberOfTrailingZeros(targets);
            genPawnMove(toIndex + fromOffset, toIndex, (byte) 0);
            targets &= targets - 1;
        }
    }

    public void genEnPassant(int from, int to) {
        addMove(createEnPassantMove(from, to, sideToMove == nWhite ? B_PAWN : W_PAWN));
    }

    public void addCastlingMove(CastlingMove castlingMove) {
        addMove(createCastlingMove(castlingMove));
    }

    public int size() {
        return size;
    }

    public int get(int i) {
        return moves[i];
    }

    public void reset(int sideToMove) {
        this.sideToMove = sideToMove;
        size = 0;
    }

    public void addMove(int aMove) {
        moves[size & MOVES_MASK] = aMove;
        size++;
    }

    /**
     * Extracts a java util ist with all moves a move objects.
     * This is not used during search as it would be too slow.
     * Its only for debugging purpose in test code since this is more handy
     * to inspect than an encoded int list.
     *
     * @return
     */
    public List<MoveImpl> extractList() {
        ArrayList<MoveImpl> l1 = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            l1.add(new MoveImpl(moves[i]));
        }
        l1.sort(Comparator.comparingInt(MoveImpl::getMoveInt));
        return l1;
    }

}