package com.pelarikalcer.entity;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.pelarikalcer.PelariKalcer;
import com.pelarikalcer.data.Gag;
import com.pelarikalcer.item.KalcerMedal;
import com.pelarikalcer.registry.ModAttachments;
import com.pelarikalcer.registry.ModEntities;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * /pelarikalcer summon: bring him over now (5 blocks in front of you).
 * /pelarikalcer stats: your record.
 * /pelarikalcer bokong &lt;players&gt; &lt;size&gt;: set a butt size (operators).
 */
@EventBusSubscriber(modid = PelariKalcer.MODID)
public final class PkCommand {
    private PkCommand() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("pelarikalcer")
                .then(Commands.literal("summon").requires(s -> s.hasPermission(2)).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    ServerLevel level = p.serverLevel();
                    Runner r = ModEntities.RUNNER.get().create(level);
                    if (r == null) return 0;
                    Vec3 at = p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(5));
                    r.moveTo(at.x, p.getY(), at.z, p.getYRot() + 180, 0);
                    r.finalizeSpawn(level, level.getCurrentDifficultyAt(r.blockPosition()), MobSpawnType.COMMAND, null);
                    level.addFreshEntity(r);
                    c.getSource().sendSuccess(() -> Component.translatable("pelarikalcer.command.summoned"), false);
                    return 1;
                }))
                .then(Commands.literal("stats").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    Gag g = p.getData(ModAttachments.GAG);
                    c.getSource().sendSuccess(() -> Component.translatable("pelarikalcer.command.stats", g.wins(), g.losses(),
                            g.best() > 0 ? KalcerMedal.time(g.best()) : "-", g.bokong()), false);
                    return 1;
                }))
                .then(Commands.literal("bokong").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.argument("size", IntegerArgumentType.integer(0, 8)).executes(c -> {
                                    int size = IntegerArgumentType.getInteger(c, "size");
                                    int n = 0;
                                    for (ServerPlayer p : EntityArgument.getPlayers(c, "targets")) {
                                        Gag g = p.getData(ModAttachments.GAG);
                                        p.setData(ModAttachments.GAG, g.withBokong(size, p.level().getGameTime()));
                                        Component name = p.getDisplayName();
                                        c.getSource().sendSuccess(() -> Component.translatable("pelarikalcer.command.bokong", name, size), true);
                                        n++;
                                    }
                                    return n;
                                })))));
    }
}
