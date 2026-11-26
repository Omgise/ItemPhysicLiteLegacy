/*
 * ItemPhysic Lite Legacy
 * Copyright (C) 2026 Omgise
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 */
package com.omgise.itemphysiclite.client;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemCloth;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.IItemRenderer;
import net.minecraftforge.client.MinecraftForgeClient;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import com.omgise.itemphysiclite.Config;

/**
 * Drop-in replacement for {@link RenderItem} that draws dropped items as flat cards lying on the ground.
 *
 * <p>
 * Everything here is a pose change: the item icon is drawn with the exact same atlas coordinates, tint and glint as
 * vanilla, only the model-view matrix differs. Items are rotated -90 degrees around X so the sprite lies in the
 * horizontal plane, spun around the vertical axis and tumbled around X while they fly; on the ground the tumble is
 * blended back to zero so the item ends up flat and still.
 *
 * <p>
 * Items with a custom {@link IItemRenderer} ({@code ItemRenderType.ENTITY}) are handed back to a private vanilla
 * {@link RenderItem} instance, because those draw arbitrary 3D models that assume the vanilla, upright pose.
 */
public class LiteItemRenderer extends Render {

    private static final ResourceLocation GLINT_TEXTURE = new ResourceLocation(
        "textures/misc/enchanted_item_glint.png");

    /** Thickness of the sprite card, in the same units as vanilla (1/16 of a block before the 0.5 scale). */
    private static final float CARD_THICKNESS = 0.0625F;

    private final Random random = new Random();
    private final RenderBlocks renderBlocks = new RenderBlocks();
    private final RenderItem vanillaRenderer = new RenderItem();

    public LiteItemRenderer() {
        this.shadowSize = 0.15F;
        this.shadowOpaque = 0.75F;
        this.vanillaRenderer.setRenderManager(RenderManager.instance);
    }

    @Override
    public void doRender(Entity entity, double x, double y, double z, float entityYaw, float partialTicks) {
        if (!(entity instanceof EntityItem)) {
            return;
        }

        EntityItem item = (EntityItem) entity;
        ItemStack stack = item.getEntityItem();

        if (stack == null || stack.getItem() == null) {
            return;
        }

        if (!Config.enabled || RenderItem.renderInFrame
            || Config.isRenderedVanilla(stack)
            || MinecraftForgeClient.getItemRenderer(stack, IItemRenderer.ItemRenderType.ENTITY) != null) {
            this.vanillaRenderer.doRender(item, x, y, z, entityYaw, partialTicks);
            return;
        }

        ItemAnimation animation = ItemAnimation.get(item);
        animation.update(item);

        int count = getRenderCount(stack);

        GL11.glPushMatrix();
        GL11.glEnable(GL12.GL_RESCALE_NORMAL);
        GL11.glTranslated(x, y + Config.restOffset, z);

        if (is3dBlock(stack)) {
            renderBlockItem(item, stack, count, animation);
        } else {
            renderFlatItem(item, stack, count, animation);
        }

        GL11.glDisable(GL12.GL_RESCALE_NORMAL);
        GL11.glPopMatrix();
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        EntityItem item = (EntityItem) entity;
        ItemStack stack = item.getEntityItem();
        int spriteNumber = stack == null ? 1 : stack.getItemSpriteNumber();
        return this.renderManager.renderEngine.getResourceLocation(spriteNumber);
    }

    // ------------------------------------------------------------------------------------------------
    // 2D items: a sprite card lying on the floor
    // ------------------------------------------------------------------------------------------------

    private void renderFlatItem(EntityItem item, ItemStack stack, int count, ItemAnimation animation) {
        // Pose: tumble around X (world), spin around Y (which is the card normal once it is flat), then lay it flat.
        GL11.glRotatef(animation.getTilt(), 1.0F, 0.0F, 0.0F);
        GL11.glRotatef(animation.getSpin(), 0.0F, 1.0F, 0.0F);
        GL11.glRotatef(-90.0F, 1.0F, 0.0F, 0.0F);
        GL11.glScalef(0.5F, 0.5F, 0.5F);

        Item itemType = stack.getItem();
        boolean multiPass = itemType.requiresMultipleRenderPasses();
        boolean cloth = itemType instanceof ItemCloth;

        if (cloth) {
            GL11.glAlphaFunc(GL11.GL_GREATER, 0.1F);
            GL11.glEnable(GL11.GL_BLEND);
            OpenGlHelper.glBlendFunc(770, 771, 1, 0);
        }

        int passes = multiPass ? itemType.getRenderPasses(stack.getItemDamage()) : 1;

        for (int pass = 0; pass < passes; ++pass) {
            IIcon icon = multiPass ? itemType.getIcon(stack, pass) : stack.getIconIndex();
            int color = itemType.getColorFromItemStack(stack, pass);
            float red = (float) (color >> 16 & 255) / 255.0F;
            float green = (float) (color >> 8 & 255) / 255.0F;
            float blue = (float) (color & 255) / 255.0F;

            GL11.glColor4f(red, green, blue, 1.0F);
            drawCard(item, stack, icon, count, pass, red, green, blue);
        }

        if (cloth) {
            GL11.glDisable(GL11.GL_BLEND);
        }
    }

    private void drawCard(EntityItem item, ItemStack stack, IIcon icon, int count, int pass, float red, float green,
        float blue) {
        if (icon == null) {
            icon = getMissingIcon(stack);
        }

        ResourceLocation atlas = stack.getItemSpriteNumber() == 0 ? TextureMap.locationBlocksTexture
            : TextureMap.locationItemsTexture;

        Tessellator tessellator = Tessellator.instance;
        this.random.setSeed(187L + item.getEntityId() * 31L);

        float thickness = CARD_THICKNESS;

        for (int copy = 0; copy < count; ++copy) {
            GL11.glPushMatrix();

            if (copy > 0) {
                GL11.glTranslatef(
                    (this.random.nextFloat() - 0.5F) * 0.25F,
                    (this.random.nextFloat() - 0.5F) * 0.25F,
                    0.0F);
            }

            // Centered on the entity and lifted so the bottom face touches the block below; extra copies stack upwards.
            GL11.glTranslatef(-0.5F, -0.5F, thickness + copy * (thickness + 0.01F));

            // Bound per copy: the glint pass leaves its own texture and colour behind.
            this.bindTexture(atlas);
            GL11.glColor4f(red, green, blue, 1.0F);

            // The card is viewed from above (not from the front like vanilla's billboard), so the plain
            // top-left/bottom-right UV mapping is the one that keeps the icon upright on the floor.
            ItemRenderer.renderItemIn2D(
                tessellator,
                icon.getMinU(),
                icon.getMinV(),
                icon.getMaxU(),
                icon.getMaxV(),
                icon.getIconWidth(),
                icon.getIconHeight(),
                thickness);

            if (stack.hasEffect(pass)) {
                renderGlint();
            }

            GL11.glPopMatrix();
        }
    }

    // ------------------------------------------------------------------------------------------------
    // 3D block items: keep them upright, but put them down on the floor
    // ------------------------------------------------------------------------------------------------

    private void renderBlockItem(EntityItem item, ItemStack stack, int count, ItemAnimation animation) {
        Block block = Block.getBlockFromItem(stack.getItem());
        int metadata = stack.getItemDamage();

        GL11.glRotatef(animation.getTilt(), 1.0F, 0.0F, 0.0F);
        GL11.glRotatef(animation.getSpin(), 0.0F, 1.0F, 0.0F);

        int renderType = block.getRenderType();
        float scale = 0.25F;
        if (renderType == 1 || renderType == 19 || renderType == 12 || renderType == 2) {
            scale = 0.5F;
        }

        boolean blend = block.getRenderBlockPass() > 0;
        if (blend) {
            GL11.glAlphaFunc(GL11.GL_GREATER, 0.1F);
            GL11.glEnable(GL11.GL_BLEND);
            OpenGlHelper.glBlendFunc(770, 771, 1, 0);
        }

        GL11.glScalef(scale, scale, scale);
        // renderBlockAsItem samples the block atlas, so make sure the previous item card did not leave the item atlas
        // bound.
        this.bindTexture(TextureMap.locationBlocksTexture);
        // renderBlockAsItem draws the block centered on the origin; shift it half a block so it rests on the floor.
        GL11.glTranslatef(0.0F, 0.5F, 0.0F);

        this.random.setSeed(187L + item.getEntityId() * 31L);

        for (int copy = 0; copy < count; ++copy) {
            GL11.glPushMatrix();

            if (copy > 0) {
                GL11.glTranslatef(
                    (this.random.nextFloat() * 2.0F - 1.0F) * 0.2F / scale,
                    (this.random.nextFloat() * 2.0F - 1.0F) * 0.2F / scale,
                    (this.random.nextFloat() * 2.0F - 1.0F) * 0.2F / scale);
            }

            this.renderBlocks.renderBlockAsItem(block, metadata, 1.0F);
            GL11.glPopMatrix();
        }

        if (blend) {
            GL11.glDisable(GL11.GL_BLEND);
        }
    }

    // ------------------------------------------------------------------------------------------------
    // Helpers copied from vanilla's RenderItem so the visuals stay identical apart from the pose
    // ------------------------------------------------------------------------------------------------

    private void renderGlint() {
        GL11.glDepthFunc(GL11.GL_EQUAL);
        GL11.glDisable(GL11.GL_LIGHTING);
        this.renderManager.renderEngine.bindTexture(GLINT_TEXTURE);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_COLOR, GL11.GL_ONE);

        float brightness = 0.76F;
        GL11.glColor4f(0.5F * brightness, 0.25F * brightness, 0.8F * brightness, 1.0F);
        GL11.glMatrixMode(GL11.GL_TEXTURE);
        GL11.glPushMatrix();

        float scale = 0.125F;
        GL11.glScalef(scale, scale, scale);
        float offset = (float) (Minecraft.getSystemTime() % 3000L) / 3000.0F * 8.0F;
        GL11.glTranslatef(offset, 0.0F, 0.0F);
        GL11.glRotatef(-50.0F, 0.0F, 0.0F, 1.0F);
        ItemRenderer.renderItemIn2D(Tessellator.instance, 0.0F, 0.0F, 1.0F, 1.0F, 255, 255, CARD_THICKNESS);
        GL11.glPopMatrix();

        GL11.glPushMatrix();
        GL11.glScalef(scale, scale, scale);
        offset = (float) (Minecraft.getSystemTime() % 4873L) / 4873.0F * 8.0F;
        GL11.glTranslatef(-offset, 0.0F, 0.0F);
        GL11.glRotatef(10.0F, 0.0F, 0.0F, 1.0F);
        ItemRenderer.renderItemIn2D(Tessellator.instance, 0.0F, 0.0F, 1.0F, 1.0F, 255, 255, CARD_THICKNESS);
        GL11.glPopMatrix();

        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glEnable(GL11.GL_LIGHTING);
        GL11.glDepthFunc(GL11.GL_LEQUAL);
    }

    private static int getRenderCount(ItemStack stack) {
        int size = stack.stackSize;
        if (size > 40) {
            return 5;
        }
        if (size > 20) {
            return 4;
        }
        if (size > 5) {
            return 3;
        }
        if (size > 1) {
            return 2;
        }
        return 1;
    }

    private static boolean is3dBlock(ItemStack stack) {
        if (stack.getItemSpriteNumber() != 0 || !(stack.getItem() instanceof ItemBlock)) {
            return false;
        }
        Block block = Block.getBlockFromItem(stack.getItem());
        return block != null && RenderBlocks.renderItemIn3d(block.getRenderType());
    }

    private static IIcon getMissingIcon(ItemStack stack) {
        TextureManager textureManager = Minecraft.getMinecraft()
            .getTextureManager();
        ResourceLocation location = textureManager.getResourceLocation(stack.getItemSpriteNumber());
        return ((TextureMap) textureManager.getTexture(location)).getAtlasSprite("missingno");
    }
}
