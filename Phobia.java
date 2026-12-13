package com.phobiaregime;

import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

public final class Phobia {

    @FunctionalInterface
    public interface Trigger {
        boolean test(Ctx c);
    }

    /** Контекст проверки: игрок, мир, позиция, данные, уровень стака и текущий тик. */
    public record Ctx(ServerPlayerEntity player, ServerWorld world, BlockPos pos,
                      PlayerData data, int stacks, int tick) {}

    /** Эффект, который накладывается, когда фобия «сработала». */
    public record Eff(StatusEffect type, int amp) {}

    public final String id;
    public final String name;
    public final String description;
    public final PhobiaRarity rarity;
    public final Trigger trigger;
    public final Eff[] effects;
    /** Если true — каждый раз выбираются случайные эффекты из списка (Панафобия). */
    public final boolean chaos;

    public Phobia(String id, String name, String description, PhobiaRarity rarity,
                  Trigger trigger, Eff... effects) {
        this(id, name, description, rarity, false, trigger, effects);
    }

    private Phobia(String id, String name, String description, PhobiaRarity rarity,
                   boolean chaos, Trigger trigger, Eff[] effects) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.rarity = rarity;
        this.chaos = chaos;
        this.trigger = trigger;
        this.effects = effects;
    }

    public static Phobia chaotic(String id, String name, String description, PhobiaRarity rarity,
                                 Trigger trigger, Eff... effects) {
        return new Phobia(id, name, description, rarity, true, trigger, effects);
    }
}
