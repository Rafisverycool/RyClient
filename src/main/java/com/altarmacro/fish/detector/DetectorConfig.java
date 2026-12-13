package com.altarmacro.fish.detector;

import com.altarmacro.altar.calc.*;
import com.altarmacro.altar.macro.*;
import com.altarmacro.bazaar.craft.*;
import com.altarmacro.bazaar.data.*;
import com.altarmacro.bazaar.finder.*;
import com.altarmacro.bazaar.flipper.*;
import com.altarmacro.combat.*;
import com.altarmacro.core.*;
import com.altarmacro.core.inventory.*;
import com.altarmacro.core.travel.*;
import com.altarmacro.dungeons.*;
import com.altarmacro.foraging.*;
import com.altarmacro.gui.*;
import com.altarmacro.gui.altar.*;
import com.altarmacro.gui.bazaar.*;
import com.altarmacro.gui.dungeons.*;
import com.altarmacro.gui.keys.*;
import com.altarmacro.gui.misc.*;
import com.altarmacro.gui.npc.*;
import com.altarmacro.gui.recorder.*;
import com.altarmacro.gui.rift.*;
import com.altarmacro.gui.scheduler.*;
import com.altarmacro.gui.skills.*;
import com.altarmacro.hunting.*;
import com.altarmacro.keys.*;
import com.altarmacro.mining.*;
import com.altarmacro.misc.*;
import com.altarmacro.npc.*;
import com.altarmacro.recorder.*;
import com.altarmacro.scheduler.*;
import com.altarmacro.*;


import com.altarmacro.fish.AutoFishClient;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;

public final class DetectorConfig {
    public List<String> creatureNames = new ArrayList<>(List.of("Squid", "Sea Walker", "Night Squid", "Sea Guardian", "Sea Witch", "Sea Archer"));
    public double scanRadius = 10.0;

    public static DetectorConfig load() {
        Gson var0 = new GsonBuilder().setPrettyPrinting().create();
        Path var1 = FabricLoader.getInstance().getConfigDir().resolve("seacreature_detector.json");

        try {
            if (Files.notExists(var1)) {
                DetectorConfig var4 = new DetectorConfig();
                Files.createDirectories(var1.getParent());
                Files.writeString(var1, var0.toJson(var4), StandardCharsets.UTF_8);
                return var4;
            }

            DetectorConfig var2 = (DetectorConfig)var0.fromJson(Files.readString(var1, StandardCharsets.UTF_8), DetectorConfig.class);
            if (var2 != null) {
                if (var2.creatureNames == null) {
                    var2.creatureNames = new ArrayList<>();
                }

                var2.scanRadius = Math.clamp(var2.scanRadius, 1.0, 32.0);
                return var2;
            }
        } catch (JsonParseException | IOException var31) {
            AutoFishClient.LOGGER.error("Could not read {}, using defaults", var1, var31);
        }

        return new DetectorConfig();
    }
}
