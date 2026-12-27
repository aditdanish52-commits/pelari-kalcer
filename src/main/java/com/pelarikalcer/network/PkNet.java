package com.pelarikalcer.network;

import com.pelarikalcer.PelariKalcer;
import com.pelarikalcer.entity.Runner;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.function.Consumer;

/** Opening a dialogue, answering it, and the race as the racer sees it. */
public final class PkNet {
    private PkNet() {}

    /** Server to client: open a dialogue scene with this runner. */
    public record Talk(int runner, int kind, long seed, int reason) implements CustomPacketPayload {
        public static final Type<Talk> TYPE = new Type<>(PelariKalcer.id("talk"));
        public static final StreamCodec<FriendlyByteBuf, Talk> CODEC = StreamCodec.of((b, m) -> {
            b.writeVarInt(m.runner); b.writeVarInt(m.kind); b.writeLong(m.seed); b.writeVarInt(m.reason);
        }, b -> new Talk(b.readVarInt(), b.readVarInt(), b.readLong(), b.readVarInt()));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client to server: the answer to a dialogue (accept = race). */
    public record Choice(int runner, boolean accept) implements CustomPacketPayload {
        public static final Type<Choice> TYPE = new Type<>(PelariKalcer.id("choice"));
        public static final StreamCodec<FriendlyByteBuf, Choice> CODEC = StreamCodec.of((b, m) -> {
            b.writeVarInt(m.runner); b.writeBoolean(m.accept);
        }, b -> new Choice(b.readVarInt(), b.readBoolean()));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /**
     * Server to client: the race. phase 0 countdown (from t0), 1 running (since t0), 2 over; result 1 you won, 2 he
     * won, 3 foul; reason (Lines.R_*); time in ticks.
     */
    public record Race(int runner, int phase, Vec3 start, Vec3 finish, long t0, int result, int reason, int time) implements CustomPacketPayload {
        public static final Type<Race> TYPE = new Type<>(PelariKalcer.id("race"));
        public static final StreamCodec<FriendlyByteBuf, Race> CODEC = StreamCodec.of((b, m) -> {
            b.writeVarInt(m.runner); b.writeVarInt(m.phase); b.writeVec3(m.start); b.writeVec3(m.finish); b.writeLong(m.t0);
            b.writeVarInt(m.result); b.writeVarInt(m.reason); b.writeVarInt(m.time);
        }, b -> new Race(b.readVarInt(), b.readVarInt(), b.readVec3(), b.readVec3(), b.readLong(), b.readVarInt(), b.readVarInt(), b.readVarInt()));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static Consumer<Talk> onTalk = t -> {};
    public static Consumer<Race> onRace = r -> {};

    @EventBusSubscriber(modid = PelariKalcer.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class Reg {
        @SubscribeEvent
        public static void register(RegisterPayloadHandlersEvent event) {
            var r = event.registrar("1");
            r.playToClient(Talk.TYPE, Talk.CODEC, (m, ctx) -> ctx.enqueueWork(() -> onTalk.accept(m)));
            r.playToClient(Race.TYPE, Race.CODEC, (m, ctx) -> ctx.enqueueWork(() -> onRace.accept(m)));
            r.playToServer(Choice.TYPE, Choice.CODEC, (m, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer p && p.level().getEntity(m.runner()) instanceof Runner run) run.choice(p, m.accept());
            }));
        }
    }
}
