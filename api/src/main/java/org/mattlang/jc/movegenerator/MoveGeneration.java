
package org.mattlang.jc.movegenerator;

import static org.mattlang.jc.board.BB.getKingAttacs;
import static org.mattlang.jc.board.BB.getKnightAttacs;
import static org.mattlang.jc.board.Color.nBlack;
import static org.mattlang.jc.board.Color.nWhite;
import static org.mattlang.jc.board.FigureConstants.*;
import static org.mattlang.jc.board.bitboard.MagicBitboards.genBishopAttacs;
import static org.mattlang.jc.board.bitboard.MagicBitboards.genRookAttacs;

import org.mattlang.jc.board.BB;
import org.mattlang.jc.board.BoardRepresentation;
import org.mattlang.jc.board.Color;
import org.mattlang.jc.board.bitboard.BitChessBoard;
import org.mattlang.jc.board.bitboard.BoardCastlings;
import org.mattlang.jc.engine.MoveList;
import org.mattlang.jc.moves.CastlingMove;
import org.mattlang.jc.engine.MoveListCollector;

/**
 * Bitboard move generation used in staged move generation.
 */
public final class MoveGeneration {

    public static void generateQuiets(BoardRepresentation board, int side, MoveListCollector collector) {

        BitChessBoard bb = board.getBoard();

        long occupancy = bb.getPieces();
        long empty = ~occupancy;

        genPawnMoves(bb, empty, collector, side);

        genBishopQuiets(side, collector, bb, occupancy, empty);

        genKnightQuiets(side, collector, bb, empty);

        genRookQuiets(side, collector, bb, occupancy, empty);

        genQueenQuiets(side, collector, bb, occupancy, empty);

        genKingQuiets(side, collector, bb, empty);

        generateCastlingMoves(board, board.getBoardCastlings(), side, collector);
    }

    private static void genKingQuiets(int side, MoveListCollector collector, BitChessBoard bb, long empty) {
        long kingBB = bb.getPieceSet(FT_KING, side);
        final int king = Long.numberOfTrailingZeros(kingBB);

        long quietMoves = getKingAttacs(king) & empty;
        collector.genQuietMoves(FT_KING, king, quietMoves);
    }

    private static void genKnightQuiets(int side, MoveListCollector collector, BitChessBoard bb, long empty) {
        long knightBB = bb.getPieceSet(FT_KNIGHT, side);
        while (knightBB != 0) {
            final int knight = Long.numberOfTrailingZeros(knightBB);

            long quietMoves = getKnightAttacs(knight) & empty;
            collector.genQuietMoves(FT_KNIGHT, knight, quietMoves);

            knightBB &= knightBB - 1;
        }
    }

    private static void genQueenQuiets(int side, MoveListCollector collector, BitChessBoard bb, long occupancy, long empty) {
        long queenBB = bb.getPieceSet(FT_QUEEN, side);
        while (queenBB != 0) {
            final int queen = Long.numberOfTrailingZeros(queenBB);

            long quiet = (genRookAttacs(queen, occupancy) | genBishopAttacs(queen, occupancy)) & empty;
            collector.genQuietMoves(FT_QUEEN, queen, quiet);

            queenBB &= queenBB - 1;
        }
    }

    private static void genBishopQuiets(int side, MoveListCollector collector, BitChessBoard bb, long occupancy, long empty) {
        long bishopBB = bb.getPieceSet(FT_BISHOP, side);
        while (bishopBB != 0) {
            final int bishop = Long.numberOfTrailingZeros(bishopBB);

            long quiet = genBishopAttacs(bishop, occupancy) & empty;
            collector.genQuietMoves(FT_BISHOP, bishop, quiet);

            bishopBB &= bishopBB - 1;
        }
    }

    private static void genRookQuiets(int side, MoveListCollector collector, BitChessBoard bb, long occupancy, long empty) {
        long rookBB = bb.getPieceSet(FT_ROOK, side);
        while (rookBB != 0) {
            final int rook = Long.numberOfTrailingZeros(rookBB);

            long quiet = genRookAttacs(rook, occupancy) & empty;
            collector.genQuietMoves(FT_ROOK, rook, quiet);

            rookBB &= rookBB - 1;
        }
    }

    private static void generateCastlingMoves(BoardRepresentation board, BoardCastlings boardCastlings, int side,
            MoveListCollector collector) {
        switch (side) {
        case nWhite:
            addCheckCastling(board, boardCastlings.getCastlingWhiteLong(), collector);
            addCheckCastling(board, boardCastlings.getCastlingWhiteShort(), collector);

            break;
        case nBlack:
            addCheckCastling(board, boardCastlings.getCastlingBlackShort(), collector);
            addCheckCastling(board, boardCastlings.getCastlingBlackLong(), collector);
            break;
        }
    }

    private static void addCheckCastling(BoardRepresentation board, CastlingMove castlingMove, MoveListCollector collector) {
        if (castlingMove.getDef().check(board)) {
            collector.addCastlingMove(castlingMove);
        }
    }

    public static void generateAttacks(BoardRepresentation board, int side, MoveListCollector collector) {

        BitChessBoard bb = board.getBoard();

        long opponentFigsMask = bb.getColorMask(Color.invert(side));
        long occupancy = bb.getPieces();

        genPawnCaptureMoves(board, collector, side);

        genBishopAttacks(side, collector, bb, occupancy, opponentFigsMask);

        genKnightAttacks(side, collector, bb, opponentFigsMask);

        genRookAttacks(side, collector, bb, occupancy, opponentFigsMask);

        genQueenAttacks(side, collector, bb, occupancy, opponentFigsMask);

        genKingAttacks(side, collector, bb, opponentFigsMask);

    }

    private static void genKingAttacks(int side, MoveListCollector collector, BitChessBoard bb, long opponentFigsMask) {
        long kingBB = bb.getPieceSet(FT_KING, side);
        final int king = Long.numberOfTrailingZeros(kingBB);

        long attacks = getKingAttacs(king) & opponentFigsMask;
        genAttacks(collector, FT_KING, king, attacks, bb);
    }

    private static void genKnightAttacks(int side, MoveListCollector collector, BitChessBoard bb, long opponentFigsMask) {
        long knightBB = bb.getPieceSet(FT_KNIGHT, side);
        while (knightBB != 0) {
            final int knight = Long.numberOfTrailingZeros(knightBB);

            long attacks = getKnightAttacs(knight) & opponentFigsMask;
            genAttacks(collector, FT_KNIGHT, knight, attacks, bb);

            knightBB &= knightBB - 1;
        }
    }

    private static void genQueenAttacks(int side, MoveListCollector collector, BitChessBoard bb, long occupancy,
            long opponentFigsMask) {
        long queenBB = bb.getPieceSet(FT_QUEEN, side);
        while (queenBB != 0) {
            final int queen = Long.numberOfTrailingZeros(queenBB);

            long attacks = genRookAttacs(queen, occupancy) | genBishopAttacs(queen, occupancy);
            genAttacks(collector, FT_QUEEN, queen, attacks & opponentFigsMask, bb);

            queenBB &= queenBB - 1;
        }
    }

    private static void genBishopAttacks(int side, MoveListCollector collector, BitChessBoard bb, long occupancy,
            long opponentFigsMask) {
        long bishopBB = bb.getPieceSet(FT_BISHOP, side);
        while (bishopBB != 0) {
            final int bishop = Long.numberOfTrailingZeros(bishopBB);

            long attacks = genBishopAttacs(bishop, occupancy);
            genAttacks(collector, FT_BISHOP, bishop, attacks & opponentFigsMask, bb);

            bishopBB &= bishopBB - 1;
        }
    }

    private static void genRookAttacks(int side, MoveListCollector collector, BitChessBoard bb, long occupancy,
            long opponentFigsMask) {
        long rookBB = bb.getPieceSet(FT_ROOK, side);
        while (rookBB != 0) {
            final int rook = Long.numberOfTrailingZeros(rookBB);

            long attacks = genRookAttacs(rook, occupancy);
            genAttacks(collector, FT_ROOK, rook, attacks & opponentFigsMask, bb);

            rookBB &= rookBB - 1;
        }
    }

    public static void genPawnCaptureMoves(BoardRepresentation bitBoard, MoveListCollector collector, int side) {
        BitChessBoard bb = bitBoard.getBoard();
        long pawns = bb.getPieceSet(FT_PAWN, side);

        long otherPieces = side == nWhite ? bb.getColorMask(nBlack) : bb.getColorMask(nWhite);

        if (side == nWhite) {
            long capturesEast = pawns & BB.bPawnWestAttacks(otherPieces);

            genPawnCaptures(collector, bb, capturesEast, 9);

            long capturesWest = pawns & BB.bPawnEastAttacks(otherPieces);

            genPawnCaptures(collector, bb, capturesWest, 7);

            // en passant:
            if (bitBoard.getEnPassantMoveTargetPos() >= 0) {
                long epMask = 1L << bitBoard.getEnPassantMoveTargetPos();

                capturesEast = pawns & BB.bPawnWestAttacks(epMask);
                genEnPassants(collector, capturesEast, 9);

                capturesWest = pawns & BB.bPawnEastAttacks(epMask);
                genEnPassants(collector, capturesWest, 7);

            }

        } else {
            long capturesEast = pawns & BB.wPawnWestAttacks(otherPieces);

            genPawnCaptures(collector, bb, capturesEast, -7);

            long capturesWest = pawns & BB.wPawnEastAttacks(otherPieces);
            genPawnCaptures(collector, bb, capturesWest, -9);

            // en passant:
            if (bitBoard.getEnPassantMoveTargetPos() >= 0) {
                long epMask = 1L << bitBoard.getEnPassantMoveTargetPos();

                capturesEast = pawns & BB.wPawnWestAttacks(epMask);
                genEnPassants(collector, capturesEast, -7);

                capturesWest = pawns & BB.wPawnEastAttacks(epMask);
                genEnPassants(collector, capturesWest, -9);

            }
        }
    }

    private static void genEnPassants(MoveListCollector collector, long enPassantCaptureMask, int toOffset) {
        while (enPassantCaptureMask != 0) {
            final int fromIndex = Long.numberOfTrailingZeros(enPassantCaptureMask);
            collector.genEnPassant(fromIndex, fromIndex + toOffset);
            enPassantCaptureMask &= enPassantCaptureMask - 1;
        }
    }

    private static void genPawnMoves(BitChessBoard bb, long empty, MoveListCollector collector, int side) {
        long pawns = bb.getPieceSet(FT_PAWN, side);

        if (side == nWhite) {
            long singlePushTargets = BB.wSinglePushTargets(pawns, empty);

            collector.genPawnQuiets(singlePushTargets, -8);

            long doublePushTargets = BB.wDblPushTargets(pawns, empty);
            collector.genPawnQuiets(doublePushTargets, -16);

        } else {
            long singlePushTargets = BB.bSinglePushTargets(pawns, empty);

            collector.genPawnQuiets(singlePushTargets, 8);

            long doublePushTargets = BB.bDoublePushTargets(pawns, empty);
            collector.genPawnQuiets(doublePushTargets, 16);
        }
    }

    private static void genPawnCaptures(MoveListCollector collector, BitChessBoard bb, long targets, int offset) {
        while (targets != 0) {
            final int fromIndex = Long.numberOfTrailingZeros(targets);
            collector.genPawnMove(fromIndex, fromIndex + offset, bb.get(fromIndex + offset));
            targets &= targets - 1;
        }
    }

    private static void genAttacks(MoveListCollector collector, byte figType, int figPos, long captures, BitChessBoard bb) {
        while (captures != 0) {
            final int toIndex = Long.numberOfTrailingZeros(captures);
            collector.genMove(figType, figPos, toIndex, bb.get(toIndex));
            captures &= captures - 1;
        }
    }

    public static void genPawnQuietPromotions(BitChessBoard bb, MoveListCollector collector, int side) {
        long pawns = bb.getPieceSet(FT_PAWN, side);
        long empty = ~(bb.getColorMask(nWhite) | bb.getColorMask(nBlack));

        if (side == nWhite) {
            long singlePushTargets = BB.wSinglePushTargets(pawns & BB.rank7, empty);
            while (singlePushTargets != 0) {
                final int toIndex = Long.numberOfTrailingZeros(singlePushTargets);
                collector.genPawnMove(toIndex - 8, toIndex, (byte) 0);
                singlePushTargets &= singlePushTargets - 1;
            }
        } else {
            long singlePushTargets = BB.bSinglePushTargets(pawns & BB.rank2, empty);
            while (singlePushTargets != 0) {
                final int toIndex = Long.numberOfTrailingZeros(singlePushTargets);
                collector.genPawnMove(toIndex + 8, toIndex, (byte) 0);
                singlePushTargets &= singlePushTargets - 1;
            }
        }
    }

    /**
     * Generates pawn attacs used in see algorithm for a specific square. We need only to take care about regular pawn
     * attacks,
     * not en passant, as en passant can only happen on a pawn-non-capture-move before.
     *
     * @param bitBoard
     * @param s
     * @param side
     * @return
     */
    private static long genPawnAttacs(BoardRepresentation bitBoard, int s, int side) {

        long sMask = 1L << s;
        BitChessBoard bb = bitBoard.getBoard();
        long pawns = bb.getPieceSet(FT_PAWN, side);

        long otherPieces = sMask;

        long allAttacks = 0L;

        if (side == nWhite) {
            long capturesEast = pawns & BB.bPawnWestAttacks(otherPieces);
            long capturesWest = pawns & BB.bPawnEastAttacks(otherPieces);
            allAttacks = capturesEast | capturesWest;

        } else {
            long capturesEast = pawns & BB.wPawnWestAttacks(otherPieces);
            long capturesWest = pawns & BB.wPawnEastAttacks(otherPieces);
            allAttacks = capturesEast | capturesWest;
        }

        return allAttacks;
    }

    /// Position::attackers_to() computes a bitboard of all pieces which attack a
    /// given square. Slider attacks use the occupied bitboard to indicate occupancy.

    public static long attackersTo(int s, long occupied, BoardRepresentation bitBoard) {

        BitChessBoard bb = bitBoard.getBoard();
        return (genPawnAttacs(bitBoard, s, nWhite))
               | (genPawnAttacs(bitBoard, s, nBlack))
               | (getKnightAttacs(s) & bb.getPieceSet(FT_KNIGHT))
               | (genRookAttacs(s, occupied) & (bb.getPieceSet(FT_ROOK) | bb.getPieceSet(FT_QUEEN)))
               | (genBishopAttacs(s, occupied) & (bb.getPieceSet(FT_BISHOP) | bb.getPieceSet(FT_QUEEN)))
               | (getKingAttacs(s) & bb.getPieceSet(FT_KING));
    }

    public static void generatePawnMoves(BoardRepresentation board, int side, MoveListCollector collector) {
        BitChessBoard bb = board.getBoard();

        long empty = ~bb.getPieces();

        genPawnMoves(bb, empty, collector, side);
        genPawnCaptureMoves(board, collector, side);
    }

    public static void generateRookMoves(BoardRepresentation board, int side, MoveListCollector collector) {
        BitChessBoard bb = board.getBoard();

        long opponentFigsMask = bb.getColorMask(Color.invert(side));
        long occupancy = bb.getPieces();
        long empty = ~occupancy;

        genRookQuiets(side, collector, bb, occupancy, empty);
        genRookAttacks(side, collector, bb, occupancy, opponentFigsMask);
    }

    public static void generateBishopMoves(BoardRepresentation board, int side, MoveListCollector collector) {
        BitChessBoard bb = board.getBoard();

        long opponentFigsMask = bb.getColorMask(Color.invert(side));

        long occupancy = bb.getPieces();
        long empty = ~occupancy;

        genBishopQuiets(side, collector, bb, occupancy, empty);
        genBishopAttacks(side, collector, bb, occupancy, opponentFigsMask);
    }

    public static void generateQueenMoves(BoardRepresentation board, int side, MoveListCollector collector) {
        BitChessBoard bb = board.getBoard();

        long opponentFigsMask = bb.getColorMask(Color.invert(side));

        long occupancy = bb.getPieces();
        long empty = ~occupancy;

        genQueenQuiets(side, collector, bb, occupancy, empty);
        genQueenAttacks(side, collector, bb, occupancy, opponentFigsMask);

    }

    public static void generateKnightMoves(BoardRepresentation board, int side, MoveListCollector collector) {
        BitChessBoard bb = board.getBoard();

        long opponentFigsMask = bb.getColorMask(Color.invert(side));
        long empty = ~bb.getPieces();

        genKnightQuiets(side, collector, bb, empty);
        genKnightAttacks(side, collector, bb, opponentFigsMask);

    }

    public static void generateKingMoves(BoardRepresentation board, int side, MoveListCollector collector) {
        BitChessBoard bb = board.getBoard();

        long opponentFigsMask = bb.getColorMask(Color.invert(side));
        long empty = ~bb.getPieces();

        genKingQuiets(side, collector, bb, empty);
        generateCastlingMoves(board, board.getBoardCastlings(), side, collector);
        genKingAttacks(side, collector, bb, opponentFigsMask);
    }
}
