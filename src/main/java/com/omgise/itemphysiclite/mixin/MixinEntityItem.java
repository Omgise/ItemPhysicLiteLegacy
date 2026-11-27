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

    @Unique
    private boolean itemphysiclite$playedFallSound;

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
            this.itemphysiclite$playedFallSound = false;
            return;
        }
        if (this.itemphysiclite$playedFallSound || !Config.enableFallSounds || !item.worldObj.isRemote) {
            return;
        }
        this.itemphysiclite$playedFallSound = true;

        String sound = Config.fallSound;
        if (Config.materialSensitiveFallSounds) {
            int x = MathHelper.floor_double(item.posX);
            int y = MathHelper.floor_double(item.posY - 0.5D);
            int z = MathHelper.floor_double(item.posZ);
            Block below = item.worldObj.getBlock(x, y, z);

            if (below != null && below.getMaterial() != Material.air) {
                sound = below.stepSound.getStepResourcePath();
            }
        }

        item.playSound(sound, Config.fallSoundVolume, 1.0F + item.worldObj.rand.nextFloat());
        if (Boolean.getBoolean("itemphysiclite.debug")) {
            LogManager.getLogger("ItemPhysicLite/Lifecycle")
                .info("fall sound {} for {}", sound, item.getEntityItem());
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
