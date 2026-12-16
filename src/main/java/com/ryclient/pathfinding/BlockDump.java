package com.ryclient.pathfinding;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;

/** /h blocks: writes the blocks around you (and what the pathfinder thinks of each spot) to ryclient/blockdump.txt. */
public final class BlockDump {
    private BlockDump() {
    }

    private static long autoAt;

    /** Stuck: save the blocks quietly (once a minute) for a bug report. */
    public static void auto(Minecraft mc) {
        long now = System.currentTimeMillis();
        if (now - autoAt > 60_000L) {
            autoAt = now;
            write(mc, false);
        }
    }

    public static void dump(Minecraft mc) {
        write(mc, true);
    }

    private static void write(Minecraft mc, boolean say) {
        if (mc.player == null || mc.level == null) {
            return;
        }
        BlockPos c = mc.player.blockPosition();
        StringBuilder sb = new StringBuilder();
        sb.append("player ").append(mc.player.position()).append(" yaw ").append(mc.player.getYRot()).append('\n');
        for (int y = c.getY() - 2; y <= c.getY() + 9; y++) {
            for (int x = c.getX() - 8; x <= c.getX() + 8; x++) {
                for (int z = c.getZ() - 8; z <= c.getZ() + 8; z++) {
                    BlockPos b = new BlockPos(x, y, z);
                    BlockState st = mc.level.getBlockState(b);
                    if (st.isAir()) {
                        continue;
                    }
                    var sh = st.getCollisionShape(mc.level, b);
                    sb.append(x).append(' ').append(y).append(' ').append(z).append(' ')
                        .append(BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath());
                    sb.append(' ').append(st.toString().replaceFirst("^[^\\[]*", ""));
                    sb.append(sh.isEmpty() ? " noCollide" : String.format(" box %.2f-%.2f", sh.min(net.minecraft.core.Direction.Axis.Y), sh.max(net.minecraft.core.Direction.Axis.Y)));
                    double f = PathSearch.floor(mc.level, b.above());
                    if (!Double.isNaN(f)) {
                        sb.append(" standAbove=").append(String.format("%.2f", f));
                    }
                    sb.append('\n');
                }
            }
        }
        try {
            Path out = mc.gameDirectory.toPath().resolve("ryclient").resolve("blockdump.txt");
            Files.createDirectories(out.getParent());
            Files.writeString(out, sb.toString(), StandardCharsets.UTF_8);
            if (say) mc.player.sendSystemMessage(Component.literal("[RyClient] blocks around you saved to ryclient/blockdump.txt").withStyle(ChatFormatting.GREEN));
        } catch (Exception e) {
            mc.player.sendSystemMessage(Component.literal("[RyClient] couldn't save: " + e).withStyle(ChatFormatting.RED));
        }
    }
}
