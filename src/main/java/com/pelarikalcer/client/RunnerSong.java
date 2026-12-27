package com.pelarikalcer.client;

import com.pelarikalcer.entity.Runner;
import com.pelarikalcer.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;

/**
 * His song, "Panggil Aku Pelari Kalcer" by Mister Kardus, follows the nearest runner around and loops. It fades with
 * distance (gone by about 32 blocks) and fades out smoothly when he leaves. Only one runner plays at a time.
 */
public final class RunnerSong extends AbstractTickableSoundInstance {
    static final double HEAR = 40;
    private static RunnerSong playing;

    private Runner runner;
    private float fade = 0.02F;
    private boolean leaving;

    private RunnerSong(Runner r) {
        super(ModSounds.THEME.get(), SoundSource.RECORDS, SoundInstance.createUnseededRandom());
        this.runner = r;
        this.looping = true;
        this.delay = 0;
        this.attenuation = Attenuation.LINEAR;
        this.relative = false;
        this.volume = fade;
        follow();
    }

    private void follow() {
        x = runner.getX();
        y = runner.getY() + 1.4;
        z = runner.getZ();
    }

    @Override
    public void tick() {
        if (runner.isRemoved() || leaving) {
            leaving = true;
            fade -= 0.05F;
            if (fade <= 0) { stop(); return; }
        } else {
            follow();
            fade = Math.min(1F, fade + 0.05F);
        }
        volume = Math.max(0.001F, fade);
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    /** Is the song audible now? Used to hold back the game's own music. */
    public static boolean audible() {
        Minecraft mc = Minecraft.getInstance();
        return playing != null && !playing.isStopped() && !playing.leaving && mc.player != null
                && mc.player.distanceToSqr(playing.runner) < 30 * 30;
    }

    public static void tickClient() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) { playing = null; return; }
        Runner nearest = nearest(mc);
        if (playing != null && (playing.isStopped() || !mc.getSoundManager().isActive(playing)) && !playing.leaving && playing.fade > 0.5F) {
            playing = null;   // the sound engine dropped it (e.g. sounds reloaded)
        }
        if (playing != null && playing.isStopped()) playing = null;
        if (nearest == null) {
            if (playing != null) playing.leaving = true;
            return;
        }
        if (playing != null && playing.runner != nearest && !playing.leaving) {
            // hand the song to the closer runner without restarting it
            playing.runner = nearest;
        }
        if (playing == null || playing.leaving) {
            playing = new RunnerSong(nearest);
            mc.getSoundManager().play(playing);
        }
    }

    @Nullable
    private static Runner nearest(Minecraft mc) {
        Runner best = null;
        double bd = HEAR * HEAR;
        for (Runner r : mc.level.getEntitiesOfClass(Runner.class, new AABB(mc.player.blockPosition()).inflate(HEAR))) {
            double d = r.distanceToSqr(mc.player);
            if (d < bd && r.isAlive()) { bd = d; best = r; }
        }
        return best;
    }
}
