package com.computerworks.component;

import java.nio.ByteBuffer;
import java.util.Objects;
import java.util.Optional;

import com.computerworks.blueprint.BlueprintLimits;
import com.computerworks.blueprint.BlueprintText;
import com.computerworks.blueprint.CompiledChip;
import com.computerworks.blueprint.CompiledChipCodec;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * Compiled DIP chip stored on the item and copied onto a Power Grid board.
 * New items store raw chip bytes. Older items stored the chip as a base64 string.
 */
public final class CompiledChipComponent {
    public static final Codec<CompiledChipComponent> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.optionalFieldOf("name", "").forGetter(CompiledChipComponent::name),
            Codec.BYTE_BUFFER.optionalFieldOf("chip_bytes").forGetter(component -> Optional.of(ByteBuffer.wrap(CompiledChipCodec.write(component.chip)))),
            Codec.STRING.optionalFieldOf("chip").forGetter(component -> Optional.empty())
    ).apply(instance, CompiledChipComponent::decode));

    public static final StreamCodec<RegistryFriendlyByteBuf, CompiledChipComponent> STREAM_CODEC = StreamCodec.of(
            (buf, component) -> {
                buf.writeUtf(component.name, BlueprintText.NAME_LIMIT);
                buf.writeByteArray(CompiledChipCodec.write(component.chip));
            },
            buf -> new CompiledChipComponent(
                    buf.readUtf(BlueprintText.NAME_LIMIT),
                    CompiledChipCodec.read(buf.readByteArray(BlueprintLimits.MAX_BYTES))
            )
    );

    private final String name;
    private final CompiledChip chip;

    public CompiledChipComponent(String name, CompiledChip chip) {
        this.name = BlueprintText.sanitize(name, BlueprintText.NAME_LIMIT);
        this.chip = Objects.requireNonNull(chip, "chip");
    }

    public String name() {
        return name;
    }

    public CompiledChip chip() {
        return chip;
    }

    private static CompiledChipComponent decode(String name, Optional<ByteBuffer> bytes, Optional<String> legacy) {
        if (bytes.isPresent()) {
            CompiledChip chip = CompiledChipCodec.read(ChipBlueprintComponent.copy(bytes.get()));
            return new CompiledChipComponent(name.isEmpty() ? chip.name() : name, chip);
        }
        if (legacy.isPresent() && !legacy.get().isEmpty()) {
            CompiledChip chip = CompiledChipCodec.fromBase64(legacy.get());
            return new CompiledChipComponent(name.isEmpty() ? chip.name() : name, chip);
        }
        throw new IllegalArgumentException("missing compiled chip");
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof CompiledChipComponent other)) {
            return false;
        }
        return name.equals(other.name) && java.util.Arrays.equals(CompiledChipCodec.write(chip), CompiledChipCodec.write(other.chip));
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, java.util.Arrays.hashCode(CompiledChipCodec.write(chip)));
    }
}
