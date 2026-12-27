package com.pelarikalcer.client;

import com.pelarikalcer.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;

/**
 * A little spring per wobbly backside. Bigger sizes are springier and less damped, so they keep jiggling longer.
 * Steps nudge it, landings slam it (with a boing), turning swings it sideways.
 */
public final class Jiggle {
    private Jiggle() {}

    public static final class Spring {
        float y, vy, oy, x, vx, ox;
        boolean ground = true;
        double lastVy;
        float lastYaw;
        int boingCooldown;

        public float value(float pt) { return Mth.lerp(pt, oy, y); }
        public float side(float pt) { return Mth.lerp(pt, ox, x); }
    }

    private static final Map<Integer, Spring> SPRINGS = new HashMap<>();

    @Nullable
    public static Spring get(Entity e) {
        return SPRINGS.get(e.getId());
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) { SPRINGS.clear(); return; }
        SPRINGS.keySet().removeIf(id -> {
            Entity e = mc.level.getEntity(id);
            return !(e instanceof LivingEntity le) || BokongLayer.level(le) <= 0;
        });
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof LivingEntity le)) continue;
            int lvl = BokongLayer.level(le);
            if (lvl <= 0) continue;
            Spring s = SPRINGS.computeIfAbsent(e.getId(), k -> new Spring());
            step(s, le, lvl);
        }
    }

    private static void step(Spring s, LivingEntity e, int lvl) {
        s.oy = s.y;
        s.ox = s.x;
        float k = 0.36F - 0.035F * lvl;          // stiffness
        float damp = 0.80F + 0.03F * lvl;        // velocity kept per tick
        // footsteps: a push at each stride
        float speed = e.walkAnimation.speed();
        float stride = Mth.sin(e.walkAnimation.position() * 0.6662F * 2);
        s.vy += stride * speed * 0.55F * (0.6F + 0.2F * lvl) * 0.2F;
        // turning swings it sideways
        float yaw = e.yBodyRot;
        float dYaw = Mth.wrapDegrees(yaw - s.lastYaw);
        s.lastYaw = yaw;
        s.vx += Mth.clamp(dYaw, -30, 30) * 0.012F;
        // landing
        boolean ground = e.onGround();
        double vy = e.getDeltaMovement().y;
        if (ground && !s.ground && s.lastVy < -0.25) {
            float hit = (float) Math.min(1.6, -s.lastVy);
            s.vy += hit * (2.2F + 0.5F * lvl);
            if (s.boingCooldown <= 0 && hit > 0.35F) {
                s.boingCooldown = 6;
                e.level().playLocalSound(e.getX(), e.getY(), e.getZ(), ModSounds.BOING.get(), SoundSource.PLAYERS,
                        Math.min(1F, 0.35F + hit * 0.4F), 1.35F - 0.09F * lvl, false);
            }
        }
        if (s.boingCooldown > 0) s.boingCooldown--;
        s.ground = ground;
        s.lastVy = vy;
        s.vy += -k * s.y;
        s.vy *= damp;
        s.y = Mth.clamp(s.y + s.vy, -4F, 4F);
        s.vx += -0.3F * s.x;
        s.vx *= damp;
        s.x = Mth.clamp(s.x + s.vx, -2F, 2F);
    }
}
