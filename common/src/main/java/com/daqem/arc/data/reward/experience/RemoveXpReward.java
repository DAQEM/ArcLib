package com.daqem.arc.data.reward.experience;

import com.daqem.arc.api.action.result.ActionResult;
import com.daqem.arc.api.definition.*;
import com.daqem.arc.api.math.INumberProvider;
import com.daqem.arc.api.reward.AbstractReward;
import com.daqem.arc.api.reward.IRewardType;
import com.daqem.arc.data.ActionData;
import com.daqem.arc.data.math.ConstantNumberProvider;
import com.google.gson.JsonObject;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.GsonHelper;

public final class RemoveXpReward extends AbstractReward {
    private final INumberProvider amount;
    private final boolean levels;

    public RemoveXpReward(double chance, int priority, INumberProvider amount, boolean levels) {
        super(chance, priority);
        this.amount = amount;
        this.levels = levels;
    }

    @Override public IRewardType<?> getType() { return IRewardType.REMOVE_XP; }
    @Override public Component getDescription() {
        return getDescription(amount.getDescription(), Component.translatable(levels ? "arc.xp.levels" : "arc.xp.points"));
    }

    // totalExperience does not track level commands or enchanting. Sum vanilla level costs instead.
    public static long points(ServerPlayer player) {
        long level = player.experienceLevel;
        long base = level < 15 ? level * (level + 6)
                : level < 30 ? 315 + (level - 15) * (74 + 5 * (level - 16)) / 2
                : 1395 + (level - 30) * (224 + 9 * (level - 31)) / 2;
        return base + Math.round(player.experienceProgress * player.getXpNeededForNextLevel());
    }

    public boolean tryRemove(ActionData data) {
        if (data.isPreview() || !(data.getPlayer() instanceof ServerPlayer player)) return false;
        long required = Math.round(amount.resolve(data));
        if (required <= 0 || required > Integer.MAX_VALUE || required > (levels ? player.experienceLevel : points(player))) return false;
        if (levels) player.giveExperienceLevels(-(int) required);
        else player.giveExperiencePoints(-(int) required);
        return true;
    }

    @Override public ActionResult apply(ActionData data) {
        tryRemove(data);
        return new ActionResult();
    }

    public static final class Serializer implements FieldSerializer.Reward<RemoveXpReward> {
        @Override public void define(ArcFields<RemoveXpReward> fields) {
            fields.field("amount", ArcField.Type.NUMBER_PROVIDER, r -> r.amount).optional(1).range(1, Integer.MAX_VALUE);
            fields.field("levels", ArcField.Type.BOOLEAN, r -> r.levels).optional(false);
        }

        @Override public RemoveXpReward fromJson(JsonObject json, double chance, int priority) {
            return new RemoveXpReward(chance, priority, getNumberProvider(json, "amount", new ConstantNumberProvider(1)),
                    GsonHelper.getAsBoolean(json, "levels", false));
        }
    }
}
