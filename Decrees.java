package com.phobiaregime;

import com.phobiaregime.Decree.Mode;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.inventory.Inventories;
import net.minecraft.item.AxeItem;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.item.SwordItem;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.stat.Stats;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Список абсурдных королевских указов. */
public final class Decrees {
    public static final List<Decree> ALL = new ArrayList<>();
    private static final Random RND = new Random();

    private Decrees() {}

    static {
        ALL.add(new Decree("Запрет на бег", 60, Mode.CONTINUOUS,
                s -> "Бег подрывает порядок в королевстве! Передвигаться только шагом.",
                p -> p.isSprinting()));

        ALL.add(new Decree("Запрет на прыжки", 45, Mode.CONTINUOUS,
                s -> "Прыжки — бунт против королевской гравитации!",
                p -> jumps(p) > RegimeManager.jumpBase.getOrDefault(p.getUuid(), Integer.MAX_VALUE))
                .start(p -> RegimeManager.jumpBase.put(p.getUuid(), jumps(p))));

        ALL.add(new Decree("Королевский поклон", 30, Mode.DEADLINE,
                s -> "Когда ударит колокол — немедленно присядьте (Shift)! Не успеете — в камеру.",
                p -> !p.isSneaking()).grace(3));

        ALL.add(new Decree("Запрет на острое", 60, Mode.CONTINUOUS,
                s -> "Король боится острого! Держать мечи и топоры в руках запрещено.",
                p -> p.getMainHandStack().getItem() instanceof SwordItem
                        || p.getMainHandStack().getItem() instanceof AxeItem
                        || p.getOffHandStack().getItem() instanceof SwordItem
                        || p.getOffHandStack().getItem() instanceof AxeItem));

        ALL.add(new Decree("Головной убор обязателен", 40, Mode.DEADLINE,
                s -> "Король не выносит непокрытых голов! К концу указа наденьте что-нибудь на голову.",
                p -> p.getEquippedStack(EquipmentSlot.HEAD).isEmpty()));

        ALL.add(new Decree("Небо принадлежит королю", 40, Mode.CONTINUOUS,
                s -> "Смотреть на небо запрещено — оно собственность короны!",
                p -> p.getPitch() < -60));

        ALL.add(new Decree("Молчание — золото", 45, Mode.CONTINUOUS,
                s -> "Королю нужна тишина. Любое сообщение в чате — государственная измена.",
                p -> RegimeManager.chatted.contains(p.getUuid())));

        ALL.add(new Decree("Вода — собственность казны", 45, Mode.CONTINUOUS,
                s -> "Купаться в королевской воде без разрешения запрещено!",
                p -> p.isTouchingWater()));

        ALL.add(new Decree("Королевский портрет", 20, Mode.CONTINUOUS,
                s -> "Все замерли! Художник пишет портрет — не сходите с места дальше чем на 1 блок.",
                p -> {
                    var start = RegimeManager.startPos.get(p.getUuid());
                    return start != null && p.getPos().squaredDistanceTo(start) > 2.25;
                })
                .start(p -> RegimeManager.startPos.put(p.getUuid(), p.getPos())));

        ALL.add(tax("железные слитки", Items.IRON_INGOT, 3));
        ALL.add(tax("хлеб", Items.BREAD, 5));
        ALL.add(tax("уголь", Items.COAL, 8));

        ALL.add(new Decree("Королевская очередь", 120, Mode.DEADLINE,
                s -> {
                    BlockPos sp = s.getOverworld().getSpawnPos();
                    return "Все — в очередь за королевским хлебом! Трон: X=" + sp.getX() + " Z=" + sp.getZ()
                            + ". Встаньте в радиусе 8 блоков (Верхний мир). Кто ближе — тот выше в очереди и получит больше хлеба.";
                },
                p -> !atThrone(p)).queue());
    }

    public static Decree random() {
        return ALL.get(RND.nextInt(ALL.size()));
    }

    private static Decree tax(String name, Item item, int n) {
        return new Decree("Налог: " + name, 90, Mode.DEADLINE,
                s -> "Сдайте королю " + n + " × " + name + "! Предметы будут изъяты из инвентаря. Не принесёте — тюрьма.",
                p -> p.getInventory().count(item) < n)
                .success(p -> {
                    Inventories.remove(p.getInventory(), st -> st.isOf(item), n, false);
                    p.sendMessage(Text.literal("💰 Налог изъят: " + n + " × " + name).formatted(Formatting.GOLD));
                });
    }

    private static int jumps(ServerPlayerEntity p) {
        return p.getStatHandler().getStat(Stats.CUSTOM.getOrCreateStat(Stats.JUMP));
    }

    public static double throneDist(ServerPlayerEntity p) {
        if (RegimeManager.server == null) return Double.MAX_VALUE;
        if (p.getWorld().getRegistryKey() != World.OVERWORLD) return Double.MAX_VALUE;
        BlockPos sp = RegimeManager.server.getOverworld().getSpawnPos();
        double dx = p.getX() - (sp.getX() + 0.5);
        double dz = p.getZ() - (sp.getZ() + 0.5);
        return Math.sqrt(dx * dx + dz * dz);
    }

    private static boolean atThrone(ServerPlayerEntity p) {
        return throneDist(p) <= 8.0;
    }
}
