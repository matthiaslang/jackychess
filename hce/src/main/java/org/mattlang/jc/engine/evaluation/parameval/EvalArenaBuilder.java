package org.mattlang.jc.engine.evaluation.parameval;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.mattlang.jc.engine.evaluation.evaltables.Pattern;
import org.mattlang.jc.engine.evaluation.parameval.functions.ArrayFunction;

/**
 * Packs multiple Patterns and ArrayFunctions into a single contiguous int[]
 * to maximize L1 data cache locality and minimize object/pointer overhead.
 */
public final class EvalArenaBuilder {

    private final List<int[]> chunks = new ArrayList<>();
    private final List<Consumer<int[]>> binders = new ArrayList<>();
    private int currentOffset = 0;

    /**
     * Registers a Pattern and provides the packed instance via callback once build() is called.
     */
    public EvalArenaBuilder addPattern(Pattern source, Consumer<Pattern> targetSetter) {
        int[] data = source.getRawDataArray(); // 64 ints

        int offsetBlack = appendChunk(data);

        binders.add(arena -> targetSetter.accept(new Pattern(arena, offsetBlack, offsetBlack+64)));
        return this;
    }

    /**
     * Registers an ArrayFunction and provides the packed instance via callback once build() is called.
     */
    public EvalArenaBuilder addFunction(ArrayFunction source, Consumer<ArrayFunction> targetSetter) {
        int[] vals = source.getRawArray();
        int offset = appendChunk(vals);
        int size = vals.length;

        binders.add(arena -> targetSetter.accept(new ArrayFunction(arena, offset, size)));
        return this;
    }

    private int appendChunk(int[] data) {
        int startOffset = currentOffset;
        chunks.add(data);
        currentOffset += data.length;
        return startOffset;
    }

    /**
     * Allocates the single contiguous arena array, copies all data into it,
     * and binds all packed Pattern and ArrayFunction instances.
     */
    public int[] build() {
        int[] arena = new int[currentOffset];
        int pos = 0;
        for (int[] chunk : chunks) {
            System.arraycopy(chunk, 0, arena, pos, chunk.length);
            pos += chunk.length;
        }
        for (Consumer<int[]> binder : binders) {
            binder.accept(arena);
        }
        return arena;
    }

//
//    EvalArenaBuilder builder = new EvalArenaBuilder();
//
//builder.addPattern(pawnPst, p -> this.pawnPst = p)
//            .addPattern(knightPst, p -> this.knightPst = p)
//            .addPattern(bishopPst, p -> this.bishopPst = p)
//            // ... weitere Patterns ...
//            .addFunction(knightMobility, f -> this.knightMobility = f)
//            .addFunction(rookMobility, f -> this.rookMobility = f)
//            .addFunction(kingSafety, f -> this.kingSafety = f);
//
//// Baut das eine große int[] und tauscht alle Referenzen aus:
//builder.build();
}
