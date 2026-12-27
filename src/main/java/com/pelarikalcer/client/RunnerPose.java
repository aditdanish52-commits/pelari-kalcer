package com.pelarikalcer.client;

import com.pelarikalcer.data.Lines;
import com.pelarikalcer.entity.Runner;
import com.pelarikalcer.entity.RunnerAnim;
import net.minecraft.util.Mth;

/**
 * One frame of the runner's body language: limb angles (radians), how far he leans and bobs, and how firmly each
 * hand holds its end of the towel. Poses are computed per state and blended, so every change of state is smooth.
 */
public final class RunnerPose {
    public float hx, hy, hz;              // head, on top of where he looks
    public float rax, ray, raz, lax, lay, laz;
    public float rlx, rlz, llx, llz;
    public float lean, roll, spin, bob;   // whole body: degrees forward, degrees sideways, degrees turn, pixels up
    public float rHold = 1, lHold = 1;    // towel ends in hand
    public boolean lookAround = true;

    private static final float PI = Mth.PI;

    public static RunnerPose of(Runner r, float partial, float age) {
        RunnerAnim a = r.anim;
        float pos = r.walkAnimation.position(partial), amt = Math.min(1F, r.walkAnimation.speed(partial));
        RunnerPose cur = compute(r, a.key, pos, amt, age);
        float t = a.blend(partial);
        if (t < 1F && a.prevKey != a.key) cur = compute(r, a.prevKey, pos, amt, age).lerp(cur, t);
        if (a.waving() && (RunnerAnim.state(a.key) == Runner.JOG || RunnerAnim.state(a.key) == Runner.IDLE)) {
            float w = Math.min(1F, Math.min(a.bubbleAge + partial, 45 - a.bubbleAge - partial) / 6F);
            RunnerPose wave = cur.copy();
            wave.rax = -2.75F;
            wave.raz = 0.25F + Mth.sin(age * 0.7F) * 0.35F;
            wave.ray = 0;
            wave.rHold = 0;
            cur = cur.lerp(wave, Mth.clamp(w, 0, 1));
        }
        return cur;
    }

    private static RunnerPose compute(Runner r, int key, float pos, float amt, float age) {
        RunnerPose p = new RunnerPose();
        int state = RunnerAnim.state(key);
        switch (state) {
            case Runner.RACE -> p.jog(pos, amt, age, 1.25F, 13F);
            case Runner.COUNTDOWN -> p.ready(age, amt, pos);
            case Runner.IDLE -> p.idle(r, age);
            case Runner.TALK -> p.talk(RunnerAnim.gesture(key), age);
            case Runner.WIN -> p.win(age);
            case Runner.LOSE -> p.lose(age, pos, amt);
            default -> p.jog(pos, amt, age, 1.0F, 7F);
        }
        return p;
    }

    /** Arms bent up to hold the towel ends, a short swing against the legs, a bounce in every stride. */
    private void jog(float pos, float amt, float age, float size, float leanMax) {
        float ph = pos * 0.62F;
        float c = Mth.cos(ph);
        rlx = c * 0.95F * size * amt;
        llx = -c * 0.95F * size * amt;
        rax = -0.6F - c * 0.3F * size * amt;
        lax = -0.6F + c * 0.3F * size * amt;
        raz = -0.26F;
        laz = 0.26F;
        ray = 0.1F * c * amt;
        lay = 0.1F * c * amt;
        bob = Math.abs(Mth.sin(ph)) * 1.1F * size * amt;
        lean = leanMax * amt;
        roll = Mth.sin(ph) * 1.6F * amt;
        hx = -Mth.DEG_TO_RAD * lean * 0.6F + Mth.sin(ph * 2) * 0.035F * amt;
        // standing still: a gentle breath
        float still = 1 - amt;
        rax += Mth.sin(age * 0.08F) * 0.03F * still;
        lax += Mth.sin(age * 0.08F) * 0.03F * still;
    }

    private void ready(float age, float amt, float pos) {
        if (amt > 0.2F) { jog(pos, amt, age, 0.9F, 6F); return; }   // still walking to the line
        rlx = -0.38F; llx = 0.32F;
        rax = -0.75F; lax = -0.45F; raz = -0.26F; laz = 0.26F;
        lean = 14F;
        bob = Math.abs(Mth.sin(age * 0.32F)) * 0.7F;
        hx = -0.25F;
        lookAround = false;
    }

    private void idle(Runner r, float age) {
        rax = -0.32F; lax = -0.32F; raz = -0.2F; laz = 0.2F;
        rax += Mth.sin(age * 0.08F) * 0.03F;
        lax += Mth.sin(age * 0.08F + 0.5F) * 0.03F;
        // every eight seconds or so, a big overhead stretch with a lean to each side
        float cyc = (age + r.getId() * 37) % 160F;
        if (cyc < 56) {
            float s = cyc / 56F;
            float up = Mth.sin(Math.min(1F, s * 1.6F) * PI * 0.5F) * (s > 0.82F ? 1 - (s - 0.82F) / 0.18F : 1);
            rax = Mth.lerp(up, rax, -2.95F);
            lax = Mth.lerp(up, lax, -2.95F);
            raz = Mth.lerp(up, raz, 0.18F);
            laz = Mth.lerp(up, laz, -0.18F);
            roll = Mth.sin(s * PI * 2) * 9F * up;
            hx = -0.25F * up;
            rHold = 1 - up;
            lHold = 1 - up;
        }
    }

    private void talk(int g, float age) {
        lax = -0.38F; laz = 0.22F;
        rax = -0.38F; raz = -0.22F;
        switch (g) {
            case Lines.POINT -> {
                rax = -1.4F + Mth.sin(age * 0.45F) * 0.09F; ray = -0.45F; raz = 0.1F; rHold = 0;
                lax = -0.1F; laz = 0.55F; lHold = 0.2F;
                hx = 0.05F;
            }
            case Lines.FLEX -> {
                float pump = Mth.sin(age * 0.35F) * 0.16F;
                raz = 1.35F + pump; laz = -1.35F - pump; rax = -0.25F; lax = -0.25F;
                rHold = 0; lHold = 0;
                hx = -0.2F; lean = -4F;
            }
            case Lines.LAUGH -> {
                rax = -0.62F; lax = -0.62F; raz = -0.38F; laz = 0.38F;
                hx = -0.38F + Mth.sin(age * 1.3F) * 0.07F;
                bob = Math.abs(Mth.sin(age * 0.65F)) * 0.6F;
                lean = -5F;
                roll = Mth.sin(age * 0.65F) * 2F;
            }
            case Lines.WIPE -> {
                rax = -2.35F; ray = 0.45F; raz = -0.3F + Mth.sin(age * 0.32F) * 0.16F;
                hx = -0.12F; hz = 0.06F;
            }
            case Lines.SHRUG -> {
                float s = Mth.sin(age * 0.12F) * 0.08F;
                rax = -0.45F; lax = -0.45F; raz = 0.6F + s; laz = -0.6F - s;
                rHold = 0.3F; lHold = 0.3F;
                hz = 0.2F; hx = 0.05F;
            }
            case Lines.SULK -> {
                rax = 0.05F; lax = 0.05F; raz = 0.05F; laz = -0.05F;
                hx = 0.55F + Mth.sin(age * 0.07F) * 0.04F;
                lean = 5F;
                rHold = 0.4F; lHold = 0.4F;
                lookAround = false;
            }
            default -> {   // talking with his right hand
                rax = -1.0F + Mth.sin(age * 0.24F) * 0.24F;
                ray = Mth.sin(age * 0.13F) * 0.3F;
                raz = -0.1F;
                rHold = 0;
                hx = Mth.sin(age * 0.3F) * 0.07F;
            }
        }
    }

    private void win(float age) {
        float hop = Mth.sin(age * 0.36F);
        bob = Math.abs(hop) * 3.2F;
        rax = -2.9F; lax = -2.9F;
        raz = 0.25F + hop * 0.3F; laz = -0.25F + hop * 0.3F;
        rlx = hop * 0.45F; llx = -hop * 0.45F;
        spin = Mth.sin(age * 0.18F) * 28F;
        hx = -0.3F;
        rHold = 0; lHold = 0;
        lookAround = false;
    }

    private void lose(float age, float pos, float amt) {
        if (amt > 0.2F) {   // trudging over to talk
            jog(pos, amt * 0.6F, age, 0.6F, 4F);
            hx = 0.4F;
            return;
        }
        lean = 30F;
        rax = -0.42F; lax = -0.42F; raz = -0.12F; laz = 0.12F;
        rlz = 0.1F; llz = -0.1F;
        hx = -0.45F;
        bob = Mth.sin(age * 0.55F) * 0.45F;
        rHold = 0.5F; lHold = 0.5F;
        lookAround = false;
    }

    RunnerPose copy() {
        return lerp(this, 0);
    }

    RunnerPose lerp(RunnerPose o, float t) {
        RunnerPose p = new RunnerPose();
        p.hx = Mth.lerp(t, hx, o.hx); p.hy = Mth.lerp(t, hy, o.hy); p.hz = Mth.lerp(t, hz, o.hz);
        p.rax = Mth.lerp(t, rax, o.rax); p.ray = Mth.lerp(t, ray, o.ray); p.raz = Mth.lerp(t, raz, o.raz);
        p.lax = Mth.lerp(t, lax, o.lax); p.lay = Mth.lerp(t, lay, o.lay); p.laz = Mth.lerp(t, laz, o.laz);
        p.rlx = Mth.lerp(t, rlx, o.rlx); p.rlz = Mth.lerp(t, rlz, o.rlz); p.llx = Mth.lerp(t, llx, o.llx); p.llz = Mth.lerp(t, llz, o.llz);
        p.lean = Mth.lerp(t, lean, o.lean); p.roll = Mth.lerp(t, roll, o.roll); p.spin = Mth.lerp(t, spin, o.spin); p.bob = Mth.lerp(t, bob, o.bob);
        p.rHold = Mth.lerp(t, rHold, o.rHold); p.lHold = Mth.lerp(t, lHold, o.lHold);
        p.lookAround = t < 0.5F ? lookAround : o.lookAround;
        return p;
    }
}
