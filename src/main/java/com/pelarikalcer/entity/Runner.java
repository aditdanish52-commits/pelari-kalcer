package com.pelarikalcer.entity;

import com.pelarikalcer.Config;
import com.pelarikalcer.data.Lines;
import com.pelarikalcer.network.PkNet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.Random;
import java.util.UUID;

/**
 * The Pelari Kalcer. Jogs about in the daytime with a towel round his neck, greets people, and races anyone who
 * talks to him. Everything he does is one of a few states, synced so the client can pose him.
 */
public class Runner extends PathfinderMob {
    public static final int JOG = 0, IDLE = 1, TALK = 2, COUNTDOWN = 3, RACE = 4, WIN = 5, LOSE = 6;

    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(Runner.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BUBBLE = SynchedEntityData.defineId(Runner.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BOKONG = SynchedEntityData.defineId(Runner.class, EntityDataSerializers.INT);

    // a mob's ground speed grows with the square of (attribute x modifier): with 0.3 these give about
    // 3.5 m/s jogging and 5.2 m/s running away
    static final double JOG_SPEED = 0.94, PANIC_SPEED = 1.12;

    private int stateTicks;
    private int idleFor;
    private int panic;
    private int bubbleSeq;
    private int greetCooldown;
    private long bokongChanged;
    @Nullable private UUID talker;
    @Nullable Race race;
    final Random rand = new Random();

    // client-only: what the dialogue screen wants him to act out, and animation memory for the model
    public int clientGesture = -1;
    public final RunnerAnim anim = new RunnerAnim();

    public Runner(EntityType<? extends Runner> type, Level level) {
        super(type, level);
        this.xpReward = 0;
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(STATE, JOG);
        b.define(BUBBLE, 0);
        b.define(BOKONG, 0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    // ------------------------------------------------------------------------------------------------ accessors

    public int getState() { return entityData.get(STATE); }
    public int getBubble() { return entityData.get(BUBBLE); }
    public int getBokong() { return entityData.get(BOKONG); }

    void setState(int s) {
        if (getState() != s) { entityData.set(STATE, s); stateTicks = 0; }
    }

    void setBokong(int b) {
        entityData.set(BOKONG, Math.max(0, Math.min(Config.MAX_BOKONG.get(), b)));
        bokongChanged = level().getGameTime();
    }

    public void say(int cat) {
        entityData.set(BUBBLE, Lines.bubble(++bubbleSeq, cat, rand));
    }

    public boolean busy() {
        int s = getState();
        return s == TALK || s == COUNTDOWN || s == RACE || s == WIN || s == LOSE;
    }

    @Nullable
    public ServerPlayer talker() {
        return talker != null && level() instanceof ServerLevel sl && sl.getPlayerByUUID(talker) instanceof ServerPlayer sp ? sp : null;
    }

    // ------------------------------------------------------------------------------------------------ talking

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        ServerPlayer sp = (ServerPlayer) player;
        if (race != null || getState() == WIN || getState() == LOSE) {
            if (race == null || !race.racer.equals(sp.getUUID())) say(Lines.BUSY);
            return InteractionResult.CONSUME;
        }
        if (getState() == TALK && talker != null && !talker.equals(sp.getUUID()) && talker() != null) {
            say(Lines.QUEUE);
            return InteractionResult.CONSUME;
        }
        if (Race.racing(sp)) return InteractionResult.CONSUME;
        openTalk(sp, Lines.INTRO, Lines.R_NONE);
        return InteractionResult.CONSUME;
    }

    void openTalk(ServerPlayer sp, int kind, int reason) {
        talker = sp.getUUID();
        getNavigation().stop();
        setState(TALK);
        PacketDistributor.sendToPlayer(sp, new PkNet.Talk(getId(), kind, rand.nextLong(), reason));
    }

    /** The talker's answer: race, or not now. */
    public void choice(ServerPlayer sp, boolean accept) {
        int st = getState();
        if (talker == null || !talker.equals(sp.getUUID()) || !(st == TALK || st == WIN || st == LOSE) || pendingKind >= 0) return;
        talker = null;
        if (!accept) {
            say(Lines.DECLINE);
            setState(IDLE);
            idleFor = 50;
            return;
        }
        if (sp.distanceTo(this) > 160 || Race.racing(sp)) { setState(IDLE); idleFor = 40; return; }
        Race r = Race.plan(this, sp);
        if (r == null) {
            say(Lines.NO_TRACK);
            setState(IDLE);
            idleFor = 60;
            return;
        }
        race = r;
        setState(COUNTDOWN);
        r.announce(this, sp);
    }

    // ------------------------------------------------------------------------------------------------ ticking

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        stateTicks++;
        if (greetCooldown > 0) greetCooldown--;
        if (panic > 0) panic--;
        if (getBokong() > 0 && level().getGameTime() - bokongChanged >= Config.SHRINK_MINUTES.get() * 1200L) setBokong(getBokong() - 1);

        if (race != null) {
            race.tick(this);
            return;
        }
        switch (getState()) {
            case TALK -> {
                ServerPlayer p = talker();
                if (p == null || p.distanceTo(this) > 160 || stateTicks > 2400) { talker = null; setState(JOG); break; }
                approach(p);
            }
            case WIN, LOSE -> {
                ServerPlayer p = talker();
                if (p != null && stateTicks > 70) approach(p); else getNavigation().stop();   // catch breath / celebrate first
                if (pendingKind >= 0 && --pendingDelay <= 0) {
                    int k = pendingKind;
                    pendingKind = -1;
                    if (p != null && p.distanceTo(this) < 160) {
                        // a winner's dance plays on behind the dialogue; the screen asks for the rest
                        PacketDistributor.sendToPlayer(p, new PkNet.Talk(getId(), k, rand.nextLong(), pendingReason));
                    }
                }
                if (stateTicks > 160 && pendingKind < 0) {
                    ServerPlayer t = talker();
                    if (t != null && t.distanceTo(this) < 160) setState(TALK); else { talker = null; setState(IDLE); }
                }
            }
            case COUNTDOWN, RACE -> setState(IDLE);   // a race that vanished (reload): carry on
            case IDLE -> {
                getNavigation().stop();
                Player near = level().getNearestPlayer(this, 8);
                if (near != null) getLookControl().setLookAt(near, 20, 20);
                if (stateTicks > Math.max(idleFor, 20)) setState(JOG);
                nightCheck();
            }
            default -> {
                jog();
                nightCheck();
            }
        }
        greet();
    }

    /** Walk over to whoever he's talking to, then face them. */
    private void approach(ServerPlayer p) {
        if (distanceTo(p) > 3.5) {
            if (tickCount % 10 == 0) getNavigation().moveTo(p, distanceTo(p) > 20 ? PANIC_SPEED : JOG_SPEED);
        } else getNavigation().stop();
        getLookControl().setLookAt(p, 30, 30);
    }

    private void jog() {
        if (getNavigation().isDone() || stateTicks % 200 == 199) {
            if (panic <= 0 && rand.nextFloat() < 0.18F && stateTicks > 60) {
                setState(IDLE);
                idleFor = 60 + rand.nextInt(80);
                return;
            }
            Vec3 to = LandRandomPos.getPos(this, 22, 6);
            if (to != null) getNavigation().moveTo(to.x, to.y, to.z, panic > 0 ? PANIC_SPEED : JOG_SPEED);
        }
    }

    private void greet() {
        if (greetCooldown > 0 || busy()) return;
        Player p = level().getNearestPlayer(this, 6);
        if (p != null && !p.isSpectator()) {
            say(Lines.GREET);
            greetCooldown = 600 + rand.nextInt(400);
        }
    }

    private void nightCheck() {
        if (!level().isDay() && tickCount % 40 == 0 && level().getNearestPlayer(this, 24) == null) discard();
    }

    private int pendingKind = -1, pendingReason, pendingDelay;

    /** After a race: celebrate or sulk for a moment, then talk it over with the racer. */
    void pendingTalk(ServerPlayer p, int kind, int reason, int delay) {
        talker = p.getUUID();
        pendingKind = kind;
        pendingReason = reason;
        pendingDelay = delay;
    }

    void endRace() {
        race = null;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean r = super.hurt(source, amount);
        if (r && !level().isClientSide && source.getEntity() instanceof Player) {
            say(Lines.HURT);
            if (!busy()) { panic = 80; setState(JOG); getNavigation().stop(); }
        }
        return r;
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide && race != null) race.abandon(this);
        super.remove(reason);
    }

    @Override
    public boolean removeWhenFarAway(double dist) {
        return !busy();
    }

    @Override
    public boolean requiresCustomPersistence() {
        return busy();
    }

    @Override
    public boolean isPersistenceRequired() {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Bokong", getBokong());
        tag.putLong("BokongChanged", bokongChanged);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(BOKONG, tag.getInt("Bokong"));
        bokongChanged = tag.getLong("BokongChanged");
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) anim.tick(this);
    }

    public static boolean isSpawnSurface(Level level, BlockPos below) {
        var s = level.getBlockState(below);
        return s.is(net.minecraft.tags.BlockTags.DIRT) || s.is(net.minecraft.world.level.block.Blocks.DIRT_PATH)
                || s.is(net.minecraft.tags.BlockTags.SAND) || s.is(net.minecraft.world.level.block.Blocks.GRAVEL);
    }
}
