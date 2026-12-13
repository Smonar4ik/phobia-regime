package com.phobiaregime;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

public class PhobiaRegimeMod implements ModInitializer {
    public static final String MOD_ID = "phobiaregime";

    @Override
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(PhobiaState::init);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            PhobiaState.STATE = null;
            RegimeManager.reset();
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            PhobiaManager.tick(server);
            RegimeManager.tick(server);
        });

        ServerMessageEvents.CHAT_MESSAGE.register((message, sender, params) -> {
            PhobiaManager.onChat(sender);
            RegimeManager.onChat(sender);
        });

        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            if (!alive) PhobiaManager.onDeath(newPlayer);
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                RegimeManager.onJoin(handler.getPlayer()));

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                ModCommands.register(dispatcher));
    }
}
