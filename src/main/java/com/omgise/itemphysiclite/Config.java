/*
 * ItemPhysic Lite Legacy
 * Copyright (C) 2026 Omgise
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 */
package com.omgise.itemphysiclite;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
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
    private static final int CONFIG_VERSION = 7;

    /** Sound category name, kept out of the method bodies so the migration can address it too. */
    private static final String CATEGORY_SOUND = "sound";

    /** Master switch. */
    public static boolean enabled = true;

    /** Multiplier for the spin / tumble animation. {@code 0} freezes items in their resting pose. */
    public static float rotationSpeed = 1.0F;

    /** Lay the models of mod-provided 3D dropped-item renderers flat too (Avaritia, ...). */
    /** How far the flat card is pushed down towards the block top, to line it up with the vanilla drop shadow. */
    public static float flatCardSink = 0.0F;

    /** Replace Avaritia Expanded's immortal-drop burst with a flat one that follows the item. */
    public static boolean flatImmortalDrops = true;

    /** Extra height (blocks) of the flat burst above the card centre. */
    public static float immortalBurstHeight = 0.0F;

    /** Item registry names whose mod-provided 3D dropped model is laid flat like a normal item. */
    private static final Set<String> FLAT_RENDERER_ITEMS = new HashSet<String>();

    /**
     * Per-item centring for flat 3D models, in blocks, applied in the card frame: {@code name <x> <y>}.
     *
     * <p>
     * A mod's dropped-item model is authored around its own pivot, and that pivot is not always the visual centre -
     * Thaumcraft's wand, for one, is modelled from one end, so laying it flat leaves the drop shadow at the wand's tip
     * instead of under its middle. {@code ItemSilhouette} measures that offset at runtime, once per item and NBT
     * variant (the wand swaps its rod, and the rod sets the length). This list is the manual override for anything the
     * measurement gets wrong; an item listed here also gets its drop shadow hidden (see {@link #hidesDropShadow}).
     */
    private static final java.util.Map<String, float[]> FLAT_MODEL_CENTRE = new java.util.HashMap<String, float[]>();

    /**
     * Whether the visual centre of a flat model is measured at runtime ({@code ItemSilhouette}).
     *
     * <p>
     * Turning this off falls back to {@link #FLAT_MODEL_CENTRE} and, for items that are not listed there, to the
     * renderer's own card offset - the behaviour before the measurement existed.
     */
    public static boolean autoCentreFlatModels = true;

    /** Whether items with a {@link #FLAT_MODEL_CENTRE} entry skip their drop shadow. */
    public static boolean hideShadowForOffsetModels = false;

    /**
     * Dev hook for the self-test harness: hide every drop shadow, listed in {@link #FLAT_MODEL_CENTRE} or not.
     *
     * <p>
     * Measuring the silhouette of a flat model from a screenshot needs a frame without the shadow; differencing two
     * frames that differ only by the shadow then gives the shadow's centre exactly. Set by
     * {@code -Ditemphysiclite.selftest.hideShadow}.
     */
    public static boolean hideAllDropShadows = false;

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

    /**
     * The wand centring v1.8.5-v1.8.13 shipped as a default.
     *
     * <p>
     * It was measured on the default rod only, so files that still contain exactly this line get it removed by the
     * {@code configVersion 7} migration - otherwise it would win over the runtime measurement and every other rod would
     * stay off centre.
     */
    private static final String LEGACY_WAND_CENTRE = "Thaumcraft:WandCasting -0.010 0.131";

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

            flatCardSink = configuration.getFloat(
                "flatCardSink",
                Configuration.CATEGORY_GENERAL,
                flatCardSink,
                -0.5F,
                0.5F,
                "Extra downward offset (in blocks) added on top of the automatic placement. 0 = the card centre sits on the drop shadow, 0.05 = slightly lower, negative lifts it.");

            flatImmortalDrops = configuration.getBoolean(
                "flatImmortalDrops",
                Configuration.CATEGORY_GENERAL,
                flatImmortalDrops,
                "Replace Avaritia Expanded's immortal-drop burst with a flat one that follows the item.");

            immortalBurstHeight = configuration.getFloat(
                "immortalBurstHeight",
                Configuration.CATEGORY_GENERAL,
                immortalBurstHeight,
                -1.0F,
                1.0F,
                "Extra height (blocks) of the flat burst above the card centre.");

            String[] flatItems = configuration.getStringList(
                "flatRendererItems",
                Configuration.CATEGORY_GENERAL,
                new String[] { "Avaritia:Infinity_Sword", "Avaritia:Infinity_Shovel", "Avaritia:Infinity_Pickaxe",
                    "Avaritia:Infinity_Axe", "Avaritia:Infinity_Bow", "Avaritia:Infinity_Helm",
                    "Avaritia:Infinity_Chest", "Avaritia:Infinity_Pants", "Avaritia:Infinity_Shoes",
                    "Thaumcraft:WandCasting" },
                "Item registry names whose mod-provided 3D dropped model should be laid flat like a normal item, one per line (e.g. Avaritia:Infinity_Sword). A line may contain one '*' to cover a whole mod (e.g. Thaumcraft:*). Items that are not listed keep the pose their own renderer chooses; run with -Ditemphysiclite.debug=true to log the names of items that have their own dropped-item renderer.");
            FLAT_RENDERER_ITEMS.clear();
            FLAT_RENDERER_ITEMS.addAll(Arrays.asList(flatItems));

            String[] centreEntries = configuration.getStringList(
                "flatModelCentre",
                Configuration.CATEGORY_GENERAL,
                new String[0],
                "Per-item centring for the flat model of an item listed in flatRendererItems, in blocks, written as 'registryname x y'. "
                    + "It is a manual override: flat models are measured at runtime (see autoCentreFlatModels), which covers models whose length depends on NBT such as Thaumcraft's wand and staff. Only add an entry here for an item the measurement gets wrong.");
            FLAT_MODEL_CENTRE.clear();
            for (String entry : centreEntries) {
                if (entry == null) {
                    continue;
                }
                String[] parts = entry.trim()
                    .split("\\s+");
                if (parts.length != 3) {
                    continue;
                }
                try {
                    FLAT_MODEL_CENTRE
                        .put(parts[0], new float[] { Float.parseFloat(parts[1]), Float.parseFloat(parts[2]) });
                } catch (NumberFormatException ignored) {
                    // A malformed line should not stop the mod from loading.
                }
            }

            hideShadowForOffsetModels = configuration.getBoolean(
                "hideShadowForOffsetModels",
                Configuration.CATEGORY_GENERAL,
                hideShadowForOffsetModels,
                "Hide the drop shadow of an item listed in flatModelCentre. A model built around its own pivot (Thaumcraft's wand is modelled from one end) cannot have its shadow under its middle, and a shadow stuck to the item's tip looks worse than none.");

            autoCentreFlatModels = configuration.getBoolean(
                "autoCentreFlatModels",
                Configuration.CATEGORY_GENERAL,
                autoCentreFlatModels,
                "Measure where the visual centre of a flat model actually is and centre it on its drop shadow. Covers models whose length depends on NBT (each Thaumcraft wand rod) without a config entry per variant. Set to false to go back to flatModelCentre / the renderer's own offset only.");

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

        if (from < 5) {
            // The old boolean flattened every mod-provided 3D dropped model; it is replaced by an explicit list.
            general.remove("flatCustomEntityRenderers");
        }

        if (from < 6) {
            // v1.8.5 added Thaumcraft's wand/staff to the default list, but Forge never rewrites an existing list, so
            // every config written before that kept the Avaritia-only defaults. Append the new entries without
            // touching anything the player added or removed.
            Property flat = general.get("flatRendererItems");
            if (flat != null) {
                List<String> values = new ArrayList<String>(Arrays.asList(flat.getStringList()));
                boolean changed = false;
                for (String required : new String[] { "Thaumcraft:WandCasting" }) {
                    if (!values.contains(required)) {
                        values.add(required);
                        changed = true;
                    }
                }
                if (changed) {
                    flat.set(values.toArray(new String[0]));
                    FLAT_RENDERER_ITEMS.addAll(values);
                }
            }
        }

        if (from < 7) {
            // v1.8.14 measures a flat model's visual centre at runtime, which covers every wand rod instead of only the
            // one the old shipped default had been measured with. Remove that default line so the measurement is used;
            // a value the player edited is left alone and keeps working as the manual override.
            Property centre = general.get("flatModelCentre");
            if (centre != null) {
                List<String> values = new ArrayList<String>(Arrays.asList(centre.getStringList()));
                boolean changed = false;
                for (int i = values.size() - 1; i >= 0; --i) {
                    if (LEGACY_WAND_CENTRE.equals(
                        values.get(i)
                            .trim())) {
                        values.remove(i);
                        changed = true;
                    }
                }
                if (changed) {
                    centre.set(values.toArray(new String[0]));
                    FLAT_MODEL_CENTRE.remove("Thaumcraft:WandCasting");
                }
            }
        }

        Property version = general.get("configVersion");
        if (version != null) {
            version.set(CONFIG_VERSION);
        }
    }

    /** Dev hook for the self-test harness: overrides one entry of {@link #FLAT_MODEL_CENTRE}. */
    public static void putFlatModelCentre(String name, float x, float y) {
        FLAT_MODEL_CENTRE.put(name, new float[] { x, y });
    }

    /**
     * Whether the drop shadow of this item has to be hidden.
     *
     * <p>
     * A model built around its own pivot (Thaumcraft's wand is modelled from one end) cannot have its shadow land
     * under its middle - the shadow is always at the entity, and the model is not. {@code flatModelCentre} can shift
     * the model there, but only once the right value is known; until then a missing shadow looks far better than a
     * shadow stuck to the item's tip, so listed items hide it.
     */
    public static boolean hidesDropShadow(ItemStack stack) {
        return hideAllDropShadows || hideShadowForOffsetModels && flatModelCentre(stack) != null;
    }

    /** Configured centring for a flat model, or {@code null} when the item is not listed. */
    public static float[] flatModelCentre(ItemStack stack) {
        if (FLAT_MODEL_CENTRE.isEmpty() || stack == null || stack.getItem() == null) {
            return null;
        }
        String name = Item.itemRegistry.getNameForObject(stack.getItem());
        if (name == null) {
            return null;
        }
        // A model whose length depends on NBT (Thaumcraft's wands swap the rod, and the rod sets the length) needs one
        // entry per variant: "registryname|rod", where the rod may contain '*' ("|*_staff"). Fall back to the plain
        // name for everything else.
        String variant = stack.hasTagCompound() ? stack.getTagCompound()
            .getString("rod") : "";
        if (!variant.isEmpty()) {
            float[] specific = FLAT_MODEL_CENTRE.get(name + "|" + variant);
            if (specific != null) {
                return specific;
            }
            for (java.util.Map.Entry<String, float[]> entry : FLAT_MODEL_CENTRE.entrySet()) {
                String key = entry.getKey();
                int bar = key.indexOf('|');
                if (bar < 0 || !key.startsWith(name)) {
                    continue;
                }
                String pattern = key.substring(bar + 1);
                int star = pattern.indexOf('*');
                if (star < 0) {
                    continue;
                }
                if (variant.startsWith(pattern.substring(0, star)) && variant.endsWith(pattern.substring(star + 1))) {
                    return entry.getValue();
                }
            }
        }
        return FLAT_MODEL_CENTRE.get(name);
    }

    public static boolean isFlatCustomRenderer(ItemStack stack) {
        if (FLAT_RENDERER_ITEMS.isEmpty()) {
            return false;
        }
        Item item = stack.getItem();
        if (item == null) {
            return false;
        }
        String name = Item.itemRegistry.getNameForObject(item);
        if (name == null) {
            return false;
        }
        if (FLAT_RENDERER_ITEMS.contains(name)) {
            return true;
        }
        // Entries may contain a '*' so a whole mod can be flattened without listing every item, e.g. "Thaumcraft:*".
        for (String pattern : FLAT_RENDERER_ITEMS) {
            int star = pattern.indexOf('*');
            if (star < 0) {
                continue;
            }
            if (name.startsWith(pattern.substring(0, star)) && name.endsWith(pattern.substring(star + 1))) {
                return true;
            }
        }
        return false;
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
