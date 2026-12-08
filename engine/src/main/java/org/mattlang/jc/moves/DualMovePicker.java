package org.mattlang.jc.moves;


import java.util.Objects;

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
        offset = EngineMoveList.startIndexOfPicker(ply, no);
        Objects.checkFromIndexSize(offset, MAX_MOVES, scoredMoves.length);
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

        if (start < 0 || end > arr.length || start >= end) {
            throw new IndexOutOfBoundsException();
        }

        int bestIdx = start;
        long best = arr[start]; // kein Check nötig!
        for (int i = start + 1; i < end; i++) {
            long curr = arr[i]; // kein Check und keine AND-Maske nötig!
            if (curr > best) {
                best = curr;
                bestIdx = i;
            }
        }
        if (bestIdx != start) {
            arr[bestIdx] = arr[start];
            arr[start] = best;
        }

        currentScoredMove = best;
        this.goodIndex = start + 1;
        return (int) best;
    }

    public boolean hasNextBad() {
        return badIndex > badStart;
    }

    public int nextBad() {
        final long[] arr = this.scoredMoves;
// Vorwärts-Schleife von (badStart + 1) bis einschließlich badIndex:
        final int first = this.badStart + 1;
        final int last = this.badIndex;
        if (first < 0 || last >= arr.length || first > last) {
            throw new IndexOutOfBoundsException();
        }
        int bestIdx = last;
        long best = arr[last];
        for (int i = first; i < last; i++) {
            long curr = arr[i];
            if (curr > best) {
                best = curr;
                bestIdx = i;
            }
        }
        if (bestIdx != last) {
            arr[bestIdx] = arr[last];
            arr[last] = best;
        }
        currentScoredMove = best;
        this.badIndex = last - 1;
        return (int) best;
    }

    public int getCurrentMove() {
        return (int) currentScoredMove;
    }

    public int getCurrentOrder() {
        return (int) (currentScoredMove >>> 32);
    }
}