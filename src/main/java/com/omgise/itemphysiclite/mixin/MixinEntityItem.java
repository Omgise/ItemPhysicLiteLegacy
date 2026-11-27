/*
 * ItemPhysic Lite Legacy
 * Copyright (C) 2026 Omgise
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 */
package com.omgise.itemphysiclite.mixin;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.item.ItemExpireEvent;

import org.apache.logging.log4j.LogManager;
import org.spongepowered.asm.lib.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.omgise.itemphysiclite.Config;

/**
 * Item lifecycle features: landing sounds and the configurable despawn timer.
 *
 * <p>
 * Both are otherwise vanilla behaviour in 1.7.10 - items are silent when they hit the ground and always despawn after
 * 6000 ticks. The despawn replacement mirrors vanilla's age/lifespan handling (including the Forge
 * {@link ItemExpireEvent}) so mods that extend an item's lifetime keep working.
 */
@Mixin(EntityItem.class)
public abstract class MixinEntityItem {

    /** Ticks the item has been airborne in a row. A landing only counts after a real fall, not a one-tick flicker. */
    @Unique
    private int itemphysiclite$airTicks;

    /** Age of the last landing sound, used to keep bouncing items from spamming the sound engine. */
    @Unique
    private int itemphysiclite$lastSoundAge = -1000;

    /**
     * Vanilla reads {@code onGround} for the first time right before applying ground friction; play the sound there.
     */
    @Inject(
        method = "onUpdate",
        at = @At(
            value = "FIELD",
            target = "Lnet/minecraft/entity/item/EntityItem;onGround:Z",
            opcode = Opcodes.GETFIELD,
            ordinal = 0))
    private void itemphysiclite$fallSound(CallbackInfo ci) {
        EntityItem item = (EntityItem) (Object) this;

        if (!item.onGround) {
            ++this.itemphysiclite$airTicks;
            return;
        }

        int airTicks = this.itemphysiclite$airTicks;
        this.itemphysiclite$airTicks = 0;

        if (airTicks < 3 || !Config.enableFallSounds || !item.worldObj.isRemote) {
            return;
        }
        // Bouncing / jittering items touch the ground over and over; one sound per second is plenty.
        if (item.age - this.itemphysiclite$lastSoundAge < 10) {
            return;
        }
        this.itemphysiclite$lastSoundAge = item.age;

        String sound = Config.fallSound;
        Block support = null;
        if (Config.materialSensitiveFallSounds) {
            int x = MathHelper.floor_double(item.posX);
            int z = MathHelper.floor_double(item.posZ);
            // Start just under the item's feet and walk down until a non-air block is found, so partial blocks
            // (snow layers, slabs, ...) are picked up as the block the item actually rests on instead of the
            // full block underneath them.
            int y = MathHelper.floor_double(item.posY - 0.01D);
            Block below = item.worldObj.getBlock(x, y, z);

            for (int i = 0; i < 3 && (below == null || below.getMaterial() == Material.air); ++i) {
                below = item.worldObj.getBlock(x, --y, z);
            }
            support = below;

            if (below != null && below.getMaterial() != Material.air) {
                sound = below.stepSound.getStepResourcePath();
            }
        }

        // Entity.playSound goes through World.playSoundAtEntity, which is a no-op on the client (RenderGlobal's
        // implementation is empty) - the sound has to go through the 7-argument World.playSound to be audible
        // client-side, which is also what makes the mod work on a client-only install.
        item.worldObj.playSound(
            item.posX,
            item.posY,
            item.posZ,
            sound,
            Config.fallSoundVolume,
            0.9F + item.worldObj.rand.nextFloat() * 0.2F,
            false);
        if (Boolean.getBoolean("itemphysiclite.debug")) {
            LogManager.getLogger("ItemPhysicLite/Lifecycle")
                .info(
                    "fall sound {} from [{}] for {} (#{} y={} air={})",
                    sound,
                    support == null ? "null" : Block.blockRegistry.getNameForObject(support),
                    item.getEntityItem(),
                    item.getEntityId(),
                    (float) item.posY,
                    airTicks);
        }
    }

    /** Replaces vanilla's {@code ++age} plus despawn block with a configurable version. */
    @Inject(
        method = "onUpdate",
        at = @At(
            value = "FIELD",
            target = "Lnet/minecraft/entity/item/EntityItem;age:I",
            opcode = Opcodes.PUTFIELD,
            ordinal = 0),
        cancellable = true)
    private void itemphysiclite$despawn(CallbackInfo ci) {
        EntityItem item = (EntityItem) (Object) this;
        ItemStack stack = item.getDataWatcher()
            .getWatchableObjectItemStack(10);

        ++item.age;

        if (Config.enableItemDespawn) {
            if (item.lifespan == 6000 && item.lifespan != Config.despawnTicks) {
                item.lifespan = Config.despawnTicks;
            }

            if (!item.worldObj.isRemote && item.age >= item.lifespan) {
                if (stack != null) {
                    ItemExpireEvent event = new ItemExpireEvent(
                        item,
                        stack.getItem() == null ? 6000
                            : stack.getItem()
                                .getEntityLifespan(stack, item.worldObj));
                    if (MinecraftForge.EVENT_BUS.post(event)) {
                        item.lifespan += event.extraLife;
                    } else {
                        item.setDead();
                    }
                } else {
                    item.setDead();
                }
            }
        }

        if (stack != null && stack.stackSize <= 0) {
            item.setDead();
        }

        ci.cancel();
    }
}
