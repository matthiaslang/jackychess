package org.mattlang.jc.engine.evaluation.parameval.functions;

import org.mattlang.jc.engine.evaluation.parameval.MgEgScore;

import java.util.Arrays;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * A function which is backed by an array to lookup the values.
 */
public final class ArrayFunction {

    private final int[] sharedVals;
    private final int offset;
    private final int size;

    public ArrayFunction(int[] funVals) {
        this.sharedVals = funVals;
        offset = 0;
        size = funVals.length;
    }

    // Konstruktor für gepacktes Flat-Array
    public ArrayFunction(int[] sharedVals, int offset, int size) {
        Objects.checkFromIndexSize(offset, size, sharedVals.length);
        this.sharedVals = sharedVals;
        this.offset = offset;
        this.size = size;
    }

    public int calc(int x) {
        return sharedVals[offset + x];
    }

    public static ArrayFunction parse(String data) {

        String[] splittedVals = data.split(",");
        int[] funVals = new int[splittedVals.length];
        int i = 0;
        for (String part : splittedVals) {
            funVals[i++] = Integer.parseInt(part.trim());
        }
        return new ArrayFunction(funVals);
    }

    public String convertDataToString() {
        return Arrays.stream(sharedVals, offset, offset + size)
                .mapToObj(v -> String.format("%1$4s", v))
                .collect(Collectors.joining(", "));
    }

    public ArrayFunction copy() {
        return ArrayFunction.parse(convertDataToString());
    }

    public int getSize() {
        return size;
    }

    public void setVal(int index, int val) {
        sharedVals[offset + index] = val;
    }

    public static ArrayFunction combine(ArrayFunction funMG, ArrayFunction funEG) {
        return new ArrayFunction(combineArr(funMG, funEG));
    }

    public static int[] combineArr(ArrayFunction funMG, ArrayFunction funEG) {
        int combinedSize = Math.max(funEG.getSize(), funMG.getSize());
        int[] vals = new int[combinedSize];
        for (int i = 0; i < combinedSize; i++) {
            int valMg = i < funMG.getSize() ? funMG.calc(i) : 0;
            int valEg = i < funEG.getSize() ? funEG.calc(i) : 0;
            vals[i] = MgEgScore.createMgEgScore(valMg, valEg);
        }
        return vals;
    }

    /**
     * experimental: linear interpolates all values of the function.
     * <p>
     * use apache commons math spline interpolation instead...!!!
     */
    public void linearInterpolate() {
        for (int i = 0; i < getSize(); i++) {
            if (i + 2 < getSize()) {
                int mid = calc(i + 1);

                int x1 = i;
                int x = i + 1;
                int x2 = i + 2;

                int y = interpolate(x1, x, x2);
                setVal(x, y);

            }
        }
    }

    private int interpolate(int x1, int x, int x2) {
        int y1 = calc(x1);
        int y2 = calc(x2);
        return y1 + (y2 - y1) / (x2 - x1) * (x - x1);
    }

    public int[] getRawArray() {
        return Arrays.copyOfRange(sharedVals, offset, offset + size);
    }
}
