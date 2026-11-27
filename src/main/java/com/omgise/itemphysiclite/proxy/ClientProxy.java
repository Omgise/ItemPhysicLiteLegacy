/*
 * ItemPhysic Lite Legacy
 * Copyright (C) 2026 Omgise
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 */
package com.omgise.itemphysiclite.proxy;

import com.omgise.itemphysiclite.ItemPhysicLiteLegacy;
import com.omgise.itemphysiclite.client.ClientTickHandler;
import com.omgise.itemphysiclite.client.SelfTest;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;

public class ClientProxy extends CommonProxy {

    @Override
    public void postInit(FMLPostInitializationEvent event) {
        super.postInit(event);

        // The render pose itself is applied by MixinRenderItem; this handler only keeps the per-frame rotation clock.
        FMLCommonHandler.instance()
            .bus()
            .register(new ClientTickHandler());
        ItemPhysicLiteLegacy.LOG.info("Installed the lite dropped-item pose (mixin)");

        if (SelfTest.isEnabled()) {
            FMLCommonHandler.instance()
                .bus()
                .register(new SelfTest());
            ItemPhysicLiteLegacy.LOG.info("Self test enabled");
        }
    }
}
