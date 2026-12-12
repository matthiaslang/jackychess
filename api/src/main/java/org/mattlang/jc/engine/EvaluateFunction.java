package org.mattlang.jc.engine;

import org.mattlang.jc.board.BoardRepresentation;
import org.mattlang.jc.board.Move;
import org.mattlang.jc.engine.search.SearchThreadContextCache;

public interface EvaluateFunction {

    int eval(BoardRepresentation currBoard, int who2Move, int alpha, int beta);

    // Fallback-Überladung für Tests, Tuning oder Static-Eval-Aufrufe ohne Fenster:
    default int eval(BoardRepresentation currBoard, int who2Move) {
        return eval(currBoard, who2Move, -1_000_000_000, 1_000_000_000);
    }

    /**
     * Enables the evaluation function to keep a cache on thread level for their usage.
     * The evaluation function gets called once it is created with this method and
     * is then able to either create or reuse its own cache structure.
     * Its up to the evaluation function to make use of this.
     *
     * @param cache
     */
    void associateThreadCache(SearchThreadContextCache cache);

    TuningCache getTuningCache();

    default void init(BoardRepresentation currBoard) {

    }


    default void undoMove(BoardRepresentation board, int move) {
    }

    default void doMove(BoardRepresentation board, int move) {
    }
}
