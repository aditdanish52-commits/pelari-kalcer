package com.pelarikalcer.entity;

import com.pelarikalcer.data.Lines;

/**
 * Client-side animation memory for one runner (plain data, safe on a server): which pose he is in, which he is
 * blending from, and how long his speech bubble has been up.
 */
public final class RunnerAnim {
    public static final int BLEND = 7;
    private static final int[] CYCLE = {Lines.TALK, Lines.POINT, Lines.SHRUG, Lines.WIPE, Lines.TALK, Lines.FLEX};

    public int key = -1, prevKey = -1, blendTicks = BLEND;
    public int bubble, bubbleAge = 999;
    public float lastBounce;

    public static int state(int key) { return key >> 4; }
    public static int gesture(int key) { return key & 15; }

    void tick(Runner r) {
        int state = r.getState();
        int g = 0;
        // while the dialogue screen is open he acts out its lines, whatever he was doing
        if (r.clientGesture >= 0) state = Runner.TALK;
        if (state == Runner.TALK) g = r.clientGesture >= 0 ? r.clientGesture : CYCLE[(r.tickCount / 70) % CYCLE.length];
        int k = state << 4 | g;
        if (key < 0) { key = prevKey = k; }
        else if (k != key) { prevKey = key; key = k; blendTicks = 0; }
        else if (blendTicks < BLEND) blendTicks++;
        int b = r.getBubble();
        if (b != bubble) { bubble = b; bubbleAge = 0; } else bubbleAge++;
    }

    /** 0..1 eased progress from the previous pose to the current one. */
    public float blend(float partial) {
        float t = Math.min(1F, (blendTicks + partial) / BLEND);
        return t * t * (3 - 2 * t);
    }

    public boolean waving() {
        return bubbleAge < 45 && ((bubble >> 4) & 0xFF) == Lines.GREET && bubble != 0;
    }
}
