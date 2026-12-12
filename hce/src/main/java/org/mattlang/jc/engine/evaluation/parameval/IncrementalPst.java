package org.mattlang.jc.engine.evaluation.parameval;

import static org.mattlang.jc.board.Figure.*;

import org.mattlang.jc.board.BoardRepresentation;
import org.mattlang.jc.board.FigureConstants;
import org.mattlang.jc.engine.evaluation.evaltables.Pattern;

/**
 * Maintains the incremental Piece-Square-Table (PST) score during make/unmake move.
 */
public final class IncrementalPst {

    // 32 Figure-Codes * 64 Felder = 2048 ints (8 KB -> liegt komplett im L1-Cache!)
    private static final int SIZE = 32 * 64;
    private static final int MASK = SIZE - 1; // 2047

    private final int[] pstTable = new int[SIZE];

    public void initFrom(ParameterizedPstEvaluation pstEval) {
        fillPiece(W_Pawn.figureCode, pstEval.getPawnMGEG(), true);
        fillPiece(W_Knight.figureCode, pstEval.getKnightMGEG(), true);
        fillPiece(W_Bishop.figureCode, pstEval.getBishopMGEG(), true);
        fillPiece(W_Rook.figureCode, pstEval.getRookMGEG(), true);
        fillPiece(W_Queen.figureCode, pstEval.getQueenMGEG(), true);
        fillPiece(W_King.figureCode, pstEval.getKingMGEG(), true);

        fillPiece(B_Pawn.figureCode, pstEval.getPawnMGEG(), false);
        fillPiece(B_Knight.figureCode, pstEval.getKnightMGEG(), false);
        fillPiece(B_Bishop.figureCode, pstEval.getBishopMGEG(), false);
        fillPiece(B_Rook.figureCode, pstEval.getRookMGEG(), false);
        fillPiece(B_Queen.figureCode, pstEval.getQueenMGEG(), false);
        fillPiece(B_King.figureCode, pstEval.getKingMGEG(), false);
    }

    private void fillPiece(byte figureCode, Pattern pattern, boolean isWhite) {
        int base = (figureCode & 31) << 6;
        for (int sq = 0; sq < 64; sq++) {
            int packed = isWhite ? pattern.getValWhite(sq) : pattern.getValBlack(sq);
            int mg = MgEgScore.getMgScore(packed);
            int eg = MgEgScore.getEgScore(packed);
            pstTable[base + sq] = isWhite
                    ? MgEgScore.createMgEgScore(mg, eg)
                    : MgEgScore.createMgEgScore(-mg, -eg);
        }
    }

    public int getDelta(int pos, byte figureCode) {
        return pstTable[(((figureCode & 31) << 6) | (pos & 63)) & MASK];
    }

    public int calcFullScore(BoardRepresentation board) {
        int score = 0;
        for (int sq = 0; sq < 64; sq++) {
            byte fig = board.getFigureCode(sq);
            if (fig != FigureConstants.FT_EMPTY) {
                score += getDelta(sq, fig);
            }
        }
        return score;
    }
}
