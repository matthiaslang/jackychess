package org.mattlang.jc.perft;

import org.mattlang.jc.board.Move;

/**
 * Common interface for perft move iterators.
 * Both MoveBoardIterator and StagedMoveIterationPreparer implement this.
 */
public interface PerftIterator extends Move, AutoCloseable {

    @Override
    void close();

    boolean doNextValidMove();
}
