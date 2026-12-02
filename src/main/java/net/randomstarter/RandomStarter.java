package net.randomstarter;

import com.cobblemon.mod.common.Cobblemon;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Gives every new player a random Pokémon by replacing Cobblemon's starter handler (its official hook),
 * so the starter selection screen never appears and Cobblemon's config doesn't need changing.
 */
public final class RandomStarter implements ModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("Random Starter");

    /** Players who just joined -> server tick at which to give their starter. */
    private static final Map<UUID, Long> PENDING = new HashMap<>();
    private static long tick;

    @Override
    public void onInitialize() {
        RandomStarterConfig.load();
        // Installed when the server starts, after Cobblemon has finished setting itself up.
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            RandomStarterConfig.load();
            PENDING.clear();
            Cobblemon.INSTANCE.setStarterHandler(new RandomStarterHandler());
            LOG.info("Random starters enabled ({} species in the pool)", RandomStarterConfig.get().pool.size());
        });
        ServerTickEvents.END_SERVER_TICK.register(RandomStarter::onTick);
    }

    static void queueJoin(ServerPlayer player) {
        PENDING.put(player.getUUID(), tick + Math.max(1, RandomStarterConfig.get().joinDelayTicks));
    }

    private static void onTick(MinecraftServer server) {
        tick++;
        if (PENDING.isEmpty()) return;
        Iterator<Map.Entry<UUID, Long>> it = PENDING.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Long> e = it.next();
            if (e.getValue() > tick) continue;
            it.remove();
            ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
            if (player == null) continue;   // left before the delay ran out; handled on their next join
            try {
                RandomStarterHandler.onJoinSettled(player);
            } catch (Exception ex) {
                LOG.error("Could not give {} a starter", player.getGameProfile().getName(), ex);
            }
        }
    }
}
