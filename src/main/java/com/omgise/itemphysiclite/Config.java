/*
 * ItemPhysic Lite Legacy
 * Copyright (C) 2026 Omgise
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 */
package com.omgise.itemphysiclite;

import java.io.File;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.config.Configuration;

/**
 * Configuration, stored in {@code config/itemphysiclite.cfg}.
 *
 * <p>
 * The option names follow ItemPhysic-Legacy-Unofficial where the feature exists there, so an existing config from the
 * full mod can be understood without renaming anything.
 */
public final class Config {

    /** Master switch. */
    public static boolean enabled = true;

    /** Multiplier for the spin / tumble animation. {@code 0} freezes items in their resting pose. */
    public static float rotationSpeed = 1.0F;

    /** Whether dropped items disappear after {@link #despawnTicks}. */
    public static boolean enableItemDespawn = true;

    /** Ticks an item lives before despawning (vanilla: 6000). */
    public static int despawnTicks = 6000;

    /** Whether items play a sound when they land. */
    public static boolean enableFallSounds = true;

    /** Fallback sound when material detection is off or the block below is air. */
    public static String fallSound = "step.cloth";

    /** Use the step sound of the block below the item instead of {@link #fallSound}. */
    public static boolean materialSensitiveFallSounds = true;

    /** Volume of the landing sound. */
    public static float fallSoundVolume = 0.4F;

    /**
     * Items listed here (registry names such as {@code minecraft:ender_pearl}) are drawn by the vanilla renderer
     * instead. Useful for items whose dropped form is a custom model that does not survive being rotated.
     */
    private static final Set<String> VANILLA_RENDERED = new HashSet<String>();

    private Config() {}

    public static void load(File file) {
        Configuration configuration = new Configuration(file);
        try {
            configuration.load();

            enabled = configuration.getBoolean(
                "enabled",
                Configuration.CATEGORY_GENERAL,
                enabled,
                "Set to false to restore the vanilla dropped item rendering.");

            rotationSpeed = configuration.getFloat(
                "rotationSpeed",
                Configuration.CATEGORY_GENERAL,
                rotationSpeed,
                0.0F,
                5.0F,
                "Multiplier for the spin/tumble animation. 0 = items never move, 1 = default.");

            enableItemDespawn = configuration.getBoolean(
                "enableItemDespawn",
                Configuration.CATEGORY_GENERAL,
                enableItemDespawn,
                "Whether items despawn after a while.");

            despawnTicks = configuration.getInt(
                "despawn",
                Configuration.CATEGORY_GENERAL,
                despawnTicks,
                0,
                Integer.MAX_VALUE,
                "Number of ticks an item takes to despawn (only used when enableItemDespawn is true).");

            enableFallSounds = configuration.getBoolean(
                "enableDropSounds",
                "sound",
                enableFallSounds,
                "Whether items play a sound when they hit the ground.");

            fallSound = configuration.getString(
                "itemDropSound",
                "sound",
                fallSound,
                "Sound played when an item hits the ground (used when material-sensitive sounds are off).");

            materialSensitiveFallSounds = configuration.getBoolean(
                "enableMaterialSensitiveFallSounds",
                "sound",
                materialSensitiveFallSounds,
                "Use the step sound of the block below the item instead of itemDropSound.");

            fallSoundVolume = configuration
                .getFloat("itemFallSoundVolume", "sound", fallSoundVolume, 0.0F, 64.0F, "Volume of the landing sound.");

            String[] vanilla = configuration.getStringList(
                "vanillaRendered",
                Configuration.CATEGORY_GENERAL,
                new String[0],
                "Item registry names rendered by the vanilla renderer, one per line (e.g. minecraft:ender_pearl).");
            VANILLA_RENDERED.clear();
            VANILLA_RENDERED.addAll(Arrays.asList(vanilla));

            if (configuration.hasChanged()) {
                configuration.save();
            }
        } finally {
            if (configuration.hasChanged()) {
                configuration.save();
            }
        }
    }

    public static boolean isRenderedVanilla(ItemStack stack) {
        if (VANILLA_RENDERED.isEmpty()) {
            return false;
        }
        Item item = stack.getItem();
        if (item == null) {
            return false;
        }
        return VANILLA_RENDERED.contains(Item.itemRegistry.getNameForObject(item));
    }
}
