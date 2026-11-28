/*
 * ItemPhysic Lite Legacy
 * Copyright (C) 2026 Omgise
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 */
package com.omgise.itemphysiclite;

import java.util.Collections;
import java.util.List;
import java.util.Set;

import com.gtnewhorizon.gtnhmixins.ILateMixinLoader;
import com.gtnewhorizon.gtnhmixins.LateMixin;

/**
 * Late-mixin entry point for mixins that target another mod.
 *
 * <p>
 * A mixin config listed in the jar manifest is parsed and locked on the first class transformation, before FML has put
 * the other mods' jars into the classloader. Listing a mixin for a mod that is not installed there only produces a
 * {@code Mixin target ... was not found} WARN. GTNHMixins finds this class through {@link LateMixin} and calls
 * {@link #getMixins(Set)} once the mod jars are visible, so returning an empty list is the reliable way to skip the
 * mixin entirely.
 *
 * <p>
 * Only the Avaritia Expanded compatibility lives here; everything that targets vanilla classes stays in the main
 * {@code mixins.itemphysiclite.json}.
 */
@LateMixin
public class LateMixins implements ILateMixinLoader {

    private static final String CONFIG = "mixins.itemphysiclite.late.json";

    private static final String AVARITIA_EXPANDED = "AvaritiaExpanded";

    @Override
    public String getMixinConfig() {
        return CONFIG;
    }

    @Override
    public List<String> getMixins(Set<String> loadedMods) {
        boolean present = loadedMods.contains(AVARITIA_EXPANDED);
        org.apache.logging.log4j.LogManager.getLogger("itemphysiclite")
            .info("late mixins: {}={} -> {}", AVARITIA_EXPANDED, present, present ? "MixinRenderImmortalDrop" : "none");
        if (present) {
            return Collections.singletonList("MixinRenderImmortalDrop");
        }
        return Collections.emptyList();
    }
}
