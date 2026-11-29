/*
 * ItemPhysic Lite Legacy
 * Copyright (C) 2026 Omgise
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 */
package com.omgise.itemphysiclite.client;

import java.lang.reflect.Method;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.omgise.itemphysiclite.Config;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/**
 * Developer harness, dormant unless the game is started with {@code -Ditemphysiclite.selftest=true}.
 *
 * <p>
 * It creates a superflat creative world, drops a small zoo of items (sword for orientation, block item for the 3D
 * path, potion for the multi-pass path, a stack of five, a plain item and a cross-shaped block) on the grass in front
 * of the player, then keeps tossing a sword so screenshots can also catch the airborne animation. When the scene is in
 * place it logs {@code SELFTEST_READY}; starting the same thing with
 * {@code -Ditemphysiclite.selftest.vanilla=true} renders the identical scene with the vanilla renderer for comparison.
 */
public final class SelfTest {

    private static final Logger LOG = LogManager.getLogger("ItemPhysicLite/SelfTest");

    /** Ticks to wait before the main menu is up and the world can be launched. */
    private static final int LAUNCH_AT_TICK = 80;

    /** Ticks after the world appeared before the scene is built (chunks / player need a moment). */
    private static final int BUILD_AFTER_WORLD_TICKS = 40;

    /** Ticks between building the scene and reporting readiness. */
    private static final int READY_AFTER_BUILD_TICKS = 40;

    private static final double GROUND_Y = 4.0D;

    private int ticks;
    private int worldTicks;
    private boolean launched;
    private boolean built;
    private boolean ready;
    private int baseX;
    private int baseZ;

    public static boolean isEnabled() {
        return Boolean.getBoolean("itemphysiclite.selftest");
    }

    /**
     * Dev hook: overrides the flat-model centring for the wand scene, so the right value can be measured without a
     * rebuild per attempt. Format {@code "x y"} in blocks, e.g. {@code -Ditemphysiclite.selftest.wandCentre="0 -0.5"}.
     */
    private static void applyCentreOverride() {
        String hideShadow = System.getProperty("itemphysiclite.selftest.hideShadow");
        if (hideShadow != null) {
            // "true" hides every drop shadow (so a frame can be differenced against one with the shadow); "false"
            // shows them even for items that normally hide it.
            Config.hideAllDropShadows = Boolean.parseBoolean(hideShadow);
            Config.hideShadowForOffsetModels = Boolean.parseBoolean(hideShadow);
            LOG.info(
                "SELFTEST: hideShadowForOffsetModels={} hideAllDropShadows={}",
                Config.hideShadowForOffsetModels,
                Config.hideAllDropShadows);
        }
        String autoCentre = System.getProperty("itemphysiclite.selftest.autoCentre");
        if (autoCentre != null) {
            Config.autoCentreFlatModels = Boolean.parseBoolean(autoCentre);
            LOG.info("SELFTEST: autoCentreFlatModels={}", Config.autoCentreFlatModels);
        }
        String value = System.getProperty("itemphysiclite.selftest.wandCentre");
        if (value == null) {
            return;
        }
        String[] parts = value.trim()
            .split("[\\s,;]+");
        if (parts.length != 2) {
            LOG.warn("SELFTEST: ignoring malformed wandCentre '{}'", value);
            return;
        }
        try {
            Config.putFlatModelCentre("Thaumcraft:WandCasting", Float.parseFloat(parts[0]), Float.parseFloat(parts[1]));
            LOG.info("SELFTEST: wand centre override {} {}", parts[0], parts[1]);
        } catch (NumberFormatException e) {
            LOG.warn("SELFTEST: ignoring malformed wandCentre '{}'", value);
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null) {
            return;
        }

        this.ticks++;

        if (!this.launched && this.ticks >= LAUNCH_AT_TICK && minecraft.theWorld == null) {
            this.launched = true;
            WorldSettings settings = new WorldSettings(
                1234567890L,
                WorldSettings.GameType.CREATIVE,
                false,
                false,
                WorldType.FLAT).enableCommands();
            LOG.info("SELFTEST: launching superflat test world");
            minecraft.launchIntegratedServer("ItemPhysicLiteSelfTest", "ItemPhysicLiteSelfTest", settings);
            return;
        }

        if (minecraft.theWorld == null || minecraft.thePlayer == null) {
            return;
        }

        this.worldTicks++;
        minecraft.theWorld.setWorldTime(6000L);

        if (!this.built && this.worldTicks > BUILD_AFTER_WORLD_TICKS) {
            this.built = true;
            applyCentreOverride();
            buildScene(minecraft);
        }

        if (this.built) {
            // Re-apply every tick: the integrated server likes to push its own look angles back onto the client.
            minecraft.thePlayer.rotationYaw = 180.0F;
            minecraft.thePlayer.rotationPitch = 35.0F;
            // Pin the eye position too, so a scene built next to a leftover save (or a player still settling) does not
            // change the camera between runs - measurements of screen offsets are worthless if the view moves.
            if ("wand".equals(scene()) || "empty".equals(scene())) {
                // Straight down onto the wand: the ground plane is then perpendicular to the view, so a screen offset
                // converts to blocks one to one instead of being foreshortened by the camera angle.
                minecraft.thePlayer.setPosition(this.baseX + 0.5D, GROUND_Y + 3.2D, this.baseZ + 0.5D - 3.5D);
                minecraft.thePlayer.rotationYaw = 180.0F;
                minecraft.thePlayer.rotationPitch = 90.0F;
                minecraft.thePlayer.motionX = 0.0D;
                minecraft.thePlayer.motionY = 0.0D;
                minecraft.thePlayer.motionZ = 0.0D;
            }
            if ("boss".equals(scene())) {
                frameBossDrop(minecraft);
            }
            // Screenshots are taken by an external tool, so do not let a lost-focus pause menu cover the scene.
            if (minecraft.currentScreen instanceof GuiIngameMenu) {
                minecraft.displayGuiScreen(null);
            }
        }

        if (this.built && !this.ready && this.worldTicks > BUILD_AFTER_WORLD_TICKS + READY_AFTER_BUILD_TICKS) {
            this.ready = true;
            dumpEntities(minecraft);
            LOG.info("SELFTEST_READY");
        }

        // Keep something in the air so a screenshot taken at an arbitrary moment still shows the flight pose.
        if (this.built && this.worldTicks % 40 == 0 && "all".equals(scene())) {
            tossSword(minecraft);
        }
    }

    /**
     * Parks the camera in front of the boss's drop position while the drop floats up.
     *
     * <p>
     * The player is placed twelve blocks back so both the hovering special drop (about four blocks above the ground)
     * and the plain item next to it stay inside the field of view.
     */
    private void frameBossDrop(Minecraft minecraft) {
        minecraft.thePlayer.setPosition(this.baseX + 0.5D, GROUND_Y, this.baseZ + 0.5D - 12.0D);
        minecraft.thePlayer.motionX = 0.0D;
        minecraft.thePlayer.motionY = 0.0D;
        minecraft.thePlayer.motionZ = 0.0D;
        minecraft.thePlayer.rotationYaw = 0.0F;
        minecraft.thePlayer.rotationPitch = -10.0F;
    }

    private void dumpEntities(Minecraft minecraft) {
        int count = 0;
        for (Object object : minecraft.theWorld.loadedEntityList) {
            if (object instanceof EntityItem) {
                EntityItem item = (EntityItem) object;
                count++;
                Object renderer = net.minecraft.client.renderer.entity.RenderManager.instance
                    .getEntityRenderObject(item);
                LOG.info(
                    "SELFTEST: entity #{} {} at ({}, {}, {}) onGround={} motion=({}, {}, {}) class={} renderer={} dead={} invisible={}",
                    item.getEntityId(),
                    item.getEntityItem(),
                    (float) item.posX,
                    (float) item.posY,
                    (float) item.posZ,
                    item.onGround,
                    (float) item.motionX,
                    (float) item.motionY,
                    (float) item.motionZ,
                    item.getClass()
                        .getName(),
                    renderer == null ? "null"
                        : renderer.getClass()
                            .getName(),
                    item.isDead,
                    item.isInvisible());
            }
        }
        LOG.info("SELFTEST: {} item entities in the world", count);
    }

    private static String scene() {
        return System.getProperty("itemphysiclite.selftest.scene", "all");
    }

    private void buildScene(Minecraft minecraft) {
        World world = minecraft.theWorld;
        this.baseX = MathHelper.floor_double(minecraft.thePlayer.posX);
        this.baseZ = MathHelper.floor_double(minecraft.thePlayer.posZ);

        minecraft.thePlayer.rotationYaw = 180.0F;
        minecraft.thePlayer.rotationPitch = 35.0F;
        minecraft.gameSettings.fancyGraphics = true;

        ItemStack[] stacks = sceneStacks();

        int columns = Math.min(3, stacks.length);
        for (int i = 0; i < stacks.length; ++i) {
            int column = i % columns;
            int row = i / columns;
            double x = this.baseX + 0.5D + (column - (columns - 1) / 2.0D) * 1.8D;
            double z = this.baseZ + 0.5D - ("panel".equals(scene()) ? 2.2D : 3.5D) - row * 2.8D;

            // Spawn a bit above the floor and far enough apart that collisions do not shove the test items around.
            EntityItem entity = new EntityItem(world, x, GROUND_Y + 0.7D, z, stacks[i]);
            entity.motionX = 0.0D;
            entity.motionY = 0.0D;
            entity.motionZ = 0.0D;
            world.spawnEntityInWorld(entity);

            LOG.info("SELFTEST: spawned {} at {}, {}, {}", stacks[i], x, GROUND_Y, z);
        }

        if (Boolean.getBoolean("itemphysiclite.selftest.despawn")) {
            for (int i = 0; i < 2; ++i) {
                double x = this.baseX + 0.5D - 2.2D + i * 0.6D;
                double z = this.baseZ + 0.5D - 3.5D;
                minecraft.thePlayer.sendChatMessage(
                    String.format(
                        "/summon Item %.2f %.2f %.2f {Item:{id:\"minecraft:diamond\",Count:1b}}",
                        x,
                        GROUND_Y + 0.7D,
                        z));
            }
            LOG.info("SELFTEST: summoned 2 server-side diamonds for the despawn test");
        }

        if ("boss".equals(scene())) {
            spawnAndKillBoss(minecraft);
        }

        if ("immortal".equals(scene())) {
            spawnImmortalDrops(minecraft, world);
        }

        // The wand scene is measured by centroid, so it must contain nothing else that the pixel masks could pick up.
        if ("wand".equals(scene()) || "empty".equals(scene())) {
            return;
        }

        ItemStack tool = tinkersTool();
        if (tool != null) {
            // Tinkers' tools are dropped as FancyEntityItem on the server (Forge converts a plain EntityItem), so the
            // realistic test is to spawn the converted entity directly.
            spawnItem(world, this.baseX + 2.7D, GROUND_Y + 0.7D, this.baseZ + 0.5D - 3.5D, tool, true);
            LOG.info("SELFTEST: spawned Tinkers tool (FancyEntityItem)");
        }
    }

    /** Item name of the drop the immortal scene uses, so the armour / bow / sword paths can all be exercised. */
    private static String immortalItemName() {
        return System.getProperty("itemphysiclite.selftest.immortalItem", "Infinity_Sword");
    }

    /**
     * Drops Avaritia's own immortal-item entities, which Avaritia Expanded turns into {@code EntityImmortalDrop} and
     * decorates with its glow - the effect this mod replaces with a flat burst.
     */
    private void spawnImmortalDrops(Minecraft minecraft, World clientWorld) {
        int count = Integer.getInteger("itemphysiclite.selftest.immortalCount", 1);
        // Spawn on the integrated server: the client then receives the drop through the normal entity pipeline, which
        // is what the game does when a player throws the item.
        net.minecraft.server.MinecraftServer server = net.minecraft.server.MinecraftServer.getServer();
        World world = server == null ? clientWorld : server.worldServerForDimension(0);
        for (int i = 0; i < count; ++i) {
            double x = this.baseX + 0.5D + (i - (count - 1) / 2.0D) * 2.0D;
            double z = this.baseZ + 0.5D - 3.5D;
            if (Boolean.getBoolean("itemphysiclite.selftest.immortalOnBlock")) {
                // Mimics dropping the item onto a block-high display pedestal.
                world.setBlock(MathHelper.floor_double(x), (int) GROUND_Y, MathHelper.floor_double(z), Blocks.stone);
            }
            EntityItem drop = null;
            try {
                Class<?> type = Class.forName("fox.spiteful.avaritia.entity.EntityImmortalItem");
                drop = (EntityItem) type
                    .getConstructor(World.class, double.class, double.class, double.class, ItemStack.class)
                    .newInstance(world, x, GROUND_Y + 0.6D, z, new ItemStack(avaritiaItem(immortalItemName())));
            } catch (Throwable t) {
                LOG.info("SELFTEST: EntityImmortalItem unavailable ({}), using a plain EntityItem", t.toString());
            }
            if (drop == null) {
                drop = new EntityItem(world, x, GROUND_Y + 0.6D, z, new ItemStack(avaritiaItem(immortalItemName())));
            }
            drop.motionX = 0.0D;
            drop.motionY = 0.0D;
            drop.motionZ = 0.0D;
            String yaw = System.getProperty("itemphysiclite.selftest.immortalYaw");
            if (yaw != null) {
                drop.rotationYaw = Float.parseFloat(yaw);
            }
            world.spawnEntityInWorld(drop);
            LOG.info(
                "SELFTEST: spawned immortal drop {} at {}, {}, {} yaw={}",
                drop.getClass()
                    .getName(),
                x,
                GROUND_Y,
                z,
                drop.rotationYaw);
        }
    }

    /**
     * Spawns a Thaumcraft boss a few blocks in front of the player and kills it with one Infinity Sword hit.
     *
     * <p>
     * Everything happens on the <em>integrated server</em>: the boss's own death path then drops its loot (the
     * Primordial Pearl) through the normal entity pipeline, so the client sees exactly what a player would see. Boss
     * class and hit are overridable with {@code -Ditemphysiclite.selftest.boss=<class>} / {@code ...bossDamage=<n>}.
     */
    private void spawnAndKillBoss(Minecraft minecraft) {
        String bossName = System.getProperty(
            "itemphysiclite.selftest.boss",
            "thaumcraft.common.entities.monster.boss.EntityTaintacleGiant");
        net.minecraft.server.MinecraftServer server = net.minecraft.server.MinecraftServer.getServer();
        if (server == null) {
            LOG.warn("SELFTEST: no integrated server, cannot spawn the boss");
            return;
        }
        World world = server.worldServerForDimension(0);
        net.minecraft.entity.player.EntityPlayerMP player = null;
        if (!world.playerEntities.isEmpty()) {
            player = (net.minecraft.entity.player.EntityPlayerMP) world.playerEntities.get(0);
        }
        double x = this.baseX + 0.5D;
        double z = this.baseZ + 0.5D - 3.0D;
        ItemStack sword = null;
        try {
            sword = new ItemStack(avaritiaItem("Infinity_Sword"));
        } catch (Throwable t) {
            LOG.info("SELFTEST: Infinity Sword unavailable ({})", t.toString());
        }
        if (sword != null) {
            minecraft.thePlayer.inventory.setInventorySlotContents(0, sword.copy());
            minecraft.thePlayer.inventory.currentItem = 0;
            if (player != null) {
                player.inventory.setInventorySlotContents(0, sword.copy());
                player.inventory.currentItem = 0;
            }
        }
        try {
            Class<?> type = Class.forName(bossName);
            net.minecraft.entity.Entity boss = (net.minecraft.entity.Entity) type.getConstructor(World.class)
                .newInstance(world);
            boss.setPosition(x, GROUND_Y, z);
            world.spawnEntityInWorld(boss);
            LOG.info("SELFTEST: spawned boss {} at {}, {}, {}", bossName, x, GROUND_Y, z);
            if (boss instanceof net.minecraft.entity.EntityLivingBase && player != null) {
                net.minecraft.entity.EntityLivingBase living = (net.minecraft.entity.EntityLivingBase) boss;
                // Exactly what the video did: swing the Infinity Sword at the boss.
                player.attackTargetEntityWithCurrentItem(boss);
                LOG.info(
                    "SELFTEST: swung the Infinity Sword at the boss (max {}, now {})",
                    living.getMaxHealth(),
                    living.getHealth());
                if (living.getHealth() > 0.0F) {
                    // Boss damage caps can swallow a single hit. Kill it through the same player source, which keeps
                    // the recently-hit flag set so the loot still drops once the death animation finishes.
                    living.attackEntityFrom(net.minecraft.util.DamageSource.causePlayerDamage(player), 100000.0F);
                    if (living.getHealth() > 0.0F) {
                        living.setHealth(0.0F);
                    }
                    LOG.info("SELFTEST: boss forced dead, deathTime={}", living.deathTime);
                }
            }
        } catch (Throwable t) {
            LOG.warn("SELFTEST: boss {} unavailable ({})", bossName, t.toString());
        }
        // A pearl the player dropped by hand is a plain EntityItem - same item, different entity - so one frame can
        // show both render paths side by side.
        try {
            net.minecraft.item.Item pearl = (net.minecraft.item.Item) Item.itemRegistry
                .getObject("Thaumcraft:ItemEldritchObject");
            if (pearl != null) {
                EntityItem dropped = new EntityItem(
                    minecraft.theWorld,
                    x + 1.5D,
                    GROUND_Y + 0.5D,
                    z + 1.5D,
                    new ItemStack(pearl, 1, 3));
                dropped.motionX = 0.0D;
                dropped.motionY = 0.0D;
                dropped.motionZ = 0.0D;
                minecraft.theWorld.spawnEntityInWorld(dropped);
                LOG.info("SELFTEST: dropped a plain pearl next to the boss drop");
            }
        } catch (Throwable t) {
            LOG.info("SELFTEST: plain pearl unavailable ({})", t.toString());
        }
    }

    private static void spawnItem(World world, double x, double y, double z, ItemStack stack, boolean fancy) {
        EntityItem entity = null;
        try {
            if (fancy) {
                Class<?> type = Class.forName("tconstruct.tools.entity.FancyEntityItem");
                entity = (EntityItem) type
                    .getConstructor(World.class, double.class, double.class, double.class, ItemStack.class)
                    .newInstance(world, x, y, z, stack);
            }
        } catch (Throwable t) {
            LOG.info("SELFTEST: FancyEntityItem unavailable ({})", t.toString());
        }
        if (entity == null) {
            entity = new EntityItem(world, x, y, z, stack);
        }
        entity.motionX = 0.0D;
        entity.motionY = 0.0D;
        entity.motionZ = 0.0D;
        world.spawnEntityInWorld(entity);
        LOG.info("SELFTEST: spawned {} at {}, {}, {} (fancy={})", stack, x, y, z, fancy);
    }

    /** Builds an iron pickaxe through Tinkers' Construct, or {@code null} when Tinkers' is not installed. */
    private static ItemStack tinkersTool() {
        try {
            Class<?> registryClass = Class.forName("tconstruct.library.TConstructRegistry");
            Map<?, ?> materials = (Map<?, ?>) registryClass.getField("toolMaterials")
                .get(null);
            int materialId = -1;
            for (Map.Entry<?, ?> entry : materials.entrySet()) {
                Object material = entry.getValue();
                String name = (String) material.getClass()
                    .getField("materialName")
                    .get(material);
                if ("Iron".equals(name)) {
                    materialId = (Integer) entry.getKey();
                    break;
                }
            }
            if (materialId < 0) {
                return null;
            }
            Class<?> toolsClass = Class.forName("tconstruct.tools.TinkerTools");
            Item head = (Item) toolsClass.getField("pickaxeHead")
                .get(null);
            Item rod = (Item) toolsClass.getField("toolRod")
                .get(null);
            Item binding = (Item) toolsClass.getField("binding")
                .get(null);
            Class<?> builderClass = Class.forName("tconstruct.library.crafting.ToolBuilder");
            Object builder = builderClass.getField("instance")
                .get(null);
            Method build = builderClass
                .getMethod("buildTool", ItemStack.class, ItemStack.class, ItemStack.class, String.class);
            return (ItemStack) build.invoke(
                builder,
                new ItemStack(head, 1, materialId),
                new ItemStack(rod, 1, materialId),
                new ItemStack(binding, 1, materialId),
                "Test Pickaxe");
        } catch (Throwable t) {
            LOG.info("SELFTEST: Tinkers tool unavailable ({})", t.toString());
            return null;
        }
    }

    private static net.minecraft.item.Item avaritiaItem(String name) {
        net.minecraft.item.Item item = (net.minecraft.item.Item) net.minecraft.item.Item.itemRegistry
            .getObject("Avaritia:" + name);
        if (item == null) {
            item = (net.minecraft.item.Item) net.minecraft.item.Item.itemRegistry.getObject("avaritia:" + name);
        }
        if (item == null) {
            item = (net.minecraft.item.Item) net.minecraft.item.Item.itemRegistry.getObject(name);
        }
        if (item == null) {
            StringBuilder keys = new StringBuilder();
            for (Object key : net.minecraft.item.Item.itemRegistry.getKeys()) {
                String k = String.valueOf(key);
                if (k.toLowerCase()
                    .contains("infinity")
                    || k.toLowerCase()
                        .contains("skullfire")) {
                    keys.append(k)
                        .append(", ");
                }
            }
            LOG.info("SELFTEST: matching registry keys: {}", keys);
            throw new IllegalStateException("missing Avaritia item: " + name);
        }
        return item;
    }

    private static ItemStack[] sceneStacks() {
        String scene = scene();

        if ("empty".equals(scene)) {
            // Baseline frame for measuring: same pinned camera, nothing dropped, so differencing shows the silhouette.
            return new ItemStack[0];
        }

        if ("boss".equals(scene)) {
            // The boss and its loot are spawned by spawnAndKillBoss; nothing is dropped up front.
            return new ItemStack[0];
        }

        if ("immortal".equals(scene)) {
            // The immortal drop is spawned by spawnImmortalDrops; nothing is dropped up front.
            return new ItemStack[0];
        }

        if ("avaritia".equals(scene)) {
            return new ItemStack[] { new ItemStack(avaritiaItem("Infinity_Sword")),
                new ItemStack(avaritiaItem("Infinity_Pickaxe")), new ItemStack(avaritiaItem("Infinity_Bow")),
                new ItemStack(net.minecraft.init.Items.diamond) };
        }

        if ("stone".equals(scene)) {
            return new ItemStack[] { new ItemStack(Blocks.stone) };
        }
        if ("flower".equals(scene)) {
            return new ItemStack[] { new ItemStack(Blocks.yellow_flower) };
        }
        if ("sword".equals(scene)) {
            return new ItemStack[] { new ItemStack(Items.wooden_sword) };
        }
        if ("enchanted".equals(scene)) {
            ItemStack enchantedSword = new ItemStack(Items.diamond_sword);
            enchantedSword.addEnchantment(Enchantment.sharpness, 3);
            return new ItemStack[] { enchantedSword };
        }
        if ("potion".equals(scene)) {
            return new ItemStack[] { new ItemStack(Items.potionitem, 1, 16421) };
        }
        if ("arrows".equals(scene)) {
            return new ItemStack[] { new ItemStack(Items.arrow, 5) };
        }
        if ("panel".equals(scene)) {
            return new ItemStack[] { new ItemStack(Items.diamond) };
        }
        if ("diamond".equals(scene)) {
            return new ItemStack[] { new ItemStack(Items.diamond) };
        }

        if ("wand".equals(scene)) {
            // Thaumcraft's wand/staff shares one item; the model is what matters here, and plain stacks render it.
            net.minecraft.item.Item wand = (net.minecraft.item.Item) net.minecraft.item.Item.itemRegistry
                .getObject("Thaumcraft:WandCasting");
            if (wand == null) {
                LOG.warn("SELFTEST: Thaumcraft:WandCasting is not registered, falling back to diamond");
                return new ItemStack[] { new ItemStack(Items.diamond) };
            }
            return new ItemStack[] { wandStack(wand) };
        }

        ItemStack enchantedSword = new ItemStack(Items.diamond_sword);
        enchantedSword.addEnchantment(Enchantment.sharpness, 3);

        return new ItemStack[] { new ItemStack(Items.wooden_sword), new ItemStack(Blocks.stone),
            new ItemStack(Items.potionitem, 1, 16421), new ItemStack(Items.arrow, 5), new ItemStack(Items.diamond),
            enchantedSword };
    }

    /**
     * Builds the wand the measurement scene drops, optionally with a specific rod.
     *
     * <p>
     * {@code -Ditemphysiclite.selftest.rod=wood} picks the rod through Thaumcraft's own API, because the rod is what
     * decides the model's length - and therefore how far the model's middle sits from the entity.
     */
    private static ItemStack wandStack(net.minecraft.item.Item wand) {
        ItemStack stack = new ItemStack(wand);
        try {
            // Thaumcraft is a runtime dependency only, so its API is reached reflectively (same as tinkersTool).
            Class<?> rodType = Class.forName("thaumcraft.api.wands.WandRod");
            java.util.Map<?, ?> rods = (java.util.Map<?, ?>) rodType.getField("rods")
                .get(null);
            LOG.info("SELFTEST: wand rods = {}", rods.keySet());
            String rodTag = System.getProperty("itemphysiclite.selftest.rod");
            if (rodTag == null) {
                return stack;
            }
            Object rod = rods.get(rodTag);
            if (rod == null) {
                LOG.warn("SELFTEST: unknown wand rod '{}'", rodTag);
                return stack;
            }
            wand.getClass()
                .getMethod("setRod", ItemStack.class, rodType)
                .invoke(wand, stack, rod);
            LOG.info("SELFTEST: wand rod = {}", rodTag);
        } catch (Throwable e) {
            LOG.warn("SELFTEST: could not set the wand rod", e);
        }
        return stack;
    }

    private void tossSword(Minecraft minecraft) {
        World world = minecraft.theWorld;
        EntityItem entity = new EntityItem(
            world,
            this.baseX + 0.5D,
            GROUND_Y + 0.02D,
            this.baseZ + 0.5D - 7.5D,
            new ItemStack(Items.iron_sword));
        entity.motionX = 0.0D;
        entity.motionY = 0.9D;
        entity.motionZ = -0.08D;
        world.spawnEntityInWorld(entity);
        LOG.info("SELFTEST: tossed a sword");
    }
}
