package com.pelarikalcer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pelarikalcer.PelariKalcer;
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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** A worn Kalcer Medal: a red-and-white ribbon round the neck and the tier's disc on the chest, swinging a little. */
public class MedalLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(PelariKalcer.id("medal"), "main");
    public static final ResourceLocation TEX = PelariKalcer.id("textures/entity/medal.png");
    private static ModelPart ribbon;
    private static final ModelPart[] DISC = new ModelPart[5];

    public MedalLayer(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    public static LayerDefinition create() {
        MeshDefinition m = new MeshDefinition();
        PartDefinition r = m.getRoot();
        PartDefinition rib = r.addOrReplaceChild("ribbon", CubeListBuilder.create(), PartPose.ZERO);
        rib.addOrReplaceChild("r", CubeListBuilder.create().texOffs(0, 0).addBox(-0.7F, 0, -0.1F, 1.4F, 6.2F, 0.2F),
                PartPose.offsetAndRotation(-2.5F, -0.1F, 0, 0, 0, -0.4F));
        rib.addOrReplaceChild("l", CubeListBuilder.create().texOffs(4, 0).addBox(-0.7F, 0, -0.1F, 1.4F, 6.2F, 0.2F),
                PartPose.offsetAndRotation(2.5F, -0.1F, 0, 0, 0, 0.4F));
        for (int t = 1; t <= 4; t++) {
            r.addOrReplaceChild("disc" + t, CubeListBuilder.create().texOffs((t - 1) * 8, 8).addBox(-1.5F, 0, -0.25F, 3, 3, 0.5F)
                    .texOffs((t - 1) * 8, 16).addBox(-0.5F, -0.6F, -0.15F, 1, 0.8F, 0.3F), PartPose.ZERO);
        }
        return LayerDefinition.create(m, 32, 32);
    }

    public static void bake(ModelPart root) {
        ribbon = root.getChild("ribbon");
        for (int t = 1; t <= 4; t++) DISC[t] = root.getChild("disc" + t);
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buffers, int light, T e, float ls, float la, float partial, float age, float hy, float hp) {
        if (!(e instanceof Player p) || ribbon == null || e.isInvisible()) return;
        int tier = p.getData(ModAttachments.GAG).medal();
        if (tier < 1 || tier > 4) return;
        var vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEX));
        int overlay = LivingEntityRenderer.getOverlayCoords(e, 0);
        boolean armour = !e.getItemBySlot(EquipmentSlot.CHEST).isEmpty();
        ps.pushPose();
        getParentModel().body.translateAndRotate(ps);
        ps.translate(0, 0, (armour ? -3.35F : -2.15F) / 16F);
        ribbon.render(ps, vc, light, overlay);
        float swing = (float) Math.sin(ls * 0.6662F) * la * 0.25F;
        ps.translate(0, 5.6F / 16F, 0);
        ps.mulPose(com.mojang.math.Axis.ZP.rotation(swing));
        ps.mulPose(com.mojang.math.Axis.XP.rotation(-Math.abs(swing) * 0.6F));
        DISC[tier].render(ps, vc, light, overlay);
        ps.popPose();
    }
}
