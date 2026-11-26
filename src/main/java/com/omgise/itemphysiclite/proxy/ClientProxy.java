/*
 * ItemPhysic Lite Legacy
 * Copyright (C) 2026 Omgise
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 */
package com.omgise.itemphysiclite.proxy;

import net.minecraft.entity.item.EntityItem;

import com.omgise.itemphysiclite.ItemPhysicLiteLegacy;
import com.omgise.itemphysiclite.client.LiteItemRenderer;
import com.omgise.itemphysiclite.client.SelfTest;

import cpw.mods.fml.client.registry.RenderingRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;

public class ClientProxy extends CommonProxy {

    @Override
    public void postInit(FMLPostInitializationEvent event) {
        super.postInit(event);

        // RenderingRegistry entries are flushed into RenderManager.entityRenderMap after all mods finished loading,
        // so registering here replaces the vanilla RenderItem for dropped items without touching any bytecode.
        RenderingRegistry.registerEntityRenderingHandler(EntityItem.class, new LiteItemRenderer());
        ItemPhysicLiteLegacy.LOG.info("Installed the lite dropped-item renderer");

        if (SelfTest.isEnabled()) {
            FMLCommonHandler.instance()
                .bus()
                .register(new SelfTest());
            ItemPhysicLiteLegacy.LOG.info("Self test enabled");
        }
    }
}
