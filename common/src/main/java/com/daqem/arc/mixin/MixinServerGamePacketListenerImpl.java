package com.daqem.arc.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class MixinServerGamePacketListenerImpl {

    /**
     * Knot measures the distance of a horse ride with this call. The rider only follows its vehicle when the vehicle
     * ticks, so Minecraft passes a distance of zero here until 1.21, which passes the movement of the vehicle instead.
     */
    @WrapOperation(
            method = "handleMoveVehicle",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerPlayer;checkMovementStatistics(DDD)V"
            )
    )
    private void arc$passVehicleMovement(ServerPlayer player, double movedX, double movedY, double movedZ, Operation<Void> original, @Local(ordinal = 0) Entity vehicle, @Local(ordinal = 0) double oldX, @Local(ordinal = 1) double oldY, @Local(ordinal = 2) double oldZ) {
        original.call(player, vehicle.getX() - oldX, vehicle.getY() - oldY, vehicle.getZ() - oldZ);
    }
}
