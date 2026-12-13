package com.altarmacro.hunting;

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
import com.altarmacro.keys.*;
import com.altarmacro.mining.*;
import com.altarmacro.misc.*;
import com.altarmacro.npc.*;
import com.altarmacro.recorder.*;
import com.altarmacro.scheduler.*;
import com.altarmacro.*;


import com.altarmacro.fish.config.ModConfig;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.gizmos.GizmoProperties;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo.Style;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class LushEsp {
    private static final int MAX_DRAWN = 400;
    private static final int SCAN_EVERY = 10;
    private static List<BlockPos> bushes = List.of();
    private static ClientLevel scannedLevel;
    private static int tickNo;

    private LushEsp() {
    }

    private static ModConfig.Hunting cfg() {
        return ModConfig.get().hunt;
    }

    private static boolean enabled() {
        ModConfig.Hunting cfg = cfg();
        return cfg.espOn && (!cfg.espOnlyHunting || Hunter.running());
    }

    public static void tick(Minecraft client) {
        if (enabled() && client.player != null && client.level != null) {
            if (client.level != scannedLevel) {
                scannedLevel = client.level;
                bushes = List.of();
                tickNo = 0;
            }

            if (tickNo++ % 10 == 0) {
                bushes = scan(client.level, client.player, cfg().espRange);
            }
        } else {
            bushes = List.of();
        }
    }

    private static List<BlockPos> scan(ClientLevel level, LocalPlayer player, int range) {
        BlockPos center = player.blockPosition();
        int minX = center.getX() - range;
        int maxX = center.getX() + range;
        int minY = center.getY() - range;
        int maxY = center.getY() + range;
        int minZ = center.getZ() - range;
        int maxZ = center.getZ() + range;
        long rangeSq = (long)range * range;
        List<BlockPos> found = new ArrayList<>();
        MutableBlockPos pos = new MutableBlockPos();

        for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
            for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
                if (level.hasChunk(cx, cz)) {
                    LevelChunk chunk = level.getChunk(cx, cz);
                    LevelChunkSection[] sections = chunk.getSections();

                    for (int i = 0; i < sections.length; i++) {
                        LevelChunkSection section = sections[i];
                        int baseY = level.getSectionYFromSectionIndex(i) << 4;
                        if (section != null
                            && !section.hasOnlyAir()
                            && baseY + 15 >= minY
                            && baseY <= maxY
                            && section.maybeHas(state -> state.is(Blocks.FLOWERING_AZALEA))) {
                            for (int y = 0; y < 16; y++) {
                                for (int z = 0; z < 16; z++) {
                                    for (int x = 0; x < 16; x++) {
                                        if (section.getBlockState(x, y, z).is(Blocks.FLOWERING_AZALEA)) {
                                            pos.set((cx << 4) + x, baseY + y, (cz << 4) + z);
                                            if (pos.distSqr(center) <= rangeSq) {
                                                found.add(pos.immutable());
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        found.sort(Comparator.comparingLong(block -> (long)block.distSqr(center)));
        return found.size() > 400 ? List.copyOf(found.subList(0, 400)) : List.copyOf(found);
    }

    public static void draw() {
        if (!bushes.isEmpty() && enabled()) {
            Minecraft client = Minecraft.getInstance();
            LocalPlayer player = client.player;
            if (player != null && client.level == scannedLevel) {
                ModConfig.Hunting cfg = cfg();
                int rgb = cfg.espColor & 16777215;
                int fill = Math.round(Math.clamp((long)cfg.espFill, 0, 100) * 2.55F) << 24 | rgb;
                int border = Math.round(Math.clamp((long)cfg.espBorder, 0, 100) * 2.55F) << 24 | rgb;
                float width = Math.clamp(cfg.espWidth, 0.5F, 6.0F);
                GizmoStyle style = cfg.espFill <= 0
                    ? GizmoStyle.stroke(border, width)
                    : (cfg.espBorder <= 0 ? GizmoStyle.fill(fill) : GizmoStyle.strokeAndFill(border, width, fill));
                Vec3 eye = player.getEyePosition();
                Vec3 tracerStart = eye.add(player.getViewVector(1.0F).scale(0.5));

                for (BlockPos bush : bushes) {
                    if (client.level.getBlockState(bush).is(Blocks.FLOWERING_AZALEA)) {
                        AABB box = new AABB(bush).inflate(0.01);
                        onTop(Gizmos.cuboid(box, style), cfg.espThroughWalls);
                        if (cfg.espTracers) {
                            onTop(Gizmos.line(tracerStart, box.getCenter(), border | 0xFF000000, Math.max(1.0F, width - 0.5F)), cfg.espThroughWalls);
                        }

                        if (cfg.espLabels) {
                            String label = String.format(Locale.ROOT, "Lushlilac %.0fm", Math.sqrt(bush.distToCenterSqr(eye)));
                            onTop(
                                Gizmos.billboardText(
                                    label,
                                    new Vec3(bush.getX() + 0.5, bush.getY() + 1.3, bush.getZ() + 0.5),
                                    Style.forColorAndCentered(0xFF000000 | rgb).withScale(0.5F)
                                ),
                                cfg.espThroughWalls
                            );
                        }
                    }
                }
            }
        }
    }

    private static void onTop(GizmoProperties gizmo, boolean throughWalls) {
        if (throughWalls) {
            gizmo.setAlwaysOnTop();
        }
    }

    public static int count() {
        return bushes.size();
    }
}
