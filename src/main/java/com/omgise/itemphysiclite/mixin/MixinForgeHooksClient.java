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
import com.omgise.itemphysiclite.client.ClientPhysic;
import com.omgise.itemphysiclite.client.ItemSilhouette;
import com.omgise.itemphysiclite.client.TinkersCompat;

/**
 * Takes over the Forge custom-item-renderer hook.
 *
 * <p>
 * Tinkers' Construct tools are drawn by hand (their renderer is a full copy of {@code RenderItem} and needs its own
 * scale). Every other mod that ships a 3D dropped-item model (Avaritia's cosmic items, ...) keeps using the vanilla
 * hook, but gets the lite pose applied in front of it so the model lies flat and tumbles like the 2D items do.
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
        // The silhouette measurement calls this hook again, with the same entity; it must draw the bare model.
        if (ItemSilhouette.isMeasuring()) {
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

    /**
     * Lays the model of any other custom dropped-item renderer flat. The vanilla hook keeps doing the actual drawing
     * (atlas binding, scale, helper translations), we only prepend the pose, so mods that expect the vanilla matrix
     * keep working.
     */
    @Inject(method = "renderEntityItem", at = @At("HEAD"), remap = false)
    private static void itemphysiclite$flatCustomRenderer(EntityItem entity, ItemStack item, float bobing,
        float rotation, Random random, TextureManager engine, RenderBlocks renderBlocks, int count,
        CallbackInfoReturnable<Boolean> cir) {
        if (!Config.enabled || entity == null || item == null || item.getItem() == null) {
            return;
        }
        // The silhouette measurement calls this hook again, with the same entity; it must draw the bare model.
        if (ItemSilhouette.isMeasuring()) {
            return;
        }
        IItemRenderer renderer = MinecraftForgeClient.getItemRenderer(item, IItemRenderer.ItemRenderType.ENTITY);
        if (Boolean.getBoolean("itemphysiclite.debug") && renderer != null && !Config.isFlatCustomRenderer(item)) {
            // A mod item with its own dropped-item renderer keeps that pose unless it is listed in flatRendererItems
            // (exact name or a "modid:*" pattern). This line names them so the config can be filled in.
            org.apache.logging.log4j.LogManager.getLogger("ItemPhysicLite/Flat")
                .info(
                    "FLAT-CANDIDATE {} renderer={}",
                    net.minecraft.item.Item.itemRegistry.getNameForObject(item.getItem()),
                    renderer.getClass()
                        .getName());
        }
        if (!Config.isFlatCustomRenderer(item)) {
            return;
        }
        if (Config.isRenderedVanilla(item)) {
            return;
        }
        if (renderer == null || TinkersCompat.isFlexibleToolRenderer(renderer)) {
            return;
        }
        // Items that are displayed (static, not on the ground) keep the vanilla orientation, same rule as the 2D pose.
        if (!(entity.prevPosY != entity.posY || entity.onGround)) {
            return;
        }
        ClientPhysic.applyFlatPose(entity, renderer, renderBlocks, engine);
    }
}
