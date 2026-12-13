package com.phobiaregime;

import com.phobiaregime.Phobia.Ctx;
import com.phobiaregime.Phobia.Eff;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;

import java.util.*;

public final class PhobiaManager {
    /** Максимальный стак одной фобии. */
    public static final int MAX_STACKS = 10;
    private static final int MAX_AMP = 3;
    /** Шанс, что новая фобия будет УЖЕ имеющейся (т.е. усилит её, а не добавит новую). */
    private static final float STACK_CHANCE = 0.35f;
    private static final Random RND = new Random();

    private PhobiaManager() {}

    public static void tick(MinecraftServer server) {
        PhobiaState st = PhobiaState.STATE;
        if (st == null) return;
        int t = server.getTicks();

        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            PlayerData d = st.get(p.getUuid());

            // отслеживаем получение урона
            float hp = p.getHealth();
            if (d.lastHealth >= 0 && hp < d.lastHealth - 0.01f) d.lastHurtTick = t;
            d.lastHealth = hp;

            if (p.isCreative() || p.isSpectator()) continue;

            // независимые таймеры для каждой редкости: 6 / 10 / 12 минут
            for (PhobiaRarity r : PhobiaRarity.values()) {
                int i = r.ordinal();
                d.timers[i] = Math.min(d.timers[i], r.intervalTicks);
                if (--d.timers[i] <= 0) {
                    d.timers[i] = r.intervalTicks;
                    rollNew(p, d, r);
                }
            }

            if (t % 20 == 0) {
                // случайные «приступы» Апоплексифобии
                int ap = d.phobias.getOrDefault(Phobias.APOPLEXYPHOBIA.id, 0);
                if (ap > 0 && t >= d.strokeUntil && RND.nextInt(Math.max(30, 160 - 12 * ap)) == 0) {
                    d.strokeUntil = t + 100;
                    p.sendMessage(Text.literal("💢 Внезапный приступ!").formatted(Formatting.DARK_RED), true);
                }
                applyEffects(p, d, t);
            }
        }
    }

    /** Выдать новую фобию заданной редкости (или усилить уже имеющуюся). */
    private static void rollNew(ServerPlayerEntity p, PlayerData d, PhobiaRarity r) {
        List<Phobia> pool = new ArrayList<>();
        for (Phobia ph : Phobias.byRarity(r)) {
            if (d.phobias.getOrDefault(ph.id, 0) < MAX_STACKS) pool.add(ph);
        }
        if (pool.isEmpty()) return;

        List<Phobia> owned = new ArrayList<>();
        for (Phobia ph : pool) if (d.phobias.containsKey(ph.id)) owned.add(ph);

        Phobia pick = (!owned.isEmpty() && RND.nextFloat() < STACK_CHANCE)
                ? owned.get(RND.nextInt(owned.size()))
                : pool.get(RND.nextInt(pool.size()));
        grant(p, d, pick, 1);
    }

    /** Добавить фобию: СТАКАЕТСЯ, а не заменяет прежние. */
    public static void grant(ServerPlayerEntity p, PlayerData d, Phobia ph, int amount) {
        int old = d.phobias.getOrDefault(ph.id, 0);
        int now = Math.min(MAX_STACKS, old + amount);
        d.phobias.put(ph.id, now);
        d.panicUntil = p.getServer().getTicks() + 200; // для Фобофобии

        MutableText msg = Text.literal(old == 0 ? "☠ Новая фобия: " : "☠ Фобия усилилась: ")
                .formatted(Formatting.RED, Formatting.BOLD)
                .append(Text.literal(ph.name + " [" + ph.rarity.title + "] ×" + now).formatted(ph.rarity.color, Formatting.BOLD))
                .append(Text.literal("\n" + ph.description).formatted(Formatting.DARK_GRAY, Formatting.ITALIC));
        p.sendMessage(msg);

        ServerWorld w = p.getServerWorld();
        BlockPos pos = p.getBlockPos();
        w.playSound(null, pos,
                ph.rarity == PhobiaRarity.MYTHIC ? SoundEvents.ENTITY_WITHER_AMBIENT : SoundEvents.ENTITY_WARDEN_HEARTBEAT,
                SoundCategory.PLAYERS, 1.0f, 0.8f);

        if (ph.rarity == PhobiaRarity.MYTHIC) {
            p.getServer().getPlayerManager().broadcast(
                    Text.literal("⚡ " + p.getEntityName() + " получил МИФИЧЕСКУЮ фобию: " + ph.name + " ×" + now)
                            .formatted(Formatting.GOLD), false);
        }
    }

    private static int metaBonus(PlayerData d) {
        int s = d.phobias.getOrDefault(Phobias.PHOBOPHOBIA.id, 0);
        return s == 0 ? 0 : 1 + s / 4;
    }

    /** Раз в секунду: проверяем условия всех фобий и накладываем эффекты, суммируя их. */
    private static void applyEffects(ServerPlayerEntity p, PlayerData d, int tick) {
        if (d.phobias.isEmpty()) return;
        ServerWorld w = p.getServerWorld();
        BlockPos pos = p.getBlockPos();
        int bonus = metaBonus(d);

        Map<StatusEffect, Integer> out = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> en : d.phobias.entrySet()) {
            Phobia ph = Phobias.get(en.getKey());
            if (ph == null) continue;
            int stacks = en.getValue();

            boolean on;
            try {
                on = ph.trigger.test(new Ctx(p, w, pos, d, stacks, tick));
            } catch (Exception ex) {
                on = false;
            }
            if (!on) continue;

            Eff[] effs = ph.chaos ? pickRandom(ph.effects, 2 + stacks / 3) : ph.effects;
            for (Eff e : effs) {
                int amp = e.amp() + (stacks - 1) / 2 + bonus;
                // одинаковый эффект от разных фобий складывается: max + 1
                out.merge(e.type(), amp, (a, b) -> Math.max(a, b) + 1);
            }
        }

        for (Map.Entry<StatusEffect, Integer> en : out.entrySet()) {
            int amp = Math.min(MAX_AMP, en.getValue());
            p.addStatusEffect(new StatusEffectInstance(en.getKey(), 60, amp, true, false, true));
        }
    }

    private static Eff[] pickRandom(Eff[] arr, int n) {
        List<Eff> list = new ArrayList<>(Arrays.asList(arr));
        Collections.shuffle(list, RND);
        return list.subList(0, Math.min(n, list.size())).toArray(new Eff[0]);
    }

    // ---------- события ----------
    public static void onChat(ServerPlayerEntity sender) {
        if (PhobiaState.STATE == null) return;
        PlayerData d = PhobiaState.STATE.get(sender.getUuid());
        int s = d.phobias.getOrDefault(Phobias.GLOSSOPHOBIA.id, 0);
        if (s > 0) d.speechUntil = sender.getServer().getTicks() + 100 + 60 * s;
    }

    public static void onDeath(ServerPlayerEntity respawned) {
        if (PhobiaState.STATE == null) return;
        PlayerData d = PhobiaState.STATE.get(respawned.getUuid());
        d.lastHealth = -1;
        int s = d.phobias.getOrDefault(Phobias.ATYCHIPHOBIA.id, 0);
        if (s > 0) d.failUntil = respawned.getServer().getTicks() + 400 + 200 * s;
    }
}
