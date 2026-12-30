package com.computerworks.component;

import com.computerworks.blueprint.PackageJob;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Pins already attached to an unfinished package. */
public record PackageComponent(int pinsAttached, int pinsRequired) {
    public static final Codec<PackageComponent> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("attached", 0).forGetter(PackageComponent::pinsAttached),
            Codec.INT.fieldOf("required").forGetter(PackageComponent::pinsRequired)
    ).apply(instance, PackageComponent::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, PackageComponent> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PackageComponent::pinsAttached,
            ByteBufCodecs.VAR_INT, PackageComponent::pinsRequired,
            PackageComponent::new
    );

    public PackageComponent {
        PackageJob job = new PackageJob(pinsAttached, pinsRequired);
        pinsAttached = job.pinsAttached();
        pinsRequired = job.pinsRequired();
    }

    public static PackageComponent of(PackageJob job) {
        return new PackageComponent(job.pinsAttached(), job.pinsRequired());
    }

    public PackageJob job() {
        return new PackageJob(pinsAttached, pinsRequired);
    }
}
