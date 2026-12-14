package com.ryclient.gui.dashboard;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Mob face icons, cut straight out of each mob's own entity texture (so they always match the game and its resource
 * pack). Mobs without a face recipe here fall back to their spawn egg.
 */
public final class MobHeads {
    /** One textured piece of a face: a region of a texture drawn at (dx, dy) on a cw x ch grid of texture pixels. */
    private record Layer(Identifier tex, int texW, int texH, int u, int v, int w, int h, int dx, int dy) {
    }

    private record Face(int cw, int ch, Layer... layers) {
    }

    private static final Map<String, Face> FACES = new HashMap<>();

    private static Layer l(String path, int texW, int texH, int u, int v, int w, int h, int dx, int dy) {
        return new Layer(Identifier.withDefaultNamespace("textures/entity/" + path), texW, texH, u, v, w, h, dx, dy);
    }

    private static void add(String id, int cw, int ch, Layer... layers) {
        FACES.put("minecraft:" + id, new Face(cw, ch, layers));
    }

    static {
        // generated from each mob's own skin: the front of its head (or the most face-like side)
        add("allay", 5, 5,
            l("allay/allay.png", 32, 32, 5, 5, 5, 5, 0, 0));
        add("armadillo", 11, 12,
            l("armadillo/armadillo.png", 64, 64, 42, 10, 11, 12, 0, 0));
        add("axolotl", 8, 5,
            l("axolotl/axolotl_lucy.png", 64, 64, 5, 6, 8, 5, 0, 0));
        add("bat", 4, 3,
            l("bat/bat.png", 32, 32, 2, 9, 4, 3, 0, 0));
        add("bee", 7, 7,
            l("bee/bee.png", 64, 64, 10, 10, 7, 7, 0, 0));
        add("blaze", 8, 8,
            l("blaze/blaze.png", 64, 32, 8, 8, 8, 8, 0, 0));
        add("bogged", 8, 8,
            l("skeleton/bogged.png", 64, 32, 8, 8, 8, 8, 0, 0),
            l("skeleton/bogged_overlay.png", 64, 32, 8, 8, 8, 8, 0, 0));
        add("breeze", 8, 8,
            l("breeze/breeze.png", 32, 32, 8, 8, 8, 8, 0, 0),
            l("breeze/breeze_eyes.png", 32, 32, 8, 8, 8, 8, 0, 0));
        add("camel", 13, 10,
            l("camel/camel.png", 128, 128, 25, 7, 13, 10, 0, 0));
        add("camel_husk", 13, 10,
            l("camel/camel_husk.png", 128, 128, 25, 7, 13, 10, 0, 0));
        add("cat", 5, 4,
            l("cat/cat_tabby.png", 64, 32, 5, 5, 5, 4, 0, 0));
        add("cave_spider", 8, 8,
            l("spider/cave_spider.png", 64, 32, 40, 12, 8, 8, 0, 0),
            l("spider/spider_eyes.png", 64, 32, 40, 12, 8, 8, 0, 0));
        add("chicken", 4, 6,
            l("chicken/chicken_temperate.png", 64, 32, 3, 3, 4, 6, 0, 0),
            l("chicken/chicken_temperate.png", 64, 32, 16, 2, 4, 2, 0, 2),
            l("chicken/chicken_temperate.png", 64, 32, 16, 6, 2, 2, 1, 4));
        add("cod", 7, 4,
            l("fish/cod.png", 32, 32, 0, 7, 7, 4, 0, 0));
        add("cow", 8, 8,
            l("cow/cow_temperate.png", 64, 64, 6, 6, 8, 8, 0, 0));
        add("creaking", 6, 10,
            l("creaking/creaking.png", 64, 64, 6, 6, 6, 10, 0, 0),
            l("creaking/creaking_eyes.png", 64, 64, 6, 6, 6, 10, 0, 0));
        add("creeper", 8, 8,
            l("creeper/creeper.png", 64, 32, 8, 8, 8, 8, 0, 0));
        add("dolphin", 8, 7,
            l("dolphin/dolphin.png", 64, 64, 6, 6, 8, 7, 0, 0));
        add("donkey", 9, 10,
            l("horse/donkey.png", 64, 64, 0, 18, 9, 10, 0, 0));
        add("drowned", 8, 8,
            l("zombie/drowned.png", 64, 64, 8, 8, 8, 8, 0, 0),
            l("zombie/drowned_outer_layer.png", 64, 64, 8, 8, 8, 8, 0, 0));
        add("elder_guardian", 12, 12,
            l("guardian/guardian_elder.png", 64, 64, 16, 16, 12, 12, 0, 0),
            l("guardian/guardian_elder.png", 64, 64, 9, 1, 2, 2, 5, 5));
        add("ender_dragon", 24, 16,
            l("enderdragon/dragon.png", 256, 256, 124, 44, 24, 16, 0, 0));
        add("enderman", 8, 8,
            l("enderman/enderman.png", 64, 32, 8, 8, 8, 8, 0, 0),
            l("enderman/enderman_eyes.png", 64, 32, 8, 8, 8, 8, 0, 0));
        add("endermite", 4, 3,
            l("endermite/endermite.png", 64, 32, 2, 2, 4, 3, 0, 0));
        add("evoker", 8, 10,
            l("illager/evoker.png", 64, 64, 8, 8, 8, 10, 0, 0),
            l("illager/evoker.png", 64, 64, 26, 2, 2, 4, 3, 7));
        add("fox", 8, 6,
            l("fox/fox.png", 48, 32, 7, 11, 8, 6, 0, 0));
        add("frog", 7, 5,
            l("frog/frog_temperate.png", 48, 48, 12, 10, 7, 3, 0, 2),
            l("frog/frog_temperate.png", 48, 48, 2, 2, 3, 2, 0, 0),
            l("frog/frog_temperate.png", 48, 48, 2, 7, 3, 2, 4, 0));
        add("ghast", 32, 32,
            l("ghast/ghast.png", 128, 64, 32, 32, 32, 32, 0, 0));
        add("giant", 8, 8,
            l("zombie/zombie.png", 64, 64, 8, 8, 8, 8, 0, 0),
            l("zombie/zombie.png", 64, 64, 40, 8, 8, 8, 0, 0));
        add("glow_squid", 12, 16,
            l("squid/glow_squid.png", 64, 32, 12, 12, 12, 16, 0, 0));
        add("goat", 5, 7,
            l("goat/goat.png", 64, 64, 44, 56, 5, 7, 0, 0));
        add("guardian", 12, 12,
            l("guardian/guardian.png", 64, 64, 16, 16, 12, 12, 0, 0),
            l("guardian/guardian.png", 64, 64, 9, 1, 2, 2, 5, 5));
        add("happy_ghast", 32, 32,
            l("ghast/happy_ghast.png", 128, 128, 32, 32, 32, 32, 0, 0));
        add("hoglin", 14, 19,
            l("hoglin/hoglin.png", 128, 64, 80, 1, 14, 19, 0, 0));
        add("horse", 9, 10,
            l("horse/horse_brown.png", 64, 64, 0, 18, 9, 10, 0, 0));
        add("husk", 8, 8,
            l("zombie/husk.png", 64, 64, 8, 8, 8, 8, 0, 0),
            l("zombie/husk.png", 64, 64, 40, 8, 8, 8, 0, 0));
        add("illusioner", 8, 10,
            l("illager/illusioner.png", 64, 64, 8, 8, 8, 10, 0, 0),
            l("illager/illusioner.png", 64, 64, 26, 2, 2, 4, 3, 7));
        add("iron_golem", 8, 10,
            l("iron_golem/iron_golem.png", 128, 128, 8, 8, 8, 10, 0, 0),
            l("iron_golem/iron_golem.png", 128, 128, 26, 2, 2, 4, 3, 6));
        add("llama", 10, 12,
            l("llama/llama_brown.png", 128, 64, 5, 16, 10, 12, 0, 0));
        add("magma_cube", 8, 8,
            l("slime/magmacube.png", 64, 64, 8, 8, 8, 1, 0, 0),
            l("slime/magmacube.png", 64, 64, 8, 17, 8, 1, 0, 1),
            l("slime/magmacube.png", 64, 64, 8, 26, 8, 1, 0, 2),
            l("slime/magmacube.png", 64, 64, 8, 35, 8, 1, 0, 3),
            l("slime/magmacube.png", 64, 64, 40, 8, 8, 1, 0, 4),
            l("slime/magmacube.png", 64, 64, 40, 17, 8, 1, 0, 5),
            l("slime/magmacube.png", 64, 64, 40, 26, 8, 1, 0, 6),
            l("slime/magmacube.png", 64, 64, 40, 35, 8, 1, 0, 7));
        add("mooshroom", 8, 8,
            l("cow/mooshroom_red.png", 64, 64, 6, 6, 8, 8, 0, 0));
        add("mule", 9, 10,
            l("horse/mule.png", 64, 64, 0, 18, 9, 10, 0, 0));
        add("nautilus", 11, 10,
            l("nautilus/nautilus.png", 128, 128, 2, 66, 11, 10, 0, 0));
        add("ocelot", 5, 4,
            l("cat/ocelot.png", 64, 32, 5, 5, 5, 4, 0, 0));
        add("panda", 13, 10,
            l("panda/panda.png", 64, 64, 9, 15, 13, 10, 0, 0));
        add("parched", 8, 8,
            l("skeleton/parched.png", 64, 64, 8, 8, 8, 8, 0, 0));
        add("parrot", 6, 6,
            l("parrot/parrot_red_blue.png", 32, 32, 2, 1, 6, 6, 0, 0));
        add("phantom", 7, 3,
            l("phantom/phantom.png", 64, 64, 5, 5, 7, 3, 0, 0));
        add("pig", 8, 8,
            l("pig/pig_temperate.png", 64, 64, 8, 8, 8, 8, 0, 0),
            l("pig/pig_temperate.png", 64, 64, 17, 17, 4, 3, 2, 4));
        add("piglin", 10, 8,
            l("piglin/piglin.png", 64, 64, 8, 8, 10, 8, 0, 0),
            l("piglin/piglin.png", 64, 64, 32, 2, 4, 4, 3, 4));
        add("piglin_brute", 10, 8,
            l("piglin/piglin_brute.png", 64, 64, 8, 8, 10, 8, 0, 0),
            l("piglin/piglin_brute.png", 64, 64, 32, 2, 4, 4, 3, 4));
        add("pillager", 8, 10,
            l("illager/pillager.png", 64, 64, 8, 8, 8, 10, 0, 0),
            l("illager/pillager.png", 64, 64, 26, 2, 2, 4, 3, 7));
        add("player", 8, 8,
            l("player/wide/steve.png", 64, 64, 8, 8, 8, 8, 0, 0),
            l("player/wide/steve.png", 64, 64, 40, 8, 8, 8, 0, 0));
        add("polar_bear", 7, 7,
            l("bear/polarbear.png", 128, 64, 7, 7, 7, 7, 0, 0));
        add("pufferfish", 8, 8,
            l("fish/pufferfish.png", 32, 32, 8, 8, 8, 8, 0, 0));
        add("rabbit", 5, 5,
            l("rabbit/rabbit_brown.png", 64, 64, 5, 21, 5, 5, 0, 0));
        add("ravager", 16, 20,
            l("illager/ravager.png", 128, 128, 16, 16, 16, 20, 0, 0));
        add("salmon", 8, 5,
            l("fish/salmon.png", 32, 32, 0, 8, 8, 5, 0, 0));
        add("sheep", 6, 6,
            l("sheep/sheep.png", 64, 32, 8, 8, 6, 6, 0, 0));
        add("shulker", 6, 6,
            l("shulker/shulker.png", 64, 64, 6, 58, 6, 6, 0, 0));
        add("silverfish", 3, 2,
            l("silverfish/silverfish.png", 64, 32, 2, 2, 3, 2, 0, 0));
        add("skeleton", 8, 8,
            l("skeleton/skeleton.png", 64, 32, 8, 8, 8, 8, 0, 0));
        add("skeleton_horse", 9, 10,
            l("horse/horse_skeleton.png", 64, 64, 0, 18, 9, 10, 0, 0));
        add("slime", 8, 8,
            l("slime/slime.png", 64, 32, 8, 8, 8, 8, 0, 0),
            l("slime/slime.png", 64, 32, 6, 22, 6, 6, 1, 1),
            l("slime/slime.png", 64, 32, 34, 2, 2, 2, 1, 2),
            l("slime/slime.png", 64, 32, 34, 6, 2, 2, 5, 2),
            l("slime/slime.png", 64, 32, 33, 9, 1, 1, 4, 5));
        add("sniffer", 52, 34,
            l("sniffer/sniffer.png", 192, 192, 6, 24, 52, 34, 0, 0));
        add("snow_golem", 8, 8,
            l("snow_golem/snow_golem.png", 64, 64, 8, 8, 8, 8, 0, 0));
        add("spider", 8, 8,
            l("spider/spider.png", 64, 32, 40, 12, 8, 8, 0, 0),
            l("spider/spider_eyes.png", 64, 32, 40, 12, 8, 8, 0, 0));
        add("squid", 12, 16,
            l("squid/squid.png", 64, 32, 12, 12, 12, 16, 0, 0));
        add("stray", 8, 8,
            l("skeleton/stray.png", 64, 32, 8, 8, 8, 8, 0, 0),
            l("skeleton/stray_overlay.png", 64, 32, 8, 8, 8, 8, 0, 0));
        add("strider", 16, 14,
            l("strider/strider.png", 64, 128, 16, 16, 16, 14, 0, 0));
        add("sulfur_cube", 16, 16,
            l("sulfur_cube/sulfur_cube_outer.png", 128, 128, 16, 16, 16, 16, 0, 0));
        add("tadpole", 5, 3,
            l("tadpole/tadpole.png", 16, 16, 0, 3, 5, 3, 0, 0));
        add("trader_llama", 10, 12,
            l("llama/llama_creamy.png", 128, 64, 5, 16, 10, 12, 0, 0));
        add("tropical_fish", 6, 3,
            l("fish/tropical_a.png", 32, 32, 0, 3, 6, 3, 0, 0));
        add("turtle", 6, 5,
            l("turtle/turtle.png", 128, 64, 9, 6, 6, 5, 0, 0));
        add("vex", 5, 5,
            l("illager/vex.png", 32, 32, 5, 5, 5, 5, 0, 0));
        add("villager", 8, 10,
            l("villager/villager.png", 64, 64, 8, 8, 8, 10, 0, 0),
            l("villager/villager.png", 64, 64, 26, 2, 2, 4, 3, 7));
        add("vindicator", 8, 10,
            l("illager/vindicator.png", 64, 64, 8, 8, 8, 10, 0, 0),
            l("illager/vindicator.png", 64, 64, 26, 2, 2, 4, 3, 7));
        add("wandering_trader", 8, 10,
            l("wandering_trader/wandering_trader.png", 64, 64, 8, 8, 8, 10, 0, 0),
            l("wandering_trader/wandering_trader.png", 64, 64, 26, 2, 2, 4, 3, 7));
        add("warden", 16, 16,
            l("warden/warden.png", 128, 128, 10, 42, 16, 16, 0, 0));
        add("witch", 8, 10,
            l("witch/witch.png", 64, 128, 8, 8, 8, 10, 0, 0),
            l("witch/witch.png", 64, 128, 26, 2, 2, 4, 3, 7));
        add("wither", 8, 8,
            l("wither/wither.png", 64, 64, 8, 8, 8, 8, 0, 0));
        add("wither_skeleton", 8, 8,
            l("skeleton/wither_skeleton.png", 64, 32, 8, 8, 8, 8, 0, 0));
        add("wolf", 6, 6,
            l("wolf/wolf.png", 64, 32, 4, 4, 6, 6, 0, 0));
        add("zoglin", 14, 19,
            l("hoglin/zoglin.png", 128, 64, 80, 1, 14, 19, 0, 0));
        add("zombie", 8, 8,
            l("zombie/zombie.png", 64, 64, 8, 8, 8, 8, 0, 0),
            l("zombie/zombie.png", 64, 64, 40, 8, 8, 8, 0, 0));
        add("zombie_horse", 9, 10,
            l("horse/horse_zombie.png", 64, 64, 0, 18, 9, 10, 0, 0));
        add("zombie_nautilus", 11, 10,
            l("nautilus/zombie_nautilus.png", 128, 128, 2, 66, 11, 10, 0, 0));
        add("zombie_villager", 8, 10,
            l("zombie_villager/zombie_villager.png", 64, 64, 8, 8, 8, 10, 0, 0),
            l("zombie_villager/zombie_villager.png", 64, 64, 26, 2, 2, 4, 3, 7));
        add("zombified_piglin", 10, 8,
            l("piglin/zombified_piglin.png", 64, 64, 8, 8, 10, 8, 0, 0),
            l("piglin/zombified_piglin.png", 64, 64, 32, 2, 4, 4, 3, 4));
    }

    private MobHeads() {
    }

    public static boolean hasFace(EntityType<?> type) {
        return FACES.containsKey(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
    }

    /** Draws the mob's face, flat, in a size x size box (spawn egg only for a mob with no face mapped). */
    public static void draw(GuiGraphicsExtractor g, EntityType<?> type, int x, int y, int size) {
        Face face = FACES.get(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
        if (face == null) {
            g.item(egg(type), x + (size - 16) / 2, y + (size - 16) / 2);
            return;
        }
        float px = (float) size / Math.max(face.cw(), face.ch());
        float ox = x + (size - face.cw() * px) / 2.0F;
        float oy = y + (size - face.ch() * px) / 2.0F;
        for (Layer l : face.layers()) {
            int dx = Math.round(ox + l.dx() * px);
            int dy = Math.round(oy + l.dy() * px);
            int dw = Math.max(1, Math.round(ox + (l.dx() + l.w()) * px) - dx);
            int dh = Math.max(1, Math.round(oy + (l.dy() + l.h()) * px) - dy);
            g.blit(RenderPipelines.GUI_TEXTURED, l.tex(), dx, dy, (float) l.u(), (float) l.v(), dw, dh, l.w(), l.h(), l.texW(), l.texH());
        }
    }

    private static ItemStack egg(EntityType<?> type) {
        Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        Item item = BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath(id.getNamespace(), id.getPath() + "_spawn_egg")).orElse(Items.EGG);
        return new ItemStack(item);
    }
}
