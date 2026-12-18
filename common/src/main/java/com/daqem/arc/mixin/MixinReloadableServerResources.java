package com.daqem.arc.mixin;

import com.daqem.arc.data.RegistryOpsContext;
import net.minecraft.commands.Commands;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.world.flag.FeatureFlagSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ReloadableServerResources.class)
public class MixinReloadableServerResources {

    @Inject(method = "<init>", at = @At("RETURN"))
    private void arc$captureRegistryAccess(RegistryAccess.Frozen registryAccess, FeatureFlagSet enabledFeatures, Commands.CommandSelection commandSelection, int functionCompilationLevel, CallbackInfo ci) {
        // Capture the active Registry Access for our ActionManager to use during prepare()
        RegistryOpsContext.set(registryAccess);
    }
}
