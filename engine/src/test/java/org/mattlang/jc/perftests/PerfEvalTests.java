package org.mattlang.jc.perftests;

import static org.mattlang.jc.perftests.PerfTests.DEFAULT_SUPPLIER;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mattlang.jc.board.BoardRepresentation;
import org.mattlang.jc.board.Color;
import org.mattlang.jc.board.bitboard.BitBoard;
import org.mattlang.jc.engine.EvaluateFunction;
import org.mattlang.jc.engine.MoveCursor;
import org.mattlang.jc.engine.search.SearchThreadContexts;
import org.mattlang.jc.perft.Perft;
import org.mattlang.jc.perft.PerftConsumer;

/**
 * PerfTests to evaluate each position. Used to measure eval optimizations.
 * Ignored in pipelines, since it is only for local testing.
 */
@Tag("SlowTests")
@Disabled
public class PerfEvalTests {

    private final EvaluateFunction evaluation = SearchThreadContexts.CONTEXTS.getContext(0).getEvaluate();

    private boolean debug = false;
    private PerftConsumer perftEvaluator = new PerftConsumer() {

        @Override
        public void accept(BoardRepresentation board, Color color, int depth, MoveCursor cursor) {
            evaluation.eval(board, color.ordinal());
        }

        @Override
        public void init(BoardRepresentation board) {
            evaluation.init(board);
        }
    };

    @Test
    public void initialPositionPerformanceLegalMoves() {
        BoardRepresentation board = new BitBoard();
        board.setStartPosition();

        Perft perft = new Perft(DEFAULT_SUPPLIER);
        perft.setVisitor(perftEvaluator);

        perft.perftInitialPosition();

    }

    @Test
    public void position2() {
        Perft perft = new Perft(DEFAULT_SUPPLIER);
        perft.setVisitor(perftEvaluator);

        perft.position2();

    }

    @Test
    public void position3() {
        Perft perft = new Perft(DEFAULT_SUPPLIER);
        perft.setVisitor(perftEvaluator);

        perft.position3();
    }

    @Test
    public void position4() {
        Perft perft = new Perft(DEFAULT_SUPPLIER);
        perft.setVisitor(perftEvaluator);

        perft.position4();
    }

}
