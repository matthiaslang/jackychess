package org.mattlang.jc.moves;

import org.mattlang.jc.board.BoardRepresentation;
import org.mattlang.jc.board.FigureType;
import org.mattlang.jc.board.Move;

import static org.mattlang.jc.board.IndexConversion.convert;
import static org.mattlang.jc.moves.MoveImpl.CASTLING_BLACK_LONG_TYPE;
import static org.mattlang.jc.moves.MoveImpl.CASTLING_WHITE_LONG_TYPE;

/**
 * Methods to convert Moves to String representations.
 */
public class MoveToStringConverter {

    /**
     * UCI representation for a null move.
     */
    public static final String UCI_NULL_MOVE = "0000";

    public static String toStr(Move move) {
        String coords = convert(move.getFromIndex()) + convert(move.getToIndex());
        if (move.isPromotion()) {
            char figureChar = Character.toLowerCase(move.getPromotedFigure().figureChar);
            coords += figureChar;
        }
        return coords;
    }

    public static String toStr(int move) {
        String coords = convert(MoveImpl.getFromIndex(move)) + convert(MoveImpl.getToIndex(move));
        if (MoveImpl.isPromotion(move)) {
            char figureChar = Character.toLowerCase(MoveImpl.getPromotedFigure(move).figureChar);
            coords += figureChar;
        }
        return coords;
    }
    public static String toUCIString(Move move, BoardRepresentation board) {
        String coords = convert(move.getFromIndex()) + convert(move.getToIndex());
        if (move.isPromotion()) {
            char figureChar = Character.toLowerCase(move.getPromotedFigure().figureChar);
            coords += figureChar;
        }
        // in chess960 we code a castling move as king captures rook to make it distinct.
        // otherwise in some chess960 positions it could not be distinguished between a normal king move.
        if (board.isChess960() && move.isCastling()) {
            CastlingMove castlingMove = board.getBoardCastlings().getCastlingMove(move.getType());
            coords = convert(castlingMove.getKingFrom()) + convert(castlingMove.getRookFrom());
        }

        return coords;
    }

    public static String toUCIString(int move, BoardRepresentation board) {
        if (move == 0) {
            return UCI_NULL_MOVE;
        }

        String coords = convert(MoveImpl.getFromIndex(move)) + convert(MoveImpl.getToIndex(move));
        if (MoveImpl.isPromotion(move)) {
            char figureChar = Character.toLowerCase(MoveImpl.getPromotedFigure(move).figureChar);
            coords += figureChar;
        }
        // in chess960 we code a castling move as king captures rook to make it distinct.
        // otherwise in some chess960 positions it could not be distinguished between a normal king move.
        if (board.isChess960() && MoveImpl.isCastling(move)) {
            CastlingMove castlingMove = board.getBoardCastlings().getCastlingMove(MoveImpl.getType(move));
            coords = convert(castlingMove.getKingFrom()) + convert(castlingMove.getRookFrom());
        }

        return coords;
    }

    /**
     * Returns a long algebraic like representation. Maybe not complete to standard... as it is currently only
     * used for debugging
     *
     * @return
     */
    public static String toLongAlgebraic(Move move) {
        if (move.isCastling()) {
            if (move.getType() == CASTLING_WHITE_LONG_TYPE || move.getType() == CASTLING_BLACK_LONG_TYPE) {
                return "O-O-O";
            } else {
                return "O-O";
            }
        }
        String coords;
        if (move.isCapture()) {
            coords = convert(move.getFromIndex()) + "x" + convert(move.getToIndex());
        } else {
            coords = convert(move.getFromIndex()) + "-" + convert(move.getToIndex());
        }
        for (FigureType value : FigureType.values()) {
            if (move.getFigureType() == value.figureCode && move.getFigureType() != FigureType.Pawn.figureCode) {
                coords = Character.toUpperCase(value.figureChar) + coords;

            }
        }
        if (move.isPromotion()) {
            char figureChar = Character.toUpperCase(move.getPromotedFigure().figureChar);
            coords += "=" + figureChar;
        }

        return coords;

    }
}
