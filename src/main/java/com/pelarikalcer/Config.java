package com.pelarikalcer;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class Config {
    private Config() {}

    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue SPAWNING = B
            .comment("Whether the Pelari Kalcer turns up on his own in the daytime near players in the Overworld.")
            .define("spawning.enabled", true);
    public static final ModConfigSpec.IntValue SPAWN_MINUTES = B
            .comment("Roughly how many minutes of daylight pass between his appearances near a player.")
            .defineInRange("spawning.averageMinutes", 5, 1, 120);
    public static final ModConfigSpec.IntValue RACE_MIN = B
            .comment("Shortest race, in blocks.")
            .defineInRange("race.minDistance", 90, 30, 400);
    public static final ModConfigSpec.IntValue RACE_MAX = B
            .comment("Longest race, in blocks.")
            .defineInRange("race.maxDistance", 130, 30, 400);
    public static final ModConfigSpec.IntValue MAX_BOKONG = B
            .comment("How big a loser's butt can get (sizes).")
            .defineInRange("gag.maxSize", 5, 1, 8);
    public static final ModConfigSpec.IntValue SHRINK_MINUTES = B
            .comment("Minutes for a butt to shrink back by one size on its own (20 = one Minecraft day). Winning a race also shrinks it.")
            .defineInRange("gag.shrinkMinutes", 20, 1, 1000);

    public static final ModConfigSpec SPEC = B.build();
}
