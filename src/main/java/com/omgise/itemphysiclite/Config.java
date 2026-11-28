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
import net.minecraftforge.common.config.ConfigCategory;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;

/**
 * Configuration, stored in {@code config/itemphysiclite.cfg}.
 *
 * <p>
 * The option names follow ItemPhysic-Legacy-Unofficial where the feature exists there, so an existing config from the
 * full mod can be understood without renaming anything.
 *
 * <p>
 * The file carries an internal {@code configVersion}. When the mod is updated, {@link #migrate(Configuration, int)}
 * brings older files up to date: obsolete options are removed, options added by newer versions are written with their
 * defaults, and a default that changed in a way that would surprise returning players (the landing sound volume) is
 * only adjusted when the stored value is still the old default - values the player picked on purpose are kept.
 */
public final class Config {

    /** Incremented whenever the options change in a way that needs a migration. */
    private static final int CONFIG_VERSION = 3;

    /** Sound category name, kept out of the method bodies so the migration can address it too. */
    private static final String CATEGORY_SOUND = "sound";

    /** Master switch. */
    public static boolean enabled = true;

    /** Multiplier for the spin / tumble animation. {@code 0} freezes items in their resting pose. */
    public static float rotationSpeed = 1.0F;

    /** Extra height (blocks) of Avaritia Expanded's burst above the dropped item; 0.15 is what that mod uses. */
    public static float immortalBurstHeight = 0.0F;

    /** Lay Avaritia Expanded's immortal-drop burst flat together with the item. */
    public static boolean flatImmortalDrops = true;

    /** Lay the models of mod-provided 3D dropped-item renderers flat too (Avaritia, ...). */
    public static boolean flatCustomEntityRenderers = true;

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

    /** Default volume of the landing sound; also used by the migration for files that kept the old 0.8 default. */
    private static final float DEFAULT_FALL_SOUND_VOLUME = 0.4F;

    /** Volume of the landing sound. */
    public static float fallSoundVolume = DEFAULT_FALL_SOUND_VOLUME;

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

            int storedVersion = configuration.getInt(
                "configVersion",
                Configuration.CATEGORY_GENERAL,
                0,
                0,
                Integer.MAX_VALUE,
                "Internal: version of the options this file was written by. Do not edit.");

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

            immortalBurstHeight = configuration.getFloat(
                "immortalBurstHeight",
                Configuration.CATEGORY_GENERAL,
                immortalBurstHeight,
                -1.0F,
                1.0F,
                "Height (in blocks) of Avaritia Expanded's immortal-drop burst above the item. 0 puts the star at the item's position (default); 0.15 matches that mod's own height.");

            flatImmortalDrops = configuration.getBoolean(
                "flatImmortalDrops",
                Configuration.CATEGORY_GENERAL,
                flatImmortalDrops,
                "Lay Avaritia Expanded's immortal-drop burst flat together with the item (requires that mod).");

            flatCustomEntityRenderers = configuration.getBoolean(
                "flatCustomEntityRenderers",
                Configuration.CATEGORY_GENERAL,
                flatCustomEntityRenderers,
                "Lay the models of mod-provided 3D dropped-item renderers (Avaritia, ...) flat like normal items.");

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
                CATEGORY_SOUND,
                enableFallSounds,
                "Whether items play a sound when they hit the ground.");

            fallSound = configuration.getString(
                "itemDropSound",
                CATEGORY_SOUND,
                fallSound,
                "Sound played when an item hits the ground (used when material-sensitive sounds are off).");

            materialSensitiveFallSounds = configuration.getBoolean(
                "enableMaterialSensitiveFallSounds",
                CATEGORY_SOUND,
                materialSensitiveFallSounds,
                "Use the step sound of the block below the item instead of itemDropSound.");

            fallSoundVolume = configuration.getFloat(
                "itemFallSoundVolume",
                CATEGORY_SOUND,
                fallSoundVolume,
                0.0F,
                64.0F,
                "Volume of the landing sound.");

            String[] vanilla = configuration.getStringList(
                "vanillaRendered",
                Configuration.CATEGORY_GENERAL,
                new String[0],
                "Item registry names rendered by the vanilla renderer, one per line (e.g. minecraft:ender_pearl).");
            VANILLA_RENDERED.clear();
            VANILLA_RENDERED.addAll(Arrays.asList(vanilla));

            if (storedVersion < CONFIG_VERSION) {
                migrate(configuration, storedVersion);
            }

            if (configuration.hasChanged()) {
                configuration.save();
            }
        } finally {
            if (configuration.hasChanged()) {
                configuration.save();
            }
        }
    }

    /** Brings a config written by an older version up to {@link #CONFIG_VERSION}. */
    private static void migrate(Configuration configuration, int from) {
        ConfigCategory general = configuration.getCategory(Configuration.CATEGORY_GENERAL);
        ConfigCategory sound = configuration.getCategory(CATEGORY_SOUND);

        if (from < 2) {
            // v1.2.0 briefly shipped 0.8 as the default volume; files that never touched the option should end up
            // with the current default instead of the loud value.
            if (sound != null) {
                Property volume = sound.get("itemFallSoundVolume");
                // Float -> double conversion makes 0.8f read back as 0.800000011920929, so compare with a tolerance.
                if (volume != null && Math.abs(volume.getDouble() - 0.8D) < 0.001D) {
                    volume.set(String.valueOf(DEFAULT_FALL_SOUND_VOLUME));
                }
            }

            // Options of features that were dropped again (pickup panel / scripted throwing).
            for (String removed : new String[] { "showPickupTooltip", "customThrow", "showPowerText",
                "throwPowerTickCoefficient", "throwPowerMax" }) {
                general.remove(removed);
            }
        }

        if (from < 3) {
            // v1.4.5 shipped 0.15 as the default height for the Avaritia Expanded burst; the flat pose needs 0 so the
            // star sits on the item. Only touch files that still carry that default.
            Property height = general.get("immortalBurstHeight");
            if (height != null && Math.abs(height.getDouble() - 0.15D) < 0.001D) {
                height.set("0.0");
                immortalBurstHeight = 0.0F;
            }
        }

        Property version = general.get("configVersion");
        if (version != null) {
            version.set(CONFIG_VERSION);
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
