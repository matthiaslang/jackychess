package org.mattlang.jc.engine.search;

import lombok.Getter;
import lombok.Setter;
import org.mattlang.jc.BuildConstants;
import org.mattlang.jc.ConfigValues;
import org.mattlang.jc.ConfigurationListener;
import org.mattlang.jc.UciConfigParam;
import org.mattlang.jc.board.*;
import org.mattlang.jc.engine.MoveCursor;
import org.mattlang.jc.engine.MoveList;
import org.mattlang.jc.engine.evaluation.Weights;
import org.mattlang.jc.engine.see.SEE;
import org.mattlang.jc.engine.sorting.OrderCalculator;
import org.mattlang.jc.engine.tt.TTResult;
import org.mattlang.jc.moves.MoveBoardIterator;
import org.mattlang.jc.moves.MoveImpl;
import org.mattlang.jc.uci.GameContext;
import org.mattlang.jc.util.IntList;
import org.mattlang.jc.util.MoveValidator;

import java.util.logging.Logger;

import static java.lang.Math.abs;
import static java.lang.Math.min;
import static java.util.logging.Level.FINE;
import static org.mattlang.jc.Constants.MAX_PLY_INDEX;
import static org.mattlang.jc.board.Color.nBlack;
import static org.mattlang.jc.board.Color.nWhite;
import static org.mattlang.jc.board.FigureConstants.FT_PAWN;
import static org.mattlang.jc.engine.evaluation.Weights.*;
import static org.mattlang.jc.engine.sorting.OrderCalculator.*;
import static org.mattlang.jc.engine.tt.TTResult.NO_HASH_EVAL;
import static org.mattlang.jc.engine.tt.TTResult.ONLY_EVAL;
import static org.mattlang.jc.moves.MoveListToStringConverter.movedescr;
import static org.mattlang.jc.moves.MoveToStringConverter.toLongAlgebraic;


/**
 * Negamax with Alpha Beta Pruning. Supports PVS Search which could be optional activated.
 * Supports TT Cache
 */
public final class NegaMaxAlphaBetaPVS implements ConfigurationListener {

    private static final Logger LOGGER = Logger.getLogger(NegaMaxAlphaBetaPVS.class.getSimpleName());

    /**
     * Maximum recursion depth in number of plies: the maximum -2 to have one for the current iteration and probably one
     * for an extension.
     */
    private static final int MAX_PLY_NEGAMAXDEPTH = MAX_PLY_INDEX - 2;

    private static final int[] RAZORING_MARGIN = {0, 240, 280, 300};

    public static final int ALPHA_START = -1000000000;
    public static final int BETA_START = +1000000000;

    private static final int[] STATIC_NULLMOVE_MARGIN = {0, 60, 130, 210, 300, 400, 510};
    private static final int[] FUTILITY_MARGIN = {0, 80, 170, 270, 380, 500, 630};

    /**
     * predefined LMR reductions per depth and performed moves.
     */
    private static final int[][] LMR_TABLE = new int[64][64];
    public static final long UPDATE_INTERVAL = 3L * 1_000_000_000;
    private static final int MAX_QUIESCENCE_TT_PLY = 64;

    public static final int TT_RESEARCH_MARGIN = 141;


    @UciConfigParam
    private static int improvingFutilityMarginOffset = 0;//60;
    @UciConfigParam
    private static int imprLmrFactor = 3;
    @UciConfigParam
    private static int lmrFactor = 3;
    @UciConfigParam
    private static int imprLmrBase = 3;
    @UciConfigParam
    private static int lmrBase = 3;
    @UciConfigParam
    private static int seDepth = 8;
    @UciConfigParam
    private static int lmrImprovingReduction = 0; // e.g. 1

    static {
        // Ethereal LMR formula with depth and number of performed moves
        for (int depth = 1; depth < 64; depth++) {
            for (int moveNumber = 1; moveNumber < 64; moveNumber++) {
                LMR_TABLE[depth][moveNumber] = (int) (0.6f + Math.log(depth) * Math.log(moveNumber * 1.2f) / 2.5f);
            }
        }
    }

    private final PVTriangularArray pvArray = new PVTriangularArray();

    private long stopTime = 0;

    private long nextUpdateTime = 0;

    private SearchListener searchListener;

    /**
     * parent moves.
     */
    private final int[] parentMoves = new int[MAX_PLY_INDEX];

    /**
     * excluded moves marker from a nested singular search.
     */
    private final int[] excludedMoves = new int[MAX_PLY_INDEX];

    /**
     * Evaluation score during recursive search. Used to determine if we are improving our searched score.
     * Contains the evaluation of that ply. if the position is in check, the score is set to No score to mark
     * it, because check positions are not used for improvement decisions.
     */
    private final int[] evalScore = new int[MAX_PLY_INDEX];

    private SearchContext searchContext;

    private final MoveValidator moveValidator = new MoveValidator();

    @Getter
    private final SearchStatistics statistics = new SearchStatistics();

    private boolean isWorker = false;

    @Setter
    private int maxNodes = Integer.MAX_VALUE;


    static {
        ConfigValues.getConfigValues().registerConfigurableClass(NegaMaxAlphaBetaPVS.class);
    }

    public NegaMaxAlphaBetaPVS() {
        reset();
    }

    public Move search(GameState gameState, GameContext context, int depth) {
        assert depth > 0;
        reset();

        searchWithScore(null, null, SearchThreadContexts.CONTEXTS.getContext(0), gameState, context, depth,
                ALPHA_START, BETA_START,
                stopTime);
        return new MoveImpl(searchContext.getSavedMove());
    }

    public void resetStatistics() {
        statistics.resetStatistics();
    }

    public void reset() {
        maxNodes = Integer.MAX_VALUE;
        resetStatistics();
    }

    private int negaMaximize(final int ply, final int depth, final int color,
                             int alpha, int beta, boolean cutnode) {

        /**
         * Return immediately if it is a repetition or draw by material.
         * By draw by material we only immediately return on higher plys because otherwise we would not return a move.
         */

        if (ply != 1) {
            if (searchContext.isDrawByMaterial()) {
                statistics.drawByMaterialDetected++;
                return Weights.REPETITION_WEIGHT;
            }

            if (searchContext.isRepetition()) {
                statistics.drawByRepetionDetected++;
                return searchContext.evaluateRepetition(color);
            }

            // if we are too deep, we need to stop here:
            if (ply >= MAX_PLY_NEGAMAXDEPTH) {
                final boolean areWeInCheck = searchContext.isInCheck(color);
                return areWeInCheck ? PATT_WEIGHT : searchContext.eval(color, alpha, beta);
            }

        }

        final int mateValue = KING_WEIGHT - ply;

        statistics.nodesVisited++;
        if (statistics.nodesVisited > maxNodes) {
            throw new TimeoutException();
        }
        final boolean not_pv = abs(beta - alpha) <= 1;

        final int excludedMove = excludedMoves[ply];
        final boolean singularSearch = excludedMove != 0;

        /**************************************************************************
         * MATE DISTANCE PRUNING, a minor improvement that helps to shave off some *
         * some nodes when the checkmate is near. Basically it prevents looking    *
         * for checkmates taking longer than one we have already found. No Elo     *
         * gain expected, but it's a nice feature. Don't use it at the root,       *
         * since  this code  doesn't return a move, only a value.                  *
         **************************************************************************/
        if (ply != 1) {
            if (alpha < -mateValue)
                alpha = -mateValue;
            if (beta > mateValue - 1)
                beta = mateValue - 1;
            if (alpha >= beta) {
                statistics.mateDistancePruningCount++;
                return alpha;
            }
        }

        if (depth == 0) {
            return quiesce(ply + 1, color, alpha, beta);
        }

        int hashMove = 0;
        int hashScore = 0;
        int hashDepth = 0;
        boolean isLowerBoundOrExact = false;

        TTResult ttProbe = searchContext.getTTEntry();
        final int hashEval = ttProbe != null ? ttProbe.getEval() : NO_HASH_EVAL;

        // prove tt cache. skip that for singular seach
        TTResult tte = singularSearch ? null : ttProbe;
        if (tte != null && tte.getType() != 0) {
            if (tte.getDepth() >= depth
                    && ply != 1
                    && (depth == 1 || not_pv)
                    && (cutnode || tte.getScore() <= alpha)) {

                if (tte.isExact()
                        || tte.isLowerBound() && tte.getScore() >= beta
                        || tte.isUpperBound() && tte.getScore() <= alpha) {// stored value is exact
                    statistics.ttPruningCount++;
                    return tte.getAdjustedScore(ply);
                }
            }
            isLowerBoundOrExact = tte.isLowerBound() || tte.isExact();

            if (not_pv
                    && tte.getDepth() >= depth - 1
                    && tte.isUpperBound()
                    && cutnode || tte.getScore() <= alpha
                    && tte.getScore() + TT_RESEARCH_MARGIN <= alpha) {
                return alpha;
            }


            hashMove = tte.getMove();
            hashScore = tte.getScore();
            hashDepth = tte.getDepth();
        }

        checkTimeout();

        // Reset killers of children to keep them local to similar positions
        searchContext.resetKillers(ply + 1);

        boolean applyFutilityPruning = false;

        final boolean areWeInCheck = searchContext.isInCheck(color);

        final boolean pruneable = not_pv && !areWeInCheck;

        // determine a static eval, mainly for pruning decisions, but also as base for improvment decisions:
        final int staticEval = hashEval != NO_HASH_EVAL ? hashEval : !areWeInCheck ? getRefinedStaticEval(color, depth, tte, alpha, beta) : hashEval;
        // save that eval for improvmenent decisions, if we are in check save no hash:
        evalScore[ply] = areWeInCheck ? NO_HASH_EVAL : staticEval;
        final boolean improving = isImproving(ply);

        if (pruneable) {

            if (!singularSearch) {
                /**************************************************************************
                 * EVAL PRUNING / STATIC NULL MOVE                                         *
                 **************************************************************************/

                if (depth < STATIC_NULLMOVE_MARGIN.length
                        && abs(beta - 1) > ALPHA_START + 100) {

                    int eval_margin = STATIC_NULLMOVE_MARGIN[depth];
                    if (staticEval - eval_margin >= beta) {
                        statistics.staticNullMovePruningCount++;
                        return staticEval;
                    }
                }

                /**
                 * null move reduction:
                 * only, for non pv nodes,
                 * and no null move has already been chosen in this row
                 * and we have non pawn material (because of zugzwang issues)
                 * and we are not in check (also for zugzwang)
                 */
                if (depth > 2 &&
                        searchContext.getNullMoveCounter() == 0 &&
                        searchContext.isNoZugzwang()
                ) {
                    final int R = (depth > 6) ? 3 : 2;

                    searchContext.doPrepareNullMove();
                    int eval = -negaMaximize(ply + 1, depth - R, Color.invert(color), -beta, -beta + 1, !cutnode);
                    searchContext.undoNullMove();
                    statistics.nullMoveTryCount++;
                    if (eval >= beta) {
                        statistics.nullMovePruningCount++;
                        if (depth >= 10) {
                            // do verification at high depths:
                            int verifyScore = negaMaximize(ply + 1, depth - R, Color.invert(color), beta + 1, beta, !cutnode);
                            searchContext.resetNullMoveCounter();
                            if (verifyScore >= beta)
                                return verifyScore;
                        } else {
                            searchContext.resetNullMoveCounter();
                            return eval;
                        }
                    }
                    searchContext.resetKillers(ply + 1);
                }

                // ProbCut
                // If a winning capture scores much higher than beta on a shallow search,
                // then we can assume a beta cutoff would happen on the full search as
                // well, and return early.
                // Idea from Stockfish
                if (depth >= 6 && staticEval >= beta - 100 - 20 * depth
                        && abs(beta) < VALUE_TB_WIN_IN_MAX_PLY) {
                    final int probCutMargin = beta + 90;
                    int probCutCount = 0;
                    try (MoveBoardIterator moveCursor = searchContext.genQuiescenceMoves(ply, color,
                            hashMove, 0,
                            probCutMargin - staticEval)) {
                        while (moveCursor.nextMove() && probCutCount < 3) {
                            if (moveCursor.doValidMove()) {
                                probCutCount++;
                                if (moveCursor.getMoveInt() != hashMove) {
                                    int score =
                                            -negaMaximize(ply + 1, depth - depth / 4 - 4, Color.invert(color), -probCutMargin,
                                                    -probCutMargin + 1, !cutnode);
                                    if (score >= probCutMargin)
                                        return score;
                                }
                            }
                        }
                    }
                }

                /**************************************************************************
                 *  RAZORING - if a node is close to the leaf and its static score is low, *
                 *  we drop directly to the quiescence search.                             *
                 **************************************************************************/
                if (tte == null
                        && searchContext.getNullMoveCounter() == 0
                        && noPawnPromotions(searchContext.getBoard()) // no pawns to promote in one move
                        && depth < RAZORING_MARGIN.length
                        && Math.abs(alpha) < KING_WEIGHT) {
                    final int razorMarginOfDepth = RAZORING_MARGIN[depth];
                    if (staticEval + razorMarginOfDepth < alpha) {
                        statistics.razoringTryCount++;
                        int val = quiesce(ply + 1, color, alpha - razorMarginOfDepth, alpha - razorMarginOfDepth + 1);
                        if (val + razorMarginOfDepth <= alpha) {
                            statistics.razoringPruningCount++;
                            return val;
                        }
                    }
                }
            }
            /**************************************************************************
             *  Decide  if FUTILITY PRUNING  is  applicable. If we are not in check,   *
             *  not searching for a checkmate and eval is below (alpha - margin), it   *
             *  might  mean that searching non-tactical moves at low depths is futile  *
             *  so we set a flag allowing this pruning.                                *
             **************************************************************************/

            if (  //                ply > 3 &&
                    depth < FUTILITY_MARGIN.length
                            && abs(alpha) < 9000
                            && staticEval + FUTILITY_MARGIN[depth]
                            - (improving ? improvingFutilityMarginOffset : 0) <= alpha) {
                applyFutilityPruning = true;
            }
        }
        int max = alpha;

        int bestMove = 0;

        pvArray.reset(ply);

        final int parentMove = ply <= 1 ? 0 : parentMoves[ply - 1];
        final int grandparentMove = ply <= 2 ? 0 : parentMoves[ply - 2];

        if (hashMove == 0) {
            doInternalIterativeDeepening(ply, depth, color, alpha, beta, not_pv, areWeInCheck);
            hashMove = searchContext.probeTTHashMove();
        }

        try (MoveBoardIterator moveCursor = searchContext.genRegularMoves(ply, color, hashMove, parentMove, 0)) {

            int searchedMoves = 0;

            if (BuildConstants.ASSERTIONS) {
                LOGGER.fine("ply: " + ply + " depth: " + depth + " hashmove: " + hashMove + " start traversion");
            }

            while (moveCursor.nextMove()) {

                if (BuildConstants.ASSERTIONS) {
                    LOGGER.fine("ply: " + ply + " depth: " + depth + " traversing move " + movedescr(moveCursor));
                }

                // skip excluded move from singular search:
                if (moveCursor.getMoveInt() == excludedMove) {
                    continue;
                }

                parentMoves[ply] = moveCursor.getMoveInt();

                /**********************************************************************
                 *  When the futility pruning flag is set, prune moves which do not    *
                 *  give  check and do not change material balance.  Some  programs    *
                 *  prune insufficient captures as well, but that seems too risky.     *
                 **********************************************************************/

                final boolean quietMove = !moveCursor.isCapture() && !moveCursor.isPromotion();

                // todo the condition that it gives check is now out-commented...
                if (applyFutilityPruning
                        && searchedMoves > 0
                        && quietMove
                    //                        && moveCursor.getOrder() > OrderCalculator.KILLER_SCORE
                    /*&& !searchContext.isInCheck(color.invert())*/) {
                    statistics.futilityPruningCount++;
                    continue;
                }

                // todo additional checks: no discovering move...
                // && !cb.isDiscoveredMove(MoveUtil.getFromIndex(move)), order rel. below...?
                if (pruneable && searchedMoves > 0 && !OrderCalculator.isRelevantMove(moveCursor.getOrder())) {
                    /* late move pruning */
                    if (quietMove
                            && depth <= 4
                            && searchedMoves >= calcLateMoveThreashold(depth, improving)) {
                        statistics.lateMovePruningCount++;
                        continue;
                    }
                    /** SEE Pruning*/
                    if (moveCursor.isCapture() && !moveCursor.isPromotion() && depth <= 6
                            && SEE.see_ge(searchContext.getBoard(), moveCursor.getMoveInt(), -20 * depth * depth)) {
                        statistics.seePruningCount++;
                        continue;
                    }
                }
                int extension = 0;

                // Singular extensions
                // If the TT move appears to be much better than all others, extend the move
                if (ply > 1
                        && depth >= seDepth
                        && hashMove == moveCursor.getMoveInt()
                        && abs(hashScore) < VALUE_TB_WIN_IN_MAX_PLY
                        && isLowerBoundOrExact
                        //&& !not_pv
                        //&& (nodeType == CUT_NODE || nodeType == PV_NODE)
                        && hashDepth >= depth - 3) {

                    // The window is lowered more for higher depths
                    extension = determineSingularExtensions(not_pv, ply, depth, hashMove, color, hashScore, cutnode);

                }
                // extend if we are in check:
                if (ply > 1 && extension == 0 && areWeInCheck) {
                    extension = 1;
                }

                if (moveCursor.doValidMove()) {

                    searchedMoves++;

                    final boolean doWeGiveCheck = searchContext.isInCheck(Color.invert(color));
                    //                if (!doMovecountpruning && dowegivecheck && SEE.see_ge(searchContext.getBoard(), moveCursor, 0)){
                    //                    extension++;
                    //                }


                    /**
                     * Late move reduction
                     */
                    final int r =
                            determineLateMoveReduction(searchedMoves, depth, moveCursor, areWeInCheck, doWeGiveCheck,
                                    not_pv, improving);

//                    if (r > 0) {
//                        extension = 0;
//                    }
                    int score;

                    if (searchedMoves > 1) {
                        // pvs try 0 window
                        score = -negaMaximize(ply + 1, depth - 1 - r + extension, Color.invert(color), -max - 1, -max, true);

                        // research if the reduced search did not fail low
                        if (r > 0 && score > max) {
                            score = -negaMaximize(ply + 1, depth - 1 + extension, Color.invert(color), -max - 1, -max, !cutnode);
                        }

                        /**
                         * do a full window search in pvs search if score is out of our max, beta window:
                         */
                        if (max < score && score < beta) {
                            score = -negaMaximize(ply + 1, depth - 1 + extension, Color.invert(color), -beta, -max, false);
                        }
                    } else {
                        /**
                         * do full search (for pvs search on the first move, or if pvs search is deactivated)
                         */
                        score = -negaMaximize(ply + 1, depth - 1 + extension, Color.invert(color), -beta, -max, false);
                    }

                    if (score > max) {
                        max = score;

                        bestMove = moveCursor.getMoveInt();

                        if (BuildConstants.ASSERTIONS) {
                            LOGGER.fine("ply: " + ply + " depth: " + depth + " found new bestmove: "
                                    + toLongAlgebraic(moveCursor) + " score: " + max);
                        }

                        pvArray.set(bestMove, ply);
                        searchContext.updateRootBestMove(depth, bestMove, score);

                        if (max >= beta) {
                            if (BuildConstants.ASSERTIONS) {
                                LOGGER.fine("ply: " + ply + " depth: " + depth + " found cut off: "
                                        + toLongAlgebraic(moveCursor) + " score: " + max + " beta: " + beta);
                            }

                            if (!areWeInCheck) {
                                searchContext.updateCutOffHeuristics(ply, depth, color, grandparentMove, parentMove,
                                        bestMove, moveCursor);
                            }
                            statistics.countCutOff(moveCursor, searchedMoves);
                            break;
                        }

                    }

                    // update "bad" heuristic
                    if (!areWeInCheck) {
                        searchContext.updateBadHeuristic(depth, color, grandparentMove, parentMove, moveCursor);
                    }
                }
            }
            statistics.noCutOffFoundCount++;

            if (searchedMoves == 0) {
                if (singularSearch) {
                    return alpha;
                }
                return determineCheckMateOrPatt(ply, areWeInCheck);
            }
        }

        // save score and best move info in tt:
        if (!singularSearch) {
            searchContext.storeTT(max, alpha, beta, depth, bestMove, staticEval);
        }
        return max;
    }

    private int calcLateMoveThreashold(int depth, boolean improving) {
        int factor = improving ? imprLmrFactor : lmrFactor;
        int base = improving ? imprLmrBase : lmrBase;
        return depth * factor + base;
    }

    private boolean checkToApplyFutilityPruning(int depth, int alpha, boolean improving, int staticEval) {
        if (depth < FUTILITY_MARGIN.length && abs(alpha) < 9000) {
            int futilityMargin = FUTILITY_MARGIN[depth]
                    - (improving ? improvingFutilityMarginOffset : 0);
            if (staticEval + futilityMargin <= alpha) {
                return true;
            }
        }
        return false;
    }

    private int determineSingularExtensions(boolean not_pv, int ply, int depth, int hashMove, int color, int hashScore, boolean cutnode) {

        // The window is lowered more for higher depths
        int seWindow = hashScore - depth;
        //        int seWindow = hashScore - 2*depth;
        // Do a reduced search for fail-low confirmation
        int seDepth = depth / 2 - 1;

        int extension = 0;

        excludedMoves[ply + 1] = hashMove;
        int score = negaMaximize(ply + 1, seDepth, color, seWindow - 1, seWindow, cutnode);
        excludedMoves[ply + 1] = 0;

        if (score < seWindow) {
            if (not_pv && score < seWindow - 16) {
                extension = 2;
            } else
                extension = 1;
        }

        return extension;
    }

    private void doInternalIterativeDeepening(int ply, int depth, int color, int alpha, int beta, boolean not_pv,
                                              boolean areWeInCheck) {
        boolean is_pv = !not_pv;
        // Internal iterative deepening
        // When there is no hash move available, it is sometimes worth doing a
        // shallow search to try and look for one
        // This is especially true at PV nodes and potential cut nodes
        if (!areWeInCheck
                && ((is_pv && depth >= 7)
                || (not_pv && depth >= 8))) {
            statistics.iterativeDeepeningCount++;
            int iidDepth = is_pv ? depth - depth / 2 - 1 : (depth - 2) / 2;
            negaMaximize(ply, iidDepth, color, alpha, beta, true);

        }
    }

    /**
     * No more legal moves means either we are check mate or we have a stale mate.
     *
     * @param ply
     * @param areWeInCheck
     * @return
     */
    private int determineCheckMateOrPatt(int ply, boolean areWeInCheck) {
        if (areWeInCheck) {
            // no more legal moves, that means we have checkmate:
            // in negamax "our" score is highest, so we need to return the negative king weight adjusted by ply:
            return -KING_WEIGHT + ply;
        } else {
            return -PATT_WEIGHT;
        }
    }

    /**
     * Determines if we should try a late move reduction.
     * We do it for later moves (after the 3 best moves in the ordered
     *
     * @param searchedMoves
     * @param depth
     * @param areWeInCheck
     * @return
     */
    private int determineLateMoveReduction(int searchedMoves, int depth, MoveCursor moveCursor,
                                           boolean areWeInCheck,
                                           boolean doWeGiveCheck,
                                           boolean not_pv,
                                           boolean improving) {
        if (searchedMoves > 1 &&
                depth > 2 &&
                !moveCursor.isCapture() &&
                !moveCursor.isPromotion() &&
                !isPawnPush(moveCursor)) {

            int reduction = LMR_TABLE[min(depth, 63)][min(searchedMoves, 63)];

            if (isHashMove(moveCursor.getOrder())
                    || isKillerMove(moveCursor.getOrder())
                    || isCounterMove(moveCursor.getOrder())) {
                reduction--;
            }

            if (areWeInCheck || doWeGiveCheck) {
                reduction--;
            }
            if (not_pv) {
                reduction++;
            }

            int heuristic = moveCursor.getOrder();
            if (OrderCalculator.isHistory(heuristic)) {
                int val = heuristic - HISTORY_SCORE;
                // reduce for a good history score
                if (val > 0) {
                    reduction--;
                }
            }

            if (!improving) {
                reduction += lmrImprovingReduction;
            }
            reduction = AbstractHistory.clamp(reduction, 0, depth - 1);

            return reduction;

        } else {
            return 0;
        }
    }

    /**
     * Is the move a pawn push to rank7 or rank2 with option to promote quickly within the next move?
     *
     * @param moveCursor
     * @return
     */
    private boolean isPawnPush(MoveCursor moveCursor) {
        return moveCursor.getFigureType() == FT_PAWN && (moveCursor.getToIndex() > 47 || moveCursor.getToIndex() < 16);
    }

    private void checkTimeout() {
        // if we got interrupted, e.g. by a uci stop, then stop:
        if (Thread.interrupted()) {
            throw new StopException();
        }
        // in pondering mode, just continue searching endless until we got ponderhit or a stop:
        if (Pondering.pondering) {
            return;
        }

        // otherwise check if search time is over:
        if (stopTime != 0 && System.nanoTime() > stopTime) {
            throw new TimeoutException();
        }

        if (searchListener != null && System.nanoTime() > nextUpdateTime) {
            updateListener();
            nextUpdateTime = System.nanoTime() + UPDATE_INTERVAL;
        }
    }

    private void updateListener() {
        searchListener.updateCurrMove(searchContext.getSavedMove(),
                searchContext.getSavedMoveScore(),
                searchContext.getTargetDepth(),
                searchContext.getSelDepth(),
                getNodesVisited()
        );
    }

    private int quiesce(final int ply, final int color, int alpha, int beta) {
        statistics.nodesVisited++;
        if (statistics.nodesVisited > maxNodes) {
            throw new TimeoutException();
        }

        if (searchContext.isDrawByMaterial()) {
            return Weights.REPETITION_WEIGHT;
        }

        if (searchContext.isRepetition()) {
            return searchContext.evaluateRepetition(color);
        }

        int hashMove = 0;
        final TTResult tte = searchContext.getTTEntry();
        final int hashEval = tte != null ? tte.getEval() : NO_HASH_EVAL;

        if (tte != null && tte.getType() != ONLY_EVAL) {
            hashMove = tte.getMove();
            if (tte.isExact()) {// stored value is exact
                statistics.ttPruningCount++;
                return tte.getAdjustedScore(MAX_QUIESCENCE_TT_PLY);
            }
            if (tte.isLowerBound() && tte.getScore() > alpha)
                alpha = tte.getAdjustedScore(MAX_QUIESCENCE_TT_PLY); // update lowerbound alpha if needed
            else if (tte.isUpperBound() && tte.getScore() < beta)
                beta = tte.getAdjustedScore(MAX_QUIESCENCE_TT_PLY); // update upperbound beta if needed
            if (alpha >= beta) {
                statistics.ttPruningCount++;
                return tte.getAdjustedScore(MAX_QUIESCENCE_TT_PLY); // if lowerbound surpasses upperbound
            }
        }

        final int eval;
        if (hashEval != NO_HASH_EVAL)
            eval = hashEval;
        else {
            eval = searchContext.eval(color, alpha, beta);
            searchContext.storeTTEval(0, eval);
        }
        /* are we too deep? */
        if (ply >= MAX_PLY_NEGAMAXDEPTH) {
            return eval;
        }

        checkTimeout();

        /* check with the evaluation function */
        if (eval >= beta)
            return beta;
        if (eval > alpha)
            alpha = eval;

        int bestValue = eval;
        final int futilityBase = eval + 200;

        int movecount = 0;

        try (MoveBoardIterator moveCursor = searchContext.genQuiescenceMoves(ply, color, hashMove, 0,
                0)) {
            statistics.quiescenceNodesVisited++;
            searchContext.adjustSelDepth(ply);

            /* loop through the capture moves */

            while (moveCursor.nextMove()) {

                // skip low promotions
                if (moveCursor.isPromotion() && !moveCursor.isQueenPromotion()) {
                    statistics.skipLowPromotionsCount++;
                    continue;
                }

                /**********************************************************************
                 *  Delta cutoff - a move guarentees the score well below alpha, so    *
                 *  there's no point in searching it. We don't use his heuristic in    *
                 *  the endgame, because of the insufficient material issues.          *
                 **********************************************************************/
                if (bestValue > VALUE_TB_LOSS_IN_MAX_PLY) {
                    if (!moveCursor.isPromotion()) {
                        if (movecount > 2) {
                            continue;
                        }

                        if (futilityBase + SEE.pieceVal(moveCursor.getCapturedFigure()) < alpha
                                && searchContext.isOpeningOrMiddleGame()
                        ) {
                            statistics.deltaCutoffCount++;
                            continue;
                        }

                        if (futilityBase <= alpha && !SEE.see_ge(searchContext.getBoard(), moveCursor.getMoveInt(), 1)) {
                            statistics.deltaCutoffCount++;
                            continue;
                        }

                        // Do not search moves with bad enough SEE values
                        if (!SEE.see_ge(searchContext.getBoard(), moveCursor.getMoveInt(), -95))
                            continue;
                    }
                }

                if (moveCursor.doValidMove()) {
                    movecount++;
                    final int x = -quiesce(ply + 1, Color.invert(color), -beta, -alpha);
                    if (x > bestValue) {
                        bestValue = x;
                        if (x > alpha) {
                            if (x >= beta) {
                                return beta;
                            }
                            alpha = x;
                        }
                    }
                }

            }

        }

        return alpha;
    }

    public NegaMaxResult searchWithScore(MoveList legalMovesToSearch,
                                         Move optionalLastBestMove,
                                         SearchThreadContext stc, GameState gameState,
                                         GameContext context,
                                         int depth,
                                         int alpha, int beta, long stopTime) {

        if (LOGGER.isLoggable(FINE)) {
            LOGGER.log(FINE, "negamax search depth {0} [{1} - {2}]", new Object[]{depth, alpha, beta});
        }
        searchContext =
                new SearchContext(legalMovesToSearch, optionalLastBestMove, stc, gameState, context, depth, alpha);

        this.stopTime = stopTime;
        this.nextUpdateTime = System.nanoTime() + UPDATE_INTERVAL;

        pvArray.reset();
        for (int i = 0; i < excludedMoves.length; i++) {
            excludedMoves[i] = 0;
            evalScore[i] = NO_HASH_EVAL;
        }

        int directScore = negaMaximize(1, depth, gameState.getWho2Move().ordinal(), alpha, beta, false);

        IntList pvMoves = moveValidator.validateAndCorrectPvList(pvArray.getPvMoves(), gameState);

        NegaMaxResult rslt = new NegaMaxResult(directScore,
                pvMoves, searchContext, statistics.nodesVisited,
                statistics.quiescenceNodesVisited);

        return rslt;
    }

    public int getNodesVisited() {
        return statistics.nodesVisited;
    }

    private static boolean canRefineEval(final TTResult tte, final int eval) {
        if (tte != null) {
            int score = tte.getScore();
            if (tte.isExact() || tte.isUpperBound() && score < eval || tte.isLowerBound() && score > eval) {
                return true;
            }
        }
        return false;
    }

    private int getRefinedStaticEval(int color, int depth, TTResult tte, int alpha, int beta) {
        int staticEval = searchContext.eval(color, alpha, beta);

        // use tt value as eval if possible
        if (canRefineEval(tte, staticEval)) {
            staticEval = tte.getScore();
        }
        searchContext.storeTTEval(depth, staticEval);
        // save the calculated
        return staticEval;
    }

    /**
     * Returns true if the site to move does not have any pawn promotion moves (probably).
     *
     * @param board
     * @return
     */
    private static boolean noPawnPromotions(BoardRepresentation board) {
        return board.getSiteToMove() == Color.WHITE && (board.getBoard().getPawns(nWhite) & BB.rank7) == 0
                || board.getSiteToMove() == Color.BLACK
                && (board.getBoard().getPawns(nBlack) & BB.rank2) == 0;
    }

    public void setIsWorker(boolean isWorker) {
        this.isWorker = isWorker;
    }

    public void setSearchListener(SearchListener searchListener) {
        this.searchListener = searchListener;
    }

    private boolean isImproving(int ply) {
        int currScore = evalScore[ply];
        // if we are in check or not deep enough, no improvement:
        if (ply <= 2 || currScore == NO_HASH_EVAL) {
            return false;
        }
        // if previous was not in check, use it to decide improvement:
        int prevScore = evalScore[ply - 2];
        if (prevScore != NO_HASH_EVAL) {
            return currScore > prevScore;
        }
        // if previous 2 plys ago was not in check, use that to decide improvment:
        if (ply >= 4) {
            prevScore = evalScore[ply - 4];
            if (prevScore != NO_HASH_EVAL) {
                return currScore > prevScore;
            }
        }
        // the two previous where in check, or we are not deep enough, so we have obviously improved:
        return true;
    }
}
