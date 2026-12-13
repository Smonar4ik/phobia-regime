package com.phobiaregime;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Хранит данные всех игроков в мире (переживает перезапуск сервера). */
public class PhobiaState extends PersistentState {
    public static PhobiaState STATE;

    private final Map<UUID, PlayerData> players = new HashMap<>();

    public static void init(MinecraftServer server) {
        STATE = server.getOverworld().getPersistentStateManager()
                .getOrCreate(PhobiaState::fromNbt, PhobiaState::new, PhobiaRegimeMod.MOD_ID);
    }

    public PlayerData get(UUID id) {
        markDirty();
        return players.computeIfAbsent(id, k -> new PlayerData());
    }

    public static PhobiaState fromNbt(NbtCompound nbt) {
        PhobiaState s = new PhobiaState();
        NbtCompound all = nbt.getCompound("players");
        for (String k : all.getKeys()) {
            try {
                s.players.put(UUID.fromString(k), PlayerData.fromNbt(all.getCompound(k)));
            } catch (IllegalArgumentException ignored) {
            }
        }
        return s;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt) {
        NbtCompound all = new NbtCompound();
        players.forEach((id, d) -> all.put(id.toString(), d.toNbt()));
        nbt.put("players", all);
        return nbt;
    }
}
