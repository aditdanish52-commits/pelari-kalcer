package com.pelarikalcer.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pelarikalcer.data.Lines;
import com.pelarikalcer.entity.Runner;
import com.pelarikalcer.item.KalcerMedal;
import com.pelarikalcer.network.PkNet;
import com.pelarikalcer.registry.ModSounds;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import javax.annotation.Nullable;

/** The race as the racer sees it: the countdown, a progress bar and timer, the finish beacon, the result. */
public final class RaceClient {
    private RaceClient() {}

    @Nullable private static PkNet.Race race;
    private static int lastCount = -1, resultTicks, goFlash;
    private static PkNet.Race result;

    public static void onRace(PkNet.Race r) {
        if (r.phase() == 2) {
            race = null;
            if (r.result() != 0) {
                result = r;
                resultTicks = 0;
                play(r.result() == 1 ? ModSounds.WIN.get() : ModSounds.LOSE.get(), 1F);
            }
            return;
        }
        if (r.phase() == 1) {
            goFlash = 30;
            play(ModSounds.GO.get(), 1F);
        } else lastCount = -1;
        race = r;
        result = null;
    }

    private static void play(SoundEvent s, float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, pitch, 0.9F));
    }

    private static long now() {
        var l = Minecraft.getInstance().level;
        return l == null ? 0 : l.getGameTime();
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) { race = null; result = null; return; }
        if (goFlash > 0) goFlash--;
        if (result != null && ++resultTicks > 110) result = null;
        if (race != null && race.phase() == 0 && race.t0() >= 0) {
            long e = now() - race.t0();
            int n = e < 0 ? -1 : 3 - (int) (e / 20);
            if (n != lastCount && n >= 1 && n <= 3) play(ModSounds.BEEP.get(), n == 1 ? 1.12F : 1F);
            lastCount = n;
        }
    }

    // ---------------------------------------------------------------------------------------------------- HUD

    public static void hud(GuiGraphics g, float pt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        Font font = mc.font;
        int w = g.guiWidth(), h = g.guiHeight();
        if (race != null && race.phase() == 0 && race.t0() < 0) {
            big(g, font, Component.translatable("pelarikalcer.race.waiting"), w / 2, h / 2 - 40, 1.6F, 0xFFFFFFFF, 1);
            bar(g, font, mc, w, pt);
        } else if (race != null && race.phase() == 0) {
            long e = now() - race.t0();
            if (e < 0) big(g, font, Component.translatable("pelarikalcer.race.again"), w / 2, h / 2 - 40, 2.2F, 0xFFFF5555, 1);
            else {
                int n = Math.max(1, 3 - (int) (e / 20));
                float in = ((e % 20) + pt) / 20F;
                int[] col = {0, 0xFFFFE14D, 0xFFFFA235, 0xFFFF5050};
                big(g, font, Component.literal(String.valueOf(n)), w / 2, h / 2 - 40, 5.5F - in * 1.2F, col[n], 1 - Math.max(0, in - 0.8F) * 3);
            }
            big(g, font, Component.translatable("pelarikalcer.race.ready"), w / 2, h / 2 + 2, 1.2F, 0xFFFFFFFF, 1);
            bar(g, font, mc, w, pt);
        } else if (race != null) {
            if (goFlash > 0) big(g, font, Component.translatable("pelarikalcer.race.go"), w / 2, h / 2 - 40, 4.5F + (30 - goFlash) * 0.05F, 0xFF55FF77, Math.min(1, goFlash / 10F));
            bar(g, font, mc, w, pt);
        }
        if (result != null) {
            float t = resultTicks + pt;
            float a = Math.min(1, t / 5F) * (t > 95 ? Math.max(0, 1 - (t - 95) / 15F) : 1);
            float pop = t < 6 ? 1.6F - t * 0.1F : 1;
            String key = result.result() == 1 ? "pelarikalcer.race.win" : result.result() == 2 ? "pelarikalcer.race.lose" : "pelarikalcer.race.foul";
            int col = result.result() == 1 ? 0xFFFFD84A : 0xFFFF5050;
            big(g, font, Component.translatable(key), w / 2, h / 2 - 50, 3.6F * pop, col, a);
            Component sub = result.result() == 3 ? Component.translatable("pelarikalcer.reason." + result.reason())
                    : Component.translatable("pelarikalcer.race.time", KalcerMedal.time(result.time()));
            big(g, font, sub, w / 2, h / 2 - 18, 1.3F, 0xFFFFFFFF, a);
            if (result.result() != 1) big(g, font, Component.translatable("pelarikalcer.race.grow"), w / 2, h / 2, 1.1F, 0xFFFFB0C8, a);
        }
    }

    private static void big(GuiGraphics g, Font font, Component c, int cx, int cy, float scale, int col, float alpha) {
        if (alpha <= 0.03F) return;
        int a = (int) (Mth.clamp(alpha, 0, 1) * 255);
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().scale(scale, scale, 1);
        int fw = font.width(c);
        g.drawString(font, c, -fw / 2, -4, a << 24 | (col & 0xFFFFFF), true);
        g.pose().popPose();
    }

    private static void bar(GuiGraphics g, Font font, Minecraft mc, int w, float pt) {
        PkNet.Race r = race;
        double len = horiz(r.start(), r.finish());
        double pLeft = horiz(mc.player.getPosition(pt), r.finish());
        double pProg = Mth.clamp(1 - pLeft / len, 0, 1);
        double rProg = 0;
        if (mc.level.getEntity(r.runner()) instanceof Runner run) rProg = Mth.clamp(1 - horiz(run.getPosition(pt), r.finish()) / len, 0, 1);
        int bw = 220, x0 = w / 2 - bw / 2, y = 22;
        g.fill(x0 - 4, y - 14, x0 + bw + 4, y + 20, 0x90000000);
        g.fill(x0, y, x0 + bw, y + 3, 0xFF4A4F57);
        g.fill(x0, y, x0 + (int) (bw * pProg), y + 3, 0xFF55FF77);
        // finish flag
        for (int i = 0; i < 3; i++) for (int j = 0; j < 2; j++)
            g.fill(x0 + bw + i * 2 - 2, y - 6 + j * 2, x0 + bw + i * 2, y - 4 + j * 2, (i + j) % 2 == 0 ? 0xFFFFFFFF : 0xFF000000);
        g.fill(x0 + bw - 3, y - 6, x0 + bw - 2, y + 3, 0xFFFFFFFF);
        marker(g, font, x0 + (int) (bw * rProg), y, 0xFF3D8BFF, Component.translatable("pelarikalcer.race.him"), false);
        marker(g, font, x0 + (int) (bw * pProg), y, 0xFF55FF77, Component.translatable("pelarikalcer.race.you"), true);
        String timer = r.phase() == 1 ? KalcerMedal.time((int) Math.max(0, now() - r.t0())) : "0:00.0";
        g.drawString(font, timer, x0, y - 11, 0xFFFFFFFF, true);
        Component left = Component.translatable("pelarikalcer.race.left", (int) Math.ceil(pLeft));
        g.drawString(font, left, x0 + bw - font.width(left), y - 11, 0xFFFFFFFF, true);
        // which way to the finish
        Vec3 to = r.finish().subtract(mc.player.getPosition(pt));
        float want = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90F;
        float rel = Mth.wrapDegrees(want - mc.player.getViewYRot(pt));
        String[] arrows = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
        int idx = Math.floorMod(Math.round(rel / 45F), 8);
        int ac = Math.abs(rel) < 25 ? 0xFF55FF77 : 0xFFFFD84A;
        g.pose().pushPose();
        g.pose().translate(w / 2F, y + 34, 0);
        g.pose().scale(2, 2, 1);
        g.drawString(font, arrows[idx], -font.width(arrows[idx]) / 2, -4, ac, true);
        g.pose().popPose();
    }

    private static void marker(GuiGraphics g, Font font, int x, int y, int col, Component label, boolean below) {
        g.fill(x - 2, y - 3, x + 2, y + 6, col);
        g.fill(x - 1, y - 2, x + 1, y + 5, 0xFFFFFFFF);
        g.pose().pushPose();
        g.pose().translate(x, below ? y + 9 : y - 1, 0);
        g.pose().scale(0.7F, 0.7F, 1);
        if (below) g.drawString(font, label, -font.width(label) / 2, 0, col, true);
        g.pose().popPose();
    }

    static double horiz(Vec3 a, Vec3 b) {
        double dx = a.x - b.x, dz = a.z - b.z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    // ---------------------------------------------------------------------------------------------------- world

    /** A tall golden beacon and a glowing ring at the finish, and a ring at the start during the countdown. */
    public static void world(PoseStack ps, Camera cam, float pt) {
        if (race == null) return;
        Minecraft mc = Minecraft.getInstance();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        Vec3 c = cam.getPosition();
        float t = mc.level.getGameTime() + pt;
        ps.pushPose();
        ps.translate(-c.x, -c.y, -c.z);
        Matrix4f m = ps.last().pose();
        // the beacon must show through distance fog, or a finish 100+ blocks off would be invisible
        float fogStart = RenderSystem.getShaderFogStart(), fogEnd = RenderSystem.getShaderFogEnd();
        RenderSystem.setShaderFogStart(Float.MAX_VALUE);
        RenderSystem.setShaderFogEnd(Float.MAX_VALUE);
        VertexConsumer vc = buffers.getBuffer(RenderType.lightning());
        Vec3 f = race.finish();
        float pulse = 0.75F + 0.25F * Mth.sin(t * 0.2F);
        float far = (float) Math.max(1, c.distanceTo(f) / 25);
        beam(vc, m, f, c, 70, 0.55F * far, 1F, 0.85F, 0.25F, 0.6F * pulse);
        beam(vc, m, f, c, 70, 0.18F * far, 1F, 1F, 0.85F, 0.85F);
        ring(vc, m, f.add(0, 0.06, 0), 2.5F, 0.25F, t * 0.02F, 1F, 0.85F, 0.25F, 0.8F);
        if (race.phase() == 0) ring(vc, m, race.start().add(0, 0.06, 0), 4.5F, 0.15F, -t * 0.02F, 1F, 1F, 1F, 0.5F);
        buffers.endBatch(RenderType.lightning());
        // "FINISH" floating over the beacon
        double d = c.distanceTo(f);
        ps.pushPose();
        ps.translate(f.x, f.y + 3.2 + Math.min(6, d * 0.03), f.z);
        ps.mulPose(cam.rotation());
        float s = 0.03F * (float) Math.max(1, d / 18);
        ps.scale(s, -s, s);
        Component label = Component.translatable("pelarikalcer.race.finish");
        mc.font.drawInBatch(label, -mc.font.width(label) / 2F, 0, 0xFFFFD84A, false, ps.last().pose(), buffers, Font.DisplayMode.SEE_THROUGH, 0x60000000, 0xF000F0);
        ps.popPose();
        buffers.endBatch();
        RenderSystem.setShaderFogStart(fogStart);
        RenderSystem.setShaderFogEnd(fogEnd);
        ps.popPose();
    }

    private static void beam(VertexConsumer vc, Matrix4f m, Vec3 base, Vec3 cam, float height, float half, float r, float g, float b, float a) {
        Vec3 dir = new Vec3(cam.x - base.x, 0, cam.z - base.z);
        if (dir.lengthSqr() < 1e-4) dir = new Vec3(1, 0, 0);
        dir = dir.normalize();
        Vec3 side = new Vec3(-dir.z, 0, dir.x).scale(half);
        float x0 = (float) (base.x - side.x), z0 = (float) (base.z - side.z), x1 = (float) (base.x + side.x), z1 = (float) (base.z + side.z);
        float y0 = (float) base.y, y1 = y0 + height;
        // both faces: this render type culls back faces
        vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a);
        vc.addVertex(m, x1, y0, z1).setColor(r, g, b, a);
        vc.addVertex(m, x1, y1, z1).setColor(r, g, b, 0);
        vc.addVertex(m, x0, y1, z0).setColor(r, g, b, 0);
        vc.addVertex(m, x0, y1, z0).setColor(r, g, b, 0);
        vc.addVertex(m, x1, y1, z1).setColor(r, g, b, 0);
        vc.addVertex(m, x1, y0, z1).setColor(r, g, b, a);
        vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a);
    }

    private static void ring(VertexConsumer vc, Matrix4f m, Vec3 c, float radius, float thick, float spin, float r, float g, float b, float a) {
        int n = 32;
        for (int i = 0; i < n; i++) {
            if (i % 4 == 3) continue;   // dashed, and the dashes turn
            float a0 = spin + i * Mth.TWO_PI / n, a1 = spin + (i + 1) * Mth.TWO_PI / n;
            float ro = radius, ri = radius - thick;
            float y = (float) c.y;
            float[][] q = {{Mth.cos(a0) * ri, Mth.sin(a0) * ri}, {Mth.cos(a0) * ro, Mth.sin(a0) * ro},
                    {Mth.cos(a1) * ro, Mth.sin(a1) * ro}, {Mth.cos(a1) * ri, Mth.sin(a1) * ri}};
            for (int k = 0; k < 8; k++) {
                float[] v = q[k < 4 ? k : 7 - k];
                vc.addVertex(m, (float) c.x + v[0], y, (float) c.z + v[1]).setColor(r, g, b, a);
            }
        }
    }
}
