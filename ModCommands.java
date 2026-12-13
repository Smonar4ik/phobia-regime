package com.phobiaregime;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.command.CommandSource;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;
import java.util.Map;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

public final class ModCommands {
    private ModCommands() {}

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(literal("phobias")
                .executes(ctx -> list(ctx.getSource()))
                .then(literal("give").requires(s -> s.hasPermissionLevel(2))
                        .then(argument("player", EntityArgumentType.player())
                                .then(argument("id", StringArgumentType.word())
                                        .suggests((c, b) -> CommandSource.suggestMatching(Phobias.ids(), b))
                                        .executes(c -> give(c, 1))
                                        .then(argument("amount", IntegerArgumentType.integer(1, PhobiaManager.MAX_STACKS))
                                                .executes(c -> give(c, IntegerArgumentType.getInteger(c, "amount")))))))
                .then(literal("clear").requires(s -> s.hasPermissionLevel(2))
                        .then(argument("player", EntityArgumentType.player())
                                .executes(c -> {
                                    ServerPlayerEntity t = EntityArgumentType.getPlayer(c, "player");
                                    PhobiaState.STATE.get(t.getUuid()).phobias.clear();
                                    c.getSource().sendFeedback(() -> Text.literal("Фобии игрока очищены."), true);
                                    return 1;
                                })))
                .then(literal("interval").requires(s -> s.hasPermissionLevel(2))
                        .then(argument("rarity", StringArgumentType.word())
                                .suggests((c, b) -> CommandSource.suggestMatching(List.of("common", "epic", "mythic"), b))
                                .then(argument("seconds", IntegerArgumentType.integer(5))
                                        .executes(c -> {
                                            PhobiaRarity r = PhobiaRarity.byName(StringArgumentType.getString(c, "rarity"));
                                            if (r == null) {
                                                c.getSource().sendError(Text.literal("Редкость: common / epic / mythic"));
                                                return 0;
                                            }
                                            r.intervalTicks = IntegerArgumentType.getInteger(c, "seconds") * 20;
                                            c.getSource().sendFeedback(() -> Text.literal(
                                                    "Интервал «" + r.title + "»: " + r.intervalTicks / 20 + " с."), true);
                                            return 1;
                                        })))));

        dispatcher.register(literal("regime").requires(s -> s.hasPermissionLevel(2))
                .then(literal("decree")
                        .executes(c -> {
                            RegimeManager.forceDecree(c.getSource().getServer(), null);
                            return 1;
                        })
                        .then(argument("n", IntegerArgumentType.integer(1))
                                .executes(c -> {
                                    RegimeManager.forceDecree(c.getSource().getServer(), IntegerArgumentType.getInteger(c, "n"));
                                    return 1;
                                })))
                .then(literal("jail")
                        .then(argument("player", EntityArgumentType.player())
                                .then(argument("seconds", IntegerArgumentType.integer(5, 600))
                                        .executes(c -> {
                                            RegimeManager.server = c.getSource().getServer();
                                            ServerPlayerEntity t = EntityArgumentType.getPlayer(c, "player");
                                            PlayerData d = PhobiaState.STATE.get(t.getUuid());
                                            RegimeManager.jail(t, d, IntegerArgumentType.getInteger(c, "seconds"), "приказ короля");
                                            return 1;
                                        }))))
                .then(literal("pardon")
                        .then(argument("player", EntityArgumentType.player())
                                .executes(c -> {
                                    RegimeManager.server = c.getSource().getServer();
                                    ServerPlayerEntity t = EntityArgumentType.getPlayer(c, "player");
                                    PlayerData d = PhobiaState.STATE.get(t.getUuid());
                                    if (d.jailLeft > 0) RegimeManager.release(t, d);
                                    return 1;
                                }))));
    }

    private static int give(CommandContext<ServerCommandSource> c, int amount) throws CommandSyntaxException {
        ServerPlayerEntity t = EntityArgumentType.getPlayer(c, "player");
        String id = StringArgumentType.getString(c, "id");
        Phobia ph = Phobias.get(id);
        if (ph == null) {
            c.getSource().sendError(Text.literal("Нет такой фобии: " + id));
            return 0;
        }
        PhobiaManager.grant(t, PhobiaState.STATE.get(t.getUuid()), ph, amount);
        return 1;
    }

    private static int list(ServerCommandSource src) throws CommandSyntaxException {
        ServerPlayerEntity p = src.getPlayerOrThrow();
        PlayerData d = PhobiaState.STATE.get(p.getUuid());

        src.sendFeedback(() -> Text.literal("=== Ваши фобии ===").formatted(Formatting.RED, Formatting.BOLD), false);
        if (d.phobias.isEmpty()) {
            src.sendFeedback(() -> Text.literal("Пока нет. Но это ненадолго…").formatted(Formatting.GRAY), false);
        }
        for (Map.Entry<String, Integer> e : d.phobias.entrySet()) {
            Phobia ph = Phobias.get(e.getKey());
            if (ph == null) continue;
            Text line = Text.literal(ph.name + " [" + ph.rarity.title + "] ×" + e.getValue()).formatted(ph.rarity.color)
                    .append(Text.literal(" — " + ph.description).formatted(Formatting.DARK_GRAY));
            src.sendFeedback(() -> line, false);
        }
        for (PhobiaRarity r : PhobiaRarity.values()) {
            int sec = d.timers[r.ordinal()] / 20;
            Text line = Text.literal(String.format("Следующая %s: %d:%02d", r.title.toLowerCase(), sec / 60, sec % 60))
                    .formatted(r.color);
            src.sendFeedback(() -> line, false);
        }
        if (d.jailLeft > 0) {
            src.sendFeedback(() -> Text.literal("⛓ Вы в тюрьме: " + d.jailLeft / 20 + " с.").formatted(Formatting.RED), false);
        }
        return 1;
    }
}
