package org.mattlang.jc.engine.sorting;

import lombok.Getter;
import org.mattlang.jc.ConfigValues;
import org.mattlang.jc.UciConfigParam;
import org.mattlang.jc.board.BoardRepresentation;
import org.mattlang.jc.engine.MoveList;
import org.mattlang.jc.engine.search.*;
import org.mattlang.jc.engine.see.SEE;
import org.mattlang.jc.moves.DualMovePicker;
import org.mattlang.jc.moves.EngineMoveList;
import org.mattlang.jc.moves.MoveImpl;

import static java.util.Objects.requireNonNull;
import static org.mattlang.jc.board.FigureConstants.MASK_OUT_COLOR;

@Getter
public final class OrderCalculator {

    public static final int O01 = 1 << 30;
    public static final int O02 = 1 << 29;
    public static final int O03 = 1 << 28;
    public static final int O04 = 1 << 27;
    public static final int O05 = 1 << 26;
    public static final int O06 = 1 << 25;
    public static final int O07 = 1 << 24;
    public static final int O08 = 1 << 23;


    public static final int HASHMOVE_SCORE = O01;
    public static final int GOOD_CAPTURES_SCORE = O02;
    public static final int QUEEN_PROMOTION_SCORE = O03;

    public static final int KILLER_SCORE = O04;

    public static final int COUNTER_MOVE_SCORE = O05;

    public static final int HISTORY_SCORE = O06;

    public static final int RELEVANT_MOVE_MASK = HASHMOVE_SCORE | GOOD_CAPTURES_SCORE
            | QUEEN_PROMOTION_SCORE
            | KILLER_SCORE | COUNTER_MOVE_SCORE | HISTORY_SCORE;

    // test: bad captures before normal quiets
    public static final int BAD_CAPTURES_SCORE = O07;
    public static final int QUIET = O08;

    final private HistoryHeuristic historyHeuristic;
    final private KillerMoves killerMoves;
    final private CounterMoveHeuristic counterMoveHeuristic;
    private final CaptureHeuristic captureHeuristic;
    private final ContinuationHistoryHeuristic continuationHistoryHeuristic;

    private int color;

    private int ply;

    private int hashMove;
    private int parentMove;

    private BoardRepresentation board;

    private int captureMargin = 0;

    @UciConfigParam
    private static int heurLimit = 1000000;
    @UciConfigParam
    private static int contLimit = 1000000;
    @UciConfigParam
    private static int quietScoreLimit = -1000000;
    @UciConfigParam
    private static int heuristicAugment = 1;

    static {
        ConfigValues.getConfigValues().registerConfigurableClass(OrderCalculator.class);
    }

    public OrderCalculator(SearchThreadContext stc) {
        this.historyHeuristic = requireNonNull(stc.getHistoryHeuristic());
        this.captureHeuristic = requireNonNull(stc.getCaptureHeuristic());
        this.continuationHistoryHeuristic = requireNonNull(stc.getContinuationHistoryHeuristic());
        this.killerMoves = requireNonNull(stc.getKillerMoves());
        this.counterMoveHeuristic = requireNonNull(stc.getCounterMoveHeuristic());
    }

    public void prepareOrder(int color, final int hashMove, int parentMove, final int ply,
                             BoardRepresentation board, int captureMargin) {

        this.hashMove = hashMove;
        this.parentMove = parentMove;

        this.ply = ply;
        this.color = color;
        this.board = board;
        this.captureMargin = captureMargin;
    }


    /**
     * Calc sort order:
     * <p>
     * best: pv
     * <p>
     * then good captures
     * <p>
     * then killer moves
     * <p>
     * then history heuristic
     * <p>
     * then bad captures
     *
     * @return
     */
    private void calcOrder(int moveInt, DualMovePicker picker) {
        if (hashMove == moveInt) {
            picker.addGood(moveInt, HASHMOVE_SCORE);
        } else if (MoveImpl.isCapture(moveInt)) {
            calcOrderForCaptures(moveInt, picker);
        } else if (killerMoves.isKiller(moveInt, ply)) {
            picker.addGood(moveInt, KILLER_SCORE);
        } else if (MoveImpl.isQueenPromotion(moveInt)) {
            picker.addGood(moveInt, QUEEN_PROMOTION_SCORE);
        } else if (MoveImpl.isPromotion(moveInt)) {
            int score = MvvLva.calcMMVLVAShort(moveInt);
            score += BAD_CAPTURES_SCORE;
            picker.addBad(moveInt, score);
        } else if (getCounterMove() == moveInt) {
            picker.addGood(moveInt, COUNTER_MOVE_SCORE);
        } else {
            calcOrderForQuiets(moveInt, picker);
        }
    }

    private void calcOrderForQuiets(int m, DualMovePicker picker) {
        if (MoveImpl.isQueenPromotion(m)) {
            picker.addGood(m, QUEEN_PROMOTION_SCORE);
        } else if (MoveImpl.isPromotion(m)) {
            int score = MvvLva.calcMMVLVAShort(m);
            score += BAD_CAPTURES_SCORE;
            picker.addBad(m, score);
        } else {

            int score = 0;
            // history heuristic
            int heuristic = heuristicAugment * historyHeuristic.calcValue(m, color);
            int contHist = continuationHistoryHeuristic.calcValue(parentMove, m, color);
            score += heuristic;
            score += contHist;

            if ((heuristic != 0 || contHist != 0 || score != 0)
                    && (heuristic > heurLimit || contHist > contLimit || score > quietScoreLimit)) {
                picker.addGood(m, score + HISTORY_SCORE);

            } else {
                picker.addBad(m, MoveImpl.getFigureType(m) + QUIET);
            }
        }
    }

    private static int[] MVVAUGMENT = {0, 100, 320, 330, 500, 900, 0};

    private void calcOrderForCaptures(int m, DualMovePicker picker) {
        if (MoveImpl.isQueenPromotion(m)) {
            picker.addGood(m, QUEEN_PROMOTION_SCORE);
        } else if (MoveImpl.isCapture(m)) {
            int score = MvvLva.calcMMVLVAShort(m);

            int heuristic = captureHeuristic.calcValue(m, color);

            score += heuristic / 4;

            int captFigType = MoveImpl.getCapturedFigure(m) & MASK_OUT_COLOR;
            score += MVVAUGMENT[captFigType];

            boolean goodSee = SEE.see_ge(board, m, captureMargin);
            if (goodSee) {
                picker.addGood(m, score + GOOD_CAPTURES_SCORE);
            } else {
                picker.addBad(m, score + BAD_CAPTURES_SCORE);
            }
        } else if (MoveImpl.isPromotion(m)) {
            int score = MvvLva.calcMMVLVAShort(m);
            picker.addBad(m, score + BAD_CAPTURES_SCORE);
        } else {
            throw new IllegalStateException("no capture!");
        }
    }


    /**
     * scores all moves in the movelist  with usage of a order calculator.
     * The ordercalculator can produce a order number for each move which is then used as search criteria.
     * with the lowest order for the best moves.
     *
     * @param moveList
     */
    public void scoreMoves(MoveList moveList, DualMovePicker picker) {
        final int[] moves = moveList.moves;
        final int count = moveList.size();
        if (count < 0 || count > moves.length) {
            throw new IndexOutOfBoundsException();
        }
        for (int i = 0; i < count; i++) {
            int moveInt = moves[i]; // JIT eliminiert den Bounds Check
            calcOrder(moveInt, picker);
        }
    }

    /**
     * Scores capture moves and returns the number of "good" captures.
     *
     * @param moveList
     * @return
     */
    public void scoreCaptureMoves(EngineMoveList moveList, DualMovePicker picker) {
        final int[] moves = moveList.moveList.moves; // oder moveList.getMovesArray()
        final int start = 0;
        final int end = moveList.moveList.size();
        if (start < 0 || end > moves.length) {
            throw new IndexOutOfBoundsException();
        }
        for (int i = start; i < end; i++) {
            int moveInt = moves[i]; // JIT eliminiert den Bounds Check!
            calcOrderForCaptures(moveInt, picker);
        }
    }

    public void scoreQuietMoves(EngineMoveList moveList, DualMovePicker picker) {
        final int[] moves = moveList.moveList.moves; // oder moveList.getMovesArray()
        final int start = 0;
        final int end = moveList.moveList.size();
        if (start < 0 || end > moves.length) {
            throw new IndexOutOfBoundsException();
        }
        for (int i = start; i < end; i++) {
            int moveInt = moves[i]; // JIT eliminiert den Bounds Check!
            calcOrderForQuiets(moveInt, picker);
        }
    }

    /**
     * Returns an counter move for this position or 0.
     *
     * @return
     */
    public int getCounterMove() {
        return counterMoveHeuristic.getCounter(color, parentMove);
    }

    public static boolean isGoodCapture(int order) {
        return (order & GOOD_CAPTURES_SCORE) != 0;
    }

    public static boolean isBadCapture(int order) {
        return (order & BAD_CAPTURES_SCORE) != 0;
    }

    public static boolean isGoodPromotion(int order) {
        return (order & QUEEN_PROMOTION_SCORE) != 0;
    }

    public static boolean isHistory(int order) {
        return (order & HISTORY_SCORE) != 0;
    }

    public static boolean isHashMove(int order) {
        return order == HASHMOVE_SCORE;
    }

    public static boolean isKillerMove(int order) {
        return order == KILLER_SCORE;
    }

    public static boolean isCounterMove(int order) {
        return order == COUNTER_MOVE_SCORE;
    }

    /**
     * Is this a "relevant" move in the sense, that we have any kind of statistical relevance for this move?
     * So, is it either a hash move, good capture, killer, counter, or a move with move history statistics?
     * <p>
     * This is used, to prune "non relevant" moves with certain criterias.
     *
     * @param order
     * @return
     */
    public static boolean isRelevantMove(int order) {
        return (order & RELEVANT_MOVE_MASK) != 0;
    }
}
