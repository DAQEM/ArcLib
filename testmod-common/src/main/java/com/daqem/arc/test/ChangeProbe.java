package com.daqem.arc.test;

import com.daqem.arc.api.action.IActionType;
import com.daqem.arc.api.action.result.ActionResult;
import com.daqem.arc.api.definition.*;
import com.daqem.arc.api.reward.AbstractReward;
import com.daqem.arc.api.reward.IRewardType;
import com.daqem.arc.data.ActionData;
import com.daqem.arc.data.ActionHolderManager;
import com.daqem.arc.data.ActionManager;
import com.daqem.knot.events.common.entity.player.PlayerChanges;
import com.google.gson.JsonObject;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biomes;

import java.util.*;

import static com.daqem.arc.api.action.data.IActionDataType.*;

/** Example third-party reward. Each change action sets one bit after checking its event payload. */
final class ChangeProbe extends AbstractReward {
    static final IRewardType<ChangeProbe> TYPE = IRewardType.register(TestMod.getId("probe"), new Serializer());
    private static final List<IActionType<?>> EVENTS = List.of(IActionType.INVENTORY_CHANGED, IActionType.STAT_CHANGED,
            IActionType.XP_CHANGED, IActionType.ENTER_BIOME, IActionType.ENTER_STRUCTURE);
    private static int observed;
    private final int bit;

    ChangeProbe(double chance, int priority, int bit) {
        super(chance, priority);
        this.bit = bit;
    }

    @Override public IRewardType<?> getType() { return TYPE; }

    @Override public Component getName() { return TestMod.translatable("reward.probe"); }
    @Override public Component getDescription() { return TestMod.translatable("reward.description.probe"); }

    @Override public ActionResult apply(ActionData data) {
        boolean valid = switch (bit) {
            case 0 -> !data.getData(CHANGED_SLOTS).isEmpty();
            case 1 -> data.getData(STAT).equals(Stats.CUSTOM.get(Stats.JUMP))
                    && data.getData(STAT_AFTER) > data.getData(STAT_BEFORE);
            case 2 -> !data.getData(XP_BEFORE).equals(data.getData(XP_AFTER));
            case 3 -> data.getData(BIOME).equals(Biomes.DESERT);
            case 4 -> data.getData(ENTERED_STRUCTURES).size() == 1;
            default -> false;
        };
        if (valid && data.getActionType() == EVENTS.get(bit)) observed |= 1 << bit;
        return new ActionResult();
    }

    static final class Serializer implements FieldSerializer.Reward<ChangeProbe> {
        @Override public void define(ArcFields<ChangeProbe> fields) {
            fields.field("bit", ArcField.Type.INTEGER, probe -> probe.bit).range(0, 4)
                    .keys("arc_test.bit", "arc_test.bit.description");
        }

        @Override public ChangeProbe fromJson(JsonObject json, double chance, int priority) {
            return new ChangeProbe(chance, priority, GsonHelper.getAsInt(json, "bit"));
        }
    }

    static void start(ServerPlayer player) {
        observed = 0;
        var manager = ActionHolderManager.getInstance();
        for (int i = 0; i < EVENTS.size(); i++) {
            var json = GsonHelper.parse("""
                    {"type":"%s","holder":{"type":"arc:player","id":"arc:player"},
                     "rewards":[{"type":"arc_test:probe","bit":%d}]}
                    """.formatted(EVENTS.get(i).getIdentifier(), i));
            manager.registerDynamic(ActionManager.fromJson(TestMod.getId("probe_" + i), json));
        }
        player.getInventory().setItem(0, new ItemStack(Items.STICK, 3));
        player.giveExperiencePoints(1);
        player.awardStat(Stats.JUMP);
        var dim = player.level().dimension();
        var pos = player.blockPosition();
        var empty = new PlayerChanges.Location(dim, pos, Biomes.PLAINS, Set.of());
        var inside = new PlayerChanges.Location(dim, pos, Biomes.PLAINS,
                Set.of(ResourceKey.create(Registries.STRUCTURE, Identifier.parse("minecraft:stronghold"))));
        PlayerChanges.STRUCTURE_CHANGED.invoker().changed(player, inside, empty);
        ArcChecks.check((observed & 16) == 0, "structure exit triggered entry");
        PlayerChanges.STRUCTURE_CHANGED.invoker().changed(player, empty, inside);
    }

    static int finish() {
        var manager = ActionHolderManager.getInstance();
        for (int i = 0; i < EVENTS.size(); i++) {
            if (!manager.removeDynamic(TestMod.getId("probe_" + i))) return -1;
        }
        return observed;
    }
}
