package com.phobiaregime;

import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/** Королевский указ. */
public final class Decree {
    public enum Mode {
        /** Нарушение проверяется постоянно, пока указ действует. */
        CONTINUOUS,
        /** Проверка один раз — в момент окончания указа. */
        DEADLINE
    }

    public final String title;
    public final int seconds;
    public final Mode mode;
    public final Function<MinecraftServer, String> text;
    /** true = игрок нарушает указ. */
    public final Predicate<ServerPlayerEntity> violates;

    public Consumer<ServerPlayerEntity> onStart = p -> {};
    public Consumer<ServerPlayerEntity> onSuccess;
    public int graceTicks = 0;
    public boolean queue = false;

    public Decree(String title, int seconds, Mode mode, Function<MinecraftServer, String> text,
                  Predicate<ServerPlayerEntity> violates) {
        this.title = title;
        this.seconds = seconds;
        this.mode = mode;
        this.text = text;
        this.violates = violates;
        // по умолчанию за послушание — золотой самородок
        this.onSuccess = mode == Mode.CONTINUOUS
                ? p -> p.getInventory().offerOrDrop(new ItemStack(Items.GOLD_NUGGET))
                : p -> {};
    }

    public Decree start(Consumer<ServerPlayerEntity> c) { this.onStart = c; return this; }
    public Decree success(Consumer<ServerPlayerEntity> c) { this.onSuccess = c; return this; }
    /** Для DEADLINE: за N секунд до конца подаётся сигнал (колокол). */
    public Decree grace(int sec) { this.graceTicks = sec * 20; return this; }
    public Decree queue() { this.queue = true; return this; }
}
