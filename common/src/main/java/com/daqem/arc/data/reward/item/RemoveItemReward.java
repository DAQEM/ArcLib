package com.daqem.arc.data.reward.item;

import com.daqem.arc.api.ComponentMatchType;
import com.daqem.arc.api.action.result.ActionResult;
import com.daqem.arc.api.definition.*;
import com.daqem.arc.api.math.INumberProvider;
import com.daqem.arc.api.reward.AbstractReward;
import com.daqem.arc.api.reward.IRewardType;
import com.daqem.arc.data.ActionData;
import com.daqem.arc.data.condition.item.ItemInInventoryCondition;
import com.daqem.arc.data.math.ConstantNumberProvider;
import com.google.gson.JsonObject;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import static com.daqem.arc.api.definition.ArcField.Type.*;

public final class RemoveItemReward extends AbstractReward {
    private final ItemInInventoryCondition filter;
    private final INumberProvider amount;

    public RemoveItemReward(double chance, int priority, ItemInInventoryCondition filter, INumberProvider amount) {
        super(chance, priority);
        this.filter = filter;
        this.amount = amount;
    }

    @Override public IRewardType<?> getType() { return IRewardType.REMOVE_ITEM; }
    @Override public Component getDescription() { return getDescription(amount.getDescription(), filter.alternativesText()); }

    /** Server thread. No partial submissions. */
    public boolean tryRemove(ActionData data) {
        if (data.isPreview() || !(data.getPlayer() instanceof ServerPlayer player)) return false;
        long required = Math.round(amount.resolve(data));
        if (required <= 0 || required > Integer.MAX_VALUE) return false;
        var inventory = player.getInventory();
        var stacks = inventory.getNonEquipmentItems();
        long available = 0;
        for (var stack : stacks) {
            if (filter.matches(stack)) available += stack.getCount();
            if (available >= required) break;
        }
        if (available < required) return false;
        for (int slot = 0; slot < stacks.size() && required > 0; slot++) {
            if (filter.matches(stacks.get(slot))) required -= inventory.removeItem(slot, (int) required).getCount();
        }
        inventory.setChanged();
        return true;
    }

    @Override public ActionResult apply(ActionData data) {
        tryRemove(data);
        return new ActionResult();
    }

    public static final class Serializer implements FieldSerializer.Reward<RemoveItemReward> {
        @Override public void define(ArcFields<RemoveItemReward> fields) {
            fields.field("item", ITEM, r -> r.filter.getItemStackTemplate()).picker("item", true).optional();
            fields.field("items", ITEM, r -> r.filter.getItemStackTemplate() == null ? r.filter.entries() : null)
                    .list().picker("item", true).optional();
            fields.field("check_components", ENUM, r -> r.filter.getComponentMatchType())
                    .choices(ComponentMatchType.class).optional(ComponentMatchType.NONE);
            fields.field("amount", NUMBER_PROVIDER, r -> r.amount).derived("item.count").range(1, Integer.MAX_VALUE);
        }

        @Override public RemoveItemReward fromJson(JsonObject json, double chance, int priority) {
            var filter = new ItemInInventoryCondition.Serializer().fromJson(IRewardType.REMOVE_ITEM.getIdentifier(), json, false);
            var template = filter.getItemStackTemplate();
            return new RemoveItemReward(chance, priority, filter,
                    getNumberProvider(json, "amount", new ConstantNumberProvider(template == null ? 1 : template.count())));
        }
    }
}
