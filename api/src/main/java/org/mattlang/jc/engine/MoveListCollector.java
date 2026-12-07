package org.mattlang.jc.engine;

import org.mattlang.jc.moves.CastlingMove;

public interface MoveListCollector {

    void addMove(int move);

    void genMove(byte figureType, int from, int to, byte capturedFigure);

    void genQuietMoves(byte figureType, int from, long quietTargets);

    void genPawnMove(int from, int to, byte capturedFigure);

    void genPawnQuiets(long targets, int fromOffset);

    void genEnPassant(int from, int to);

    void addCastlingMove(CastlingMove castlingMove);
}