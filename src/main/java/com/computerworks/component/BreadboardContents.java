package com.computerworks.component;

import java.util.ArrayList;
import java.util.List;

import com.computerworks.breadboard.BreadboardJumper;
import com.computerworks.breadboard.BreadboardState;
import com.computerworks.breadboard.PlacedChip;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/** Chips and jumpers stored on a broken breadboard item. */
public record BreadboardContents(List<SeatedChip> chips, List<SavedJumper> jumpers, List<SavedPart> parts) {
    public static final BreadboardContents EMPTY = new BreadboardContents(List.of(), List.of(), List.of());

    public static final Codec<BreadboardContents> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            SeatedChip.CODEC.listOf().optionalFieldOf("chips", List.of()).forGetter(BreadboardContents::chips),
            SavedJumper.CODEC.listOf().optionalFieldOf("jumpers", List.of()).forGetter(BreadboardContents::jumpers),
            SavedPart.CODEC.listOf().optionalFieldOf("parts", List.of()).forGetter(BreadboardContents::parts)
    ).apply(instance, BreadboardContents::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, BreadboardContents> STREAM_CODEC = StreamCodec.composite(
            SeatedChip.STREAM_CODEC.apply(ByteBufCodecs.list()), BreadboardContents::chips,
            SavedJumper.STREAM_CODEC.apply(ByteBufCodecs.list()), BreadboardContents::jumpers,
            SavedPart.STREAM_CODEC.apply(ByteBufCodecs.list()), BreadboardContents::parts,
            BreadboardContents::new
    );

    public BreadboardContents {
        chips = List.copyOf(chips);
        jumpers = List.copyOf(jumpers);
        parts = List.copyOf(parts);
    }

    public boolean isEmpty() {
        return chips.isEmpty() && jumpers.isEmpty() && parts.isEmpty();
    }

    public static BreadboardContents from(BreadboardState state) {
        List<SeatedChip> chips = new ArrayList<>();
        for (PlacedChip chip : state.chips()) {
            chips.add(new SeatedChip(chip.anchorCol(), chip.stack()));
        }
        List<SavedJumper> jumpers = new ArrayList<>();
        for (BreadboardJumper jumper : state.jumpers()) {
            jumpers.add(new SavedJumper(jumper.from(), jumper.to(), jumper.color()));
        }
        List<SavedPart> parts = new ArrayList<>();
        for (com.computerworks.breadboard.PlacedPart part : state.parts()) {
            parts.add(new SavedPart(part.kind().name(), part.hole(), part.levers()));
        }
        return new BreadboardContents(chips, jumpers, parts);
    }

    public void apply(BreadboardState state) {
        state.loadContents(this);
    }

    public record SeatedChip(int col, ItemStack stack) {
        public static final Codec<SeatedChip> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("col").forGetter(SeatedChip::col),
                ItemStack.CODEC.fieldOf("item").forGetter(SeatedChip::stack)
        ).apply(instance, SeatedChip::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, SeatedChip> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, SeatedChip::col,
                ItemStack.STREAM_CODEC, SeatedChip::stack,
                SeatedChip::new
        );
    }

    public record SavedPart(String kind, int hole, int levers) {
        public static final Codec<SavedPart> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("kind").forGetter(SavedPart::kind),
                Codec.INT.fieldOf("hole").forGetter(SavedPart::hole),
                Codec.INT.fieldOf("levers").forGetter(SavedPart::levers)
        ).apply(instance, SavedPart::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, SavedPart> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, SavedPart::kind,
                ByteBufCodecs.VAR_INT, SavedPart::hole,
                ByteBufCodecs.VAR_INT, SavedPart::levers,
                SavedPart::new
        );
    }

    public record SavedJumper(int from, int to, int color) {
        public static final Codec<SavedJumper> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("from").forGetter(SavedJumper::from),
                Codec.INT.fieldOf("to").forGetter(SavedJumper::to),
                Codec.INT.fieldOf("color").forGetter(SavedJumper::color)
        ).apply(instance, SavedJumper::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, SavedJumper> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, SavedJumper::from,
                ByteBufCodecs.VAR_INT, SavedJumper::to,
                ByteBufCodecs.VAR_INT, SavedJumper::color,
                SavedJumper::new
        );
    }
}
