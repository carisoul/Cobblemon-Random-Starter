package net.randomstarter;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** config/randomstarter.json. Missing keys get defaults and are written back on load. */
public final class RandomStarterConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("randomstarter.json");
    private static RandomStarterConfig instance = new RandomStarterConfig();

    /** Cobblemon properties added to every starter, same syntax as /pokegive. */
    public String properties = "level=10";
    /** Chat message sent with the starter. Empty to send nothing. */
    public String message = "A partner has joined your party!";
    /**
     * Players who already own a Pokémon (party or PC) when they join, e.g. from an earlier starter setup,
     * are only marked as having a starter and get nothing new.
     */
    public boolean skipPlayersWithPokemon = true;
    /**
     * Players already marked as having a starter but who own no Pokémon at all get one (again) on join.
     * Fixes worlds where version 1.0.0 lost the starter. Also applies if someone released every Pokémon.
     */
    public boolean regiveIfNoPokemon = true;
    /** Ticks to wait after joining before giving the starter (the party must be loaded first). 40 = 2 seconds. */
    public int joinDelayTicks = 40;
    /**
     * Species to pick from (Cobblemon names). Default: every base-stage species that is not Dragon type, not a
     * baby, not legendary/mythical/ultra beast/paradox (384 species).
     */
    public List<String> pool = new ArrayList<>();

    public static RandomStarterConfig get() {
        return instance;
    }

    public static void load() {
        RandomStarterConfig cfg = null;
        if (Files.exists(PATH)) {
            try (Reader r = Files.newBufferedReader(PATH, StandardCharsets.UTF_8)) {
                cfg = GSON.fromJson(r, RandomStarterConfig.class);
            } catch (Exception e) {
                RandomStarter.LOG.error("Could not read {}, using defaults", PATH, e);
            }
        }
        if (cfg == null) cfg = new RandomStarterConfig();
        if (cfg.pool == null || cfg.pool.isEmpty()) cfg.pool = defaultPool();
        instance = cfg;
        try {
            Files.createDirectories(PATH.getParent());
            try (Writer w = Files.newBufferedWriter(PATH, StandardCharsets.UTF_8)) {
                GSON.toJson(cfg, w);
            }
        } catch (Exception e) {
            RandomStarter.LOG.error("Could not write {}", PATH, e);
        }
    }

    private static List<String> defaultPool() {
        try (InputStream in = RandomStarterConfig.class.getResourceAsStream("/default_pool.json")) {
            return GSON.fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), new TypeToken<List<String>>() {}.getType());
        } catch (Exception e) {
            RandomStarter.LOG.error("Could not read the default starter pool", e);
            return new ArrayList<>(List.of("bulbasaur", "charmander", "squirtle"));
        }
    }
}
