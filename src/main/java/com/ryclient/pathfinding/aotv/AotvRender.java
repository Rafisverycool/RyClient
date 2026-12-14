package com.ryclient.pathfinding.aotv;

import com.ryclient.gui.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.Vec3;

/** Draws the target box, the next AOTV hop on the ground, and the cruising line in the air. */
public final class AotvRender {
    private AotvRender() {
    }

    public static void draw() {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) {
            return;
        }
        if (AotvGo.running()) {
            Gizmos.cuboid(AotvGo.targetBlock(), GizmoStyle.strokeAndFill(-9508952, 2.0F, 812574632));
            StraightStretch.Hop hop = AotvGo.hop();
            if (hop != null) {
                Gizmos.line(p.position().add(0.0, 0.1, 0.0), hop.end().add(0.0, 0.1, 0.0), Theme.accent(), 3.0F);
                Gizmos.point(hop.end().add(0.0, 0.1, 0.0), -1, 6.0F);
            }
        }
        if (AirGo.running()) {
            Gizmos.cuboid(AirGo.targetBlock(), GizmoStyle.strokeAndFill(-9508952, 2.0F, 812574632));
            Vec3 over = Vec3.atBottomCenterOf(AirGo.targetBlock());
            Vec3 a = new Vec3(p.getX(), AirGo.cruiseY(), p.getZ());
            Vec3 b = new Vec3(over.x, AirGo.cruiseY(), over.z);
            Gizmos.line(a, b, Theme.accent(), 2.0F);
            Gizmos.line(b, over, Theme.accent(), 2.0F);
        }
    }
}
