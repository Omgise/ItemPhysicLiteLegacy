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
 * Handful of knobs, stored in {@code config/itemphysiclite.cfg}.
 *
 * <p>
 * The point of this mod is that there is almost nothing to configure, so the file stays deliberately small.
 */
public final class Config {

    /** Master switch. */
    public static boolean enabled = true;

    /** Multiplier for the spin / tumble animation. {@code 0} freezes items in their resting pose. */
    public static float rotationSpeed = 1.0F;

    /**
     * How far the flat card is drawn from the item entity's origin. An item entity's {@code posY} is the center of its
     * 0.25 high hitbox, so {@code -0.12} puts the card exactly on the block surface.
     */
    public static float restOffset = -0.12F;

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

            restOffset = configuration.getFloat(
                "restOffset",
                Configuration.CATEGORY_GENERAL,
                restOffset,
                -0.3F,
                0.3F,
                "Vertical offset (in blocks) from the item entity's origin to the flat card. -0.12 = resting on the floor.");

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
