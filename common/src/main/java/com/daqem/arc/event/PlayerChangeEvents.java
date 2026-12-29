package com.daqem.arc.event;

import com.daqem.arc.api.action.IActionType;
import com.daqem.arc.api.action.data.ActionDataBuilder;
import com.daqem.arc.api.player.ArcPlayer;
import com.daqem.knot.events.common.entity.player.PlayerChanges;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashSet;
import java.util.Set;

import static com.daqem.arc.api.action.data.IActionDataType.*;

public final class PlayerChangeEvents {
    private PlayerChangeEvents() {}

    private static ActionDataBuilder event(ServerPlayer player, IActionType<?> type) {
        return new ActionDataBuilder((ArcPlayer) player, type)
                .withData(WORLD, player.level()).withData(BLOCK_POSITION, player.blockPosition());
    }

    public static void registerEvents() {
        PlayerChanges.INVENTORY_CHANGED.register((player, slots) ->
                event(player, IActionType.INVENTORY_CHANGED).withData(CHANGED_SLOTS, slots).build().sendToAction());
        PlayerChanges.STAT_CHANGED.register((player, stat, before, after) -> {
            // Vanilla increments several statistics every tick, including for idle players.
            var arcPlayer = (ArcPlayer) player;
            if (arcPlayer.arc$actionIndex().actions(arcPlayer, IActionType.STAT_CHANGED).isEmpty()) return;
            event(player, IActionType.STAT_CHANGED).withData(STAT, stat)
                    .withData(STAT_BEFORE, before).withData(STAT_AFTER, after).build().sendToAction();
        });
        PlayerChanges.XP_CHANGED.register((player, before, after) ->
                event(player, IActionType.XP_CHANGED).withData(XP_BEFORE, before).withData(XP_AFTER, after)
                        .withData(XP_LEVEL, after.level()).withData(XP_TOTAL, after.total()).build().sendToAction());
        PlayerChanges.BIOME_CHANGED.register((player, before, after) ->
                event(player, IActionType.ENTER_BIOME).withData(BIOME, after.biome()).build().sendToAction());
        PlayerChanges.STRUCTURE_CHANGED.register((player, before, after) -> {
            var entered = new HashSet<>(after.structures());
            if (before.dimension().equals(after.dimension())) entered.removeAll(before.structures());
            if (!entered.isEmpty()) event(player, IActionType.ENTER_STRUCTURE)
                    .withData(ENTERED_STRUCTURES, Set.copyOf(entered)).build().sendToAction();
        });
    }
}
