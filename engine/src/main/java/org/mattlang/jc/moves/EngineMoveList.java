package org.mattlang.jc.moves;

import org.mattlang.jc.Constants;
import org.mattlang.jc.engine.MoveListCollector;

import static org.mattlang.jc.Constants.MAX_PLY_INDEX;
import static org.mattlang.jc.board.Color.nWhite;
import static org.mattlang.jc.board.FigureConstants.*;
import static org.mattlang.jc.moves.MoveImpl.*;

public final class EngineMoveList implements MoveListCollector {
    public static final int MAX_PLY = Constants.MAX_PLY;
    public static final int MAX_MOVES_PER_PLY = Constants.MAX_MOVES;
    public static final int SIZE_PICKER_ARRAY = 2 * MAX_PLY_INDEX * MAX_MOVES_PER_PLY;
    public static final int SIZE_PICKER_ARRAY_MASK = SIZE_PICKER_ARRAY - 1;

    // Einmalig beim Start des Such-Threads allokiert!
    public final int[] moves = new int[MAX_PLY_INDEX * MAX_MOVES_PER_PLY];
    public final long[] pickers = new long[SIZE_PICKER_ARRAY];

    private int generationStart;
    private int generationIndex;
    private int sideToMove;

    public long[] getPickers() {
        return pickers;
    }

    public static int startIndexOfPicker(int ply, int no) {
        return ((ply << 1) + (no - 1)) << 8; // Entspricht: (ply * 2 + (no - 1)) * 256
    }

    // Berechnet den Start-Index für eine gegebene Suchtiefe (ply)
    public static int startIndex(int ply) {
        return ply << 8; // Entspricht: ply * 256
    }

    // Schnelles Hinzufügen eines Zuges ohne Bounds-Checks in eigenen Wrappern
    public void add(int index, int move) {
        moves[index] = move;
    }

    public void beginGeneration(int startIndex, int sideToMove) {
        this.generationStart = startIndex;
        this.generationIndex = startIndex;
        this.sideToMove = sideToMove;
    }

    public int getGenerationStart() {
        return generationStart;
    }

    public int generatedMoveCount() {
        return generationIndex - generationStart;
    }

    public int getGenerationIndex() {
        return generationIndex;
    }

    @Override
    public void addMove(int move) {
        moves[generationIndex & SIZE_PICKER_ARRAY_MASK] = move;
        generationIndex++;
    }

    @Override
    public void genMove(byte figureType, int from, int to, byte capturedFigure) {
        addMove(createNormalMove(figureType, from, to, capturedFigure));
    }

    @Override
    public void genQuietMoves(byte figureType, int from, long quietTargets) {
        final int[] m = this.moves;
        int idx = this.generationIndex;
        while (quietTargets != 0) {
            int to = Long.numberOfTrailingZeros(quietTargets);
            m[idx & SIZE_PICKER_ARRAY_MASK] = createNormalMove(figureType, from, to, (byte) 0);
            idx++;
            quietTargets &= quietTargets - 1;
        }
        this.generationIndex = idx;
    }

    @Override
    public void genPawnMove(int from, int to, byte capturedFigure) {
        if (to >= 56 || to <= 7) {
            byte queenPromotion = sideToMove == nWhite ? PAWN_PROMOTION_W_QUEEN_TYPE : PAWN_PROMOTION_B_QUEEN_TYPE;
            byte rookPromotion = sideToMove == nWhite ? PAWN_PROMOTION_W_ROOK_TYPE : PAWN_PROMOTION_B_ROOK_TYPE;
            byte bishopPromotion = sideToMove == nWhite ? PAWN_PROMOTION_W_BISHOP_TYPE : PAWN_PROMOTION_B_BISHOP_TYPE;
            byte knightPromotion = sideToMove == nWhite ? PAWN_PROMOTION_W_KNIGHT_TYPE : PAWN_PROMOTION_B_KNIGHT_TYPE;
            addMove(createPromotionMove(from, to, capturedFigure, queenPromotion));
            addMove(createPromotionMove(from, to, capturedFigure, rookPromotion));
            addMove(createPromotionMove(from, to, capturedFigure, bishopPromotion));
            addMove(createPromotionMove(from, to, capturedFigure, knightPromotion));
        } else {
            addMove(createNormalMove(FT_PAWN, from, to, capturedFigure));
        }
    }

    @Override
    public void genPawnQuiets(long targets, int fromOffset) {
        while (targets != 0) {
            int to = Long.numberOfTrailingZeros(targets);
            genPawnMove(to + fromOffset, to, (byte) 0);
            targets &= targets - 1;
        }
    }

    @Override
    public void genEnPassant(int from, int to) {
        addMove(createEnPassantMove(from, to, sideToMove == nWhite ? B_PAWN : W_PAWN));
    }

    @Override
    public void addCastlingMove(CastlingMove castlingMove) {
        addMove(createCastlingMove(castlingMove));
    }


    public int getMove(int i) {
        return moves[i];
    }
}
