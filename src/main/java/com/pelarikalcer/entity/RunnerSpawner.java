package com.pelarikalcer.entity;

import com.pelarikalcer.Config;
import com.pelarikalcer.PelariKalcer;
import com.pelarikalcer.data.Gag;
import com.pelarikalcer.registry.ModAttachments;
import com.pelarikalcer.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Random;

/**
 * Brings the runner by now and then, like the wandering trader: every 20 seconds of daylight each player in the
 * Overworld has a small chance of him jogging in from 30 to 50 blocks away, if he isn't around already. Also shrinks
 * a player's butt back over time.
 */
@EventBusSubscriber(modid = PelariKalcer.MODID)
public final class RunnerSpawner {
    private RunnerSpawner() {}

    private static final Random R = new Random();

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (!Config.SPAWNING.get()) return;
        ServerLevel level = event.getServer().getLevel(Level.OVERWORLD);
        if (level == null || level.getGameTime() % 400 != 0 || !level.isDay()) return;
        if (!level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return;
        double chance = 1.0 / (3.0 * Config.SPAWN_MINUTES.get());
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || R.nextDouble() > chance) continue;
            if (!level.getEntitiesOfClass(Runner.class, new AABB(p.blockPosition()).inflate(128)).isEmpty()) continue;
            trySpawn(level, p);
        }
    }

    public static boolean trySpawn(ServerLevel level, ServerPlayer p) {
        for (int i = 0; i < 12; i++) {
            double a = R.nextDouble() * Math.PI * 2, d = 30 + R.nextDouble() * 20;
            int x = Mth.floor(p.getX() + Math.cos(a) * d), z = Mth.floor(p.getZ() + Math.sin(a) * d);
            if (!level.hasChunkAt(new BlockPos(x, 0, z))) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos at = new BlockPos(x, y, z);
            if (!Runner.isSpawnSurface(level, at.below()) || !level.canSeeSky(at) || !level.getFluidState(at).isEmpty()) continue;
            Runner r = ModEntities.RUNNER.get().create(level);
            if (r == null) return false;
            r.moveTo(x + 0.5, y, z + 0.5, R.nextFloat() * 360, 0);
            if (!level.noCollision(r)) continue;
            r.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
            level.addFreshEntity(r);
            return true;
        }
        return false;
    }

    @SubscribeEvent
    public static void playerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 100 != 0) return;
        Gag g = p.getData(ModAttachments.GAG);
        long now = p.level().getGameTime();
        if (g.bokong() > 0 && now - g.changedAt() >= Config.SHRINK_MINUTES.get() * 1200L) p.setData(ModAttachments.GAG, g.withBokong(g.bokong() - 1, now));
        else if (g.bokong() > 0 && g.changedAt() > now) p.setData(ModAttachments.GAG, g.withBokong(g.bokong(), now));   // a world with a reset clock
    }
}
