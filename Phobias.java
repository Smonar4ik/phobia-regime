package com.phobiaregime;

import com.phobiaregime.Phobia.Ctx;
import com.phobiaregime.Phobia.Eff;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.mob.EndermanEntity;
import net.minecraft.entity.mob.EndermiteEntity;
import net.minecraft.entity.mob.SilverfishEntity;
import net.minecraft.entity.mob.SpiderEntity;
import net.minecraft.entity.passive.BeeEntity;
import net.minecraft.entity.passive.MooshroomEntity;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;

import java.util.*;
import java.util.function.Predicate;

import static net.minecraft.entity.effect.StatusEffects.*;

/** Реестр всех фобий и условий их срабатывания. */
public final class Phobias {
    private static final Map<String, Phobia> ALL = new LinkedHashMap<>();

    private static final Set<RegistryKey<Biome>> SNOWY = Set.of(
            BiomeKeys.SNOWY_PLAINS, BiomeKeys.ICE_SPIKES, BiomeKeys.FROZEN_PEAKS,
            BiomeKeys.JAGGED_PEAKS, BiomeKeys.SNOWY_SLOPES, BiomeKeys.GROVE,
            BiomeKeys.SNOWY_TAIGA, BiomeKeys.FROZEN_RIVER, BiomeKeys.FROZEN_OCEAN,
            BiomeKeys.DEEP_FROZEN_OCEAN, BiomeKeys.SNOWY_BEACH);

    private Phobias() {}

    // =====================================================================
    //                              ОБЫЧНЫЕ
    // =====================================================================
    public static final Phobia ARACHNOPHOBIA = reg(new Phobia("arachnophobia", "Арахнофобия",
            "боязнь пауков: рядом пауки", PhobiaRarity.COMMON,
            c -> near(c, SpiderEntity.class, 8 + c.stacks()),
            e(SLOWNESS, 0), e(WEAKNESS, 0)));

    public static final Phobia OPHIDIOPHOBIA = reg(new Phobia("ophidiophobia", "Офидиофобия",
            "боязнь змей (змей нет — их роль играют чешуйницы и эндермиты)", PhobiaRarity.COMMON,
            c -> near(c, SilverfishEntity.class, 8 + c.stacks()) || near(c, EndermiteEntity.class, 8 + c.stacks()),
            e(NAUSEA, 0), e(SLOWNESS, 0)));

    public static final Phobia CANINOPHOBIA = reg(new Phobia("caninophobia", "Канинофобия",
            "боязнь собак: рядом волки", PhobiaRarity.COMMON,
            c -> near(c, WolfEntity.class, 8 + c.stacks()),
            e(WEAKNESS, 0), e(NAUSEA, 0)));

    public static final Phobia ACROPHOBIA = reg(new Phobia("acrophobia", "Акрофобия",
            "боязнь высоты: стоите над пропастью или в воздухе", PhobiaRarity.COMMON,
            c -> {
                if (c.player().isClimbing() || c.player().isTouchingWater()) return false;
                World w = c.world();
                int depth = Math.max(5, 9 - c.stacks() / 2);
                BlockPos p = c.pos();
                if (dropBelow(w, p, depth)) return true;
                int open = 0;
                for (BlockPos o : new BlockPos[]{p.north(2), p.south(2), p.east(2), p.west(2)}) {
                    if (dropBelow(w, o, depth)) open++;
                }
                return open >= 2;
            },
            e(NAUSEA, 0), e(SLOWNESS, 0)));

    public static final Phobia CLAUSTROPHOBIA = reg(new Phobia("claustrophobia", "Клаустрофобия",
            "боязнь замкнутого пространства: узкие тоннели и каморки", PhobiaRarity.COMMON,
            c -> {
                BlockPos p = c.pos();
                int n = 0;
                for (int dx = -1; dx <= 1; dx++)
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dz == 0) continue;
                        for (int dy = 0; dy <= 1; dy++) if (solid(c.world(), p.add(dx, dy, dz))) n++;
                    }
                int need = Math.max(9, 13 - c.stacks() / 2);
                return n >= need && solid(c.world(), p.up(2));
            },
            e(SLOWNESS, 0), e(MINING_FATIGUE, 0), e(NAUSEA, 0)));

    public static final Phobia SCOTOPHOBIA = reg(new Phobia("scotophobia", "Скотофобия",
            "боязнь тьмы: уровень света слишком низкий", PhobiaRarity.COMMON,
            c -> c.world().getLightLevel(c.pos()) <= Math.min(7, 3 + c.stacks() / 2),
            e(SLOWNESS, 0), e(WEAKNESS, 0)));

    public static final Phobia AMATHOPHOBIA = reg(new Phobia("amathophobia", "Амитофобия",
            "боязнь пыли: песок и гравий под ногами", PhobiaRarity.COMMON,
            c -> dusty(c.world().getBlockState(c.pos())) || dusty(c.world().getBlockState(c.pos().down())),
            e(HUNGER, 0), e(WEAKNESS, 0)));

    public static final Phobia ABLUTOPHOBIA = reg(new Phobia("ablutophobia", "Аблутофобия",
            "боязнь мытья или купания: вы в воде", PhobiaRarity.COMMON,
            c -> c.player().isTouchingWater(),
            e(WEAKNESS, 0), e(SLOWNESS, 0)));

    public static final Phobia APIPHOBIA = reg(new Phobia("apiphobia", "Апифобия",
            "боязнь пчёл и ос: рядом пчёлы", PhobiaRarity.COMMON,
            c -> near(c, BeeEntity.class, 8 + c.stacks()),
            e(SLOWNESS, 0), e(NAUSEA, 0)));

    public static final Phobia ALLIUMPHOBIA = reg(new Phobia("alliumphobia", "Аллиумфобия",
            "боязнь чеснока (в игре — цветок аллиум рядом или в инвентаре)", PhobiaRarity.COMMON,
            c -> c.player().getInventory().count(Items.ALLIUM) > 0
                    || anyBlock(c, 3, s -> s.isOf(Blocks.ALLIUM) || s.isOf(Blocks.POTTED_ALLIUM)),
            e(NAUSEA, 0), e(HUNGER, 0)));

    public static final Phobia ARITHMOPHOBIA = reg(new Phobia("arithmophobia", "Аритмофобия",
            "боязнь чисел: число 13 (высота Y=13, 13 предметов в руке, 13 уровень, 13 голода)",
            PhobiaRarity.COMMON,
            c -> c.pos().getY() == 13
                    || c.player().getMainHandStack().getCount() == 13
                    || c.player().experienceLevel == 13
                    || c.player().getHungerManager().getFoodLevel() == 13,
            e(NAUSEA, 0), e(WEAKNESS, 0)));

    public static final Phobia MYCOPHOBIA = reg(new Phobia("mycophobia", "Микотофобия",
            "боязнь грибов: грибы, мицелий, грибные коровы", PhobiaRarity.COMMON,
            c -> near(c, MooshroomEntity.class, 6) || anyBlock(c, 3, s ->
                    s.isOf(Blocks.RED_MUSHROOM) || s.isOf(Blocks.BROWN_MUSHROOM)
                            || s.isOf(Blocks.RED_MUSHROOM_BLOCK) || s.isOf(Blocks.BROWN_MUSHROOM_BLOCK)
                            || s.isOf(Blocks.MUSHROOM_STEM) || s.isOf(Blocks.CRIMSON_FUNGUS)
                            || s.isOf(Blocks.WARPED_FUNGUS) || s.isOf(Blocks.MYCELIUM)),
            e(NAUSEA, 0), e(WEAKNESS, 0)));

    public static final Phobia AUTOMYSOPHOBIA = reg(new Phobia("automysophobia", "Аутомизофобия",
            "боязнь загрязнить себя: грязь под ногами или гнилая плоть в инвентаре", PhobiaRarity.COMMON,
            c -> dirty(c.world().getBlockState(c.pos())) || dirty(c.world().getBlockState(c.pos().down()))
                    || c.player().getInventory().count(Items.ROTTEN_FLESH) > 0,
            e(HUNGER, 0), e(NAUSEA, 0)));

    // =====================================================================
    //                              ЭПИЧНЫЕ
    // =====================================================================
    public static final Phobia ALGOPHOBIA = reg(new Phobia("algophobia", "Алгофобия",
            "боязнь боли: после получения урона вас парализует страх", PhobiaRarity.EPIC,
            c -> c.tick() - c.data().lastHurtTick < 80 + 40 * c.stacks(),
            e(SLOWNESS, 0), e(WEAKNESS, 0), e(MINING_FATIGUE, 0)));

    public static final Phobia HEMATOPHOBIA = reg(new Phobia("hematophobia", "Гематофобия",
            "боязнь крови: мало здоровья или вы только что ранены", PhobiaRarity.EPIC,
            c -> c.player().getHealth() <= c.player().getMaxHealth() * 0.5f
                    || c.tick() - c.data().lastHurtTick < 60,
            e(NAUSEA, 0), e(SLOWNESS, 0)));

    public static final Phobia AGORAPHOBIA = reg(new Phobia("agoraphobia", "Агорафобия",
            "боязнь публичных мест и толпы: много игроков или существ рядом", PhobiaRarity.EPIC,
            c -> {
                Box b12 = c.player().getBoundingBox().expand(12);
                List<PlayerEntity> others = c.world().getEntitiesByClass(PlayerEntity.class, b12,
                        p -> p != c.player() && !p.isSpectator());
                Box b8 = c.player().getBoundingBox().expand(8);
                int crowd = c.world().getEntitiesByClass(LivingEntity.class, b8,
                        e -> e != c.player() && e.isAlive()).size();
                return others.size() >= 2 || crowd >= Math.max(6, 14 - c.stacks());
            },
            e(WEAKNESS, 0), e(SLOWNESS, 0), e(NAUSEA, 0)));

    public static final Phobia AVIAPHOBIA = reg(new Phobia("aviaphobia", "Авиафобия",
            "боязнь полётов: элитры или долгий полёт над землёй", PhobiaRarity.EPIC,
            c -> c.player().isFallFlying()
                    || (!c.player().isOnGround() && !c.player().isTouchingWater()
                    && dropBelow(c.world(), c.pos(), 20)),
            e(NAUSEA, 0), e(DARKNESS, 0), e(WEAKNESS, 0)));

    public static final Phobia GLOSSOPHOBIA = reg(new Phobia("glossophobia", "Глоссофобия",
            "боязнь публичных выступлений: после сообщения в чат вас трясёт", PhobiaRarity.EPIC,
            c -> c.tick() < c.data().speechUntil,
            e(DARKNESS, 0), e(WEAKNESS, 1), e(SLOWNESS, 0), e(NAUSEA, 0)));

    public static final Phobia CRYOPHOBIA = reg(new Phobia("cryophobia", "Криофобия",
            "боязнь холода и льда: снег, лёд, замерзание", PhobiaRarity.EPIC,
            c -> c.player().getFrozenTicks() > 0 || anyBlock(c, 2, s ->
                    s.isOf(Blocks.ICE) || s.isOf(Blocks.PACKED_ICE) || s.isOf(Blocks.BLUE_ICE)
                            || s.isOf(Blocks.FROSTED_ICE) || s.isOf(Blocks.SNOW_BLOCK)
                            || s.isOf(Blocks.POWDER_SNOW) || s.isOf(Blocks.SNOW)),
            e(SLOWNESS, 1), e(MINING_FATIGUE, 0), e(WEAKNESS, 0)));

    public static final Phobia SELENOPHOBIA = reg(new Phobia("selenophobia", "Селенофобия",
            "боязнь Луны: ночь под открытым небом", PhobiaRarity.EPIC,
            c -> overworld(c.world()) && night(c.world()) && c.world().isSkyVisible(c.pos()),
            e(WEAKNESS, 0), e(SLOWNESS, 0)));

    public static final Phobia HELIOPHOBIA = reg(new Phobia("heliophobia", "Гелиофобия",
            "боязнь Солнца: день под открытым небом (прячьтесь в тени!)", PhobiaRarity.EPIC,
            c -> overworld(c.world()) && !night(c.world()) && !c.world().isRaining()
                    && c.world().isSkyVisible(c.pos()),
            e(WEAKNESS, 0), e(MINING_FATIGUE, 0), e(HUNGER, 0)));

    public static final Phobia ANTLOPHOBIA = reg(new Phobia("antlophobia", "Антилофобия",
            "боязнь наводнений: дождь над головой или погружение в воду", PhobiaRarity.EPIC,
            c -> c.world().hasRain(c.pos()) || c.player().isSubmergedInWater(),
            e(SLOWNESS, 0), e(NAUSEA, 0), e(WEAKNESS, 0)));

    public static final Phobia AURORAPHOBIA = reg(new Phobia("aurorophobia", "Аврорафобия",
            "боязнь северного сияния: ночное небо в снежных биомах", PhobiaRarity.EPIC,
            c -> overworld(c.world()) && night(c.world()) && c.world().isSkyVisible(c.pos())
                    && c.world().getBiome(c.pos()).getKey().map(SNOWY::contains).orElse(false),
            e(DARKNESS, 0), e(NAUSEA, 0), e(SLOWNESS, 1)));

    public static final Phobia ATYCHIPHOBIA = reg(new Phobia("atychiphobia", "Атихифобия",
            "боязнь неудачи: после смерти вы долго не можете прийти в себя", PhobiaRarity.EPIC,
            c -> c.tick() < c.data().failUntil,
            e(WEAKNESS, 1), e(SLOWNESS, 0), e(MINING_FATIGUE, 1)));

    public static final Phobia NEOPHOBIA = reg(new Phobia("neophobia", "Неофобия",
            "боязнь нового: каждая смена биома вызывает панику", PhobiaRarity.EPIC,
            c -> {
                String b = c.world().getBiome(c.pos()).getKey().map(k -> k.getValue().toString()).orElse("?");
                String last = c.data().lastBiome;
                c.data().lastBiome = b;
                if (last != null && !last.equals(b)) c.data().newBiomeUntil = c.tick() + 100 + 40 * c.stacks();
                return c.tick() < c.data().newBiomeUntil;
            },
            e(NAUSEA, 0), e(SLOWNESS, 0)));

    public static final Phobia ENDERPHOBIA = reg(new Phobia("enderphobia", "Эндерофобия",
            "(авторская) боязнь странных высоких существ: рядом эндермен", PhobiaRarity.EPIC,
            c -> near(c, EndermanEntity.class, 16),
            e(NAUSEA, 0), e(SLOWNESS, 0), e(WEAKNESS, 0)));

    public static final Phobia PYROPHOBIA = reg(new Phobia("pyrophobia", "Пирофобия",
            "(авторская) боязнь огня: огонь, лава, магма, костры рядом", PhobiaRarity.EPIC,
            c -> c.player().isOnFire() || anyBlock(c, 3, s ->
                    s.isIn(BlockTags.FIRE) || s.isOf(Blocks.LAVA) || s.isOf(Blocks.MAGMA_BLOCK)
                            || s.isOf(Blocks.CAMPFIRE) || s.isOf(Blocks.SOUL_CAMPFIRE)),
            e(NAUSEA, 0), e(SLOWNESS, 0), e(WEAKNESS, 0)));

    // =====================================================================
    //                             МИФИЧЕСКИЕ
    // =====================================================================
    public static final Phobia PANAPHOBIA = reg(Phobia.chaotic("panaphobia", "Панафобия",
            "боязнь всего: каждую секунду случайные эффекты страха", PhobiaRarity.MYTHIC,
            c -> true,
            e(SLOWNESS, 0), e(WEAKNESS, 0), e(NAUSEA, 0), e(BLINDNESS, 0),
            e(DARKNESS, 0), e(HUNGER, 0), e(MINING_FATIGUE, 0)));

    public static final Phobia APOPLEXYPHOBIA = reg(new Phobia("apoplexyphobia", "Апоплексифобия",
            "боязнь инсульта: случайные внезапные «приступы» (чем выше стак, тем чаще)", PhobiaRarity.MYTHIC,
            c -> c.tick() < c.data().strokeUntil,
            e(SLOWNESS, 3), e(NAUSEA, 0), e(BLINDNESS, 0), e(WEAKNESS, 2)));

    public static final Phobia PHOBOPHOBIA = reg(new Phobia("phobophobia", "Фобофобия",
            "(авторская) боязнь самих фобий: каждая новая фобия вызывает панику, а все ваши фобии становятся сильнее",
            PhobiaRarity.MYTHIC,
            c -> c.tick() < c.data().panicUntil,
            e(NAUSEA, 0), e(DARKNESS, 0)));

    public static final Phobia THANATOPHOBIA = reg(new Phobia("thanatophobia", "Танатофобия",
            "(авторская) боязнь смерти: здоровье ниже 30%", PhobiaRarity.MYTHIC,
            c -> c.player().getHealth() <= c.player().getMaxHealth() * 0.3f,
            e(DARKNESS, 0), e(WEAKNESS, 1), e(SLOWNESS, 1)));

    public static final Phobia BASILEOPHOBIA = reg(new Phobia("basileophobia", "Базилеофобия",
            "(авторская) боязнь короля: пока действует королевский указ или вы в тюрьме — вас трясёт от ужаса",
            PhobiaRarity.MYTHIC,
            c -> RegimeManager.isDecreeActive() || c.data().jailLeft > 0,
            e(SLOWNESS, 0), e(MINING_FATIGUE, 0), e(NAUSEA, 0)));

    public static final Phobia TAPHOPHOBIA = reg(new Phobia("taphophobia", "Тафофобия",
            "(авторская) боязнь быть погребённым заживо: глубоко под землёй (Y < 0) без доступа к небу",
            PhobiaRarity.MYTHIC,
            c -> overworld(c.world()) && c.pos().getY() < 0 && !c.world().isSkyVisible(c.pos()),
            e(DARKNESS, 0), e(WEAKNESS, 1), e(MINING_FATIGUE, 1)));

    // =====================================================================
    //                               API
    // =====================================================================
    private static Phobia reg(Phobia p) {
        ALL.put(p.id, p);
        return p;
    }

    public static Phobia get(String id) {
        return ALL.get(id);
    }

    public static Collection<Phobia> all() {
        return ALL.values();
    }

    public static List<String> ids() {
        return new ArrayList<>(ALL.keySet());
    }

    public static List<Phobia> byRarity(PhobiaRarity r) {
        List<Phobia> out = new ArrayList<>();
        for (Phobia p : ALL.values()) if (p.rarity == r) out.add(p);
        return out;
    }

    // =====================================================================
    //                            ПОМОЩНИКИ
    // =====================================================================
    private static Eff e(StatusEffect t, int a) {
        return new Eff(t, a);
    }

    private static boolean solid(World w, BlockPos p) {
        return !w.getBlockState(p).getCollisionShape(w, p).isEmpty();
    }

    private static boolean dropBelow(World w, BlockPos p, int depth) {
        for (int i = 1; i <= depth; i++) if (solid(w, p.down(i))) return false;
        return true;
    }

    private static <T extends Entity> boolean near(Ctx c, Class<T> cls, double r) {
        Box box = c.player().getBoundingBox().expand(r);
        return !c.world().getEntitiesByClass(cls, box, Entity::isAlive).isEmpty();
    }

    private static boolean anyBlock(Ctx c, int r, Predicate<BlockState> test) {
        BlockPos o = c.pos();
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int x = -r; x <= r; x++)
            for (int y = -r; y <= r; y++)
                for (int z = -r; z <= r; z++) {
                    m.set(o.getX() + x, o.getY() + y, o.getZ() + z);
                    if (test.test(c.world().getBlockState(m))) return true;
                }
        return false;
    }

    private static boolean dusty(BlockState s) {
        return s.isIn(BlockTags.SAND) || s.isOf(Blocks.GRAVEL);
    }

    private static boolean dirty(BlockState s) {
        return s.isOf(Blocks.MUD) || s.isOf(Blocks.MUDDY_MANGROVE_ROOTS) || s.isOf(Blocks.SLIME_BLOCK);
    }

    private static boolean overworld(World w) {
        return w.getRegistryKey() == World.OVERWORLD;
    }

    private static boolean night(World w) {
        long t = w.getTimeOfDay() % 24000L;
        return t >= 13000L && t < 23000L;
    }
}
