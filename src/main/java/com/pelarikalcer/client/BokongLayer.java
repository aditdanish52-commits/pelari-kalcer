package com.pelarikalcer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pelarikalcer.PelariKalcer;
import com.pelarikalcer.entity.Runner;
import com.pelarikalcer.registry.ModAttachments;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * The gag: a loser's backside grows a size per lost race, drawn as two cartoon cushions in the colours of the
 * wearer's own trousers (sampled from their skin), wobbling on a spring from {@link Jiggle}.
 */
public class BokongLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(PelariKalcer.id("bokong"), "main");
    private static ModelPart right, left;

    public BokongLayer(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    public static LayerDefinition create() {
        MeshDefinition m = new MeshDefinition();
        PartDefinition r = m.getRoot();
        r.addOrReplaceChild("right", CubeListBuilder.create()
                .texOffs(0, 20).addBox(-2, -2, 0, 4, 4, 2)
                .texOffs(4, 26).addBox(-1.5F, -1.5F, 1.8F, 3, 3, 0.6F), PartPose.ZERO);
        r.addOrReplaceChild("left", CubeListBuilder.create()
                .texOffs(16, 52).addBox(-2, -2, 0, 4, 4, 2)
                .texOffs(20, 58).addBox(-1.5F, -1.5F, 1.8F, 3, 3, 0.6F), PartPose.ZERO);
        return LayerDefinition.create(m, 64, 64);
    }

    public static void bake(ModelPart root) {
        right = root.getChild("right");
        left = root.getChild("left");
    }

    public static int level(LivingEntity e) {
        if (e instanceof Runner r) return r.getBokong();
        if (e instanceof Player p) return p.getData(ModAttachments.GAG).bokong();
        return 0;
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buffers, int light, T e, float ls, float la, float partial, float age, float hy, float hp) {
        int lvl = level(e);
        if (lvl <= 0 || right == null || e.isInvisible()) return;
        Jiggle.Spring j = Jiggle.get(e);
        float wob = j == null ? 0 : j.value(partial);
        float side = j == null ? 0 : j.side(partial);
        float s = 1 + 0.17F * lvl;
        float depth = 0.9F + 0.62F * lvl;
        var vc = buffers.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(e)));
        int overlay = LivingEntityRenderer.getOverlayCoords(e, 0);
        ps.pushPose();
        getParentModel().body.translateAndRotate(ps);
        ps.translate(0, (10.4F - 0.25F * lvl) / 16F, 1.95F / 16F);
        for (int i = 0; i < 2; i++) {
            float sx = i == 0 ? -1 : 1;
            float phase = i == 0 ? 1 : -1;
            float squash = 1 + wob * 0.05F * (1 + phase * 0.25F);
            ps.pushPose();
            ps.translate(sx * (1.95F + 0.12F * lvl) / 16F, (wob * 0.35F * (1 + phase * 0.2F)) / 16F, 0);
            ps.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(side * 6F * phase + sx * 2F));
            ps.scale(s / (float) Math.sqrt(squash), s * squash, depth / (float) Math.sqrt(squash));
            (i == 0 ? right : left).render(ps, vc, light, overlay);
            ps.popPose();
        }
        ps.popPose();
    }
}
