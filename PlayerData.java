package com.phobiaregime;

import net.minecraft.nbt.NbtCompound;

import java.util.LinkedHashMap;
import java.util.Map;

public class PlayerData {
    // ---------- сохраняемое ----------
    /** id фобии -> уровень стака. */
    public final Map<String, Integer> phobias = new LinkedHashMap<>();
    /** Оставшиеся тики до следующей фобии для каждой редкости. */
    public final int[] timers = new int[PhobiaRarity.values().length];

    public int jailLeft;     // оставшееся время тюрьмы в тиках
    public int strikes;      // количество нарушений
    public int retMode;      // режим игры до тюрьмы
    public double retX, retY, retZ;
    public String retDim = "minecraft:overworld";

    // ---------- временное ----------
    public int lastHurtTick = -100000;
    public int speechUntil, failUntil, newBiomeUntil, strokeUntil, panicUntil;
    public float lastHealth = -1;
    public String lastBiome;

    public PlayerData() {
        for (PhobiaRarity r : PhobiaRarity.values()) {
            timers[r.ordinal()] = r.intervalTicks;
        }
    }

    public NbtCompound toNbt() {
        NbtCompound n = new NbtCompound();
        NbtCompound ph = new NbtCompound();
        for (Map.Entry<String, Integer> e : phobias.entrySet()) ph.putInt(e.getKey(), e.getValue());
        n.put("phobias", ph);
        n.putIntArray("timers", timers);
        n.putInt("jailLeft", jailLeft);
        n.putInt("strikes", strikes);
        n.putInt("retMode", retMode);
        n.putDouble("retX", retX);
        n.putDouble("retY", retY);
        n.putDouble("retZ", retZ);
        n.putString("retDim", retDim);
        return n;
    }

    public static PlayerData fromNbt(NbtCompound n) {
        PlayerData d = new PlayerData();
        NbtCompound ph = n.getCompound("phobias");
        for (String k : ph.getKeys()) d.phobias.put(k, ph.getInt(k));
        int[] t = n.getIntArray("timers");
        for (int i = 0; i < Math.min(t.length, d.timers.length); i++) d.timers[i] = t[i];
        d.jailLeft = n.getInt("jailLeft");
        d.strikes = n.getInt("strikes");
        d.retMode = n.getInt("retMode");
        d.retX = n.getDouble("retX");
        d.retY = n.getDouble("retY");
        d.retZ = n.getDouble("retZ");
        if (n.contains("retDim")) d.retDim = n.getString("retDim");
        return d;
    }
}
