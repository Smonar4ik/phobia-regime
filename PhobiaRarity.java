package com.phobiaregime;

import net.minecraft.util.Formatting;

public enum PhobiaRarity {
    COMMON("Обычная", Formatting.GRAY, 6 * 60 * 20),       // каждые 6 минут
    EPIC("Эпичная", Formatting.LIGHT_PURPLE, 10 * 60 * 20), // каждые 10 минут
    MYTHIC("Мифическая", Formatting.GOLD, 12 * 60 * 20);    // каждые 12 минут

    public final String title;
    public final Formatting color;
    /** Интервал выдачи в тиках (можно менять командой /phobias interval). */
    public int intervalTicks;

    PhobiaRarity(String title, Formatting color, int intervalTicks) {
        this.title = title;
        this.color = color;
        this.intervalTicks = intervalTicks;
    }

    public static PhobiaRarity byName(String s) {
        for (PhobiaRarity r : values()) {
            if (r.name().equalsIgnoreCase(s)) return r;
        }
        return null;
    }
}
