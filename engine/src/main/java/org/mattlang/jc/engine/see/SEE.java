package org.mattlang.jc.engine.see;

import static org.mattlang.jc.board.BB.least_significant_square_bb;
import static org.mattlang.jc.board.FigureConstants.*;
import static org.mattlang.jc.board.bitboard.MagicBitboards.genBishopAttacs;
import static org.mattlang.jc.board.bitboard.MagicBitboards.genRookAttacs;
import static org.mattlang.jc.moves.MoveImpl.NORMAL_MOVE;

import org.mattlang.jc.board.*;
import org.mattlang.jc.board.bitboard.BitChessBoard;
import org.mattlang.jc.movegenerator.MoveGeneration;
import org.mattlang.jc.moves.MoveImpl;

public class SEE {

    private static int[] pieceValue = new int[MAX_FIGURE_INDEX];

    // todo take weights from evaluation instead of hard coding here...
    static {
        pieceValue[FigureType.Pawn.figureCode] = 100;
        pieceValue[Figure.B_Pawn.figureCode] = 100;
        pieceValue[Figure.W_Pawn.figureCode] = 100;

        pieceValue[FigureType.Knight.figureCode] = 325;
        pieceValue[Figure.B_Knight.figureCode] = 325;
        pieceValue[Figure.W_Knight.figureCode] = 325;

        pieceValue[FigureType.Bishop.figureCode] = 335;
        pieceValue[Figure.B_Bishop.figureCode] = 335;
        pieceValue[Figure.W_Bishop.figureCode] = 335;

        pieceValue[FigureType.Rook.figureCode] = 500;
        pieceValue[Figure.B_Rook.figureCode] = 500;
        pieceValue[Figure.W_Rook.figureCode] = 500;

        pieceValue[FigureType.Queen.figureCode] = 975;
        pieceValue[Figure.B_Queen.figureCode] = 975;
        pieceValue[Figure.W_Queen.figureCode] = 975;

        pieceValue[FigureType.King.figureCode] = 32000;
        pieceValue[Figure.B_King.figureCode] = 32000;
        pieceValue[Figure.W_King.figureCode] = 32000;

    }

    public static int pieceVal(byte fig) {
        return pieceValue[fig];
    }

    /// Position::see_ge (Static Exchange Evaluation Greater or Equal) tests if the
    /// SEE value of move is greater or equal to the given threshold. We'll use an
    /// algorithm similar to alpha-beta pruning with a null window.

    /**
     * see algorithm adapted from stockfish. Not fully implemented, and not well tested, yet.
     *
     * @param bitBoard
     * @param m
     * @param threshold
     * @return
     */
    public static boolean see_ge(BoardRepresentation bitBoard, int m, int threshold) {

        //        assert(is_ok(m));

        // Only deal with normal moves, assume others pass a simple SEE
        if (MoveImpl.getBasicType(m) != NORMAL_MOVE) {
            return 0 >= threshold;
        }

        int posfrom = MoveImpl.getFromIndex(m);
        int posto = MoveImpl.getToIndex(m);

        int swap = pieceValue[MoveImpl.getCapturedFigure(m)] - threshold;
        if (swap < 0)
            return false;

        swap = pieceValue[MoveImpl.getFigureType(m)] - swap;
        if (swap <= 0)
            return true;

        long from = 1L << posfrom;
        long to = 1L << posto;
        //        assert(color_of(piece_on(from)) == sideToMove);
        BitChessBoard b = bitBoard.getBoard();
        long occupied = b.getPieces() ^ from ^ to;
        int stm = bitBoard.getSiteToMove().ordinal();
        long attackers = MoveGeneration.attackersTo(posto, occupied, bitBoard);
        long stmAttackers, bb;
        int res = 1;

        while (true) {
            stm = Color.invert(stm);
            attackers &= occupied;

            // If stm has no more attackers then give up: stm loses
            if ((stmAttackers = attackers & b.getColorMask(stm)) == 0L)
                break;

            // Don't allow pinned pieces to attack as long as there are
            // pinners on their original square.

            // todo we can not identify pinners currently...
            //            if (pinners(~stm) & occupied)
            //                stmAttackers &= ~blockers_for_king(stm);

            if (stmAttackers == 0L)
                break;

            res ^= 1;

            // Locate and remove the next least valuable attacker, and add to
            // the bitboard 'attackers' any X-ray attackers behind it.
            if ((bb = stmAttackers & b.getPieceSet(FT_PAWN)) != 0) {
                if ((swap = pieceValue[FT_PAWN] - swap) < res)
                    break;

                occupied ^= least_significant_square_bb(bb);
                attackers |= genBishopAttacs(posto, occupied) & (b.getPieceSet(FT_BISHOP) | b.getPieceSet(FT_QUEEN));
            } else if ((bb = stmAttackers & b.getPieceSet(FT_KNIGHT)) != 0) {
                if ((swap = pieceValue[FT_KNIGHT] - swap) < res)
                    break;

                occupied ^= least_significant_square_bb(bb);
            } else if ((bb = stmAttackers & b.getPieceSet(FT_BISHOP)) != 0) {
                if ((swap = pieceValue[FT_BISHOP] - swap) < res)
                    break;

                occupied ^= least_significant_square_bb(bb);
                attackers |= genBishopAttacs(posto, occupied) & (b.getPieceSet(FT_BISHOP) | b.getPieceSet(FT_QUEEN));
            } else if ((bb = stmAttackers & b.getPieceSet(FT_ROOK)) != 0) {
                if ((swap = pieceValue[FT_ROOK] - swap) < res)
                    break;

                occupied ^= least_significant_square_bb(bb);
                attackers |= genRookAttacs(posto, occupied) & (b.getPieceSet(FT_ROOK) | b.getPieceSet(FT_QUEEN));
            } else if ((bb = stmAttackers & b.getPieceSet(FT_QUEEN)) != 0) {
                if ((swap = pieceValue[FT_QUEEN] - swap) < res)
                    break;

                occupied ^= least_significant_square_bb(bb);
                attackers |= genBishopAttacs(posto, occupied) & (b.getPieceSet(FT_BISHOP) | b.getPieceSet(FT_QUEEN))
                        | genRookAttacs(posto, occupied) & (b.getPieceSet(FT_ROOK) | b.getPieceSet(FT_QUEEN));
            } else // KING
                // If we "capture" with the king but opponent still has attackers,
                // reverse the result.
                return (attackers & ~b.getColorMask(stm)) != 0 ? (res ^ 1) != 0 : res != 0;
        }

        return res != 0;
    }
}
