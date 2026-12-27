package com.pelarikalcer.client;

import com.pelarikalcer.PelariKalcer;
import com.pelarikalcer.entity.Runner;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The runner: a classic-armed player body posed entirely in code from {@link RunnerPose}, plus a towel round his
 * neck whose two ends reach for his hands wherever they are (or hang and sway when he lets go).
 */
public class RunnerModel extends PlayerModel<Runner> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(PelariKalcer.id("pelari_kalcer"), "main");
    public static final ModelLayerLocation TOWEL = new ModelLayerLocation(PelariKalcer.id("pelari_kalcer"), "towel");
    private static final float END_LEN = 8F;
    private static final Vector3f ANCHOR_R = new Vector3f(-2.3F, 0.4F, -2.75F), ANCHOR_L = new Vector3f(2.3F, 0.4F, -2.75F);

    public final ModelPart towel, endR, endL;
    /** Forearms and shins: the lower half of each limb, hinged at the elbow and knee. */
    public final ModelPart rFore, lFore, rShin, lShin;
    public RunnerPose pose = new RunnerPose();

    public RunnerModel(ModelPart root, ModelPart towelRoot) {
        super(root, false);
        this.towel = towelRoot;
        this.endR = towelRoot.getChild("end_r");
        this.endL = towelRoot.getChild("end_l");
        this.rFore = rightArm.getChild("lower");
        this.lFore = leftArm.getChild("lower");
        this.rShin = rightLeg.getChild("lower");
        this.lShin = leftLeg.getChild("lower");
    }

    /**
     * The player mesh with jointed limbs. Each arm and leg is a 6-high upper half on the skin's usual limb texture,
     * with a 7-high lower half hinged at its end (elbow 4 px below the shoulder pivot, knee 6 px below the hip).
     * The lower half reaches 1 px back into the upper one, so bending doesn't open a gap, and is shrunk a hair so
     * the overlap doesn't flicker. Its texture sits in the skin's (unused) sleeve and trouser overlay areas.
     */
    public static LayerDefinition createBody() {
        MeshDefinition m = PlayerModel.createMesh(CubeDeformation.NONE, false);
        PartDefinition root = m.getRoot();
        CubeDeformation in = new CubeDeformation(-0.02F);
        PartDefinition ra = root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(40, 16).addBox(-3, -2, -2, 4, 6, 4), PartPose.offset(-5, 2, 0));
        ra.addOrReplaceChild("lower", CubeListBuilder.create().texOffs(40, 32).addBox(-3, -1, -2, 4, 7, 4, in), PartPose.offset(0, 4, 0));
        PartDefinition la = root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(32, 48).addBox(-1, -2, -2, 4, 6, 4), PartPose.offset(5, 2, 0));
        la.addOrReplaceChild("lower", CubeListBuilder.create().texOffs(48, 48).addBox(-1, -1, -2, 4, 7, 4, in), PartPose.offset(0, 4, 0));
        PartDefinition rl = root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 16).addBox(-2, 0, -2, 4, 6, 4), PartPose.offset(-1.9F, 12, 0));
        rl.addOrReplaceChild("lower", CubeListBuilder.create().texOffs(0, 32).addBox(-2, -1, -2, 4, 7, 4, in), PartPose.offset(0, 6, 0));
        PartDefinition ll = root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(16, 48).addBox(-2, 0, -2, 4, 6, 4), PartPose.offset(1.9F, 12, 0));
        ll.addOrReplaceChild("lower", CubeListBuilder.create().texOffs(0, 48).addBox(-2, -1, -2, 4, 7, 4, in), PartPose.offset(0, 6, 0));
        return LayerDefinition.create(m, 64, 64);
    }

    public static LayerDefinition createTowel() {
        MeshDefinition m = new MeshDefinition();
        PartDefinition r = m.getRoot();
        r.addOrReplaceChild("wrap", CubeListBuilder.create().texOffs(0, 0).addBox(-4.5F, -0.9F, -2.75F, 9, 2, 5.5F), PartPose.ZERO);
        r.addOrReplaceChild("knot", CubeListBuilder.create().texOffs(0, 24).addBox(-1.5F, -1.2F, -3.3F, 3, 2.4F, 1), PartPose.ZERO);
        r.addOrReplaceChild("drape", CubeListBuilder.create().texOffs(0, 8).addBox(-3, 1.1F, 2.05F, 6, 3, 0.6F), PartPose.ZERO);
        r.addOrReplaceChild("end_r", CubeListBuilder.create().texOffs(0, 13).addBox(-1.2F, 0, -0.3F, 2.4F, END_LEN, 0.6F),
                PartPose.offset(ANCHOR_R.x, ANCHOR_R.y, ANCHOR_R.z));
        r.addOrReplaceChild("end_l", CubeListBuilder.create().texOffs(10, 13).addBox(-1.2F, 0, -0.3F, 2.4F, END_LEN, 0.6F),
                PartPose.offset(ANCHOR_L.x, ANCHOR_L.y, ANCHOR_L.z));
        return LayerDefinition.create(m, 32, 32);
    }

    @Override
    public void setupAnim(Runner e, float limbSwing, float amount, float age, float headYaw, float headPitch) {
        RunnerPose p = pose;
        hat.visible = jacket.visible = leftSleeve.visible = rightSleeve.visible = leftPants.visible = rightPants.visible = false;
        head.setPos(0, 0, 0);
        body.setPos(0, 0, 0);
        body.setRotation(0, 0, 0);
        rightArm.setPos(-5, 2, 0);
        leftArm.setPos(5, 2, 0);
        rightLeg.setPos(-1.9F, 12, 0);
        leftLeg.setPos(1.9F, 12, 0);
        float look = p.lookAround ? 1 : 0.25F;
        head.setRotation(p.hx + headPitch * Mth.DEG_TO_RAD * look, p.hy + headYaw * Mth.DEG_TO_RAD * look, p.hz);
        rightArm.setRotation(p.rax, p.ray, p.raz);
        leftArm.setRotation(p.lax, p.lay, p.laz);
        rightLeg.setRotation(p.rlx, 0, p.rlz);
        leftLeg.setRotation(p.llx, 0, p.llz);
        rFore.setPos(0, 4, 0);
        lFore.setPos(0, 4, 0);
        rShin.setPos(0, 6, 0);
        lShin.setPos(0, 6, 0);
        rFore.setRotation(-p.rex, p.rey, p.rez);   // elbows bend forward
        lFore.setRotation(-p.lex, p.ley, p.lez);
        rShin.setRotation(p.rk, 0, 0);             // knees bend back
        lShin.setRotation(p.lk, 0, 0);
        hat.copyFrom(head);
        aim(endR, rightArm, rFore, ANCHOR_R, -1, p.rHold, age, p.lean);
        aim(endL, leftArm, lFore, ANCHOR_L, 1, p.lHold, age, p.lean);
    }

    /** Point a towel end from its anchor at the neck to the hand gripping it, stretching it to fit. */
    private static void aim(ModelPart end, ModelPart arm, ModelPart fore, Vector3f anchor, float side, float hold, float age, float lean) {
        Vector3f grip = new Vector3f(side * 1.0F, 5.4F, -0.9F);   // in the hand, in forearm space
        new Quaternionf().rotationZYX(fore.zRot, fore.yRot, fore.xRot).transform(grip);
        grip.add(fore.x, fore.y, fore.z);
        new Quaternionf().rotationZYX(arm.zRot, arm.yRot, arm.xRot).transform(grip);
        grip.add(arm.x, arm.y, arm.z).sub(anchor);
        float sway = Mth.sin(age * 0.16F + side) * 0.7F;
        Vector3f hang = new Vector3f(sway * 0.5F, 7.4F, -0.6F - lean * 0.06F + Mth.cos(age * 0.13F) * 0.3F);
        Vector3f d = grip.lerp(hang, 1 - Mth.clamp(hold, 0, 1));
        float len = Math.max(1.5F, d.length());
        d.div(len);
        end.xRot = (float) Math.asin(Mth.clamp(d.z, -1, 1));
        end.zRot = (float) Mth.atan2(-d.x, d.y);
        end.yRot = 0;
        end.yScale = Mth.clamp(len / END_LEN, 0.3F, 1.8F);
    }
}
