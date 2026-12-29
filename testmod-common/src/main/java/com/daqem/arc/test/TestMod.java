package com.daqem.arc.test;

import com.daqem.arc.api.player.ArcPlayer;
import com.daqem.knot.Knot;
import net.minecraft.commands.Commands;
import com.mojang.logging.LogUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;

public class TestMod {
    public static final String MOD_ID = "arc_test";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static void init() {
        ChangeProbe.TYPE.getIdentifier();
        Knot.Events.Server.COMMAND_REGISTER.register((dispatcher, registry, selection) -> {
            dispatcher.register(Commands.literal("arc_probe").executes(context -> {
                ChangeProbe.start(context.getSource().getPlayerOrException());
                return 1;
            }));
            dispatcher.register(Commands.literal("arc_probe_result").executes(context -> ChangeProbe.finish()));
            dispatcher.register(Commands.literal("arc_trace_fired").then(Commands.argument("action",
                    net.minecraft.commands.arguments.IdentifierArgument.id()).executes(context -> com.daqem.arc.api.action.ActionTrace
                    .get(context.getSource().getPlayerOrException(), net.minecraft.commands.arguments.IdentifierArgument.getId(context, "action"))
                    .map(com.daqem.arc.api.action.ActionTrace.Summary::fired).orElse(-1))));
        });
        Knot.Events.Server.COMMAND_REGISTER.register((dispatcher, registry, selection) ->
                dispatcher.register(Commands.literal("arc_checks").executes(context -> {
                    try {
                        ArcChecks.run((ArcPlayer) context.getSource().getPlayerOrException());
                        return 1;
                    } catch (Exception | AssertionError error) {
                        LOGGER.error("Arc checks failed", error);
                        return 0;
                    }
                })));

    }

    public static Identifier getId(String id) {
        return Identifier.fromNamespaceAndPath(MOD_ID, id);
    }

    public static MutableComponent translatable(String str) {
        return Component.translatable(MOD_ID + "." + str);
    }

    public static MutableComponent translatable(String str, Object... objects) {
        return Component.translatable(MOD_ID + "." + str, objects);
    }

    public static MutableComponent literal(String str) {
        return Component.literal(str);
    }
}
