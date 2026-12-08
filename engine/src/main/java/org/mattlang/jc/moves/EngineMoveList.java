package org.mattlang.jc.moves;

import org.mattlang.jc.Constants;
import org.mattlang.jc.engine.MoveList;

import static org.mattlang.jc.Constants.MAX_PLY_INDEX;

public final class EngineMoveList {
    public static final int MAX_MOVES_PER_PLY = Constants.MAX_MOVES;
    public static final int SIZE_PICKER_ARRAY = 2 * MAX_PLY_INDEX * MAX_MOVES_PER_PLY;

    // Einmalig beim Start des Such-Threads allokiert!
    public final MoveList moveList = new MoveList();
    public final long[] pickers = new long[SIZE_PICKER_ARRAY];

    public long[] getPickers() {
        return pickers;
    }

    public static int startIndexOfPicker(int ply, int no) {
        return ((ply << 1) + (no - 1)) << 8; // Entspricht: (ply * 2 + (no - 1)) * 256
    }

}
