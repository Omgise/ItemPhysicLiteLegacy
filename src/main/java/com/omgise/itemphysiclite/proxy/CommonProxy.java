/*
 * ItemPhysic Lite Legacy
 * Copyright (C) 2026 Omgise
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 */
package com.omgise.itemphysiclite.proxy;

import com.omgise.itemphysiclite.Config;
import com.omgise.itemphysiclite.ItemPhysicLiteLegacy;
import com.omgise.itemphysiclite.Tags;

import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;

/** Server side: only the config and the despawn timer (rendering/pickup are client-side). */
public class CommonProxy {

    public void preInit(FMLPreInitializationEvent event) {
        Config.load(event.getSuggestedConfigurationFile());
        if (Boolean.getBoolean("itemphysiclite.selftest.vanilla")) {
            Config.enabled = false;
        }
        ItemPhysicLiteLegacy.LOG.info("ItemPhysic Lite Legacy {} (dropped-item pose + lifecycle)", Tags.VERSION);
    }

    public void init(FMLInitializationEvent event) {}

    public void postInit(FMLPostInitializationEvent event) {}
}
