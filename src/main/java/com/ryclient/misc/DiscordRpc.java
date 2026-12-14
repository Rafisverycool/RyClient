package com.ryclient.misc;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.ryclient.fish.config.ModConfig;
import java.io.Closeable;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.Channels;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * Discord Rich Presence over Discord's local IPC pipe. It runs on its own
 * thread, so a slow or missing Discord never stalls the game.
 */
public final class DiscordRpc {
    /** Lines shown under the title; the shown line changes every ROTATE_MS. */
    public static final List<String> DEFAULT_LINES = List.of(
        "Petting cute cats",
        "Pawing at you",
        "Knocking things off tables",
        "Asleep on the keyboard",
        "Purring at 20 blocks per second",
        "Chasing the red dot",
        "Sitting in a box that's too small",
        "Judging you from the shelf",
        "Wearing a very festive hat",
        "Making biscuits",
        "Zoomies at 3 AM",
        "Ignoring you, lovingly",
        "Batting at the cursor",
        "Demanding treats",
        "Loafing",
        "Stuck in a cardboard box",
        "Hiding under the bed",
        "Sniffing the cobblestone",
        "Meowing at Mithril",
        "Hissing at the vacuum",
        "Nine lives, zero deaths so far",
        "Napping in a sunbeam",
        "Mlem",
        "Blep",
        "Sharpening claws on the bazaar",
        "Purr-fectly legit",
        "Bringing you a dead mouse",
        "Plotting world domination",
        "Licking a paw",
        "Fur on your keyboard"
    );
    /** The first set of lines. Configs saved with exactly these get the cat lines instead. */
    private static final List<String> OLD_LINES = List.of(
        "Touching grass (digitally)", "Powered by a cat in a hat", "Grinding so you don't have to", "Mining at 20 blocks per second",
        "Definitely not a macro", "Hypixel SkyBlock, but comfy", "Coins go brrr", "One more vein, then bed"
    );
    /**
     * RYClient's own Discord application, so everyone gets the status without making one.
     * An application id is public (every game ships its own); it can't be used to log in
     * or change anything. The client secret and bot token are never in this mod.
     */
    public static final String DEFAULT_APP_ID = "1581837330262659336";
    private static final long UPDATE_MS = 5_000; // Discord allows 5 status updates per 20 s, so 5 s stays under it
    private static final long ROTATE_MS = 4_500; // a little under UPDATE_MS so every update shows a new line
    private static final long START = System.currentTimeMillis() / 1000;

    private static Thread thread;
    private static Pipe pipe;
    private static String connectedId;
    private static String lastSent;
    private static long lastRotate;
    private static int line;

    private DiscordRpc() {}

    public static synchronized void start() {
        if (thread != null) return;
        thread = new Thread(DiscordRpc::loop, "RyClient Discord RPC");
        thread.setDaemon(true);
        thread.start();
    }

    private static void loop() {
        while (true) {
            try {
                tick();
            } catch (Throwable t) {
                close();
            }
            try {
                Thread.sleep(UPDATE_MS);
            } catch (InterruptedException e) {
                close();
                return;
            }
        }
    }

    private static void tick() throws IOException {
        ModConfig c = ModConfig.get();
        String id = c.discordAppId == null || c.discordAppId.isBlank() ? DEFAULT_APP_ID : c.discordAppId.trim();
        if (!c.discordRpc || id.isEmpty()) {
            close();
            return;
        }
        if (pipe != null && !id.equals(connectedId)) close();
        if (pipe == null) {
            pipe = Pipe.open();
            if (pipe == null) return; // Discord isn't running
            connectedId = id;
            lastSent = null;
            pipe.send(0, "{\"v\":1,\"client_id\":\"" + esc(id) + "\"}");
            pipe.read(); // READY, or an error frame for a bad id
        }
        List<String> lines = c.discordLines == null || c.discordLines.isEmpty() || c.discordLines.equals(OLD_LINES) ? DEFAULT_LINES : c.discordLines;
        long now = System.currentTimeMillis();
        if (now - lastRotate >= ROTATE_MS) {
            lastRotate = now;
            line = (line + 1) % lines.size();
        }
        String details = lines.get(Math.min(line, lines.size() - 1));
        String activity = "{\"details\":\"" + esc(details) + "\",\"state\":\"" + esc(doing()) + "\""
            + ",\"timestamps\":{\"start\":" + START + "}"
            + ",\"assets\":{\"large_image\":\"" + esc(c.discordImage) + "\",\"large_text\":\"RYClient\"}}";
        if (activity.equals(lastSent)) return;
        pipe.send(1, "{\"cmd\":\"SET_ACTIVITY\",\"args\":{\"pid\":" + ProcessHandle.current().pid()
            + ",\"activity\":" + activity + "},\"nonce\":\"" + UUID.randomUUID() + "\"}");
        pipe.read();
        lastSent = activity;
    }

    /** What the player is doing, for the second line. */
    private static String doing() {
        try {
            if (com.ryclient.mining.Commissions.running()) return "Doing commissions";
            if (com.ryclient.mining.Miner.running()) return "Mining";
            if (com.ryclient.foraging.Forager.running()) return "Foraging";
            if (com.ryclient.hunting.Hunter.running()) return "Hunting";
            if (com.ryclient.hunting.Catcher.running()) return "Catching";
            if (com.ryclient.combat.Fighter.running()) return "Fighting";
            if (com.ryclient.fish.AutoFishClient.on()) return "Fishing";
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) return "In the menus";
            return "Idle";
        } catch (Throwable t) {
            return "Idle";
        }
    }

    private static synchronized void close() {
        if (pipe != null) {
            try {
                pipe.close();
            } catch (IOException ignored) {
            }
        }
        pipe = null;
        connectedId = null;
        lastSent = null;
    }

    private static String esc(String s) {
        StringBuilder b = new StringBuilder();
        for (char ch : (s == null ? "" : s).toCharArray()) {
            switch (ch) {
                case '"' -> b.append("\\\"");
                case '\\' -> b.append("\\\\");
                case '\n' -> b.append("\\n");
                default -> {
                    if (ch < 0x20) b.append(String.format("\\u%04x", (int) ch));
                    else b.append(ch);
                }
            }
        }
        return b.toString();
    }

    public static LiteralArgumentBuilder<FabricClientCommandSource> command(String name) {
        return ClientCommands.literal(name)
            .executes(ctx -> {
                ModConfig c = ModConfig.get();
                c.discordRpc = !c.discordRpc;
                c.save();
                say("Discord status " + (c.discordRpc ? "on" : "off")
                    + ".");
                return 1;
            })
            .then(ClientCommands.literal("id").then(ClientCommands.literal("reset").executes(ctx -> {
                ModConfig c = ModConfig.get();
                c.discordAppId = "";
                c.save();
                say("Discord app id back to RYClient's own.");
                return 1;
            })).then(ClientCommands.argument("id", StringArgumentType.word()).executes(ctx -> {
                ModConfig c = ModConfig.get();
                c.discordAppId = StringArgumentType.getString(ctx, "id");
                c.discordRpc = true;
                c.save();
                say("Discord app id set. The status shows within 5 s if Discord is open.");
                return 1;
            })))
            .then(ClientCommands.literal("image").then(ClientCommands.argument("key", StringArgumentType.greedyString()).executes(ctx -> {
                ModConfig c = ModConfig.get();
                c.discordImage = StringArgumentType.getString(ctx, "key").trim();
                c.save();
                say("Discord image set to " + c.discordImage + ".");
                return 1;
            })));
    }

    private static void say(String s) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.sendSystemMessage(Component.literal("§b[RyClient] §f" + s));
    }

    /** One framed connection to Discord: op and length as little-endian ints, then JSON. */
    private static final class Pipe implements Closeable {
        private final InputStream in;
        private final OutputStream out;
        private final Closeable handle;

        private Pipe(InputStream in, OutputStream out, Closeable handle) {
            this.in = in;
            this.out = out;
            this.handle = handle;
        }

        static Pipe open() {
            boolean windows = System.getProperty("os.name", "").toLowerCase().contains("win");
            for (int i = 0; i < 10; i++) {
                if (windows) {
                    try {
                        RandomAccessFile f = new RandomAccessFile("\\\\.\\pipe\\discord-ipc-" + i, "rw");
                        return new Pipe(new InputStream() {
                            public int read() throws IOException { return f.read(); }
                            public int read(byte[] b, int o, int l) throws IOException { return f.read(b, o, l); }
                        }, new OutputStream() {
                            public void write(int b) throws IOException { f.write(b); }
                            public void write(byte[] b, int o, int l) throws IOException { f.write(b, o, l); }
                        }, f);
                    } catch (IOException ignored) {
                    }
                } else {
                    for (Path dir : unixDirs()) {
                        Path sock = dir.resolve("discord-ipc-" + i);
                        if (!Files.exists(sock)) continue;
                        try {
                            SocketChannel ch = SocketChannel.open(StandardProtocolFamily.UNIX);
                            ch.connect(UnixDomainSocketAddress.of(sock));
                            return new Pipe(Channels.newInputStream(ch), Channels.newOutputStream(ch), ch);
                        } catch (IOException ignored) {
                        }
                    }
                }
            }
            return null;
        }

        private static List<Path> unixDirs() {
            List<Path> out = new ArrayList<>();
            for (String env : new String[]{"XDG_RUNTIME_DIR", "TMPDIR", "TMP", "TEMP"}) {
                String v = System.getenv(env);
                if (v != null && !v.isBlank()) out.add(Path.of(v));
            }
            out.add(Path.of("/tmp"));
            List<Path> all = new ArrayList<>();
            for (Path p : out) {
                all.add(p);
                all.add(p.resolve("app/com.discordapp.Discord")); // Flatpak
                all.add(p.resolve("snap.discord")); // Snap
            }
            return all;
        }

        void send(int op, String json) throws IOException {
            byte[] body = json.getBytes(StandardCharsets.UTF_8);
            ByteBuffer buf = ByteBuffer.allocate(8 + body.length).order(ByteOrder.LITTLE_ENDIAN);
            buf.putInt(op).putInt(body.length).put(body);
            out.write(buf.array());
            out.flush();
        }

        String read() throws IOException {
            DataInputStream d = new DataInputStream(in);
            byte[] head = new byte[8];
            d.readFully(head);
            ByteBuffer h = ByteBuffer.wrap(head).order(ByteOrder.LITTLE_ENDIAN);
            int op = h.getInt();
            int len = h.getInt();
            if (len < 0 || len > 1 << 20) throw new IOException("bad frame");
            byte[] body = new byte[len];
            d.readFully(body);
            if (op == 2) throw new IOException("Discord closed the connection");
            return new String(body, StandardCharsets.UTF_8);
        }

        @Override
        public void close() throws IOException {
            handle.close();
        }
    }
}
