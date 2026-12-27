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
    public RunnerPose pose = new RunnerPose();

    public RunnerModel(ModelPart root, ModelPart towelRoot) {
        super(root, false);
        this.towel = towelRoot;
        this.endR = towelRoot.getChild("end_r");
        this.endL = towelRoot.getChild("end_l");
    }

    public static LayerDefinition createBody() {
        return LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, false), 64, 64);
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
        hat.copyFrom(head);
        aim(endR, rightArm, ANCHOR_R, -1, p.rHold, age, p.lean);
        aim(endL, leftArm, ANCHOR_L, 1, p.lHold, age, p.lean);
    }

    /** Point a towel end from its anchor at the neck to the hand gripping it, stretching it to fit. */
    private static void aim(ModelPart end, ModelPart arm, Vector3f anchor, float side, float hold, float age, float lean) {
        Vector3f grip = new Vector3f(side * 1.0F, 9.6F, -0.9F);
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
