/*
 * ItemPhysic Lite Legacy
 * Copyright (C) 2026 Omgise
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 */
package com.omgise.itemphysiclite.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;

import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.omgise.itemphysiclite.Config;
import com.omgise.itemphysiclite.client.ClientPhysic;

/**
 * Renders dropped items in the same pose the original ItemPhysic uses: the sprite card is laid flat on the ground,
 * spun around the vertical axis with the entity's yaw and tumbled around X while it is airborne.
 *
 * <p>
 * Instead of replacing {@code RenderItem} altogether, this mixin rewrites the pose inside it:
 * <ul>
 * <li>the vanilla bob is disabled ({@code shouldBob} returns {@code false}),</li>
 * <li>the vanilla age-based yaw of the card is cancelled and replaced by the flat pose,</li>
 * <li>the forge custom-item-renderer spin argument is zeroed.</li>
 * </ul>
 * Everything else - atlas binding, colours, glint, multi-pass icons, block item scaling, the forge
 * {@code IItemRenderer} hook - is left to vanilla, which is what makes the result look identical to the reference
 * implementation.
 */
@Mixin(RenderItem.class)
public abstract class MixinRenderItem extends Render {

    /** Vanilla's card spin, in degrees, for the given item and partial tick. */
    private static float vanillaSpin(EntityItem item, float partialTicks) {
        return (((float) item.age + partialTicks) / 20.0F + item.hoverStart) * (180F / (float) Math.PI);
    }

    private boolean lite(EntityItem item) {
        if (!Config.enabled || RenderItem.renderInFrame || item.worldObj == null) {
            return false;
        }
        // A mod may have replaced the renderer with a RenderItem subclass that draws its own effects around the item.
        // Avaritia Expanded's renderer is handled explicitly (its burst is rotated together with the item); every
        // other subclass keeps the vanilla pose so unknown effects stay aligned.
        if (!itemphysiclite$isPoseRenderer(this)) {
            return false;
        }
        // Items carried by another entity (Mo' Creatures ants, item-carrying mobs, ...) keep the vanilla pose: their
        // carrier usually drives the item's rotation and laying the card flat on the carrier looks broken.
        if (item.ridingEntity != null) {
            return false;
        }
        ItemStack stack = item.getEntityItem();
        return stack == null || !Config.isRenderedVanilla(stack);
    }

    @Inject(method = "doRender(Lnet/minecraft/entity/item/EntityItem;DDDFF)V", at = @At("HEAD"))
    private void itemphysiclite$frameRotation(EntityItem item, double x, double y, double z, float yaw,
        float partialTicks, CallbackInfo ci) {
        ClientPhysic.rotation = (System.nanoTime() - ClientPhysic.tick) / 2_500_000.0D * Config.rotationSpeed;
        if (!Minecraft.getMinecraft().inGameHasFocus) {
            ClientPhysic.rotation = 0.0D;
        }
    }

    @Inject(method = "shouldBob", at = @At("HEAD"), cancellable = true, remap = false)
    private void itemphysiclite$noBob(CallbackInfoReturnable<Boolean> cir) {
        if (Config.enabled && itemphysiclite$isPoseRenderer(this)) {
            cir.setReturnValue(Boolean.FALSE);
        }
    }

    @ModifyArg(
        method = "doRender(Lnet/minecraft/entity/item/EntityItem;DDDFF)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraftforge/client/ForgeHooksClient;renderEntityItem(Lnet/minecraft/entity/item/EntityItem;Lnet/minecraft/item/ItemStack;FFLjava/util/Random;Lnet/minecraft/client/renderer/texture/TextureManager;Lnet/minecraft/client/renderer/RenderBlocks;I)Z"),
        index = 3,
        remap = false)
    private float itemphysiclite$noCustomSpin(float original) {
        return Config.enabled && itemphysiclite$isPoseRenderer(this) ? 0.0F : original;
    }

    /** Block items: cancel the vanilla spin and apply the item's yaw and tumble instead. */
    @Inject(
        method = "doRender(Lnet/minecraft/entity/item/EntityItem;DDDFF)V",
        at = @At(
            value = "INVOKE",
            target = "Lorg/lwjgl/opengl/GL11;glRotatef(FFFF)V",
            ordinal = 0,
            shift = At.Shift.AFTER),
        remap = false)
    private void itemphysiclite$blockPose(EntityItem item, double x, double y, double z, float yaw, float partialTicks,
        CallbackInfo ci) {
        if (!lite(item)) {
            return;
        }
        GL11.glRotatef(-vanillaSpin(item, partialTicks), 0.0F, 1.0F, 0.0F);
        // Same rule as ItemPhysic: only moving or grounded items get the pose, so items displayed on pedestals
        // (static, not on the ground) keep their vanilla orientation instead of lying down.
        if (item.prevPosY != item.posY || item.onGround) {
            GL11.glRotatef(item.rotationYaw, 0.0F, 1.0F, 0.0F);
            GL11.glRotatef(item.rotationPitch, 1.0F, 0.0F, 0.0F);
        }
    }

    /**
     * Block items: update the tumble angle right before the block is drawn (the rotate above uses the previous one).
     */
    @Inject(
        method = "doRender(Lnet/minecraft/entity/item/EntityItem;DDDFF)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/RenderBlocks;renderBlockAsItem(Lnet/minecraft/block/Block;IF)V",
            shift = At.Shift.BEFORE))
    private void itemphysiclite$blockPitch(EntityItem item, double x, double y, double z, float yaw, float partialTicks,
        CallbackInfo ci) {
        if (!lite(item)) {
            return;
        }
        if (item.rotationPitch > 360.0F) {
            item.rotationPitch = 0.0F;
        }
        ClientPhysic.applyRotations(item);
    }

    /** 2D items, fancy graphics: lay the card flat and replace the vanilla age-based spin. */
    @Inject(
        method = "renderDroppedItem(Lnet/minecraft/entity/item/EntityItem;Lnet/minecraft/util/IIcon;IFFFFI)V",
        at = @At(
            value = "INVOKE",
            target = "Lorg/lwjgl/opengl/GL11;glRotatef(FFFF)V",
            ordinal = 1,
            shift = At.Shift.AFTER),
        remap = false)
    private void itemphysiclite$flatPose(EntityItem item, IIcon icon, int count, float partialTicks, float red,
        float green, float blue, int pass, CallbackInfo ci) {
        if (!lite(item)) {
            return;
        }
        GL11.glRotatef(-vanillaSpin(item, partialTicks), 0.0F, 1.0F, 0.0F);
        // Same rule as ItemPhysic: only moving or grounded items get the flat pose. Static items that are not on the
        // ground (Thaumcraft pedestals, display blocks, ...) keep the vanilla upright card instead of lying down.
        if (item.prevPosY != item.posY || item.onGround) {
            GL11.glRotatef(90.0F, 1.0F, 0.0F, 0.0F);
            GL11.glRotatef(item.rotationYaw, 0.0F, 0.0F, 1.0F);
            ClientPhysic.applyRotations(item);
            GL11.glRotatef(item.rotationPitch, 1.0F, 0.0F, 0.0F);
        }
    }

    /** 2D items, fast graphics: same pose, but the vanilla billboard angle has to be cancelled instead. */
    @Inject(
        method = "renderDroppedItem(Lnet/minecraft/entity/item/EntityItem;Lnet/minecraft/util/IIcon;IFFFFI)V",
        at = @At(
            value = "INVOKE",
            target = "Lorg/lwjgl/opengl/GL11;glRotatef(FFFF)V",
            ordinal = 2,
            shift = At.Shift.AFTER),
        remap = false)
    private void itemphysiclite$flatPoseFast(EntityItem item, IIcon icon, int count, float partialTicks, float red,
        float green, float blue, int pass, CallbackInfo ci) {
        if (!lite(item)) {
            return;
        }
        GL11.glRotatef(-(180.0F - this.renderManager.playerViewY), 0.0F, 1.0F, 0.0F);
        if (item.prevPosY != item.posY || item.onGround) {
            GL11.glRotatef(90.0F, 1.0F, 0.0F, 0.0F);
            GL11.glRotatef(item.rotationYaw, 0.0F, 0.0F, 1.0F);
            ClientPhysic.applyRotations(item);
            GL11.glRotatef(item.rotationPitch, 1.0F, 0.0F, 0.0F);
        }
    }

    /**
     * Whether this renderer instance should get the lite pose (the plain RenderItem, or the handled Avaritia renderer).
     */
    private static boolean itemphysiclite$isPoseRenderer(Object renderer) {
        Class<?> type = renderer.getClass();
        if (type == RenderItem.class) {
            return true;
        }
        return Config.flatImmortalDrops && ClientPhysic.AVARITIA_EXPANDED_RENDERER.equals(type.getName());
    }
}
