package com.pelarikalcer.client;

import com.pelarikalcer.data.Gag;
import com.pelarikalcer.data.Lines;
import com.pelarikalcer.entity.Runner;
import com.pelarikalcer.network.PkNet;
import com.pelarikalcer.registry.ModAttachments;
import com.pelarikalcer.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Random;

/**
 * Talking with the runner: his animated portrait acts out each line while the words type themselves out with a
 * blip, then the choice: race him or not. After a race the same screen holds the banter and the rematch offer.
 */
public class DialogueScreen extends Screen {
    private static final int PANEL_H = 92, PORTRAIT_W = 96;
    private static final float CPS = 1.6F;   // characters per tick

    private final int runnerId, kind;
    private final List<Lines.Line> lines;
    private final Random blip = new Random();
    private int index, ticks, shownChars;
    private boolean answered, buttonsUp;
    private float lineAge;

    public DialogueScreen(PkNet.Talk t) {
        super(Component.translatable("entity.pelarikalcer.pelari_kalcer"));
        this.runnerId = t.runner();
        this.kind = t.kind();
        Gag g = Minecraft.getInstance().player.getData(ModAttachments.GAG);
        this.lines = Lines.dialogue(t.kind(), t.seed(), g.bokong(), g.wins(), g.losses(), t.reason());
    }

    private Runner runner() {
        var lvl = Minecraft.getInstance().level;
        return lvl != null && lvl.getEntity(runnerId) instanceof Runner r ? r : null;
    }

    private Component text() {
        return Component.translatable(lines.get(index).key(), Minecraft.getInstance().player.getName());
    }

    private boolean typing() {
        return shownChars < text().getString().length();
    }

    private boolean last() {
        return index >= lines.size() - 1;
    }

    @Override
    protected void init() {
        buttonsUp = false;
        if (last() && !typing()) showButtons();
    }

    private void showButtons() {
        if (buttonsUp) return;
        buttonsUp = true;
        boolean intro = kind == Lines.INTRO;
        int pw = panelW(), px = (width - pw) / 2 + PORTRAIT_W - 4 + 70;
        int by = height - PANEL_H - 6 - 42;
        int bw = Math.min(120, (pw - PORTRAIT_W - 70) / 2 - 8);
        addRenderableWidget(Button.builder(Component.translatable(intro ? "pelarikalcer.choice.race" : "pelarikalcer.choice.rematch"), b -> answer(true))
                .bounds(px + 8, by, bw, 20).build());
        addRenderableWidget(Button.builder(Component.translatable(intro ? "pelarikalcer.choice.skip" : "pelarikalcer.choice.done"), b -> answer(false))
                .bounds(px + 14 + bw, by, bw, 20).build());
    }

    private void answer(boolean accept) {
        if (answered) return;
        answered = true;
        PacketDistributor.sendToServer(new PkNet.Choice(runnerId, accept));
        onClose();
    }

    private int panelW() {
        return Math.min(440, width - 20);
    }

    @Override
    public void tick() {
        ticks++;
        lineAge++;
        Runner r = runner();
        if (r == null || r.isRemoved() || r.distanceTo(minecraft.player) > 170) { onClose(); return; }
        r.clientGesture = lines.get(index).gesture();
        int total = text().getString().length();
        int before = shownChars;
        shownChars = Math.min(total, (int) (lineAge * CPS));
        if (shownChars > before) {
            String s = text().getString();
            for (int i = before; i < shownChars; i++) {
                if (i % 2 == 0 && !Character.isWhitespace(s.charAt(i))) {
                    float pitch = 0.95F + blip.nextFloat() * 0.3F + (lines.get(index).gesture() == Lines.LAUGH ? 0.2F : 0);
                    minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.BLIP.get(), pitch, 0.32F));
                    break;
                }
            }
        }
        if (last() && !typing()) showButtons();
    }

    private void advance() {
        if (typing()) {
            lineAge = 1000;
            shownChars = text().getString().length();
            return;
        }
        if (!last()) {
            index++;
            lineAge = 0;
            shownChars = 0;
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        advance();
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_SPACE || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            if (last() && !typing() && kind == Lines.INTRO && key != GLFW.GLFW_KEY_SPACE) { answer(true); return true; }
            advance();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void onClose() {
        if (!answered) {
            answered = true;
            PacketDistributor.sendToServer(new PkNet.Choice(runnerId, false));
        }
        Runner r = runner();
        if (r != null) r.clientGesture = -1;
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        g.fillGradient(0, height / 3, width, height, 0x00000000, 0xA0000000);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        int pw = panelW();
        int x0 = (width - pw) / 2, y0 = height - PANEL_H - 6;
        float t = ticks + pt;
        Lines.Line line = lines.get(index);
        // the portrait: him, acting the line out
        int px0 = x0, py0 = y0 - 34, px1 = x0 + PORTRAIT_W, py1 = y0 + PANEL_H;
        g.fill(px0 - 2, py0 - 2, px1 + 2, py1 + 2, 0xFF1F5FD6);
        g.fillGradient(px0, py0, px1, py1, 0xFF9FD8FF, 0xFFFFF1C9);
        Runner r = runner();
        if (r != null) {
            RunnerRenderer.inPortrait = true;
            try {
                float ax = Mth.sin(t * 0.03F) * 0.25F - 0.35F;
                InventoryScreen.renderEntityInInventoryFollowsAngle(g, px0, py0, px1, py1, 70, 0.3F, ax, -0.15F, r);
            } finally {
                RunnerRenderer.inPortrait = false;
            }
        }
        // the speech panel
        float nudge = lineAge < 4 ? (1 - (lineAge + pt) / 4F) * 3 : 0;
        int tx0 = px1 + 4, ty0 = (int) (y0 + nudge), tx1 = x0 + pw;
        g.fill(tx0 - 1, ty0 - 1, tx1 + 1, ty0 + PANEL_H + 1, 0xFF1F5FD6);
        g.fill(tx0, ty0, tx1, ty0 + PANEL_H, 0xF0FFFFFF);
        // name tag
        Component name = Component.translatable("entity.pelarikalcer.pelari_kalcer");
        int nw = font.width(name) + 12;
        g.fill(tx0 + 6, ty0 - 12, tx0 + 6 + nw, ty0 + 2, 0xFF1F5FD6);
        g.drawString(font, name, tx0 + 12, ty0 - 9, 0xFFFFFFFF, false);
        // the words so far
        String full = text().getString();
        String shown = full.substring(0, Math.min(full.length(), shownChars));
        List<FormattedCharSequence> wrapped = font.split(Component.literal(shown), tx1 - tx0 - 16);
        float shake = line.gesture() == Lines.LAUGH && typing() ? 0.8F : 0;
        for (int i = 0; i < wrapped.size() && i < 6; i++) {
            int dx = (int) (Mth.sin(t * 2.1F + i) * shake);
            g.drawString(font, wrapped.get(i), tx0 + 8 + dx, ty0 + 9 + i * 11, 0xFF202020, false);
        }
        // more to read
        if (!typing() && !last() && ((int) (t / 8)) % 2 == 0) g.drawString(font, "▼", tx1 - 14, ty0 + PANEL_H - 22, 0xFF1F5FD6, false);
        g.drawString(font, (index + 1) + "/" + lines.size(), tx1 - 26, ty0 + 4, 0xFF9AA4B0, false);
        // song credit
        Component credit = Component.translatable("pelarikalcer.credit.song");
        float scale = 0.75F;
        int cw = (int) (font.width(credit) * scale);
        int bounce = (int) (Math.abs(Mth.sin(t * 0.35F)) * 2);
        g.pose().pushPose();
        g.pose().translate(tx1 - cw - 6, ty0 + PANEL_H - 9, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, "♪", -9, -bounce, 0xFF1F5FD6, false);
        g.drawString(font, credit, 0, 0, 0xFF7A8490, false);
        g.pose().popPose();
    }
}
