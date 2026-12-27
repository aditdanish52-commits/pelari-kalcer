package com.pelarikalcer.registry;

import com.pelarikalcer.PelariKalcer;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModSounds {
    private ModSounds() {}

    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, PelariKalcer.MODID);

    /** "Panggil Aku Pelari Kalcer" by Mister Kardus: follows the runner, fading with distance. */
    public static final DeferredHolder<SoundEvent, SoundEvent> THEME = sound("theme");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLIP = sound("blip");
    public static final DeferredHolder<SoundEvent, SoundEvent> BEEP = sound("beep");
    public static final DeferredHolder<SoundEvent, SoundEvent> GO = sound("go");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOING = sound("boing");
    public static final DeferredHolder<SoundEvent, SoundEvent> WIN = sound("win");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOSE = sound("lose");
    public static final DeferredHolder<SoundEvent, SoundEvent> MEDAL = sound("medal");
    public static final DeferredHolder<SoundEvent, SoundEvent> FOUL = sound("foul");
    public static final DeferredHolder<SoundEvent, SoundEvent> GROW = sound("grow");

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(PelariKalcer.id(name)));
    }
}
