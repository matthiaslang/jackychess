package org.mattlang.jc.moves;


import static org.mattlang.jc.Constants.MAX_MOVES;
import static org.mattlang.jc.moves.EngineMoveList.SIZE_PICKER_ARRAY_MASK;

/**
 * Stores Good and Bad moves in a single contiguous long[] array (packed: upper 32 bits = order, lower 32 bits = move).
 * Good moves grow from index 0 upwards; Bad moves grow from MAX_MOVES - 1 downwards.
 */
public final class DualMovePicker {

    // Ein einziges Array (2 KB statt 8 KB für 4 MovePicker)
    private final long[] scoredMoves;
    private final int offset;

    private int goodIndex;
    private int goodEnd;

    private int badStart;
    private int badIndex;

    private long currentScoredMove;

    public DualMovePicker() {
        scoredMoves = new long[MAX_MOVES];
        offset = 0;
    }

    public DualMovePicker(EngineMoveList engineMoveList, int ply, int no) {
        scoredMoves = engineMoveList.getPickers();
        offset = engineMoveList.startIndexOfPicker(ply, no);
    }

    public void reset() {
        this.goodIndex = offset;
        this.goodEnd = offset;
        this.badStart = offset + MAX_MOVES - 1;
        this.badIndex = offset + MAX_MOVES - 1;
    }

    public void addGood(int move, int orderVal) {
        scoredMoves[goodEnd] = (((long) orderVal) << 32) | (move & 0xFFFFFFFFL);
        goodEnd++;
    }

    public void addBad(int move, int orderVal) {
        scoredMoves[badStart] = (((long) orderVal) << 32) | (move & 0xFFFFFFFFL);
        badStart--;
    }

    public void mergeBad() {
        for (int i = badStart + 1; i < badIndex + 1; i++) {
            scoredMoves[goodEnd] = scoredMoves[i & SIZE_PICKER_ARRAY_MASK];
            goodEnd++;
        }
        this.badStart = offset + MAX_MOVES - 1;
        this.badIndex = offset + MAX_MOVES - 1;
    }

    public boolean hasNextGood() {
        return goodIndex < goodEnd;
    }

    public int nextGood() {
        final long[] arr = this.scoredMoves;
        final int start = this.goodIndex;
        final int end = this.goodEnd;

        if (start < end - 1) {
            if (start < 0 || end > arr.length) {
                throw new IndexOutOfBoundsException();
            }
            int bestIdx = start;
            long best = arr[start & SIZE_PICKER_ARRAY_MASK];
            for (int i = start + 1; i < end; i++) {
                long curr = arr[i & SIZE_PICKER_ARRAY_MASK];
                if (curr > best) {
                    best = curr;
                    bestIdx = i;
                }
            }
            if (bestIdx != start) {
                arr[bestIdx] = arr[start & SIZE_PICKER_ARRAY_MASK];
                arr[start] = best;
            }
        }

        currentScoredMove = arr[start & SIZE_PICKER_ARRAY_MASK];
        this.goodIndex = start + 1;
        return (int) currentScoredMove;
    }

    public boolean hasNextBad() {
        return badIndex > badStart;
    }

    public int nextBad() {
        final long[] arr = this.scoredMoves;
        final int start = this.badIndex; // läuft von 255 rückwärts bis badStart + 1
        final int end = this.badStart;

        if (start > end + 1) {
            if (end < -1 || start >= arr.length) {
                throw new IndexOutOfBoundsException();
            }
            int bestIdx = start;
            long best = arr[start & SIZE_PICKER_ARRAY_MASK];
            for (int i = start - 1; i > end; i--) {
                long curr = arr[i & SIZE_PICKER_ARRAY_MASK];
                if (curr > best) {
                    best = curr;
                    bestIdx = i;
                }
            }
            if (bestIdx != start) {
                arr[bestIdx] = arr[start & SIZE_PICKER_ARRAY_MASK];
                arr[start] = best;
            }
        }

        currentScoredMove = arr[start & SIZE_PICKER_ARRAY_MASK];
        this.badIndex = start - 1;
        return (int) currentScoredMove;
    }

    public int getCurrentMove() {
        return (int) currentScoredMove;
    }

    public int getCurrentOrder() {
        return (int) (currentScoredMove >>> 32);
    }
}