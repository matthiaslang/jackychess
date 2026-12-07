package org.mattlang.jc.moves;

import org.mattlang.jc.board.BoardRepresentation;
import org.mattlang.jc.board.Color;
import org.mattlang.jc.engine.MoveList;
import org.mattlang.jc.engine.search.SearchThreadContext;
import org.mattlang.jc.engine.sorting.MovePicker;
import org.mattlang.jc.engine.sorting.OrderCalculator;
import org.mattlang.jc.movegenerator.GenMode;
import org.mattlang.jc.movegenerator.PseudoLegalMoveGenerator;

/**
 * Old Variant to encapsulates all preparation for move iteration in one stage.
 * Is obsolete due to the new staged move generation.
 */
public class RegularMoveIterationPreparer {

    private MoveList moveList = new MoveList();

    private PseudoLegalMoveGenerator generator = new PseudoLegalMoveGenerator();

    private MovePicker movePicker = new MovePicker();

    private MoveBoardIterator moveBoardIterator = new MoveBoardIterator();

    private OrderCalculator orderCalculator;
    private BoardRepresentation board;

    public void prepare(SearchThreadContext stc, GenMode mode, BoardRepresentation board, Color color,
                        int ply, int hashMove, int parentMove) {
        moveList.reset(color.ordinal());
        this.board = board;
        orderCalculator = stc.getOrderCalculator(); // maybe refactor this..

        generator.generate(mode, board, color.ordinal(), moveList);
        orderCalculator.prepareOrder(color.ordinal(), hashMove, parentMove, ply, board, 0);
        movePicker.reset();

        DualMovePicker dualMovePicker = new DualMovePicker();
        dualMovePicker.reset();
        orderCalculator.scoreMoves(moveList, dualMovePicker);

        while (dualMovePicker.hasNextGood()) {
            int move = dualMovePicker.nextGood();
            int order = dualMovePicker.getCurrentOrder();
            movePicker.addMoveWithOrder(move, order);
        }
        while (dualMovePicker.hasNextBad()) {
            int move = dualMovePicker.nextBad();
            int order = dualMovePicker.getCurrentOrder();
            movePicker.addMoveWithOrder(move, order);
        }

    }

    public MoveBoardIterator iterateMoves() {
        moveBoardIterator.init(movePicker, board);
        return moveBoardIterator;
    }
}
