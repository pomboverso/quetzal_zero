package com.rama.quetzal_zero.helpers;

import android.os.Handler;
import android.os.SystemClock;

/** Pausable countdown shared by the timer page. */
public final class Countdown implements Runnable {
    public interface Listener {
        void onTick(long leftMs);

        void onFinish();
    }

    private final Handler handler = new Handler();
    private final Listener listener;
    private boolean running;
    private long remainingMs;
    private long startTime;

    public Countdown(Listener listener) {
        this.listener = listener;
    }

    public boolean isRunning() {
        return running;
    }

    public long getRemainingMs() {
        return remainingMs;
    }

    /** Stops and loads a new duration. */
    public void set(long ms) {
        stop();
        remainingMs = ms;
    }

    public void start() {
        if (remainingMs <= 0) return;
        handler.removeCallbacks(this);
        running = true;
        startTime = SystemClock.elapsedRealtime();
        handler.post(this);
    }

    public void pause() {
        if (!running) return;
        remainingMs -= SystemClock.elapsedRealtime() - startTime;
        stop();
    }

    public void stop() {
        running = false;
        handler.removeCallbacks(this);
    }

    @Override
    public void run() {
        if (!running) return;
        long left = remainingMs - (SystemClock.elapsedRealtime() - startTime);
        if (left <= 0) {
            running = false;
            remainingMs = 0;
            listener.onFinish();
            return;
        }
        listener.onTick(left);
        handler.postDelayed(this, 50);
    }
}
