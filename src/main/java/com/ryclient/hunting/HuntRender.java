package com.ryclient.hunting;

import com.ryclient.hunting.Hunter.*;
import com.ryclient.pathfinding.Routes;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo.Style;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Draws targets and the warp plan. */
public final class HuntRender {
    private HuntRender() {
    }

    public static void draw() {
        Minecraft client = Minecraft.getInstance();
        if (Hunter.running && client.player != null && client.level != null && client.level == Hunter.level) {
            if (Hunter.phase == Hunter.Phase.WARP && HuntEther.to != null) {
                drawWarpPlan(client.player.position(), HuntEther.plan, HuntEther.hop);
                if (HuntEther.plan == null || HuntEther.plan.isEmpty()) {
                    Gizmos.cuboid(HuntEther.to, GizmoStyle.stroke(-11347457, 1.5F)).setAlwaysOnTop();
                }
            } else if (Hunter.phase == Hunter.Phase.ROUTE) {
                Routes.Travel.drawHuntingPlan(client.player.position());
            }

            if (Hunter.cfg().mode == 0
                && (Hunter.phase == Hunter.Phase.WARP || Hunter.phase == Hunter.Phase.CLICK)
                && Hunter.worm != null
                && !Hunter.worm.isRemoved()
                && Hunter.worm.level() == client.level) {
                Vec3 spot = Hunter.worm.position();
                drawTarget("Mudworm", new AABB(spot.x - 0.35, spot.y - 0.15, spot.z - 0.35, spot.x + 0.35, spot.y + 0.55, spot.z + 0.35), -26542);
            } else if (Hunter.cfg().mode == 1
                && (Hunter.phase == Hunter.Phase.WARP || Hunter.phase == Hunter.Phase.BREAK)
                && Hunter.bush != null
                && client.level.getBlockState(Hunter.bush).is(Blocks.FLOWERING_AZALEA)) {
                drawTarget("Lushlilac", new AABB(Hunter.bush).inflate(0.025), -1210118);
            }
        }
    }

    static void drawTarget(String name, AABB box, int color) {
        Gizmos.cuboid(box, GizmoStyle.strokeAndFill(color, 2.5F, color & 16777215 | 805306368)).setAlwaysOnTop();
        Vec3 center = box.getCenter();
        Gizmos.billboardText(name, new Vec3(center.x, box.maxY + 0.25, center.z), Style.forColorAndCentered(color).withScale(0.65F)).setAlwaysOnTop();
    }

    public static void drawWarpPlan(Vec3 feet, List<BlockPos> hops, BlockPos activeHop) {
        if (hops != null && !hops.isEmpty() || activeHop != null) {
            List<BlockPos> path = hops != null && !hops.isEmpty() ? hops : List.of(activeHop);
            Vec3 previous = feet.add(0.0, 0.2, 0.0);

            for (int i = 0; i < path.size(); i++) {
                BlockPos block = path.get(i);
                Vec3 landing = Vec3.atBottomCenterOf(block.above()).add(0.0, 0.08, 0.0);
                Gizmos.line(previous, landing, -11347457, 2.0F).setAlwaysOnTop();
                Gizmos.point(landing, i == 0 ? -12461 : -11347457, i == 0 ? 6.0F : 4.0F).setAlwaysOnTop();
                if (i == 0) {
                    Gizmos.cuboid(block, GizmoStyle.stroke(-12461, 2.0F)).setAlwaysOnTop();
                }

                previous = landing;
            }
        }
    }
}
