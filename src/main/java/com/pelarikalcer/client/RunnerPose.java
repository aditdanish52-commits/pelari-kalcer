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
    public float rex, rey, rez, lex, ley, lez;   // forearms: elbow bend (forward), twist, sideways
    public float rlx, rlz, llx, llz;
    public float rk, lk;                  // knee bend (back)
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
            wave.rax = -0.35F;          // upper arm out to the side, forearm up, waving from the elbow
            wave.raz = 1.2F;
            wave.ray = 0;
            wave.rex = 0;
            wave.rey = 0;
            wave.rez = 1.35F + Mth.sin(age * 0.7F) * 0.45F;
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

    /**
     * A real running stride: the thighs swing, each knee folds right up as its leg comes through and straightens to
     * land, the arms pump from the shoulder with the elbows bent (hands still on the towel), the body bounces twice
     * a stride and rolls with it.
     */
    private void jog(float pos, float amt, float age, float size, float leanMax) {
        float ph = pos * 0.62F;
        float c = Mth.cos(ph), s = Mth.sin(ph);
        rlx = (c * 0.85F * size - 0.12F) * amt;
        llx = (-c * 0.85F * size - 0.12F) * amt;
        // a leg is coming forward while sin > 0 (right) / < 0 (left): fold the knee, most at mid-swing
        float kick = 1.3F * size;
        rk = 0.04F + (0.1F + kick * (float) Math.pow(Math.max(0, s), 1.4)) * amt;
        lk = 0.04F + (0.1F + kick * (float) Math.pow(Math.max(0, -s), 1.4)) * amt;
        rax = -0.2F - c * 0.5F * size * amt;
        lax = -0.2F + c * 0.5F * size * amt;
        rex = 1.25F + 0.3F * c * amt;
        lex = 1.25F - 0.3F * c * amt;
        raz = -0.08F; laz = 0.08F;
        rey = -0.3F; ley = 0.3F;
        ray = 0.12F * c * amt;
        lay = 0.12F * c * amt;
        bob = Math.abs(c) * 1.2F * size * amt;
        lean = leanMax * amt;
        roll = s * 1.8F * amt;
        hx = -Mth.DEG_TO_RAD * lean * 0.6F + Mth.sin(ph * 2) * 0.035F * amt;
        // standing still: a gentle breath
        float still = 1 - amt;
        rax += Mth.sin(age * 0.08F) * 0.03F * still;
        lax += Mth.sin(age * 0.08F) * 0.03F * still;
    }

    /** Hands on the towel, elbows bent, standing easy. */
    private void holding() {
        rax = -0.12F; lax = -0.12F; raz = -0.05F; laz = 0.05F;
        rex = 1.2F; lex = 1.2F; rey = -0.35F; ley = 0.35F;
        rk = 0.04F; lk = 0.04F;
    }

    /** Crouched sprint start: front knee bent, back leg pushing, arms cocked. */
    private void ready(float age, float amt, float pos) {
        if (amt > 0.2F) { jog(pos, amt, age, 0.9F, 6F); return; }   // still walking to the line
        rlx = -0.55F; rk = 0.65F;
        llx = 0.4F; lk = 0.45F;
        rax = 0.3F; rex = 1.3F; lax = -0.6F; lex = 1.45F;
        raz = -0.08F; laz = 0.08F; rey = -0.3F; ley = 0.3F;
        lean = 18F;
        bob = -0.9F + Mth.sin(age * 0.32F) * 0.25F;
        hx = -0.3F;
        lookAround = false;
    }

    private void idle(Runner r, float age) {
        holding();
        rax += Mth.sin(age * 0.08F) * 0.03F;
        lax += Mth.sin(age * 0.08F + 0.5F) * 0.03F;
        // every eight seconds or so, a big overhead stretch with a lean to each side
        float cyc = (age + r.getId() * 37) % 160F;
        if (cyc < 56) {
            float st = cyc / 56F;
            float up = Mth.sin(Math.min(1F, st * 1.6F) * PI * 0.5F) * (st > 0.82F ? 1 - (st - 0.82F) / 0.18F : 1);
            rax = Mth.lerp(up, rax, -2.95F);
            lax = Mth.lerp(up, lax, -2.95F);
            raz = Mth.lerp(up, raz, 0.18F);
            laz = Mth.lerp(up, laz, -0.18F);
            rex = Mth.lerp(up, rex, 0.1F);
            lex = Mth.lerp(up, lex, 0.1F);
            rey = Mth.lerp(up, rey, 0);
            ley = Mth.lerp(up, ley, 0);
            roll = Mth.sin(st * PI * 2) * 9F * up;
            hx = -0.25F * up;
            rHold = 1 - up;
            lHold = 1 - up;
        }
    }

    private void talk(int g, float age) {
        holding();
        switch (g) {
            case Lines.POINT -> {   // arm straight out at you, other hand on his hip
                rax = -1.45F + Mth.sin(age * 0.45F) * 0.09F; ray = -0.45F; raz = 0.1F;
                rex = 0.08F; rey = 0; rHold = 0;
                lax = 0.15F; laz = -0.55F; lex = 0.35F; ley = 0; lez = 1.4F; lHold = 0;
                hx = 0.05F;
            }
            case Lines.FLEX -> {    // double biceps
                float pump = Mth.sin(age * 0.35F) * 0.16F;
                raz = 1.35F + pump; laz = -1.35F - pump; rax = -0.25F; lax = -0.25F;
                rex = 0; lex = 0; rey = 0; ley = 0;
                rez = 1.75F + pump * 1.5F; lez = -1.75F - pump * 1.5F;
                rHold = 0; lHold = 0;
                hx = -0.2F; lean = -4F;
            }
            case Lines.LAUGH -> {   // holding his belly
                rax = -0.3F; lax = -0.3F; raz = -0.1F; laz = 0.1F;
                rex = 1.55F; lex = 1.55F; rey = -0.75F; ley = 0.75F;
                rk = 0.12F; lk = 0.12F;
                hx = -0.38F + Mth.sin(age * 1.3F) * 0.07F;
                bob = Math.abs(Mth.sin(age * 0.65F)) * 0.6F;
                lean = -5F;
                roll = Mth.sin(age * 0.65F) * 2F;
            }
            case Lines.WIPE -> {    // mopping his forehead with the towel end
                rax = -2.05F; ray = 0.35F; raz = -0.25F;
                rex = 1.75F; rey = -0.45F + Mth.sin(age * 0.32F) * 0.3F;
                hx = -0.12F; hz = 0.06F;
            }
            case Lines.SHRUG -> {   // forearms out, palms up
                float sh = Mth.sin(age * 0.12F) * 0.08F;
                rax = -0.05F; lax = -0.05F; raz = 0.22F + sh; laz = -0.22F - sh;
                rex = 1.45F; lex = 1.45F; rey = 0.8F; ley = -0.8F;
                rHold = 0.3F; lHold = 0.3F;
                hz = 0.2F; hx = 0.05F;
            }
            case Lines.SULK -> {
                rax = 0.05F; lax = 0.05F; raz = 0.05F; laz = -0.05F;
                rex = 0.25F; lex = 0.25F; rey = -0.3F; ley = 0.3F;
                rk = 0.1F; lk = 0.1F;
                hx = 0.55F + Mth.sin(age * 0.07F) * 0.04F;
                lean = 5F;
                rHold = 0.4F; lHold = 0.4F;
                lookAround = false;
            }
            default -> {   // talking with his right hand, the forearm doing the work
                rax = -0.45F + Mth.sin(age * 0.24F) * 0.2F;
                ray = Mth.sin(age * 0.13F) * 0.25F;
                raz = -0.1F;
                rex = 1.1F + Mth.sin(age * 0.37F) * 0.35F;
                rey = -0.2F + Mth.sin(age * 0.19F) * 0.3F;
                rHold = 0;
                hx = Mth.sin(age * 0.3F) * 0.07F;
            }
        }
    }

    /** Jumping for joy, arms up in a V, landing on bent knees between hops. */
    private void win(float age) {
        float hop = Mth.sin(age * 0.36F);
        float air = Math.abs(hop), land = 1 - air;
        bob = air * 3.4F - land * 0.9F;
        rax = -2.9F; lax = -2.9F;
        raz = 0.3F + hop * 0.25F; laz = -0.3F + hop * 0.25F;
        rex = 0.3F + land * 0.4F; lex = 0.3F + land * 0.4F;
        rlx = -land * 0.45F + air * 0.1F; llx = rlx;
        rk = 0.15F + land * 0.85F; lk = rk;
        spin = Mth.sin(age * 0.18F) * 28F;
        hx = -0.3F;
        rHold = 0; lHold = 0;
        lookAround = false;
    }

    /** Out of breath: bent over, hands on his knees. */
    private void lose(float age, float pos, float amt) {
        if (amt > 0.2F) {   // trudging over to talk
            jog(pos, amt * 0.6F, age, 0.6F, 4F);
            hx = 0.4F;
            return;
        }
        lean = 32F;
        rlx = -0.4F; llx = -0.4F; rk = 0.7F; lk = 0.7F;
        rlz = 0.1F; llz = -0.1F;
        rax = -0.75F; lax = -0.75F; raz = 0.05F; laz = -0.05F;
        rex = 0.2F; lex = 0.2F;
        hx = -0.5F;
        bob = -1.6F + Mth.sin(age * 0.55F) * 0.45F;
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
        p.rex = Mth.lerp(t, rex, o.rex); p.rey = Mth.lerp(t, rey, o.rey); p.rez = Mth.lerp(t, rez, o.rez);
        p.lex = Mth.lerp(t, lex, o.lex); p.ley = Mth.lerp(t, ley, o.ley); p.lez = Mth.lerp(t, lez, o.lez);
        p.rk = Mth.lerp(t, rk, o.rk); p.lk = Mth.lerp(t, lk, o.lk);
        p.rlx = Mth.lerp(t, rlx, o.rlx); p.rlz = Mth.lerp(t, rlz, o.rlz); p.llx = Mth.lerp(t, llx, o.llx); p.llz = Mth.lerp(t, llz, o.llz);
        p.lean = Mth.lerp(t, lean, o.lean); p.roll = Mth.lerp(t, roll, o.roll); p.spin = Mth.lerp(t, spin, o.spin); p.bob = Mth.lerp(t, bob, o.bob);
        p.rHold = Mth.lerp(t, rHold, o.rHold); p.lHold = Mth.lerp(t, lHold, o.lHold);
        p.lookAround = t < 0.5F ? lookAround : o.lookAround;
        return p;
    }
}
