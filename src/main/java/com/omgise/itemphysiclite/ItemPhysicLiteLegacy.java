/*
 * ItemPhysic Lite Legacy
 * Copyright (C) 2026 Omgise
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without
 * even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 * You should have received a copy of the GNU General Public License along with this program. If not,
 * see <https://www.gnu.org/licenses/>.
 */
package com.omgise.itemphysiclite;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.omgise.itemphysiclite.proxy.CommonProxy;

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;

/**
 * A slim, client-side take on ItemPhysic for Minecraft 1.7.10.
 *
 * <p>
 * Dropped items are drawn lying flat on the ground, tumble while they are flying and settle down when they land.
 * Nothing about the server-side item entity is touched: no packets, no motion changes, no extra registry entries, no
 * mixins and no coremod. The vanilla {@code RenderItem} entry in the render manager is simply replaced with a renderer
 * that draws the same icons in a different pose, which makes the mod safe to use in large packs (and next to Pylon /
 * Beddium) where another coremod would only add conflict surface.
 */
@Mod(
    modid = ItemPhysicLiteLegacy.MODID,
    name = ItemPhysicLiteLegacy.NAME,
    version = Tags.VERSION,
    acceptedMinecraftVersions = "[1.7.10]",
    acceptableRemoteVersions = "*")
public class ItemPhysicLiteLegacy {

    public static final String MODID = "itemphysiclite";
    public static final String NAME = "ItemPhysic Lite Legacy";

    public static final Logger LOG = LogManager.getLogger(MODID);

    @SidedProxy(
        clientSide = "com.omgise.itemphysiclite.proxy.ClientProxy",
        serverSide = "com.omgise.itemphysiclite.proxy.CommonProxy")
    public static CommonProxy proxy;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        proxy.preInit(event);
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        proxy.init(event);
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        proxy.postInit(event);
    }
}
