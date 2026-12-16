package com.daqem.arc.forge;

import com.daqem.arc.Arc;
import com.daqem.arc.command.argument.ActionArgument;
import net.minecraft.commands.synchronization.ArgumentTypeInfo;
import net.minecraft.commands.synchronization.ArgumentTypeInfos;
import net.minecraft.core.registries.Registries;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;

@Mod(Arc.MOD_ID)
public class ArcForge {

    public ArcForge() {
        Arc.init();
        registerCommandArgumentTypes(FMLJavaModLoadingContext.get().getModEventBus());
    }

    private void registerCommandArgumentTypes(IEventBus modEventBus) {
        DeferredRegister<ArgumentTypeInfo<?, ?>> argTypeRegistry = DeferredRegister.create(Registries.COMMAND_ARGUMENT_TYPE, Arc.MOD_ID);
        argTypeRegistry.register("action", () -> ArgumentTypeInfos.registerByClass(ActionArgument.class, ActionArgument.TYPE));
        argTypeRegistry.register(modEventBus);
    }
}
