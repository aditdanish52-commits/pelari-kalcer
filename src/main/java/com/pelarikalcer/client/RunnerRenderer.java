package com.pelarikalcer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.pelarikalcer.PelariKalcer;
import com.pelarikalcer.data.Lines;
import com.pelarikalcer.entity.Runner;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

import java.util.List;

public class RunnerRenderer extends MobRenderer<Runner, RunnerModel> {
    public static final ResourceLocation TEX = PelariKalcer.id("textures/entity/pelari_kalcer.png");
    public static final ResourceLocation TOWEL_TEX = PelariKalcer.id("textures/entity/towel.png");
    /** Set while the dialogue screen draws his portrait: no bubble, no shadow tricks. */
    public static boolean inPortrait;

    public RunnerRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new RunnerModel(ctx.bakeLayer(RunnerModel.LAYER), ctx.bakeLayer(RunnerModel.TOWEL)), 0.5F);
        addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack ps, MultiBufferSource buffers, int light, Runner e, float ls, float la, float pt, float age, float hy, float hp) {
                RunnerModel m = getParentModel();
                ps.pushPose();
                m.body.translateAndRotate(ps);
                m.towel.render(ps, buffers.getBuffer(RenderType.entityCutoutNoCull(TOWEL_TEX)), light, LivingEntityRenderer.getOverlayCoords(e, 0));
                ps.popPose();
            }
        });
        addLayer(new BokongLayer<>(this));
    }

    @Override
    public ResourceLocation getTextureLocation(Runner e) {
        return TEX;
    }

    @Override
    protected void setupRotations(Runner e, PoseStack ps, float age, float yBodyRot, float partial, float scale) {
        RunnerPose p = RunnerPose.of(e, partial, age);
        getModel().pose = p;
        super.setupRotations(e, ps, age, yBodyRot + p.spin, partial, scale);
        ps.translate(0, p.bob / 16F, 0);
        ps.mulPose(Axis.XP.rotationDegrees(-p.lean));
        ps.mulPose(Axis.ZP.rotationDegrees(p.roll));
    }

    @Override
    public void render(Runner e, float yaw, float partial, PoseStack ps, MultiBufferSource buffers, int light) {
        super.render(e, yaw, partial, ps, buffers, light);
        if (!inPortrait) bubble(e, partial, ps, buffers, light);
    }

    private void bubble(Runner e, float partial, PoseStack ps, MultiBufferSource buffers, int light) {
        int age = e.anim.bubbleAge;
        if (e.getBubble() == 0 || age > 80 || entityRenderDispatcher.distanceToSqr(e) > 32 * 32) return;
        float t = age + partial;
        float pop = t < 5 ? Mth.sin(t / 5F * Mth.PI * 0.5F) * (1.15F - 0.15F * t / 5F) : 1;
        float alpha = t > 70 ? Math.max(0, 1 - (t - 70) / 10F) : 1;
        if (alpha <= 0.02F) return;
        Font font = getFont();
        List<FormattedCharSequence> lines = font.split(Component.translatable(Lines.bubbleKey(e.getBubble())), 140);
        int w = 0;
        for (FormattedCharSequence l : lines) w = Math.max(w, font.width(l));
        int h = lines.size() * 10;
        ps.pushPose();
        ps.translate(0, e.getBbHeight() + 0.55F + h * 0.025F * pop * 0.5F + Mth.sin(t * 0.15F) * 0.02F, 0);
        ps.mulPose(entityRenderDispatcher.cameraOrientation());
        float s = 0.025F * pop;
        ps.scale(s, -s, s);
        Matrix4f mat = ps.last().pose();
        int a = (int) (alpha * 235);
        int bg = a << 24 | 0xFFFFFF, edge = a << 24 | 0x1F5FD6;
        VertexConsumer vc = buffers.getBuffer(RenderType.textBackground());
        float x0 = -w / 2F - 5, x1 = w / 2F + 5, y0 = -h / 2F - 4, y1 = h / 2F + 3;
        rect(vc, mat, x0 - 1, y0 - 1, x1 + 1, y1 + 1, -0.03F, edge, light);
        rect(vc, mat, x0, y0, x1, y1, -0.02F, bg, light);
        // the tail, pointing down at him
        vc.addVertex(mat, -4, y1, -0.02F).setColor(bg).setLight(light);
        vc.addVertex(mat, 0, y1 + 6, -0.02F).setColor(bg).setLight(light);
        vc.addVertex(mat, 0, y1 + 6, -0.02F).setColor(bg).setLight(light);
        vc.addVertex(mat, 4, y1, -0.02F).setColor(bg).setLight(light);
        int ta = Math.max(5, (int) (alpha * 255));
        for (int i = 0; i < lines.size(); i++) {
            FormattedCharSequence l = lines.get(i);
            font.drawInBatch(l, -font.width(l) / 2F, -h / 2F + i * 10, ta << 24 | 0x202020, false, mat, buffers, Font.DisplayMode.NORMAL, 0, light);
        }
        ps.popPose();
    }

    private static void rect(VertexConsumer vc, Matrix4f m, float x0, float y0, float x1, float y1, float z, int c, int light) {
        vc.addVertex(m, x0, y0, z).setColor(c).setLight(light);
        vc.addVertex(m, x0, y1, z).setColor(c).setLight(light);
        vc.addVertex(m, x1, y1, z).setColor(c).setLight(light);
        vc.addVertex(m, x1, y0, z).setColor(c).setLight(light);
    }
}
