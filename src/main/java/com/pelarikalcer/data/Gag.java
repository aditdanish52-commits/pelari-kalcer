package com.pelarikalcer.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * A player's side of the joke: how big their butt is (0 = normal), when it last changed size, races won and lost,
 * their best winning time (ticks, 0 = none), and the tier of the medal they wear on their chest (0 = none).
 */
public record Gag(int bokong, long changedAt, int wins, int losses, int best, int medal) {
    public static final Gag NONE = new Gag(0, 0, 0, 0, 0, 0);

    public static final Codec<Gag> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("bokong", 0).forGetter(Gag::bokong),
            Codec.LONG.optionalFieldOf("changed", 0L).forGetter(Gag::changedAt),
            Codec.INT.optionalFieldOf("wins", 0).forGetter(Gag::wins),
            Codec.INT.optionalFieldOf("losses", 0).forGetter(Gag::losses),
            Codec.INT.optionalFieldOf("best", 0).forGetter(Gag::best),
            Codec.INT.optionalFieldOf("medal", 0).forGetter(Gag::medal)
    ).apply(i, Gag::new));

    public static final StreamCodec<ByteBuf, Gag> STREAM = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Gag::bokong, ByteBufCodecs.VAR_LONG, Gag::changedAt, ByteBufCodecs.VAR_INT, Gag::wins,
            ByteBufCodecs.VAR_INT, Gag::losses, ByteBufCodecs.VAR_INT, Gag::best, ByteBufCodecs.VAR_INT, Gag::medal, Gag::new);

    public Gag withBokong(int b, long at) { return new Gag(b, at, wins, losses, best, medal); }
    public Gag withMedal(int m) { return new Gag(bokong, changedAt, wins, losses, best, m); }
    public Gag won(int ticks, long at) {
        int nb = best == 0 ? ticks : Math.min(best, ticks);
        return new Gag(Math.max(0, bokong - 1), bokong > 0 ? at : changedAt, wins + 1, losses, nb, medal);
    }
    public Gag lost(int max, long at) { return new Gag(Math.min(max, bokong + 1), at, wins, losses + 1, best, medal); }

    /** Medal tier earned by a number of wins: Bronze, Silver, Gold, Kalcer Sejati. */
    public static int tierFor(int wins) {
        return wins >= 10 ? 4 : wins >= 6 ? 3 : wins >= 3 ? 2 : wins >= 1 ? 1 : 0;
    }
}
