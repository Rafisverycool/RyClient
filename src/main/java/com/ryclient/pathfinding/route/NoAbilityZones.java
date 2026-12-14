package com.ryclient.pathfinding.route;

import com.ryclient.core.Log;
import com.ryclient.pathfinding.training.GotoMemory;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * Rooms where Hypixel blocks item abilities ("A mystical force in this room prevents you from using that ability!").
 * The spot is remembered (GotoMemory), the movers stop teleporting the moment the message shows up, and route
 * planning won't plan an AOTV or etherwarp from there again.
 */
public final class NoAbilityZones {
    private static long lastAt;

    private NoAbilityZones() {
    }

    public static void onChat(String msg) {
        String m = msg.toLowerCase(Locale.ROOT);
        if (!m.contains("mystical force") || !m.contains("prevents you from using")) {
            return;
        }
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) {
            return;
        }
        lastAt = System.currentTimeMillis();
        if (GotoMemory.noAbilityAt(p.position())) {
            Log.log("trip", "abilities blocked here: remembering %s", Log.p(p.blockPosition()));
        }
    }

    /** The message showed up in the last 1.5 s: whatever teleport was going on isn't going to work. */
    public static boolean justBlocked() {
        return System.currentTimeMillis() - lastAt < 1500L;
    }

    /** Abilities were blocked near here before. */
    public static boolean blocked(Vec3 at) {
        return GotoMemory.noAbility(at);
    }

    public static boolean blocked(BlockPos at) {
        return blocked(Vec3.atBottomCenterOf(at));
    }
}
