/*
 * ItemPhysic Lite Legacy
 * Copyright (C) 2026 Omgise
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 */
package com.omgise.itemphysiclite.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.IItemRenderer;

import org.lwjgl.opengl.GL11;

/**
 * Rendering compatibility with Tinkers' Construct (the GTNH fork and the original 1.7.10 version share these classes).
 *
 * <p>
 * Tools are dropped as {@code tconstruct.tools.entity.FancyEntityItem} and drawn by
 * {@code tconstruct.tools.model.FancyItemRender}; that renderer delegates the actual drawing to
 * {@code ForgeHooksClient.renderEntityItem}, which finds the tool's {@code FlexibleToolRenderer}. Taking that call over
 * (see {@code MixinForgeHooksClient}) lays the tool flat like every other dropped item, exactly like ItemPhysic does.
 *
 * <p>
 * Everything here is class-name based so the mod keeps working without Tinkers' Construct installed and without a
 * runtime dependency on it.
 */
public final class TinkersCompat {

    private static final String FLEXIBLE_TOOL_RENDERER = "tconstruct.client.FlexibleToolRenderer";

    private static final RenderBlocks RENDER_BLOCKS = new RenderBlocks();

    private static Boolean available;

    private TinkersCompat() {}

    /** Whether Tinkers' Construct is on the classpath (checked once, without triggering class initialisers). */
    public static boolean available() {
        if (available == null) {
            try {
                Class.forName(FLEXIBLE_TOOL_RENDERER, false, TinkersCompat.class.getClassLoader());
                available = Boolean.TRUE;
            } catch (Throwable t) {
                available = Boolean.FALSE;
            }
        }
        return available.booleanValue();
    }

    public static boolean isFlexibleToolRenderer(IItemRenderer renderer) {
        if (renderer == null) {
            return false;
        }
        for (Class<?> type = renderer.getClass(); type != null; type = type.getSuperclass()) {
            if (FLEXIBLE_TOOL_RENDERER.equals(type.getName())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Draws the tool model in the caller's current matrix (which is already translated to the entity), rotated flat on
     * the ground. Mirrors ItemPhysic's {@code TC_Compat} patch.
     */
    public static void renderFlat(EntityItem item, IItemRenderer renderer, ItemStack stack) {
        // Sit the tool where the drop shadow is: posY is the centre of the EntityItem, the shadow lies one eighth of a
        // block lower, on the block top. Emitted first so it is a plain vertical shift.
        GL11.glTranslatef(0.0F, -ClientPhysic.droppedModelDropBlocks(), 0.0F);

        boolean rotate = false;
        try {
            rotate = renderer.shouldUseRenderHelper(
                IItemRenderer.ItemRenderType.ENTITY,
                stack,
                IItemRenderer.ItemRendererHelper.ENTITY_ROTATION);
        } catch (Throwable ignored) {
            // A renderer that cannot answer keeps the default pose.
        }
        if (rotate) {
            ClientPhysic.applyRotations(item);
            GL11.glRotatef(item.rotationPitch + 90.0F, 1.0F, 0.0F, 0.0F);
        }

        Minecraft.getMinecraft()
            .getTextureManager()
            .bindTexture(
                stack.getItemSpriteNumber() == 0 ? TextureMap.locationBlocksTexture : TextureMap.locationItemsTexture);
        GL11.glScalef(0.5F, 0.5F, 0.5F);
        // FlexibleToolRenderer draws an ENTITY tool with vanilla's own card offset, glTranslatef(-0.5, -0.25, 0) (see
        // its bytecode at offset 387-392): -0.5 centres the 0..1 model along its width, -0.25 is the hover. Applied
        // after our flat rotation that hover is a sideways shove, so cancel it here, in the same (scaled) frame the
        // renderer will apply it in.
        ClientPhysic.applyCardCentreOffset();
        renderer.renderItem(IItemRenderer.ItemRenderType.ENTITY, stack, RENDER_BLOCKS, item);
    }
}
