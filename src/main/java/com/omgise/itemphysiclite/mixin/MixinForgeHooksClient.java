/*
 * ItemPhysic Lite Legacy
 * Copyright (C) 2026 Omgise
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 */
package com.omgise.itemphysiclite.mixin;

import java.util.Random;

import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.ForgeHooksClient;
import net.minecraftforge.client.IItemRenderer;
import net.minecraftforge.client.MinecraftForgeClient;

import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.omgise.itemphysiclite.Config;
import com.omgise.itemphysiclite.client.TinkersCompat;

/**
 * Takes over the Forge custom-item-renderer hook for Tinkers' Construct tools so they lie flat on the ground.
 *
 * <p>
 * The hook is called by both vanilla's {@code RenderItem} and Tinkers' {@code FancyItemRender}, which is where the
 * tools actually get drawn. The mixin is gated by {@code ItemPhysicMixinPlugin} (no Tinkers' Construct = not applied).
 */
@Mixin(value = ForgeHooksClient.class, remap = false)
public abstract class MixinForgeHooksClient {

    @Inject(method = "renderEntityItem", at = @At("HEAD"), cancellable = true, remap = false)
    private static void itemphysiclite$tinkersTool(EntityItem entity, ItemStack item, float bobing, float rotation,
        Random random, TextureManager engine, RenderBlocks renderBlocks, int count,
        CallbackInfoReturnable<Boolean> cir) {
        if (!Config.enabled || entity == null || item == null || !TinkersCompat.available()) {
            return;
        }
        IItemRenderer renderer = MinecraftForgeClient.getItemRenderer(item, IItemRenderer.ItemRenderType.ENTITY);
        if (!TinkersCompat.isFlexibleToolRenderer(renderer)) {
            return;
        }
        // The caller already translated by (x, y + bob, z); drop the bob so the tool rests on the ground. The
        // caller's own shouldBob() cannot be relied on (Tinkers' renderer is a separate class).
        GL11.glTranslatef(0.0F, -bobing, 0.0F);
        TinkersCompat.renderFlat(entity, renderer, item);
        cir.setReturnValue(Boolean.TRUE);
    }
}
