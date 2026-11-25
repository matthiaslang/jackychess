package org.mattlang.jc;

import java.time.Duration;
import java.time.temporal.ChronoUnit;

public class StopWatch {

    public static final long MILLION = 1000_000L;
    private long start = System.nanoTime();
    private long stop;

    public void start() {
        start = System.nanoTime();
    }

    public void stop() {
        stop = System.nanoTime();
    }

    public long getDurationMillis() {
        return (stop - start) / MILLION;
    }

    @Override
    public String toString() {
        return getDuration().toString();
    }

    public Duration getDuration() {
        return Duration.of(stop - start, ChronoUnit.NANOS);
    }

    public long getCurrDurationMillis() {
        return (System.nanoTime() - start) / MILLION;
    }

    public String getFormattedDuration() {
        return formatDuration(getDuration());
    }

    public String getFormattedCurrDuration() {
        Duration d = Duration.of(getCurrDurationMillis(), ChronoUnit.MILLIS);
        return formatDuration(d);
    }

    public static String formatDuration(Duration duration) {

        int millis = duration.getNano() / 1_000_000;
        long seconds = duration.getSeconds();
        long absSeconds = Math.abs(seconds);
        String positive = String.format(
                "%d:%02d:%02d,%03d",
                absSeconds / 3600,
                (absSeconds % 3600) / 60,
                absSeconds % 60,
                millis);
        return seconds < 0 ? "-" + positive : positive;
    }

    private long lastTimeElapsedMeasure = 0;

    public boolean timeElapsed(int millis) {
        long nanos = millis * MILLION;
        long now = System.nanoTime();
        if (lastTimeElapsedMeasure == 0) {
            if (now - start > nanos) {
                lastTimeElapsedMeasure = now;
                return true;
            }
        } else {
            if (now - lastTimeElapsedMeasure > nanos) {
                lastTimeElapsedMeasure = now;
                return true;
            }
        }
        return false;
    }
}
