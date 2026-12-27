package com.pelarikalcer.entity;

import com.pelarikalcer.Config;
import com.pelarikalcer.data.Gag;
import com.pelarikalcer.data.Lines;
import com.pelarikalcer.item.KalcerMedal;
import com.pelarikalcer.network.PkNet;
import com.pelarikalcer.registry.ModAttachments;
import com.pelarikalcer.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** One race between the runner and one player, run on the server from the runner's tick. */
public final class Race {
    static final int COUNT = 60, TIMEOUT = 20 * 120;
    static final double FINISH_R = 2.5;
    // pace on a 0.3 attribute: 5.5 m/s (a sprinting player does 5.6, sprint-jumping about 7), 6.4 m/s when he's
    // behind, 5.0 m/s when he's well ahead
    static final double BASE = 1.18, CATCH_UP = 1.27, EASE = 1.10;
    private static final Set<UUID> RACING = new HashSet<>();

    final UUID racer;
    final Vec3 start, finish;
    private final double length;
    private long t0;
    private boolean running;
    private int falseStarts, stuck, lastLead = 99, talkCooldown = 60;
    private Vec3 lastPlayer, lastRunner;
    private double bestProgress;

    private Race(UUID racer, Vec3 start, Vec3 finish) {
        this.racer = racer;
        this.start = start;
        this.finish = finish;
        this.length = horiz(start, finish);
    }

    public static boolean racing(ServerPlayer p) {
        return RACING.contains(p.getUUID());
    }

    /** Lays out a course from the runner, starting with the way the player is facing; null if nowhere works. */
    @Nullable
    static Race plan(Runner runner, ServerPlayer p) {
        ServerLevel level = (ServerLevel) runner.level();
        int min = Math.min(Config.RACE_MIN.get(), Config.RACE_MAX.get()), max = Math.max(Config.RACE_MIN.get(), Config.RACE_MAX.get());
        double dist = min + runner.rand.nextInt(max - min + 1);
        double look = Math.toRadians(p.getYRot());
        Vec3 from = p.position();
        Vec3 best = null;
        double bestScore = -1;
        for (int i = 0; i < 12; i++) {
            double a = look + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * (Math.PI / 6);
            double dx = -Math.sin(a), dz = Math.cos(a);
            double score = 0;
            int lastY = Integer.MIN_VALUE, steps = (int) (dist / 4);
            boolean ok = true;
            Vec3 end = null;
            for (int s = 1; s <= steps; s++) {
                int x = Mth.floor(from.x + dx * s * 4), z = Mth.floor(from.z + dz * s * 4);
                if (!level.hasChunkAt(new BlockPos(x, 0, z))) { ok = false; break; }
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                BlockPos ground = new BlockPos(x, y - 1, z);
                boolean wet = !level.getFluidState(ground).isEmpty() || !level.getFluidState(ground.above()).isEmpty();
                if (wet) score -= 3; else score += 1;
                if (lastY != Integer.MIN_VALUE && Math.abs(y - lastY) > 2) score -= 2;
                lastY = y;
                if (s == steps) {
                    if (wet) ok = false;
                    end = new Vec3(x + 0.5, y, z + 0.5);
                }
            }
            if (!ok || end == null) continue;
            if (i == 0) score += 4;   // prefer straight ahead
            if (score > bestScore) { bestScore = score; best = end; }
        }
        if (best == null || bestScore < (dist / 4) * 0.4) return null;
        return new Race(p.getUUID(), from, best);
    }

    private int runnerId;

    /** Until both are at the start line (he may be far off after a rematch) the countdown waits. */
    private boolean waiting = true;
    private int waited;

    void announce(Runner r, ServerPlayer p) {
        runnerId = r.getId();
        RACING.add(racer);
        running = false;
        waiting = true;
        lastPlayer = p.position();
        t0 = -1;
        send(p, 0, 0, 0, 0);
    }

    private void send(ServerPlayer p, int phase, int result, int reason, int time) {
        PacketDistributor.sendToPlayer(p, new PkNet.Race(runnerId, phase, start, finish, t0, result, reason, time));
    }

    void tick(Runner r) {
        ServerLevel level = (ServerLevel) r.level();
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(racer);
        if (p == null || p.level() != level || !p.isAlive() || p.isSpectator()) {
            finish(r, p, 3, Lines.R_TELEPORT);
            return;
        }
        long now = level.getGameTime();
        int foul = foul(p);
        if (!running) {
            // walk to the start line beside the player, then face the finish
            Vec3 spot = start.add(finish.subtract(start).multiply(1, 0, 1).normalize().yRot((float) (Math.PI / 2)).scale(2.2));
            double away = horiz(r.position(), spot);
            if (away > 0.8) {
                if (level.getGameTime() % 10 == 0) r.getNavigation().moveTo(spot.x, spot.y, spot.z, away > 8 ? Runner.PANIC_SPEED : 0.9);
            } else {
                r.getNavigation().stop();
                r.getLookControl().setLookAt(finish.x, finish.y + 1.5, finish.z);
            }
            if (waiting) {
                lastPlayer = p.position();
                if (++waited > 300 && away > 3) {   // can't get there: hop over
                    r.teleportTo(spot.x, spot.y, spot.z);
                    away = 0;
                }
                if (away <= 3 && horiz(p.position(), start) <= 4.5) {
                    waiting = false;
                    t0 = now;
                    send(p, 0, 0, 0, 0);
                } else if (waited % 100 == 0) send(p, 0, 0, 0, 0);
                return;
            }
            if (foul != Lines.R_NONE && foul != Lines.R_TELEPORT) { finish(r, p, 3, foul); return; }
            if (horiz(p.position(), start) > 4.5) {
                if (++falseStarts >= 3) { finish(r, p, 3, Lines.R_FALSE_START); return; }
                r.say(Lines.FALSE_START);
                t0 = now + 20;
                send(p, 0, 0, 0, 0);
            } else if (now - t0 >= COUNT) {
                running = true;
                t0 = now;
                r.setState(Runner.RACE);
                r.say(Lines.GO);
                send(p, 1, 0, 0, 0);
                lastRunner = r.position();
            }
            lastPlayer = p.position();
            return;
        }
        int time = (int) (now - t0);
        if (foul != Lines.R_NONE) { finish(r, p, 3, foul); return; }
        lastPlayer = p.position();
        boolean pDone = horiz(p.position(), finish) < FINISH_R && Math.abs(p.getY() - finish.y) < 4;
        boolean rDone = horiz(r.position(), finish) < FINISH_R && Math.abs(r.getY() - finish.y) < 4;
        if (pDone) { finish(r, p, 1, time); return; }
        if (rDone) { finish(r, p, 2, time); return; }
        if (time > TIMEOUT) { finish(r, p, 3, Lines.R_TIMEOUT); return; }
        run(r, p, time);
    }

    /** Head for a point on the course a little ahead, pacing against the player. */
    private void run(Runner r, ServerPlayer p, int time) {
        double rLeft = horiz(r.position(), finish), pLeft = horiz(p.position(), finish);
        double lead = pLeft - rLeft;   // positive: he's ahead
        double mod = lead < -6 ? CATCH_UP : lead > 10 ? EASE : BASE;
        if (time % 10 == 0 || r.getNavigation().isDone()) {
            double along = Math.min(length, length - rLeft + 18);
            Vec3 dir = finish.subtract(start).multiply(1, 0, 1).normalize();
            Vec3 aim = along >= length - 1 ? finish : start.add(dir.scale(along));
            int y = r.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(aim.x), Mth.floor(aim.z));
            if (along >= length - 1) y = (int) Math.round(finish.y);
            boolean ok = r.getNavigation().moveTo(aim.x, y, aim.z, mod);
            if (!ok) r.getMoveControl().setWantedPosition(aim.x, y, aim.z, mod);
        } else {
            r.getNavigation().setSpeedModifier(mod);
        }
        // stuck: no progress for 3 s -> a little hop forward over whatever is in the way
        double progress = length - rLeft;
        if (progress > bestProgress + 0.5) { bestProgress = progress; stuck = 0; }
        else if (++stuck > 60) {
            stuck = 0;
            Vec3 dir = finish.subtract(r.position()).multiply(1, 0, 1).normalize();
            Vec3 to = r.position().add(dir.scale(3));
            int y = r.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(to.x), Mth.floor(to.z));
            ((ServerLevel) r.level()).sendParticles(ParticleTypes.CLOUD, r.getX(), r.getY() + 0.2, r.getZ(), 8, 0.3, 0.1, 0.3, 0.02);
            r.teleportTo(to.x, y, to.z);
        }
        // trash talk when the lead changes hands, and now and then
        if (--talkCooldown <= 0) {
            int side = lead > 3 ? 1 : lead < -3 ? -1 : 0;
            if (side != 0 && side != lastLead) {
                r.say(side > 0 ? Lines.LEAD : Lines.BEHIND);
                lastLead = side;
                talkCooldown = 80;
            } else if (r.rand.nextInt(240) == 0 && side != 0) {
                r.say(side > 0 ? Lines.LEAD : Lines.BEHIND);
                talkCooldown = 100;
            }
        }
    }

    private int foul(ServerPlayer p) {
        if (p.isFallFlying()) return Lines.R_ELYTRA;
        if (p.isPassenger()) return Lines.R_RIDING;
        if (p.getAbilities().flying) return Lines.R_FLYING;
        if (p.hasEffect(MobEffects.MOVEMENT_SPEED)) return Lines.R_POTION;
        if (p.isAutoSpinAttack()) return Lines.R_TRIDENT;
        if (lastPlayer != null && p.position().distanceToSqr(lastPlayer) > 64) return Lines.R_TELEPORT;
        return Lines.R_NONE;
    }

    /** result 1: the player won, 2: he won, 3: foul (code = reason); for 1 and 2 code is the time. */
    private void finish(Runner r, @Nullable ServerPlayer p, int result, int code) {
        RACING.remove(racer);
        r.endRace();
        r.getNavigation().stop();
        ServerLevel level = (ServerLevel) r.level();
        int time = result == 3 ? 0 : code, reason = result == 3 ? code : 0;
        long now = level.getGameTime();
        if (result == 1) {
            r.setState(Runner.LOSE);
            r.say(Lines.HE_LOST);
            r.setBokong(r.getBokong() + 1);
            level.playSound(null, r.blockPosition(), ModSounds.GROW.get(), SoundSource.NEUTRAL, 1.0F, 1.0F);
        } else {
            r.setState(Runner.WIN);
            r.say(result == 3 ? Lines.FOUL : Lines.HE_WON);
        }
        if (p == null) return;
        Gag before = p.getData(ModAttachments.GAG);
        Gag after = result == 1 ? before.won(time, now) : before.lost(Config.MAX_BOKONG.get(), now);
        p.setData(ModAttachments.GAG, after);
        send(p, 2, result, reason, time);
        if (result == 1) KalcerMedal.award(p, before, after);
        else level.playSound(null, p.blockPosition(), ModSounds.GROW.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        if (result == 3) level.playSound(null, p.blockPosition(), ModSounds.FOUL.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        int kind = result == 1 ? Lines.PLAYER_WON : result == 2 ? Lines.PLAYER_LOST : Lines.FOULED;
        r.pendingTalk(p, kind, reason, 50);
    }

    /** The runner is gone mid-race (unloaded, killed): nobody wins. */
    void abandon(Runner r) {
        RACING.remove(racer);
        ServerPlayer p = r.level().getServer() == null ? null : r.level().getServer().getPlayerList().getPlayer(racer);
        if (p != null) {
            send(p, 2, 0, 0, 0);
            p.displayClientMessage(Component.translatable("pelarikalcer.race.abandoned"), true);
        }
    }

    static double horiz(Vec3 a, Vec3 b) {
        double dx = a.x - b.x, dz = a.z - b.z;
        return Math.sqrt(dx * dx + dz * dz);
    }
}
