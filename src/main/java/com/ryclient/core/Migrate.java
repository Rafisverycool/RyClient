package com.ryclient.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/** One-time move of Hearth's files to RyClient's names, so settings, routes and recordings carry over. */
public final class Migrate {
    private Migrate() {
    }

    public static void fromHearth() {
        Path cfg = FabricLoader.getInstance().getConfigDir();
        Path game = FabricLoader.getInstance().getGameDir();
        move(game.resolve("hearth"), game.resolve("ryclient"));
        move(cfg.resolve("hearth"), cfg.resolve("ryclient"));
        for (String n : new String[]{"", "-npcs", "-wardrobe", "-loadouts", "-pets"}) {
            move(cfg.resolve("hearth" + n + ".json"), cfg.resolve("ryclient" + n + ".json"));
        }
    }

    private static void move(Path from, Path to) {
        if (Files.exists(from) && !Files.exists(to)) {
            try {
                Files.move(from, to);
            } catch (IOException e) {
                System.err.println("[RyClient] couldn't move " + from + ": " + e);
            }
        }
    }
}
