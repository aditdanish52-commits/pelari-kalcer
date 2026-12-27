package com.pelarikalcer.client;

import com.pelarikalcer.PelariKalcer;
import com.pelarikalcer.item.KalcerMedal;
import com.pelarikalcer.network.PkNet;
import com.pelarikalcer.registry.ModEntities;
import com.pelarikalcer.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.resources.PlayerSkin;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.*;

@EventBusSubscriber(modid = PelariKalcer.MODID, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    @EventBusSubscriber(modid = PelariKalcer.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModBus {
        @SubscribeEvent
        public static void setup(FMLClientSetupEvent event) {
            PkNet.onTalk = t -> Minecraft.getInstance().setScreen(new DialogueScreen(t));
            PkNet.onRace = RaceClient::onRace;
            event.enqueueWork(() -> ItemProperties.register(ModItems.MEDAL.get(), PelariKalcer.id("tier"),
                    (stack, level, entity, seed) -> KalcerMedal.tier(stack) / 4F));
        }

        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(ModEntities.RUNNER.get(), RunnerRenderer::new);
        }

        @SubscribeEvent
        public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
            event.registerLayerDefinition(RunnerModel.LAYER, RunnerModel::createBody);
            event.registerLayerDefinition(RunnerModel.TOWEL, RunnerModel::createTowel);
            event.registerLayerDefinition(BokongLayer.LAYER, BokongLayer::create);
            event.registerLayerDefinition(MedalLayer.LAYER, MedalLayer::create);
        }

        @SubscribeEvent
        public static void addLayers(EntityRenderersEvent.AddLayers event) {
            BokongLayer.bake(event.getEntityModels().bakeLayer(BokongLayer.LAYER));
            MedalLayer.bake(event.getEntityModels().bakeLayer(MedalLayer.LAYER));
            for (PlayerSkin.Model skin : event.getSkins()) {
                PlayerRenderer r = event.getSkin(skin);
                if (r == null) continue;
                r.addLayer(new BokongLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>(r));
                r.addLayer(new MedalLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>(r));
            }
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Jiggle.tick();
        RunnerSong.tickClient();
        RaceClient.tick();
    }

    @SubscribeEvent
    public static void hud(RenderGuiEvent.Post event) {
        RaceClient.hud(event.getGuiGraphics(), event.getPartialTick().getGameTimeDeltaPartialTick(false));
    }

    @SubscribeEvent
    public static void world(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES)
            RaceClient.world(event.getPoseStack(), event.getCamera(), event.getPartialTick().getGameTimeDeltaPartialTick(false));
    }

    @SubscribeEvent
    public static void music(SelectMusicEvent event) {
        if (RunnerSong.audible()) event.setMusic(null);
    }
}
