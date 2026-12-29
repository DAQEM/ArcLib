package com.daqem.arc;

import com.daqem.arc.api.IArcRegistryAccessor;
import com.daqem.arc.command.ArcCommand;
import com.daqem.arc.command.argument.ActionArgument;
import com.daqem.arc.config.ArcCommonConfig;
import com.daqem.arc.data.ActionHolderManager;
import com.daqem.arc.data.ActionManager;
import com.daqem.arc.data.PlayerActionHolderManager;
import com.daqem.arc.data.RegistryOpsContext;
import com.daqem.arc.event.*;
import com.daqem.arc.networking.ArcNetworking;
import com.daqem.arc.registry.ArcRegistry;
import com.daqem.arc.registry.EntityDataRegistry;
import com.daqem.knot.Knot;
import com.daqem.knot.api.platform.Platform;
import com.daqem.knot.events.client.ClientLanguageEvent;
import com.daqem.knot.registry.Registry;
import net.minecraft.commands.arguments.SerializableArgument;
import net.minecraft.core.registries.BuiltInRegistries;

public class Arc {
    public static final String MOD_ID = "arc";
    public static final Knot API = new Knot(MOD_ID);
    public static boolean DEBUG = false;

    public static void init() {
        ArcCommonConfig.init();
        ArcNetworking.init();
        registerEvents();
        ArcRegistry.init();
        EntityDataRegistry.init();
        registerCommandArgumentTypes();
        Knot.RELOAD_REGISTRY.registerData(Arc.API.getId("please_do_not_use_this"), new PlayerActionHolderManager());
        Knot.RELOAD_REGISTRY.registerData(Arc.API.getId(MOD_ID), registries -> {
            RegistryOpsContext.set(registries);
            return new ActionManager();
        });
        Platform.INFO.executeOnPhysicalClient(() -> () -> ClientLanguageEvent.registerConfigTranslations(MOD_ID));
    }

    private static void registerCommandArgumentTypes() {
        Registry<SerializableArgument.Type<?>> argTypes = Knot.REGISTRAR.createRegistry(BuiltInRegistries.COMMAND_ARGUMENT_TYPE, MOD_ID);
        argTypes.register("action", () -> ActionArgument.TYPE);
        argTypes.register();
    }

    private static void registerEvents() {
        Knot.Events.Server.COMMAND_REGISTER.register(ArcCommand::registerCommand);

        AdvancementEvents.registerEvents();
        BlockEvents.registerEvents();
        EntityEvents.registerEvents();
        ItemEvents.registerEvents();
        MovementEvents.registerEvents();
        PlayerEvents.registerEvents();
        // The 26.4 development build and released Knot 23.3.0 share the same loader version.
        try {
            Class.forName("com.daqem.knot.events.common.entity.player.PlayerChanges", false, Arc.class.getClassLoader());
            PlayerChangeEvents.registerEvents();
        } catch (ClassNotFoundException unavailable) {
            API.LOGGER.warn("Knot lacks PlayerChanges. Inventory, stat, XP and location actions are unavailable.");
        }
    }

    @SuppressWarnings("unused")
    public static IArcRegistryAccessor getRegistryAccessor() {
        return ActionHolderManager.getInstance();
    }
}
