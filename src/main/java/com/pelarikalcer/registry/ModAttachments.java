package com.pelarikalcer.registry;

import com.pelarikalcer.PelariKalcer;
import com.pelarikalcer.data.Gag;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModAttachments {
    private ModAttachments() {}

    public static final DeferredRegister<AttachmentType<?>> TYPES = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, PelariKalcer.MODID);

    /** A player's race record, butt size and worn medal: saved, kept through death, sent to everyone who sees them. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Gag>> GAG = TYPES.register("gag",
            () -> AttachmentType.builder(() -> Gag.NONE).serialize(Gag.CODEC).copyOnDeath().sync(Gag.STREAM).build());
}
