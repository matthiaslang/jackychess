package org.mattlang.jc.board.bitboard;

import lombok.Getter;
import org.mattlang.jc.BuildConstants;
import org.mattlang.jc.board.*;
import org.mattlang.jc.material.Material;
import org.mattlang.jc.moves.CastlingMove;
import org.mattlang.jc.moves.MoveImpl;
import org.mattlang.jc.uci.FenParser;
import org.mattlang.jc.zobrist.Zobrist;

import java.util.Objects;

import static org.mattlang.jc.board.CastlingType.*;
import static org.mattlang.jc.board.Color.*;
import static org.mattlang.jc.board.FigureConstants.*;

public final class BitBoard implements BoardRepresentation {

    public static final String FEN_START_POSITION = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR";

    public static final int NO_EN_PASSANT_OPTION = -1;
    public static final int MAXMOVES = 1024;
    public static final int MAXMOVES_MASK = MAXMOVES - 1;

    @Getter
    private final BitChessBoard board;

    private final CastlingRights castlingRights;

    private long zobristHash = 0L;

    /**
     * Zobrist hash based on only pawns and the kings for caching of pawn and king related evaluations.
     */
    private long pawnKingZobristHash = 0L;

    private final Material material = new Material();

    @Getter
    private Color siteToMove;

    private final int[] historyEp = new int[MAXMOVES];
    private final int[] historyMaterial = new int[MAXMOVES];
    private final long[] historyZobrist = new long[MAXMOVES];
    private final long[] historyPawnKingZobrist = new long[MAXMOVES];
    private final byte[] historyCastling = new byte[MAXMOVES];

    private int moveCounter = 0;
    /**
     * the target pos of the en passant move that could be taken as next move on the board.
     * -1 if no en passant is possible.
     */
    private int enPassantMoveTargetPos = NO_EN_PASSANT_OPTION;

    private final BoardCastlings boardCastlings = new BoardCastlings(this);
    private boolean chess960 = false;

    public BitBoard() {
        board = new BitChessBoard();
        castlingRights = new CastlingRights();
        for (int i = 0; i < 64; i++) {
            board.set(i, FT_EMPTY);
        }
        siteToMove = WHITE;
        chess960 = false;
    }

    public BitBoard(BitChessBoard board, CastlingRights castlingRights, int enPassantMoveTargetPos, Color siteToMove) {
        this.board = board.copy();
        this.castlingRights = castlingRights.copy();
        this.enPassantMoveTargetPos = enPassantMoveTargetPos;
        this.siteToMove = siteToMove;
    }

    @Override
    public void setStartPosition() {
        setPosition(FEN_START_POSITION);
    }

    @Override
    public void setPosition(String fenPosition) {
        board.setFenPositionString(fenPosition);
        moveCounter = 0;
        siteToMove = WHITE;
        castlingRights.setAllCasltingRights();
        zobristHash = Zobrist.hash(this);
        pawnKingZobristHash = Zobrist.hashPawnsAndKings(this);
        material.init(this);
    }

    @Override
    public GameState setFenPosition(String fen) {
        return FenParser.setPosition(fen, this);
    }

    private void set(int pos, byte figureCode) {
        byte oldFigure = board.set(pos, figureCode);
        if (oldFigure != FigureConstants.FT_EMPTY) {
            hashRemoveFig(pos, oldFigure);
        }
        if (figureCode != FigureConstants.FT_EMPTY) {
            hashAddFig(pos, figureCode);
        }
    }

    private void hashAddFig(int pos, byte figureCode) {
        zobristHash = Zobrist.updateFig(zobristHash, pos, figureCode);
        material.add(figureCode);
        if (Zobrist.isKingOrPawn(figureCode)) {
            pawnKingZobristHash = Zobrist.updateFig(pawnKingZobristHash, pos, figureCode);
        }
    }

    private void hashRemoveFig(int pos, byte oldFigure) {
        zobristHash = Zobrist.updateFig(zobristHash, pos, oldFigure);
        material.subtract(oldFigure);
        if (Zobrist.isKingOrPawn(oldFigure)) {
            pawnKingZobristHash = Zobrist.updateFig(pawnKingZobristHash, pos, oldFigure);
        }
    }

    /**
     * Optimized set(..) variant when we want to clear a field (from the effect identical to set(pos,
     * FigureConstants.FT_EMPTY).
     *
     * @param pos
     */
    private byte setEmpty(int pos) {
        byte oldFigure = board.setEmpty(pos);
        // remove from piece list, if this is a "override/capture" of this field:
        if (oldFigure != FigureConstants.FT_EMPTY) {
            hashRemoveFig(pos, oldFigure);
        }
        return oldFigure;
    }

    /**
     * An optimized variant of set(..) when we know definitively that the field we set the figure on is empty.
     *
     * @param pos
     * @param figureCode
     */
    private void setOnEmptyField(int pos, byte figureCode) {
        board.setOnEmptyField(pos, figureCode);
        // add this piece to piece list:
        if (figureCode != FigureConstants.FT_EMPTY) {
            hashAddFig(pos, figureCode);
        }
    }

    /**
     * Sets position based on coordinate system (0,0 is the left lower corner, the white left corner)
     *
     * @param row
     * @param col
     * @param figureChar
     */
    @Override
    public void setPos(int row, int col, char figureChar) {
        set((7 - row) * 8 + col, Figure.convertFigureChar(figureChar));
    }

    @Override
    public void setPos(int index, Figure figure) {
        set(index, figure.figureCode);
    }

    /**
     * Gets position based on coordinate system (0,0 is the left lower corner, the white left corner)
     *
     * @param row
     * @param col
     * @return
     */
    @Override
    public char getPos(int row, int col) {
        return Figure.toFigureChar(board.get((7 - row) * 8 + col));
    }

    @Override
    public Figure getFigurePos(int row, int col) {
        return Figure.getFigureByCode(board.get((7 - row) * 8 + col));
    }

    @Override
    public void clearPosition() {
        board.clearPosition();
        moveCounter = 0;
    }

    @Override
    public String toUniCodeStr() {
        return BoardPrinter.toUniCodeStr(this);
    }

    @Override
    public void println() {
        System.out.println(toUniCodeStr());
    }

    /**
     * Simple move of one figure from one field to another.
     *
     * @param from
     * @param to
     */
    private void move(byte figType, int from, int to, byte capturedFigure) {

        byte figCode = board.get(from);
        boolean isWhiteFigure = (figCode & BLACK.code) == 0;

        // remove castling rights when rooks or kings are moved:
        if (castlingRights.hasAnyCastlings()) {
            if (figType == FT_KING) {
                if (isWhiteFigure) {
                    removeWhiteCastlingRights();
                } else {
                    removeBlackCastlingRights();
                }
            } else if (figType == FT_ROOK) {
                if (isWhiteFigure) {
                    whiteRookCastlingCheck(from);
                } else {
                    blackRookCastlingCheck(from);
                }
            }
            // if a rook gets captured, we may need to update the castling rights of the opponent:
            if (capturedFigure == Figure.W_Rook.figureCode) {
                whiteRookCastlingCheck(to);
            } else if (capturedFigure == Figure.B_Rook.figureCode) {
                blackRookCastlingCheck(to);
            }
        }

        board.move(from, to, figType, isWhiteFigure ? nWhite : nBlack, capturedFigure);

        zobristMoveUpdate(figType, from, to, figCode, capturedFigure);

        resetEnPassant();

        // check double pawn move. here we need to mark an possible en passant follow up move:
        // be careful: we must not set the en passant option by undoing a double pawn move:
        if (figType == FT_PAWN && Math.abs(to - from) == 16) {
            setEnPassantOption((from + to) / 2);
        }
    }

    private void whiteRookCastlingCheck(int pos) {
        if (pos == boardCastlings.getCastlingWhiteLong().getRookFrom()) {
            zobristHash = Zobrist.updateCastling(zobristHash, getCastlingRights());
            castlingRights.removeRight(WHITE_LONG);
            zobristHash = Zobrist.updateCastling(zobristHash, getCastlingRights());
        } else if (pos == boardCastlings.getCastlingWhiteShort().getRookFrom()) {
            zobristHash = Zobrist.updateCastling(zobristHash, getCastlingRights());
            castlingRights.removeRight(WHITE_SHORT);
            zobristHash = Zobrist.updateCastling(zobristHash, getCastlingRights());
        }
    }

    private void blackRookCastlingCheck(int pos) {
        if (pos == boardCastlings.getCastlingBlackLong().getRookFrom()) {
            zobristHash = Zobrist.updateCastling(zobristHash, getCastlingRights());
            castlingRights.removeRight(BLACK_LONG);
            zobristHash = Zobrist.updateCastling(zobristHash, getCastlingRights());
        } else if (pos == boardCastlings.getCastlingBlackShort().getRookFrom()) {
            zobristHash = Zobrist.updateCastling(zobristHash, getCastlingRights());
            castlingRights.removeRight(BLACK_SHORT);
            zobristHash = Zobrist.updateCastling(zobristHash, getCastlingRights());
        }
    }

    private void zobristMoveUpdate(byte figType, int from, int to, byte figCode, byte capturedFigure) {
        zobristHash = Zobrist.updateFig(zobristHash, from, figCode);
        zobristHash = Zobrist.updateFig(zobristHash, to, figCode);
        if (capturedFigure != 0) {
            hashRemoveFig(to, capturedFigure);
        }
        if (figType == FT_PAWN || figType == FT_KING) {
            pawnKingZobristHash = Zobrist.updateFig(pawnKingZobristHash, from, figCode);
            pawnKingZobristHash = Zobrist.updateFig(pawnKingZobristHash, to, figCode);
        }
    }

    private void removeWhiteCastlingRights() {
        zobristHash = Zobrist.updateCastling(zobristHash, getCastlingRights());
        castlingRights.removeRight(WHITE_SHORT);
        castlingRights.removeRight(WHITE_LONG);
        zobristHash = Zobrist.updateCastling(zobristHash, getCastlingRights());
    }

    private void removeBlackCastlingRights() {
        zobristHash = Zobrist.updateCastling(zobristHash, getCastlingRights());
        castlingRights.removeRight(BLACK_SHORT);
        castlingRights.removeRight(BLACK_LONG);
        zobristHash = Zobrist.updateCastling(zobristHash, getCastlingRights());
    }

    @Override
    public void switchSiteToMove() {
        siteToMove = siteToMove.invert();
        zobristHash = Zobrist.colorFlip(zobristHash);
        //        pawnZobristHash = Zobrist.colorFlip(pawnZobristHash);
    }

    @Override
    public Figure getFigure(int i) {
        return Figure.getFigureByCode(board.get(i));
    }

    @Override
    public final byte getFigureCode(int i) {
        return board.get(i);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o == null || getClass() != o.getClass())
            return false;
        BitBoard bitBoard = (BitBoard) o;
        return enPassantMoveTargetPos == bitBoard.enPassantMoveTargetPos && board.equals(bitBoard.board)
                && castlingRights.equals(bitBoard.castlingRights) && siteToMove == bitBoard.siteToMove;
    }

    @Override
    public int hashCode() {
        return Objects.hash(board, castlingRights, siteToMove, enPassantMoveTargetPos);
    }

    @Override
    public BitBoard copy() {
        BitBoard copied = new BitBoard(board, castlingRights, enPassantMoveTargetPos, siteToMove);
        copied.zobristHash = Zobrist.hash(copied);
        copied.pawnKingZobristHash = Zobrist.hashPawnsAndKings(copied);
        copied.material.init(copied);
        System.arraycopy(historyCastling, 0, copied.historyCastling, 0, historyCastling.length);
        System.arraycopy(historyZobrist, 0, copied.historyZobrist, 0, historyZobrist.length);
        System.arraycopy(historyEp, 0, copied.historyEp, 0, historyEp.length);
        copied.boardCastlings.initFrom(boardCastlings);
        copied.moveCounter = moveCounter;
        copied.chess960 = chess960;
        return copied;
    }

    @Override
    public int getKingPos(int color) {
        long kingBB = board.getPieceSet(FT_KING, color);
        return Long.numberOfTrailingZeros(kingBB);
    }

    @Override
    public boolean isEnPassantCapturePossible(int n) {
        return enPassantMoveTargetPos == n;
    }

    @Override
    public int getEnPassantCapturePos() {
        return calcEnPassantCaptureFromEnPassantOption();
    }

    @Override
    public int getEnPassantMoveTargetPos() {
        return enPassantMoveTargetPos;
    }

    @Override
    public void setEnPassantOption(int enPassantOption) {
        zobristHash = Zobrist.updateEnPassant(zobristHash, enPassantMoveTargetPos);
        //        pawnZobristHash = Zobrist.updateEnPassant(pawnZobristHash, enPassantMoveTargetPos);
        this.enPassantMoveTargetPos = enPassantOption;

        zobristHash = Zobrist.updateEnPassant(zobristHash, enPassantMoveTargetPos);
        //        pawnZobristHash = Zobrist.updateEnPassant(pawnZobristHash, enPassantMoveTargetPos);
    }

    private int calcEnPassantCaptureFromEnPassantOption() {
        if (enPassantMoveTargetPos >= 16 && enPassantMoveTargetPos <= 23) {
            return enPassantMoveTargetPos + 8;
        } else {
            return enPassantMoveTargetPos - 8;
        }
    }

    private void resetEnPassant() {
        zobristHash = Zobrist.updateEnPassant(zobristHash, enPassantMoveTargetPos);
        //        pawnZobristHash = Zobrist.updateEnPassant(pawnZobristHash, enPassantMoveTargetPos);
        enPassantMoveTargetPos = NO_EN_PASSANT_OPTION;
        zobristHash = Zobrist.updateEnPassant(zobristHash, enPassantMoveTargetPos);
        //        pawnZobristHash = Zobrist.updateEnPassant(pawnZobristHash, enPassantMoveTargetPos);
    }

    @Override
    public boolean isCastlingAllowed(CastlingType castlingType) {
        return castlingRights.isAllowed(castlingType);
    }

    @Override
    public void setCastlingAllowed(CastlingType castlingType, CastlingMove castlingMove) {
        zobristHash = Zobrist.updateCastling(zobristHash, getCastlingRights());
        castlingRights.setAllowed(castlingType);
        zobristHash = Zobrist.updateCastling(zobristHash, getCastlingRights());

        boardCastlings.setCastlingMove(castlingType, castlingMove);
    }

    @Override
    public byte getCastlingRights() {
        return castlingRights.getRights();
    }

    @Override
    public long getZobristHash() {
        return zobristHash;
    }

    @Override
    public long getPawnKingZobristHash() {
        return pawnKingZobristHash;
    }

    @Override
    public void domove(Move move) {
        doMove(move.getMoveInt());
    }

    @Override
    public void doMove(int imove) {
        if (BuildConstants.ASSERTIONS) {
            board.doAssertions();
        }

        pushHistory();

        switch (MoveImpl.getBasicType(imove)) {
            case MoveImpl.NORMAL_MOVE:
                move(MoveImpl.getFigureType(imove), MoveImpl.getFromIndex(imove), MoveImpl.getToIndex(imove), MoveImpl.getCapturedFigure(imove));
                break;
            case MoveImpl.CASTLING_MOVE:
                /**
                 * do a castling move by unsetting the rook and the king, and then setting the rook/king again.
                 * We do this instead direkt moving, since this would not work in case of fisher random in all cases, e.g. when
                 * just changing rook & king or when e.g. the king does not even move.
                 */
                CastlingMove castlingMove = getCastlingMove(imove);
                boolean isWhite = (siteToMove == WHITE);

                byte rookCode = setEmpty(castlingMove.getRookFrom());
                byte kingCode = setEmpty(castlingMove.getKingFrom());
                setOnEmptyField(castlingMove.getRookTo(), rookCode);
                setOnEmptyField(castlingMove.getKingTo(), kingCode);

                if (isWhite) {
                    removeWhiteCastlingRights();
                } else {
                    removeBlackCastlingRights();
                }
                resetEnPassant();
                break;
            case MoveImpl.ENPASSANT_MOVE:
                move(MoveImpl.getFigureType(imove), MoveImpl.getFromIndex(imove), MoveImpl.getToIndex(imove), (byte) 0);
                setEmpty(getEnPassantCapturePos(imove));
                break;
            case MoveImpl.PROMOTION_MOVE:
                int fromIndex = MoveImpl.getFromIndex(imove);
                int toIndex = MoveImpl.getToIndex(imove);
                byte capturedFigure = MoveImpl.getCapturedFigure(imove);

                // 1. Falls ein gegnerischer Turm auf seinem Startfeld geschlagen wird, Rochaderechte anpassen
                if (castlingRights.hasAnyCastlings()) {
                    if (capturedFigure == Figure.W_Rook.figureCode) {
                        whiteRookCastlingCheck(toIndex);
                    } else if (capturedFigure == Figure.B_Rook.figureCode) {
                        blackRookCastlingCheck(toIndex);
                    }
                }

                // 2. Bauern vom Startfeld entfernen & umgewandelte Figur direkt aufs Zielfeld setzen
                // (aktualisiert Bitboards, Mailbox, Zobrist-Hash und Material in einem Rutsch)
                setEmpty(fromIndex);
                set(toIndex, MoveImpl.getPromotedFigureByte(imove));

                resetEnPassant();
                break;

        }

        switchSiteToMove();

        if (BuildConstants.ASSERTIONS) {
            board.doAssertions();
        }
    }

    @Override
    public void undo(Move move) {
        undoMove(move.getMoveInt());

    }

    @Override
    public void undoMove(int imove) {

        if (BuildConstants.ASSERTIONS) {
            board.doAssertions();
        }

        byte capturedFigure = MoveImpl.getCapturedFigure(imove);
        int fromIndex = MoveImpl.getFromIndex(imove);
        int toIndex = MoveImpl.getToIndex(imove);
        boolean isWhiteFigure = (board.get(toIndex) & BLACK.code) == 0;

        byte figureType = MoveImpl.getFigureType(imove);

        switch (MoveImpl.getBasicType(imove)) {
            case MoveImpl.NORMAL_MOVE:
                board.move(toIndex, fromIndex, figureType, isWhiteFigure ? nWhite : nBlack);
                if (capturedFigure != 0) {
                    board.setOnEmptyField(toIndex, capturedFigure);
                }
                break;
            case MoveImpl.ENPASSANT_MOVE:
                board.move(toIndex, fromIndex, figureType, isWhiteFigure ? nWhite : nBlack);

                // set the special en passant capture pos which we need to reset with the captured figure
                board.setOnEmptyField(getEnPassantCapturePos(imove), capturedFigure);
                break;
            case MoveImpl.PROMOTION_MOVE:
                // 1. Zielfeld zurücksetzen: entweder geschlagene Figur wiederherstellen oder leeren
                if (capturedFigure != 0) {
                    board.set(toIndex, capturedFigure);
                } else {
                    board.setEmpty(toIndex);
                }

                // 2. Bauern auf das Ausgangsfeld zurücksetzen (ist garantiert leer)
                byte pawn = isWhiteFigure ? Figure.W_Pawn.figureCode : Figure.B_Pawn.figureCode;
                board.setOnEmptyField(fromIndex, pawn);
                break;

            case MoveImpl.CASTLING_MOVE:
                CastlingMove castlingMove = getCastlingMove(imove);

                /**
                 * unset and set the figures to work properly in fischerandom when e.g king/rook switch or king is on identical position after castling
                 */
                byte rook = board.setEmpty(castlingMove.getRookTo());
                byte king = board.setEmpty(castlingMove.getKingTo());

                board.setOnEmptyField(castlingMove.getRookFrom(), rook);
                board.setOnEmptyField(castlingMove.getKingFrom(), king);
                break;
        }

        siteToMove = siteToMove.invert();

        popHistory();

        if (BuildConstants.ASSERTIONS) {
            board.doAssertions();
        }
    }

    private void popHistory() {
        moveCounter--;
        final int idx = moveCounter & MAXMOVES_MASK; // eliminiert alle 5 Bounds Checks!
        castlingRights.setRights(historyCastling[idx]);
        enPassantMoveTargetPos = historyEp[idx];
        zobristHash = historyZobrist[idx];
        pawnKingZobristHash = historyPawnKingZobrist[idx];
        material.setMaterial(historyMaterial[idx]);
    }

    @Override
    public void undoNullMove() {
        siteToMove = siteToMove.invert();
        popHistory();
    }

    @Override
    public void doNullMove() {
        pushHistory();
        switchSiteToMove();

        // reset ep option, otherwise the same side would use its own ep option for an ep move..
        int enPassantBeforeNullMove = getEnPassantMoveTargetPos();
        if (enPassantBeforeNullMove != BitBoard.NO_EN_PASSANT_OPTION) {
            setEnPassantOption(BitBoard.NO_EN_PASSANT_OPTION);
        }
    }

    private void pushHistory() {
        final int idx = moveCounter & MAXMOVES_MASK; // eliminiert alle 5 Bounds Checks!
        historyCastling[idx] = castlingRights.getRights();
        historyEp[idx] = enPassantMoveTargetPos;
        historyMaterial[idx] = material.getMaterial();
        historyZobrist[idx] = zobristHash;
        historyPawnKingZobrist[idx] = pawnKingZobristHash;
        moveCounter++;
    }

    @Override
    public boolean isRepetition() {
        // if we would have infos about the latest move, we could also use this condition first:
        //        if (!MoveUtil.isQuiet(move) || figure == PAWN) {
        //            return false;
        //        }
        final int moveCountMin = Math.max(0, moveCounter - 50);
        for (int i = moveCounter - 2; i >= moveCountMin; i -= 2) {
            if (zobristHash == historyZobrist[i]) {
                return true;
            }
        }
        return false;

    }

    @Override
    public boolean isvalidmove(int color, int aMove) {

        int from = MoveImpl.getFromIndex(aMove);

        if (color != board.getColorOfPos(from)) {
            return false;
        }

        byte figureType = MoveImpl.getFigureType(aMove);
        if (!board.isFigureType(from, figureType)) {
            return false;
        }

        int to = MoveImpl.getToIndex(aMove);

        if (MoveImpl.isEnPassant(aMove)) {
            if (to != enPassantMoveTargetPos) {
                return false;
            }
        } else if (MoveImpl.isCastling(aMove)) {
            if (!boardCastlings.getCastlingMove(MoveImpl.getType(aMove)).getDef().check(this)) {
                return false;
            }
        } else {
            // regular moves:

            if (MoveImpl.isCapture(aMove)) {
                if (board.get(to) != MoveImpl.getCapturedFigure(aMove)) {
                    return false;
                }
            } else {
                if (!board.isEmpty(to)) {
                    return false;
                }
            }
            long allPieces = board.getPieces();
            if (figureType == FT_BISHOP
                    || figureType == FT_ROOK
                    || figureType == FT_QUEEN) {
                if ((BB.IN_BETWEEN[from][to] & allPieces) != 0) {
                    return false;
                }
            } else if (figureType == FT_PAWN) {
                if (color == nWhite) {
                    if (from > to) {
                        return false;
                    }
                    // 2-move
                    if (to - from == 16 && (allPieces & (1L << (from + 8))) != 0) {
                        return false;
                    }
                } else {
                    if (from < to) {
                        return false;
                    }
                    // 2-move
                    if (from - to == 16 && (allPieces & (1L << (from - 8))) != 0) {
                        return false;
                    }
                }
            }
        }

        // todo validate promotions...eps further?

        return true;
    }

    @Override
    public Material getMaterial() {
        return material;
    }

    @Override
    public boolean isDrawByMaterial() {
        return material.isDrawByMaterial();
    }

    public void doAssertLogs() {
        try {
            board.doAssertions();
        } catch (AssertionError e) {
            println();
            e.printStackTrace();
        }
    }

    @Override
    public BoardCastlings getBoardCastlings() {
        return boardCastlings;
    }

    @Override
    public void clearCastlingRights() {
        zobristHash = Zobrist.updateCastling(zobristHash, getCastlingRights());
        castlingRights.clearCastlingRights();
        zobristHash = Zobrist.updateCastling(zobristHash, getCastlingRights());
    }

    @Override
    public boolean isChess960() {
        return chess960;
    }

    @Override
    public void setChess960(boolean chess960) {
        this.chess960 = chess960;
    }

    private CastlingMove getCastlingMove(Move move) {
        return boardCastlings.getCastlingMove(move.getType());
    }

    private CastlingMove getCastlingMove(int move) {
        return boardCastlings.getCastlingMove(MoveImpl.getType(move));
    }

    /**
     * For an en passant move this returns the position of the captured pawn.
     *
     * @param move
     * @return
     */
    private int getEnPassantCapturePos(Move move) {
        if (move.getFromIndex() < move.getToIndex()) {
            // white en passant:
            return move.getToIndex() - 8;
        } else {
            return move.getToIndex() + 8;
        }
    }

    private int getEnPassantCapturePos(int move) {
        if (MoveImpl.getFromIndex(move) < MoveImpl.getToIndex(move)) {
            // white en passant:
            return MoveImpl.getToIndex(move) - 8;
        } else {
            return MoveImpl.getToIndex(move) + 8;
        }
    }
}
