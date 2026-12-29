package com.daqem.arc.command;

import com.daqem.arc.api.action.IAction;
import com.daqem.arc.api.condition.ConditionEvaluator;
import com.daqem.arc.api.action.data.ActionDataBuilder;
import com.daqem.arc.api.action.holder.IActionHolder;
import com.daqem.arc.api.player.ArcServerPlayer;
import com.daqem.arc.command.argument.ActionArgument;
import com.daqem.arc.data.ActionHolderManager;
import com.daqem.arc.networking.ClientboundActionHoldersScreenPacket;
import com.daqem.arc.networking.ClientboundActionScreenPacket;
import com.daqem.knot.Knot;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import java.util.List;

public class ArcCommand {

    public static void registerCommand(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext registry, Commands.CommandSelection selection) {
        dispatcher.register(Commands.literal("arc").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .then(Commands.literal("explain")
                        .then(Commands.argument("action", ActionArgument.action()).executes(context -> {
                            var source = context.getSource();
                            var action = ActionArgument.getAction(context, "action");
                            var player = (ArcServerPlayer) source.getPlayerOrException();
                            var data = new ActionDataBuilder(player, action.getType()).build();
                            var entry = player.arc$actionIndex().actions(player, action.getType()).stream()
                                    .filter(e -> e.action().getIdentifier().equals(action.getIdentifier())).findFirst();
                            entry.ifPresent(e -> data.setSourceActionHolder(e.holder()));
                            var result = ConditionEvaluator.evaluate(data, action.getConditions());
                            String key = entry.isEmpty() ? "no_holder" :
                                    !entry.get().holder().passedHolderCondition(data) ? "holder_failed" :
                                            result.passed() ? "passed" : "failed";
                            source.sendSuccess(() -> Component.translatable("arc.explain." + key,
                                    action.getIdentifier().toString()), false);
                            explain(source, result.checks(), "");
                            return 1;
                        })))
                .then(Commands.literal("screen")
                        .then(Commands.literal("action")
                                .then(Commands.argument("action", ActionArgument.action())
                                        .executes(context -> {
                                            IAction action = ActionArgument.getAction(context, "action");
                                            return openActionScreen(context.getSource(), action);
                                        })
                                )
                                .executes(context -> {
                                    List<IAction> actions = ActionHolderManager.getInstance().getActions();
                                    if (actions.isEmpty()) {
                                        context.getSource().sendFailure(Component.literal("No actions found"));
                                        return 1;
                                    } else {
                                        return openActionScreen(context.getSource(), actions.getFirst());
                                    }
                                }))
                        .then(Commands.literal("holders")
                                .executes(context -> {
                                    if (context.getSource().getPlayer() instanceof ArcServerPlayer arcServerPlayer) {
                                        List<IActionHolder> actionHolders = arcServerPlayer.arc$getActionHolders();
                                        if (actionHolders.isEmpty()) {
                                            context.getSource().sendFailure(Component.literal("No action holders found"));
                                            return 1;
                                        } else {
                                            return openActionHoldersScreen(context.getSource(), actionHolders);
                                        }
                                    }
                                    return 0;
                                })
                        )
                )
        );
    }

    private static void explain(CommandSourceStack source, List<ConditionEvaluator.Check> checks, String indent) {
        for (var check : checks) {
            source.sendSuccess(() -> Component.literal(indent).append(check.explanation()), false);
            explain(source, check.children(), indent + "  ");
        }
    }

    private static int openActionScreen(CommandSourceStack source, IAction action) {
        if (action == null) {
            source.sendFailure(Component.literal("Unknown action"));
            return 0;
        }
        if (source.getPlayer() != null) {
            Knot.NETWORKING.sendToPlayer(source.getPlayer(), new ClientboundActionScreenPacket(action));
        }
        return 1;
    }

    private static int openActionHoldersScreen(CommandSourceStack source, List<IActionHolder> actionHolders) {
        if (source.getPlayer() != null) {
            Knot.NETWORKING.sendToPlayer(source.getPlayer(), new ClientboundActionHoldersScreenPacket(actionHolders));
        }
        return 1;
    }
}
