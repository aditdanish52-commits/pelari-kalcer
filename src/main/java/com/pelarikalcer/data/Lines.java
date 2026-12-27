package com.pelarikalcer.data;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Everything the runner says, as translation keys: short speech bubbles over his head (sent as one synced number) and
 * the dialogue scenes (built on the client from a kind and a seed).
 */
public final class Lines {
    private Lines() {}

    // ---------------------------------------------------------------- bubbles
    public static final int GREET = 0, BUSY = 1, QUEUE = 2, DECLINE = 3, FALSE_START = 4, LEAD = 5, BEHIND = 6,
            HE_WON = 7, HE_LOST = 8, NO_TRACK = 9, HURT = 10, FOUL = 11, GO = 12;
    private static final String[] CAT = {"greet", "busy", "queue", "decline", "false_start", "lead", "behind",
            "he_won", "he_lost", "no_track", "hurt", "foul", "go"};
    private static final int[] COUNT = {4, 3, 2, 3, 2, 5, 5, 3, 3, 2, 3, 2, 3};

    /** A bubble's synced value: a counter (so the same line can play twice), the category and the variant. */
    public static int bubble(int seq, int cat, Random r) {
        return (seq & 0xFFFFF) << 12 | cat << 4 | r.nextInt(COUNT[cat]);
    }

    public static String bubbleKey(int value) {
        int cat = (value >> 4) & 0xFF, v = value & 0xF;
        if (cat >= CAT.length) return "";
        return "pelarikalcer.bubble." + CAT[cat] + "." + v;
    }

    // ---------------------------------------------------------------- dialogue
    public static final int INTRO = 0, PLAYER_WON = 1, PLAYER_LOST = 2, FOULED = 3;
    public static final int TALK = 0, POINT = 1, FLEX = 2, LAUGH = 3, WIPE = 4, SHRUG = 5, SULK = 6;
    /** Why a race was lost on a foul. */
    public static final int R_NONE = 0, R_ELYTRA = 1, R_RIDING = 2, R_FLYING = 3, R_POTION = 4, R_TELEPORT = 5,
            R_TRIDENT = 6, R_FALSE_START = 7, R_TIMEOUT = 8;

    public record Line(String key, int gesture) {}

    public static List<Line> dialogue(int kind, long seed, int bokong, int wins, int losses, int reason) {
        Random r = new Random(seed);
        List<Line> out = new ArrayList<>();
        switch (kind) {
            case INTRO -> {
                out.add(new Line("pelarikalcer.talk.open." + r.nextInt(4), TALK));
                if (bokong >= 3) out.add(new Line("pelarikalcer.talk.big", LAUGH));
                else if (bokong > 0) out.add(new Line("pelarikalcer.talk.fat", POINT));
                else if (wins > 0) out.add(new Line("pelarikalcer.talk.champ", WIPE));
                else if (losses > 0) out.add(new Line("pelarikalcer.talk.loser", LAUGH));
                out.add(new Line("pelarikalcer.talk.pitch." + r.nextInt(3), FLEX));
                out.add(new Line("pelarikalcer.talk.rules", SHRUG));
                out.add(new Line("pelarikalcer.talk.ask." + r.nextInt(2), POINT));
            }
            case PLAYER_WON -> {
                out.add(new Line("pelarikalcer.talk.won.0", SULK));
                out.add(new Line("pelarikalcer.talk.won.1", WIPE));
                out.add(new Line("pelarikalcer.talk.won.medal", TALK));
                out.add(new Line("pelarikalcer.talk.won.grow", SHRUG));
                out.add(new Line("pelarikalcer.talk.rematch.0", POINT));
            }
            case PLAYER_LOST -> {
                out.add(new Line("pelarikalcer.talk.lost." + r.nextInt(3), LAUGH));
                out.add(new Line(bokong >= 3 ? "pelarikalcer.talk.lost.huge" : "pelarikalcer.talk.lost.grow", POINT));
                out.add(new Line("pelarikalcer.talk.lost.jiggle", FLEX));
                out.add(new Line("pelarikalcer.talk.rematch.1", TALK));
            }
            default -> {
                out.add(new Line("pelarikalcer.talk.foul." + reason, POINT));
                out.add(new Line("pelarikalcer.talk.foul.penalty", LAUGH));
                out.add(new Line("pelarikalcer.talk.rematch.2", SHRUG));
            }
        }
        return out;
    }
}
