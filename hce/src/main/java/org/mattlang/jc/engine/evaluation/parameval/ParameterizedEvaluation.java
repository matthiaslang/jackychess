package org.mattlang.jc.engine.evaluation.parameval;

import lombok.Getter;
import lombok.Setter;
import org.mattlang.jc.BuildConstants;
import org.mattlang.jc.board.BoardRepresentation;
import org.mattlang.jc.engine.EvaluateFunction;
import org.mattlang.jc.engine.TuningCache;
import org.mattlang.jc.engine.evaluation.annotation.EvalConfigurable;
import org.mattlang.jc.engine.evaluation.annotation.EvalConfigurator;
import org.mattlang.jc.engine.search.SearchThreadContextCache;
import org.mattlang.jc.moves.CastlingMove;
import org.mattlang.jc.moves.MoveImpl;

import java.util.function.Consumer;
import java.util.function.IntSupplier;

import static org.mattlang.jc.Constants.MAX_PLY_INDEX;
import static org.mattlang.jc.board.Color.nWhite;
import static org.mattlang.jc.engine.TuningCache.EvalComponentName.*;
import static org.mattlang.jc.engine.evaluation.parameval.ParameterizedEvaluation.TuningCacheAction.RECALCED_EVAL;
import static org.mattlang.jc.engine.evaluation.parameval.ParameterizedEvaluation.TuningCacheAction.USED_CACHED_EVAL;

/**
 * Another experimental evaluation.
 * This evaluation is parametrized as much as possible with parameters read from resource files.
 * Reason is to make different configurations during testing and optimization.
 * <p>
 * The evaluation has different components which can all be configured via resource files.
 * All parameters are bundled by a named "configuration" which can be selected via UCI (or property).
 * All parameters of a bundled configuration are inside a resource folder with the same name as the configuration.
 */
@EvalConfigurable
public class ParameterizedEvaluation implements EvaluateFunction {

    // Konservative Sicherheitsmarge in Centipawns (z. B. 400–500 cp).
// Muss groß genug sein, damit kombinierte Boni aus Mobilität + KingSafety + PassedPawns
// diesen Wert nicht übersteigen!
    private static final int LAZY_MARGIN = 450;
    public static final String PAWN_CACHE_KEY = "pawnCache";
    @Getter
    private final ParameterizedMaterialEvaluation matEvaluation;

    @Getter
    private final ParameterizedPstEvaluation pstEvaluation;

    @Getter
    private final ParameterizedMobilityEvaluation mobEvaluation;

    @Getter
    private final ParameterizedKingEvaluation kingEvaluation;

    @Getter
    private final ParameterizedPawnEvaluation pawnEvaluation;

    @Getter
    private final ParameterizedThreatsEvaluation threatsEvaluation;

    @Getter
    private final ParameterizedComplexityEvaluation complexityEvaluation;

    private final ParameterizedSpaceEvaluation spaceEvaluation;

//    private final ParameterizedMaterialCorrectionEvaluation matCorrection;

    @Getter
    private final ParameterizedAdjustmentsEvaluation adjustments;

    private final EvalResult result = new EvalResult();

    @Getter
    @Setter
    private boolean caching = false;


    private boolean optimizeMode = false;

    @Getter
    /**
     * set in tuning runs.
     */
    private boolean forTuning = false;

    @Getter
    private TuningCache tuningCache = new TuningCache();


    private PawnCache pawnCache = PawnCache.EMPTY_CACHE;

    private final IncrementalPst incrementalPst = new IncrementalPst();
    private final int[] pstHistoryStack = new int[MAX_PLY_INDEX];

    private final static int STACK_MASK = MAX_PLY_INDEX - 1;
    private int pstStackTop = 0;
    private int currentPstScore = 0;

    public ParameterizedEvaluation() {
        this(false);
    }

    public ParameterizedEvaluation(boolean forTuning) {
        this(new EvalConfig(), forTuning);
    }

    public ParameterizedEvaluation(String configName, boolean forTuning) {
        this(new EvalConfig(configName), forTuning);
    }

    public ParameterizedEvaluation(EvalConfig config, boolean forTuning) {
        this.forTuning = forTuning;

        caching = config.getBoolProp("caching.active");

        EvalConfigurator configurator = new EvalConfigurator(config);

        matEvaluation = new ParameterizedMaterialEvaluation();
        pstEvaluation = new ParameterizedPstEvaluation();

        mobEvaluation = new ParameterizedMobilityEvaluation();
        pawnEvaluation = new ParameterizedPawnEvaluation(forTuning, caching);

//        matCorrection = new ParameterizedMaterialCorrectionEvaluation(config);
        adjustments = new ParameterizedAdjustmentsEvaluation();

        threatsEvaluation = new ParameterizedThreatsEvaluation();

        spaceEvaluation = new ParameterizedSpaceEvaluation();

        kingEvaluation = new ParameterizedKingEvaluation();
        complexityEvaluation = new ParameterizedComplexityEvaluation();

        configurator.configure(this);

        if (!forTuning) {
            incrementalPst.initFrom(this.pstEvaluation);
        }
    }

    /**
     * Creates a parameterized evaluation for tuning: disabled cache and disabled end game functions.
     *
     * @return
     */
    public static ParameterizedEvaluation createForTuning(EvalConfig evalConfig, boolean optimizeMode) {
        ParameterizedEvaluation eval = new ParameterizedEvaluation(evalConfig, true);
        // disable caching for tuning since the parameters change during tuning:
        eval.caching = false;
        eval.optimizeMode = optimizeMode;
        return eval;
    }

    public static ParameterizedEvaluation createForTuning(String startEvalConfig) {
        //
        ParameterizedEvaluation eval = new ParameterizedEvaluation(startEvalConfig, true);
        // disable caching for tuning since the parameters change during tuning:
        eval.caching = false;
        return eval;
    }

    @Override
    public int eval(BoardRepresentation currBoard, int who2Move, int alpha, int beta) {

        if (forTuning && optimizeMode) {
            return evalForTuningOptimizedMode(currBoard, who2Move);
        }

        result.clear(who2Move);

        // do mat evaluation first to have material values used for end game rules to decide the stronger side
        result.add(matEvaluation.eval(result, currBoard));

        if (!forTuning) {
            if (BuildConstants.ASSERTIONS) {
                int fullPst = pstEvaluation.eval(result, currBoard);
                if (currentPstScore != fullPst) {
                    throw new AssertionError("PST desync: inc=" + currentPstScore + ", full=" + fullPst);
                }
            }
            result.add(currentPstScore);
        } else {
            result.add(pstEvaluation.eval(result, currBoard));
        }

        final int who2mov = (who2Move == nWhite) ? 1 : -1;

        // 2. Lazy-Eval-Check: Liegt der grobe Score schon weit außerhalb [alpha, beta]?
        final int coarseScore = result.calcCompleteScore(currBoard) * who2mov;
        if (coarseScore - LAZY_MARGIN >= beta || coarseScore + LAZY_MARGIN <= alpha) {
            return coarseScore;
        }

        if (caching) {
            long pawnHashKey = currBoard.getPawnKingZobristHash();
            result.setPawnEntry(pawnCache.find(pawnHashKey));
        }

        // do mobility rel. early as it calculates attacks which are needed by some evaluations later on:
        result.add(mobEvaluation.eval(result, currBoard));
        result.add(pawnEvaluation.eval(result, currBoard));
        result.add(adjustments.eval(result, currBoard));

        result.add(threatsEvaluation.eval(result, currBoard));

        result.add(kingEvaluation.eval(result, currBoard));

        result.add(complexityEvaluation.eval(result, currBoard));

        result.add(spaceEvaluation.eval(result, currBoard));

        int score = result.calcCompleteScore(currBoard);

//        score = matCorrection.correct(currBoard, score);

        score = score * who2mov;

        if (caching) {
            if (result.getPawnEntry() == null) {
                pawnCache.save(currBoard.getPawnKingZobristHash(), result);
            }
        }

        return score;
    }

    public int evalForTuningOptimizedMode(BoardRepresentation currBoard, int who2Move) {

        result.clear(who2Move);

        // do mat evaluation first to have material values used for end game rules to decide the stronger side
        withTuningCaching(MAT, () -> matEvaluation.eval(result, currBoard));
        withTuningCaching(PST, () -> pstEvaluation.eval(result, currBoard));
        // do mobility rel. early as it calculates attacks which are needed by some evaluations later on:
        withTuningCaching(MOB, () -> mobEvaluation.eval(result, currBoard),
                a -> {
                    if (a == USED_CACHED_EVAL) {
                        // mobility calculates also attack information.
                        // if the mobility cache is used, we need to calc attack information in addition:
                        mobEvaluation.calcAttacksOnly(result, currBoard);
                    }
                });
        withTuningCaching(PAWN, () -> pawnEvaluation.eval(result, currBoard));
        withTuningCaching(ADJUSTMENTS, () -> adjustments.eval(result, currBoard));

        withTuningCaching(THREATS, () -> threatsEvaluation.eval(result, currBoard));

        withTuningCaching(KING, () -> kingEvaluation.eval(result, currBoard));

        withTuningCaching(COMPLEXITY, () -> complexityEvaluation.eval(result, currBoard));

        withTuningCaching(SPACE, () -> spaceEvaluation.eval(result, currBoard));

        int score = result.calcCompleteScore(currBoard);

//        score = matCorrection.correct(currBoard, score);

        int who2mov = who2Move == nWhite ? 1 : -1;
        score = score * who2mov;

        return score;
    }

    private void withTuningCaching(TuningCache.EvalComponentName name, IntSupplier doEvalComponent) {
        int tuneCachedVal = tuningCache.get(name);
        if (tuneCachedVal != Integer.MIN_VALUE) {
            result.add(tuneCachedVal);
        } else {
            int score = doEvalComponent.getAsInt();
            result.add(score);
            tuningCache.put(name, score);
        }
    }

    public enum TuningCacheAction {
        USED_CACHED_EVAL,
        RECALCED_EVAL
    }

    private void withTuningCaching(TuningCache.EvalComponentName name, IntSupplier doEvalComponent,
                                   Consumer<TuningCacheAction> additionalWorkWhenCached) {
        int tuneCachedVal = tuningCache.get(name);
        if (tuneCachedVal != Integer.MIN_VALUE) {
            result.add(tuneCachedVal);
            additionalWorkWhenCached.accept(USED_CACHED_EVAL);
        } else {
            int score = doEvalComponent.getAsInt();
            result.add(score);
            tuningCache.put(name, score);
            additionalWorkWhenCached.accept(RECALCED_EVAL);
        }
    }

    @Override
    public void associateThreadCache(SearchThreadContextCache cache) {
        pawnCache = (PawnCache) cache.getCacheObject(PAWN_CACHE_KEY);
        if (pawnCache == null) {
            pawnCache = new PawnCache(13);
            cache.setCacheObject(PAWN_CACHE_KEY, pawnCache);
        }
    }


    @Override
    public void init(BoardRepresentation currBoard) {
        if (!forTuning) {
            pstStackTop = 0;
            currentPstScore = incrementalPst.calcFullScore(currBoard);
        }
    }

    @Override
    public void doMove(BoardRepresentation board, int move) {
        if (forTuning) {
            return;
        }

        // 1. Alten Score für schnelles undoMove auf den Stack pushen:
        pstHistoryStack[pstStackTop & STACK_MASK] = currentPstScore;
        pstStackTop++;

        final int from = MoveImpl.getFromIndex(move);
        final int to = MoveImpl.getToIndex(move);
        final byte captured = MoveImpl.getCapturedFigure(move);

        switch (MoveImpl.getBasicType(move)) {
            case MoveImpl.NORMAL_MOVE: {
                byte fig = board.getFigureCode(from);
                currentPstScore += incrementalPst.getDelta(to, fig) - incrementalPst.getDelta(from, fig);
                if (captured != 0) {
                    currentPstScore -= incrementalPst.getDelta(to, captured);
                }
                break;
            }
            case MoveImpl.PROMOTION_MOVE: {
                byte pawn = board.getFigureCode(from);
                byte promoted = MoveImpl.getPromotedFigureByte(move);
                currentPstScore += incrementalPst.getDelta(to, promoted) - incrementalPst.getDelta(from, pawn);
                if (captured != 0) {
                    currentPstScore -= incrementalPst.getDelta(to, captured);
                }
                break;
            }
            case MoveImpl.ENPASSANT_MOVE: {
                byte pawn = board.getFigureCode(from);
                // Ziel-Feld des geschlagenen Bauern liegt auf der Reihe von 'from' und der Linie von 'to':
                int epCaptureSq = (from & ~7) | (to & 7);
                currentPstScore += incrementalPst.getDelta(to, pawn)
                        - incrementalPst.getDelta(from, pawn)
                        - incrementalPst.getDelta(epCaptureSq, captured);
                break;
            }
            case MoveImpl.CASTLING_MOVE: {
                // Funktioniert universell für Standard-Schach UND Chess960:
                CastlingMove cm = board.getBoardCastlings().getCastlingMove(MoveImpl.getType(move));
                byte king = board.getFigureCode(cm.getKingFrom());
                byte rook = board.getFigureCode(cm.getRookFrom());
                currentPstScore += incrementalPst.getDelta(cm.getKingTo(), king)
                        - incrementalPst.getDelta(cm.getKingFrom(), king)
                        + incrementalPst.getDelta(cm.getRookTo(), rook)
                        - incrementalPst.getDelta(cm.getRookFrom(), rook);
                break;
            }
        }
    }

    @Override
    public void undoMove(BoardRepresentation board, int move) {
        if (!forTuning) {
            pstStackTop--;
            currentPstScore = pstHistoryStack[pstStackTop & STACK_MASK];
        }
    }

}
