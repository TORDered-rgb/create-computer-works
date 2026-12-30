package com.computerworks.component;

import com.computerworks.blueprint.DieArea;
import com.computerworks.blueprint.WaferStock;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Remaining area and the exposed die site on a polished wafer. */
public record WaferComponent(int remainingHundredths, boolean exposed, int exposedSize) {
    public static final Codec<WaferComponent> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("remaining", DieArea.WAFER_HUNDREDTHS).forGetter(WaferComponent::remainingHundredths),
            Codec.BOOL.optionalFieldOf("exposed", false).forGetter(WaferComponent::exposed),
            Codec.INT.optionalFieldOf("die", 0).forGetter(WaferComponent::exposedSize)
    ).apply(instance, WaferComponent::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, WaferComponent> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, WaferComponent::remainingHundredths,
            ByteBufCodecs.BOOL, WaferComponent::exposed,
            ByteBufCodecs.VAR_INT, WaferComponent::exposedSize,
            WaferComponent::new
    );

    public WaferComponent {
        WaferStock stock = new WaferStock(remainingHundredths, exposed, exposedSize);
        remainingHundredths = stock.remainingHundredths();
        exposed = stock.exposed();
        exposedSize = stock.exposedSize();
    }

    public static WaferComponent fresh() {
        return of(WaferStock.fresh());
    }

    public static WaferComponent of(WaferStock stock) {
        return new WaferComponent(stock.remainingHundredths(), stock.exposed(), stock.exposedSize());
    }

    public WaferStock stock() {
        return new WaferStock(remainingHundredths, exposed, exposedSize);
    }
}
