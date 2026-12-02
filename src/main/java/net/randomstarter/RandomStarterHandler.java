package net.randomstarter;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.advancement.CobblemonCriteria;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.api.events.starter.StarterChosenEvent;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.api.starter.StarterHandler;
import com.cobblemon.mod.common.api.storage.player.GeneralPlayerData;
import com.cobblemon.mod.common.api.storage.player.PlayerInstancedDataStoreTypes;
import com.cobblemon.mod.common.config.starter.StarterCategory;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.world.gamerules.CobblemonGameRules;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/** Cobblemon starter handler that hands out a random Pokémon instead of opening the selection screen. */
public final class RandomStarterHandler implements StarterHandler {

    @Override
    public List<StarterCategory> getStarterList(ServerPlayer player) {
        return List.of();
    }

    /**
     * Cobblemon calls this every time a player joins, but before the player's party has finished loading:
     * a Pokémon added right here is lost. So the gift is queued and given a couple of seconds later.
     */
    @Override
    public void handleJoin(ServerPlayer player) {
        RandomStarter.queueJoin(player);
    }

    /** Runs from the server tick once the player has been online for a moment. */
    static void onJoinSettled(ServerPlayer player) {
        giveIfNeeded(player, false);
    }

    /** The "choose starter" key / command: gives the random starter if the player somehow has none yet. */
    @Override
    public void requestStarterChoice(ServerPlayer player) {
        giveIfNeeded(player, true);
    }

    @Override
    public void chooseStarter(ServerPlayer player, String categoryName, int index) {
        giveIfNeeded(player, true);
    }

    private static void giveIfNeeded(ServerPlayer player, boolean tell) {
        GeneralPlayerData data = Cobblemon.INSTANCE.getPlayerDataManager().getGenericData(player);
        boolean owns = ownsPokemon(player);
        if (data.getStarterSelected()) {
            // Repair: marked as having a starter but owns no Pokémon at all (e.g. the starter was lost by
            // version 1.0.0 of this mod, which gave it before the party had loaded). Give one again.
            if (owns || !RandomStarterConfig.get().regiveIfNoPokemon) {
                if (tell) player.sendSystemMessage(Component.translatable("cobblemon.ui.starter.alreadyselected").withStyle(ChatFormatting.RED));
                return;
            }
            RandomStarter.LOG.info("{} is marked as having a starter but owns no Pokémon; giving one", player.getGameProfile().getName());
        }
        RandomStarterConfig cfg = RandomStarterConfig.get();
        if (cfg.skipPlayersWithPokemon && owns) {
            markChosen(player, data, null);
            return;
        }
        Pokemon pokemon = create(player, cfg);
        if (pokemon == null) return;

        StarterChosenEvent event = new StarterChosenEvent(player, PokemonProperties.Companion.parse(pokemon.getSpecies().showdownId()), pokemon);
        CobblemonEvents.STARTER_CHOSEN.emit(event);
        if (event.isCanceled()) return;
        pokemon = event.getPokemon();

        if (player.level().getGameRules().getBoolean(CobblemonGameRules.SHINY_STARTERS)) pokemon.setShiny(true);
        if (!Cobblemon.INSTANCE.getStorage().getParty(player).add(pokemon)) {
            RandomStarter.LOG.error("Could not add the starter to {}'s party; will try again next join", player.getGameProfile().getName());
            return;
        }
        markChosen(player, data, pokemon);
        try {
            CobblemonCriteria.PICK_STARTER.trigger(player, pokemon);
        } catch (Exception e) {
            RandomStarter.LOG.debug("Pick-starter advancement trigger failed", e);
        }
        if (cfg.message != null && !cfg.message.isEmpty()) {
            player.sendSystemMessage(Component.literal(cfg.message).withStyle(ChatFormatting.GOLD));
        }
        RandomStarter.LOG.info("Gave {} a random starter: {}", player.getGameProfile().getName(), pokemon.getSpecies().getName());
    }

    private static boolean ownsPokemon(ServerPlayer player) {
        if (Cobblemon.INSTANCE.getStorage().getParty(player).occupied() > 0) return true;
        for (Pokemon p : Cobblemon.INSTANCE.getStorage().getPC(player)) {
            if (p != null) return true;
        }
        return false;
    }

    /** Picks a random valid species from the pool (skipping names Cobblemon doesn't know) and creates it. */
    private static Pokemon create(ServerPlayer player, RandomStarterConfig cfg) {
        List<String> pool = cfg.pool;
        for (int tries = 0; tries < 20 && !pool.isEmpty(); tries++) {
            String name = pool.get(ThreadLocalRandom.current().nextInt(pool.size())).trim().toLowerCase(Locale.ROOT);
            String speciesName = name.contains(":") ? name.substring(name.indexOf(':') + 1) : name;
            if (PokemonSpecies.getByName(speciesName) == null) {
                RandomStarter.LOG.warn("Starter pool entry '{}' is not a Cobblemon species, skipping", name);
                continue;
            }
            try {
                return PokemonProperties.Companion.parse(speciesName + " " + cfg.properties).create(player);
            } catch (Exception e) {
                RandomStarter.LOG.error("Could not create starter '{}' with properties '{}'", name, cfg.properties, e);
            }
        }
        RandomStarter.LOG.error("No valid species in the starter pool; check config/randomstarter.json");
        return null;
    }

    private static void markChosen(ServerPlayer player, GeneralPlayerData data, Pokemon starter) {
        data.setStarterPrompted(true);
        data.setStarterSelected(true);
        data.setStarterLocked(true);
        if (starter != null) data.setStarterUUID(starter.getUuid());
        Cobblemon.INSTANCE.getPlayerDataManager().saveSingle(data, PlayerInstancedDataStoreTypes.INSTANCE.getGENERAL());
        data.sendToPlayer(player);
    }
}
