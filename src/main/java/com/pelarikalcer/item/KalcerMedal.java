package com.pelarikalcer.item;

import com.pelarikalcer.data.Gag;
import com.pelarikalcer.registry.ModAttachments;
import com.pelarikalcer.registry.ModItems;
import com.pelarikalcer.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Won from the Pelari Kalcer. It shows its owner's record and climbs Bronze, Silver, Gold, Kalcer Sejati as they win
 * more. Use it to wear it on your chest (everyone can see it) or take it off.
 */
public class KalcerMedal extends Item {
    public static final ChatFormatting[] TIER_COLOUR = {ChatFormatting.GRAY, ChatFormatting.GOLD, ChatFormatting.WHITE, ChatFormatting.YELLOW, ChatFormatting.AQUA};

    public KalcerMedal(Properties p) {
        super(p);
    }

    public static int wins(ItemStack s) {
        return s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt("Wins");
    }

    public static int best(ItemStack s) {
        return s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt("Best");
    }

    public static int tier(ItemStack s) {
        return Math.max(1, Gag.tierFor(wins(s)));
    }

    static void write(ItemStack s, Gag g) {
        CustomData.update(DataComponents.CUSTOM_DATA, s, (CompoundTag t) -> {
            t.putInt("Wins", g.wins());
            t.putInt("Best", g.best());
        });
    }

    public static String time(int ticks) {
        int tenths = ticks / 2, s = tenths / 10;
        return String.format("%d:%02d.%d", s / 60, s % 60, tenths % 10);
    }

    /** A race was won: update the medals they carry, or hand over a new one. */
    public static void award(ServerPlayer p, Gag before, Gag after) {
        boolean found = false;
        for (ItemStack s : p.getInventory().items) if (s.is(ModItems.MEDAL.get())) { write(s, after); found = true; }
        for (ItemStack s : p.getInventory().offhand) if (s.is(ModItems.MEDAL.get())) { write(s, after); found = true; }
        int oldTier = Gag.tierFor(before.wins()), newTier = Gag.tierFor(after.wins());
        if (!found) {
            ItemStack m = new ItemStack(ModItems.MEDAL.get());
            write(m, after);
            if (!p.getInventory().add(m)) p.drop(m, false);
        }
        if (after.medal() > 0 && after.medal() != newTier) p.setData(ModAttachments.GAG, after.withMedal(newTier));
        if (!found || newTier > oldTier) {
            p.level().playSound(null, p.blockPosition(), ModSounds.MEDAL.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
            p.displayClientMessage(Component.translatable(found ? "pelarikalcer.medal.upgraded" : "pelarikalcer.medal.got",
                    Component.translatable("pelarikalcer.tier." + newTier).withStyle(TIER_COLOUR[newTier], ChatFormatting.BOLD)), false);
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (!level.isClientSide) {
            Gag g = player.getData(ModAttachments.GAG);
            int t = tier(s);
            boolean wear = g.medal() == 0;
            player.setData(ModAttachments.GAG, g.withMedal(wear ? t : 0));
            level.playSound(null, player.blockPosition(), ModSounds.MEDAL.get(), SoundSource.PLAYERS, 0.6F, wear ? 1.2F : 0.8F);
            player.displayClientMessage(Component.translatable(wear ? "pelarikalcer.medal.worn" : "pelarikalcer.medal.off"), true);
        }
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }

    @Override
    public Component getName(ItemStack s) {
        return Component.translatable("item.pelarikalcer.kalcer_medal.tier", Component.translatable("pelarikalcer.tier." + tier(s)))
                .withStyle(TIER_COLOUR[tier(s)]);
    }

    @Override
    public boolean isFoil(ItemStack s) {
        return tier(s) >= 4;
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("pelarikalcer.medal.wins", wins(s)).withStyle(ChatFormatting.GRAY));
        if (best(s) > 0) lines.add(Component.translatable("pelarikalcer.medal.best", time(best(s))).withStyle(ChatFormatting.GRAY));
        int t = Gag.tierFor(wins(s));
        int[] next = {1, 3, 6, 10};
        if (t < 4) lines.add(Component.translatable("pelarikalcer.medal.next", next[t] - wins(s),
                Component.translatable("pelarikalcer.tier." + (t + 1))).withStyle(ChatFormatting.DARK_GRAY));
        lines.add(Component.translatable("pelarikalcer.medal.use").withStyle(ChatFormatting.BLUE));
    }
}
