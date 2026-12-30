package com.computerworks.component;

import java.nio.ByteBuffer;
import java.util.Objects;
import java.util.Optional;

import com.computerworks.blueprint.BlueprintLimits;
import com.computerworks.blueprint.BlueprintText;
import com.computerworks.blueprint.ChipLayout;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * Persistent blueprint stored on a chip blueprint item.
 * New items store raw layout bytes. Older items stored the layout as a base64 string.
 */
public final class ChipBlueprintComponent {
    public static final Codec<ChipBlueprintComponent> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.optionalFieldOf("name", "").forGetter(ChipBlueprintComponent::name),
            Codec.BYTE_BUFFER.optionalFieldOf("layout_bytes").forGetter(component -> Optional.of(ByteBuffer.wrap(component.layoutBytes()))),
            Codec.STRING.optionalFieldOf("layout").forGetter(component -> Optional.empty())
    ).apply(instance, ChipBlueprintComponent::decode));

    public static final StreamCodec<RegistryFriendlyByteBuf, ChipBlueprintComponent> STREAM_CODEC = StreamCodec.of(
            (buf, component) -> {
                buf.writeUtf(component.name, BlueprintText.NAME_LIMIT);
                buf.writeByteArray(component.layout.toBytes());
            },
            buf -> new ChipBlueprintComponent(
                    buf.readUtf(BlueprintText.NAME_LIMIT),
                    ChipLayout.fromBytes(buf.readByteArray(BlueprintLimits.MAX_BYTES))
            )
    );

    private final String name;
    private final ChipLayout layout;

    public ChipBlueprintComponent(String name, ChipLayout layout) {
        this.name = BlueprintText.sanitize(name, BlueprintText.NAME_LIMIT);
        this.layout = Objects.requireNonNull(layout, "layout").copy();
    }

    public static ChipBlueprintComponent empty() {
        return new ChipBlueprintComponent("", ChipLayout.empty());
    }

    public static ChipBlueprintComponent fromStack(ItemStack stack) {
        ChipBlueprintComponent data = stack.get(com.computerworks.registry.ModDataComponents.BLUEPRINT.get());
        return data == null ? empty() : data;
    }

    public String name() {
        return name;
    }

    public ChipLayout layout() {
        return layout.copy();
    }

    public byte[] layoutBytes() {
        return layout.toBytes();
    }

    private static ChipBlueprintComponent decode(String name, Optional<ByteBuffer> bytes, Optional<String> legacy) {
        if (bytes.isPresent()) {
            return new ChipBlueprintComponent(name, ChipLayout.fromBytes(copy(bytes.get())));
        }
        if (legacy.isPresent() && !legacy.get().isEmpty()) {
            return new ChipBlueprintComponent(name, ChipLayout.fromBase64(legacy.get()));
        }
        return new ChipBlueprintComponent(name, ChipLayout.empty());
    }

    static byte[] copy(ByteBuffer buffer) {
        ByteBuffer view = buffer.duplicate();
        byte[] data = new byte[view.remaining()];
        view.get(data);
        return data;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof ChipBlueprintComponent other)) {
            return false;
        }
        return name.equals(other.name) && layout.equals(other.layout);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, layout);
    }
}
