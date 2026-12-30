package com.computerworks.blueprint;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Per-player template libraries stored in the world. The mod ships no premade cells.
 */
public final class TemplateLibraryData extends SavedData {
    public static final String NAME = "computerworks_templates";
    public static final int MAX_TEMPLATES = 32;
    public static final Factory<TemplateLibraryData> FACTORY = new Factory<>(TemplateLibraryData::new, TemplateLibraryData::load);

    private final Map<UUID, List<ChipTemplate>> libraries = new HashMap<>();

    public static TemplateLibraryData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    public static TemplateLibraryData load(CompoundTag tag, HolderLookup.Provider registries) {
        TemplateLibraryData data = new TemplateLibraryData();
        CompoundTag players = tag.getCompound("players");
        for (String key : players.getAllKeys()) {
            try {
                UUID id = UUID.fromString(key);
                data.libraries.put(id, new ArrayList<>(TemplateCodec.read(players.getByteArray(key))));
            } catch (RuntimeException ignored) {
                // Drop a corrupt library rather than failing the world load.
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag players = new CompoundTag();
        for (Map.Entry<UUID, List<ChipTemplate>> entry : libraries.entrySet()) {
            players.putByteArray(entry.getKey().toString(), TemplateCodec.write(entry.getValue()));
        }
        tag.put("players", players);
        return tag;
    }

    public List<ChipTemplate> library(UUID player) {
        return List.copyOf(libraries.getOrDefault(player, List.of()));
    }

    public byte[] bytes(UUID player) {
        return TemplateCodec.write(library(player));
    }

    public boolean put(UUID player, ChipTemplate template) {
        List<ChipTemplate> list = libraries.computeIfAbsent(player, ignored -> new ArrayList<>());
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id().equals(template.id())) {
                list.set(i, template);
                setDirty();
                return true;
            }
        }
        if (list.size() >= MAX_TEMPLATES) {
            return false;
        }
        list.add(template);
        setDirty();
        return true;
    }

    public boolean rename(UUID player, String id, String name, String description) {
        List<ChipTemplate> list = libraries.get(player);
        if (list == null) {
            return false;
        }
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id().equals(id)) {
                list.set(i, list.get(i).renamed(name, description));
                setDirty();
                return true;
            }
        }
        return false;
    }

    public boolean delete(UUID player, String id) {
        List<ChipTemplate> list = libraries.get(player);
        if (list == null) {
            return false;
        }
        boolean removed = list.removeIf(template -> template.id().equals(id));
        if (removed) {
            setDirty();
        }
        return removed;
    }
}
