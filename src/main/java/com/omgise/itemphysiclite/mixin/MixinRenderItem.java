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
import org.spongepowered.asm.mixin.Unique;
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

    /**
     * Whether the entity being rendered right now keeps the vanilla pose (see {@link #lite(EntityItem)}).
     *
     * <p>
     * {@code shouldBob()} takes no entity and is called from inside {@code doRender}, so the answer is stashed here by
     * the injection at the head of {@code doRender} - the vanilla bob belongs to the vanilla pose, and a special drop
     * that is drawn as a vanilla floating card has to keep it.
     */
    @Unique
    private boolean itemphysiclite$vanillaPose;

    /** Vanilla's card spin, in degrees, for the given item and partial tick. */
    private static float vanillaSpin(EntityItem item, float partialTicks) {
        return (((float) item.age + partialTicks) / 20.0F + item.hoverStart) * (180F / (float) Math.PI);
    }

    /**
     * Whether this {@code RenderItem} instance is the one {@code RenderManager} itself picked for the entity.
     *
     * <p>
     * A mod that presents a drop its own way still lands here: Thaumcraft's special drops (the Primordial Pearl the
     * eldritch bosses drop among them) draw their own burst and then hand the item to a brand-new {@code RenderItem}
     * of their own, which inherits this class. That throwaway renderer owns the presentation, so it keeps the vanilla
     * pose - otherwise the card lies flat on the floor while the effect around it stays upright, which is exactly the
     * mismatch this guard exists to avoid.
     */
    private boolean itemphysiclite$isRegisteredRenderer(EntityItem item) {
        net.minecraft.client.renderer.entity.RenderManager manager = net.minecraft.client.renderer.entity.RenderManager.instance;
        if (manager == null) {
            return true;
        }
        return manager.getEntityRenderObject(item) == this;
    }

    private boolean lite(EntityItem item) {
        if (!Config.enabled || RenderItem.renderInFrame || item.worldObj == null) {
            return false;
        }
        // Items carried by another entity (Mo' Creatures ants, item-carrying mobs, ...) keep the vanilla pose: their
        // carrier usually drives the item's rotation and laying the card flat on the carrier looks broken.
        if (item.ridingEntity != null) {
            return false;
        }
        if (!itemphysiclite$isRegisteredRenderer(item)) {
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
        // Remembered for shouldBob(), which has no entity argument and is called from inside this very render.
        this.itemphysiclite$vanillaPose = !lite(item);
    }

    /**
     * Dev hook: {@code -Ditemphysiclite.selftest.hideModel=true} skips drawing the dropped item itself.
     *
     * <p>
     * {@code RenderManager} draws the drop shadow in a separate call ({@code doRenderShadowAndFire}), so the frame
     * still contains the shadow - which is exactly the reference a flat model has to be centred on. Differencing such
     * a frame against the empty scene gives the shadow's centre without the model covering its middle.
     */
    @Inject(method = "doRender(Lnet/minecraft/entity/item/EntityItem;DDDFF)V", at = @At("HEAD"), cancellable = true)
    private void itemphysiclite$hideModel(EntityItem item, double x, double y, double z, float yaw, float partialTicks,
        CallbackInfo ci) {
        if (Boolean.getBoolean("itemphysiclite.selftest.hideModel")) {
            ci.cancel();
        }
    }

    @Inject(method = "shouldBob", at = @At("HEAD"), cancellable = true, remap = false)
    private void itemphysiclite$noBob(CallbackInfoReturnable<Boolean> cir) {
        if (!Config.enabled || this.itemphysiclite$vanillaPose) {
            return;
        }
        cir.setReturnValue(Boolean.FALSE);
    }

    @ModifyArg(
        method = "doRender(Lnet/minecraft/entity/item/EntityItem;DDDFF)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraftforge/client/ForgeHooksClient;renderEntityItem(Lnet/minecraft/entity/item/EntityItem;Lnet/minecraft/item/ItemStack;FFLjava/util/Random;Lnet/minecraft/client/renderer/texture/TextureManager;Lnet/minecraft/client/renderer/RenderBlocks;I)Z"),
        index = 3,
        remap = false)
    private float itemphysiclite$noCustomSpin(float original) {
        return Config.enabled ? 0.0F : original;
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
            // The drop shadow lies on the block top, 0.125 blocks below the entity's centre, so push the card down
            // until its lowest face rests there (plus the user's sink). Emitted before the rotations below, where
            // local +Y is still the world's up.
            GL11.glTranslatef(0.0F, -ClientPhysic.shadowDropCardUnits(), 0.0F);
            GL11.glRotatef(90.0F, 1.0F, 0.0F, 0.0F);
            GL11.glRotatef(item.rotationYaw, 0.0F, 0.0F, 1.0F);
            ClientPhysic.applyRotations(item);
            GL11.glRotatef(item.rotationPitch, 1.0F, 0.0F, 0.0F);
            // Vanilla centres the card with -0.5 along its width but keeps a -0.25 hover along its normal. Laid flat
            // that hover is a sideways shove, not a lift - cancel it in the frame it was applied in.
            ClientPhysic.applyCardCentreOffset();
        }
    }

    /**
     * 2D items, fast graphics: same pose, but the vanilla billboard angle has to be cancelled instead.
     *
     * <p>
     * The ordinal here is 4, not 2: {@code renderDroppedItem} contains five {@code glRotatef} calls and the two in the
     * middle belong to the enchantment glint, which runs inside {@code GL_TEXTURE} matrix mode. Injecting there (as
     * this mixin did until v1.6.8) left fast graphics completely unposed and garbled the glint of enchanted drops.
     * Order: 0 = the {@code renderInFrame} flip, 1 = the age based spin, 2 and 3 = the glint, 4 = the billboard.
     */
    @Inject(
        method = "renderDroppedItem(Lnet/minecraft/entity/item/EntityItem;Lnet/minecraft/util/IIcon;IFFFFI)V",
        at = @At(
            value = "INVOKE",
            target = "Lorg/lwjgl/opengl/GL11;glRotatef(FFFF)V",
            ordinal = 4,
            shift = At.Shift.AFTER),
        remap = false)
    private void itemphysiclite$flatPoseFast(EntityItem item, IIcon icon, int count, float partialTicks, float red,
        float green, float blue, int pass, CallbackInfo ci) {
        if (!lite(item)) {
            return;
        }
        GL11.glRotatef(-(180.0F - this.renderManager.playerViewY), 0.0F, 1.0F, 0.0F);
        if (item.prevPosY != item.posY || item.onGround) {
            // This path draws one zero-thickness quad, so it cannot hide the shadow inside its own thickness and is
            // kept a whole card above the ground instead of resting on it.
            GL11.glTranslatef(0.0F, -ClientPhysic.shadowDropCardUnitsFlatQuad(), 0.0F);
            GL11.glRotatef(90.0F, 1.0F, 0.0F, 0.0F);
            GL11.glRotatef(item.rotationYaw, 0.0F, 0.0F, 1.0F);
            ClientPhysic.applyRotations(item);
            GL11.glRotatef(item.rotationPitch, 1.0F, 0.0F, 0.0F);
            // The fast card bakes vanilla's (-0.5, -0.25) into its vertices instead of using glTranslatef; the hover
            // part cancels exactly the same way, in the same frame.
            ClientPhysic.applyCardCentreOffset();
        }
    }
}
