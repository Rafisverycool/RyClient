package com.ryclient.hunting;

import com.ryclient.RyClient;
import com.ryclient.core.inventory.InventoryHelper;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.fish.player.PlayerActions;
import com.ryclient.hunting.Hunter.*;
import com.ryclient.pathfinding.EtherwarpPrediction;
import com.ryclient.pathfinding.SilentAim;
import com.ryclient.rotation.Rotator;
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

/** Mudworm: finding worms, landing spots and hitting them. */
public final class MudwormHunt {
    private MudwormHunt() {
    }

    static void findWorm(Minecraft var0, LocalPlayer var1) {
        ArrayList<Entity> var2 = new ArrayList<>();
        HashSet var3 = new HashSet();

        for (Entity var5 : var0.level.entitiesForRendering()) {
            if (var5 instanceof ItemDisplay && !(var5.getY() < 80.0)) {
                long var6 = BlockPos.containing(var5.position()).asLong();
                var3.add(var6);
                if (!Hunter.done.contains(var6) && !Hunter.skip.containsKey(var6) && (Hunter.wide || !(var5.distanceTo(var1) > Hunter.cfg().range))) {
                    var2.add(var5);
                }
            }
        }

        Hunter.done.retainAll(var3);
        var2.sort(Comparator.comparingDouble(var1xx -> var1xx.distanceToSqr(var1)));
        Entity nearest = null;
        BlockPos nearestGround = null;

        for (Entity candidate : var2) {
            if (nearest == null || nearWormMarker(var1, candidate.position())) {
                BlockPos marker = BlockPos.containing(candidate.position());
                BlockPos ground = mudwormLanding(var0, marker);
                if (ground == null) {
                    Hunter.skip.put(marker.asLong(), System.currentTimeMillis() + 10000L);
                } else {
                    Vec3 hit = interactionPoint(var0, var1, ground);
                    if (hit != null) {
                        selectWorm(candidate, ground, hit);
                        return;
                    }

                    if (nearest == null) {
                        nearest = candidate;
                        nearestGround = ground;
                    }
                }
            }
        }

        if (nearest != null) {
            selectWorm(nearest, nearestGround, null);
        } else {
            Hunter.worm = null;
            BlockPos var9 = Hunter.cfg().rewarp == 2 ? Hunter.FALLBACK_TORRHUS : Hunter.FALLBACK_GALATEA;
            if (Hunter.idle == 0 && var1.position().distanceTo(Vec3.atBottomCenterOf(var9.above())) > 6.0) {
                Hunter.idle = 1;
                Hunter.land = var9;
                Hunter.goal = null;
                Hunter.targetAt = System.currentTimeMillis();
                HuntEther.begin(var9);
                Hunter.go(Hunter.Phase.WARP);
                Hunter.status = "No mudworms in sight: going to the usual spot";
            } else {
                Hunter.idle++;
                if (Hunter.idle % 40 == 0) {
                    Hunter.wide = true;
                    Hunter.skip.clear();
                    Hunter.done.clear();
                    Hunter.rescans++;
                    Hunter.status = "Rescanning for mudworms (" + Hunter.rescans + ")";
                    if (Hunter.rescans % 3 == 0) {
                        Hunter.idle = 0;
                    }

                    if (Hunter.rescans >= 4 && Hunter.cfg().rewarp != 0) {
                        Hunter.rescans = 0;
                        Hunter.idle = 0;
                        Hunter.rewarpStep = 0;
                        Hunter.go(Hunter.Phase.REWARP);
                    }
                } else {
                    Hunter.status = Hunter.wide ? "Rescanning for mudworms (" + Hunter.rescans + ")" : "No mudworms in sight";
                }
            }
        }
    }

    static BlockPos mudwormLanding(Minecraft client, BlockPos marker) {
        for (int depth = 0; depth <= 5; depth++) {
            BlockPos block = marker.below(depth);
            if (EtherwarpPrediction.canLand(client.level, block)) {
                return block;
            }
        }

        return null;
    }

    static boolean nearWormMarker(LocalPlayer player, Vec3 marker) {
        double radius = player.blockInteractionRange() + 5.0 + Math.sqrt(3.0);
        return player.getEyePosition().distanceToSqr(marker) <= radius * radius;
    }

    static boolean onWormLanding(LocalPlayer player, BlockPos landing) {
        return HuntEther.onWarpLanding(player.position(), landing);
    }

    static void selectWorm(Entity target, BlockPos ground, Vec3 hit) {
        Hunter.worm = target;
        Hunter.land = ground;
        Hunter.goal = target.position();
        Hunter.clickAt = hit;
        Hunter.targetAt = System.currentTimeMillis();
        Hunter.idle = 0;
        Hunter.wide = false;
        Hunter.rescans = 0;
        if (hit == null) {
            HuntEther.begin(ground);
            Hunter.go(Hunter.Phase.WARP);
            Hunter.status = "Etherwarping to a mudworm";
        } else {
            Hunter.go(Hunter.Phase.CLICK);
            Hunter.status = "Clicking the mudworm";
        }
    }

    static boolean crosshairCanHit(Minecraft client, LocalPlayer player, BlockPos block) {
        return SilentAim.blockHit(client, player) instanceof BlockHitResult hit
            && hit.getType() == Type.BLOCK
            && hit.getBlockPos().equals(block)
            && hit.getLocation().distanceToSqr(player.getEyePosition()) <= Math.pow(player.blockInteractionRange(), 2.0);
    }

    static Vec3 interactionPoint(Minecraft client, LocalPlayer player, BlockPos block) {
        if (!player.isWithinBlockInteractionRange(block, 0.0)) {
            return null;
        } else if (crosshairCanHit(client, player, block)) {
            return SilentAim.blockHit(client, player).getLocation();
        } else {
            Vec3 eye = player.getEyePosition();
            double range = player.blockInteractionRange();

            for (AABB local : client.level.getBlockState(block).getShape(client.level, block, CollisionContext.of(player)).toAabbs()) {
                AABB box = local.move(block);
                Vec3 center = box.getCenter();
                Vec3 closest = new Vec3(Mth.clamp(eye.x, box.minX, box.maxX), Mth.clamp(eye.y, box.minY, box.maxY), Mth.clamp(eye.z, box.minZ, box.maxZ));
                Vec3 hit = reachableHit(client, player, block, eye, closest.lerp(center, 1.0E-6), range);
                if (hit != null) {
                    return hit;
                }

                for (Direction face : Direction.values()) {
                    Vec3 normal = Vec3.atLowerCornerOf(face.getUnitVec3i());
                    Vec3 middle = center.add(normal.x * box.getXsize() / 2.0, normal.y * box.getYsize() / 2.0, normal.z * box.getZsize() / 2.0);
                    if (!(eye.subtract(middle).dot(normal) <= 0.0)) {
                        for (double u : Hunter.FACE_SAMPLES) {
                            for (double v : Hunter.FACE_SAMPLES) {
                                Vec3 sample = switch (face.getAxis()) {
                                    case X -> middle.add(0.0, u * box.getYsize(), v * box.getZsize());
                                    case Y -> middle.add(u * box.getXsize(), 0.0, v * box.getZsize());
                                    case Z -> middle.add(u * box.getXsize(), v * box.getYsize(), 0.0);
                                };
                                hit = reachableHit(client, player, block, eye, sample, range);
                                if (hit != null) {
                                    return hit;
                                }
                            }
                        }
                    }
                }
            }

            return null;
        }
    }

    static Vec3 reachableHit(Minecraft client, LocalPlayer player, BlockPos block, Vec3 eye, Vec3 point, double range) {
        Vec3 direction = point.subtract(eye).normalize();
        Vec3 end = eye.add(direction.scale(range));
        BlockHitResult hit = client.level.clip(new ClipContext(eye, end, Block.OUTLINE, Fluid.NONE, player));
        if (hit.getType() == Type.BLOCK && block.equals(hit.getBlockPos())) {
            Vec3 position = hit.getLocation();
            double distance = position.distanceToSqr(eye);
            if (distance > range * range) {
                return null;
            } else {
                EntityHitResult entity = ProjectileUtil.getEntityHitResult(
                    player, eye, position, new AABB(eye, position).inflate(1.0), target -> !target.isSpectator() && target.isPickable(), distance
                );
                return entity == null ? position : null;
            }
        } else {
            return null;
        }
    }

    static void click(Minecraft client, LocalPlayer player) {
        if (Hunter.worm != null && !Hunter.worm.isRemoved() && Hunter.land != null) {
            Hunter.clickAt = interactionPoint(client, player, Hunter.land);
            if (Hunter.clickAt == null) {
                if (onWormLanding(player, Hunter.land)) {
                    Hunter.skip.put(BlockPos.containing(Hunter.worm.position()).asLong(), System.currentTimeMillis() + 10000L);
                    Hunter.worm = null;
                    Hunter.go(Hunter.Phase.FIND);
                } else {
                    HuntEther.begin(Hunter.land);
                    Hunter.targetAt = System.currentTimeMillis();
                    Hunter.go(Hunter.Phase.WARP);
                }
            } else {
                Hunter.status = "Clicking the mudworm";
                if (onWormLanding(player, Hunter.land)) {
                    Vec3 eye = player.getEyePosition();
                    Vec3 below = eye.add(0.0, -player.blockInteractionRange(), 0.0);
                    BlockHitResult down = client.level.clip(new ClipContext(eye, below, Block.OUTLINE, Fluid.NONE, player));
                    if (down.getType() == Type.BLOCK && Hunter.land.equals(down.getBlockPos())) {
                        Hunter.clickAt = down.getLocation();
                    }
                }

                float[] angles = Rotator.anglesTo(player.getEyePosition(), Hunter.clickAt);
                Hunter.look(player, angles[0], angles[1]);
                if (crosshairCanHit(client, player, Hunter.land) && Hunter.takeActionTick()) {
                    if (SilentAim.using()) {
                        LushlilacHunt.hitNow(client, player);
                    } else {
                        PlayerActions.attack(client);
                    }

                    Hunter.clicks++;
                    Hunter.done.add(BlockPos.containing(Hunter.worm.position()).asLong());
                } else {
                    if (Hunter.ticks <= 30) {
                        return;
                    }

                    Hunter.skip.put(BlockPos.containing(Hunter.worm.position()).asLong(), System.currentTimeMillis() + 10000L);
                }

                Hunter.worm = null;
                Hunter.clickAt = null;
                Hunter.go(Hunter.Phase.FIND);
            }
        } else {
            Hunter.go(Hunter.Phase.FIND);
        }
    }

    static boolean pickLocalWorm(Minecraft client, LocalPlayer player) {
        double radius = player.blockInteractionRange() + 5.0 + Math.sqrt(3.0);
        ArrayList<Entity> nearby = new ArrayList<>(
            client.level
                .getEntities(
                    player,
                    player.getBoundingBox().inflate(radius),
                    mob -> mob instanceof ItemDisplay && mob.getY() >= 80.0 && (Hunter.wide || mob.distanceTo(player) <= Hunter.cfg().range)
                )
        );
        nearby.sort(Comparator.comparingDouble(player::distanceToSqr));

        for (Entity candidate : nearby) {
            BlockPos marker = BlockPos.containing(candidate.position());
            if (!Hunter.done.contains(marker.asLong()) && !Hunter.skip.containsKey(marker.asLong())) {
                BlockPos ground = mudwormLanding(client, marker);
                if (ground != null) {
                    Vec3 hit = interactionPoint(client, player, ground);
                    if (hit != null) {
                        HuntEther.end(client, true);
                        selectWorm(candidate, ground, hit);
                        return true;
                    }
                }
            }
        }

        return false;
    }

    static void autoReel(Minecraft var0) {
        LocalPlayer var1 = var0.player;
        if (ModConfig.get().katch.autoReel
            && var1 != null
            && var0.level != null
            && var0.gui.screen() == null
            && !Catcher.running()
            && RyClient.config().moduleOn("HUNTING")) {
            boolean var2 = InventoryHelper.name(var1.getMainHandItem()).contains("Lasso");
            boolean var3 = var2 && Catcher.reelSign(var0, var1.position(), 12.0) != null;
            if (var3 && !Hunter.reeled) {
                PlayerActions.useHeldItem(var0, var1);
            }

            Hunter.reeled = var3;
        }
    }
}
