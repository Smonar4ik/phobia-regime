package com.phobiaregime;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

import java.util.*;

/** Диктатура: указы, очереди, налоги, угрозы и тюрьма. */
public final class RegimeManager {
    public static MinecraftServer server;

    // состояние текущего указа (используется в Decrees)
    public static final Set<UUID> chatted = new HashSet<>();
    public static final Map<UUID, Integer> jumpBase = new HashMap<>();
    public static final Map<UUID, Vec3d> startPos = new HashMap<>();

    private static final Set<UUID> punished = new HashSet<>();
    private static final Random RND = new Random();
    private static final int JAIL_Y = 300;

    private static Decree active;
    private static int activeEnd, nextDecree, nextThreat, decreeNo;
    private static boolean signalled;

    private static final String[] THREATS = {
            "👑 Король следит за вами. Камера 5×5 всегда готова.",
            "🚔 Королевская стража уже выехала проверять ваши карманы.",
            "📢 Напоминаем: незнание указов не освобождает от тюрьмы.",
            "🧾 Налоговая инспекция королевства уже рядом. Спрячьте золото.",
            "⛓ Ходят слухи, что в подвале места на всех хватит.",
            "🕵 Доносчики короля слушают каждое ваше слово.",
            "🍞 Очередь за хлебом начинается там, где вас никто не ждёт.",
            "⚖ Король милостив. Пока вы послушны."
    };

    private RegimeManager() {}

    public static void reset() {
        active = null;
        nextDecree = nextThreat = decreeNo = 0;
        chatted.clear();
        jumpBase.clear();
        startPos.clear();
        punished.clear();
        server = null;
    }

    public static boolean isDecreeActive() {
        return active != null;
    }

    // =====================================================================
    public static void tick(MinecraftServer s) {
        server = s;
        PhobiaState st = PhobiaState.STATE;
        if (st == null) return;
        int t = s.getTicks();

        if (nextDecree == 0) nextDecree = t + 20 * 120;
        if (nextThreat == 0) nextThreat = t + 20 * 150;

        List<ServerPlayerEntity> players = s.getPlayerManager().getPlayerList();

        for (ServerPlayerEntity p : new ArrayList<>(players)) {
            PlayerData d = st.get(p.getUuid());
            if (d.jailLeft > 0) tickJail(p, d, t);
        }
        if (players.isEmpty()) return;

        if (active == null) {
            if (t >= nextDecree) startDecree(Decrees.random(), t);
        } else {
            if (active.mode == Decree.Mode.CONTINUOUS && t % 5 == 0) {
                for (ServerPlayerEntity p : new ArrayList<>(players)) {
                    if (eligible(p) && !punished.contains(p.getUuid()) && active.violates.test(p)) {
                        punished.add(p.getUuid());
                        punish(p, "нарушение указа «" + active.title + "»");
                    }
                }
            }
            if (active.graceTicks > 0 && !signalled && t >= activeEnd - active.graceTicks) {
                signalled = true;
                broadcast(Text.literal("🔔 ДЗЫНЬ! Король ждёт! Исполняйте указ СЕЙЧАС!").formatted(Formatting.RED, Formatting.BOLD));
                for (ServerPlayerEntity p : players) p.playSound(SoundEvents.BLOCK_BELL_USE, 1.0f, 1.0f);
            }
            if (t >= activeEnd) finishDecree(t);
        }

        if (t >= nextThreat) {
            broadcast(Text.literal(THREATS[RND.nextInt(THREATS.length)]).formatted(Formatting.DARK_RED, Formatting.ITALIC));
            nextThreat = t + 20 * (120 + RND.nextInt(120));
        }
    }

    // =====================================================================
    //                              УКАЗЫ
    // =====================================================================
    public static void startDecree(Decree d, int t) {
        active = d;
        decreeNo++;
        activeEnd = t + d.seconds * 20;
        signalled = false;
        punished.clear();
        chatted.clear();
        jumpBase.clear();
        startPos.clear();

        broadcast(Text.literal("📜 КОРОЛЕВСКИЙ УКАЗ №" + decreeNo + ": " + d.title.toUpperCase())
                .formatted(Formatting.GOLD, Formatting.BOLD));
        broadcast(Text.literal(d.text.apply(server) + " (" + d.seconds + " с.)").formatted(Formatting.YELLOW));
        broadcast(Text.literal("За неповиновение — тюрьма!").formatted(Formatting.RED));

        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            p.playSound(SoundEvents.BLOCK_BELL_USE, 1.0f, 0.7f);
            if (eligible(p)) d.onStart.accept(p);
        }
    }

    /** Для команды /regime decree. */
    public static void forceDecree(MinecraftServer s, Integer index) {
        server = s;
        Decree d = index == null ? Decrees.random()
                : Decrees.ALL.get(Math.max(1, Math.min(index, Decrees.ALL.size())) - 1);
        startDecree(d, s.getTicks());
    }

    private static void finishDecree(int t) {
        Decree d = active;
        active = null;
        PhobiaState st = PhobiaState.STATE;

        List<ServerPlayerEntity> ok = new ArrayList<>();
        int violators = punished.size();
        for (ServerPlayerEntity p : new ArrayList<>(server.getPlayerManager().getPlayerList())) {
            if (!eligible(p) || punished.contains(p.getUuid())) continue;
            if (d.mode == Decree.Mode.DEADLINE && d.violates.test(p)) {
                punished.add(p.getUuid());
                violators++;
                punish(p, "невыполнение указа «" + d.title + "»");
                continue;
            }
            ok.add(p);
        }

        if (d.queue) {
            ok.sort(Comparator.comparingDouble(Decrees::throneDist));
            for (int i = 0; i < ok.size(); i++) {
                int n = i == 0 ? 3 : (i == 1 ? 2 : 1);
                ServerPlayerEntity p = ok.get(i);
                p.getInventory().offerOrDrop(new ItemStack(Items.BREAD, n));
                p.sendMessage(Text.literal("🍞 Вы №" + (i + 1) + " в очереди. Королевский хлеб ×" + n)
                        .formatted(Formatting.GOLD));
            }
        }

        for (ServerPlayerEntity p : ok) {
            PlayerData pd = st.get(p.getUuid());
            pd.strikes = Math.max(0, pd.strikes - 1);
            d.onSuccess.accept(p);
            p.sendMessage(Text.literal("👑 Король доволен вашим послушанием.").formatted(Formatting.GREEN));
        }

        broadcast(Text.literal("📜 Указ №" + decreeNo + " завершён. Отправлено в тюрьму: " + violators)
                .formatted(Formatting.GRAY));
        nextDecree = t + 20 * (240 + RND.nextInt(180));
        punished.clear();
    }

    private static boolean eligible(ServerPlayerEntity p) {
        PlayerData d = PhobiaState.STATE.get(p.getUuid());
        return !p.isCreative() && !p.isSpectator() && d.jailLeft <= 0;
    }

    // =====================================================================
    //                              ТЮРЬМА
    // =====================================================================
    public static void punish(ServerPlayerEntity p, String reason) {
        PlayerData d = PhobiaState.STATE.get(p.getUuid());
        int sec = Math.min(180, 30 + 15 * d.strikes);
        d.strikes++;
        jail(p, d, sec, reason);
    }

    public static void jail(ServerPlayerEntity p, PlayerData d, int seconds, String reason) {
        ServerWorld jw = server.getOverworld();
        BlockPos spawn = jw.getSpawnPos();
        BlockPos base = new BlockPos(spawn.getX(), JAIL_Y, spawn.getZ());
        buildCell(jw, base);

        if (d.jailLeft <= 0) {
            d.retMode = p.interactionManager.getGameMode().getId();
            d.retX = p.getX();
            d.retY = p.getY();
            d.retZ = p.getZ();
            d.retDim = p.getWorld().getRegistryKey().getValue().toString();
        }
        d.jailLeft = Math.max(d.jailLeft, seconds * 20);

        p.changeGameMode(GameMode.ADVENTURE);
        p.teleport(jw, base.getX() + 0.5, JAIL_Y + 1, base.getZ() + 0.5, p.getYaw(), p.getPitch());
        p.fallDistance = 0;

        p.sendMessage(Text.literal("⛓ ТЮРЬМА на " + seconds + " с. Причина: " + reason).formatted(Formatting.RED, Formatting.BOLD));
        broadcast(Text.literal("🚔 " + p.getEntityName() + " отправлен в тюрьму: " + reason).formatted(Formatting.DARK_RED));

        // тюрьма порождает клаустрофобию
        PhobiaManager.grant(p, d, Phobias.CLAUSTROPHOBIA, 1);
    }

    private static void tickJail(ServerPlayerEntity p, PlayerData d, int t) {
        d.jailLeft--;
        if (d.jailLeft <= 0) {
            release(p, d);
            return;
        }
        if (t % 20 == 0) {
            ServerWorld jw = server.getOverworld();
            BlockPos spawn = jw.getSpawnPos();
            double cx = spawn.getX() + 0.5, cz = spawn.getZ() + 0.5;
            boolean outside = p.getServerWorld() != jw
                    || p.squaredDistanceTo(cx, JAIL_Y + 2, cz) > 16;
            if (outside) {
                buildCell(jw, new BlockPos(spawn.getX(), JAIL_Y, spawn.getZ()));
                p.changeGameMode(GameMode.ADVENTURE);
                p.teleport(jw, cx, JAIL_Y + 1, cz, p.getYaw(), p.getPitch());
            }
            p.sendMessage(Text.literal("⛓ Тюрьма: осталось " + (d.jailLeft / 20) + " с.").formatted(Formatting.RED), true);
        }
    }

    public static void release(ServerPlayerEntity p, PlayerData d) {
        d.jailLeft = 0;
        ServerWorld w = server.getWorld(RegistryKey.of(RegistryKeys.WORLD, new Identifier(d.retDim)));
        if (w == null) w = server.getOverworld();
        p.changeGameMode(GameMode.byId(d.retMode));
        p.teleport(w, d.retX, d.retY, d.retZ, p.getYaw(), p.getPitch());
        p.fallDistance = 0;
        p.sendMessage(Text.literal("🔓 Вы свободны. Король милостив… пока.").formatted(Formatting.GREEN));
    }

    private static void buildCell(ServerWorld w, BlockPos base) {
        BlockState brick = Blocks.STONE_BRICKS.getDefaultState();
        for (int dx = -2; dx <= 2; dx++)
            for (int dy = 0; dy <= 4; dy++)
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos pos = base.add(dx, dy, dz);
                    boolean shell = Math.abs(dx) == 2 || Math.abs(dz) == 2 || dy == 0 || dy == 4;
                    BlockState st = shell ? brick : Blocks.AIR.getDefaultState();
                    if (dy == 2 && ((Math.abs(dx) == 2 && dz == 0) || (Math.abs(dz) == 2 && dx == 0)))
                        st = Blocks.IRON_BARS.getDefaultState();
                    if (dy == 4 && dx == 0 && dz == 0) st = Blocks.SEA_LANTERN.getDefaultState();
                    if (!w.getBlockState(pos).equals(st)) w.setBlockState(pos, st);
                }
    }

    // =====================================================================
    //                              СОБЫТИЯ
    // =====================================================================
    public static void onChat(ServerPlayerEntity sender) {
        chatted.add(sender.getUuid());
    }

    public static void onJoin(ServerPlayerEntity p) {
        p.sendMessage(Text.literal("👑 Добро пожаловать в Королевство, подданный!").formatted(Formatting.GOLD, Formatting.BOLD));
        p.sendMessage(Text.literal("Здесь правят указы, очереди и налоги, а страхи множатся. Ваши фобии: /phobias")
                .formatted(Formatting.YELLOW));
    }

    private static void broadcast(Text t) {
        server.getPlayerManager().broadcast(t, false);
    }
}
