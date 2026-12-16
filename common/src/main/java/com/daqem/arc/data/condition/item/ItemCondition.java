package com.daqem.arc.data.condition.item;

import com.daqem.arc.api.ComparisonType;
import com.daqem.arc.api.ComponentMatchType;
import com.daqem.arc.api.condition.AbstractCondition;
import com.daqem.arc.api.condition.IConditionSerializer;
import com.daqem.arc.api.condition.IConditionType;
import com.daqem.arc.api.math.INumberProvider;
import com.daqem.arc.api.math.INumberProviderSerializer;
import com.daqem.arc.data.ActionData;
import com.daqem.arc.data.math.ConstantNumberProvider;
import com.daqem.arc.model.target.ArcItemTarget;
import com.daqem.knot.api.codec.KnotStreamCodecs;
import com.google.gson.JsonObject;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;

public class ItemCondition extends AbstractCondition {

    private final ItemStack itemStack;
    private final ComponentMatchType componentMatchType;
    private final boolean checkCount;
    private final INumberProvider count;
    private final ComparisonType comparisonType;
    private final ArcItemTarget target;

    public ItemCondition(boolean inverted, ItemStack itemStack, ComponentMatchType componentMatchType, boolean checkCount, INumberProvider count, ComparisonType comparisonType, ArcItemTarget target) {
        super(inverted);
        this.itemStack = itemStack;
        this.componentMatchType = componentMatchType;
        this.checkCount = checkCount;
        this.count = count;
        this.comparisonType = comparisonType;
        this.target = target;
    }

    @Override
    public Component getDescription() {
        return getDescription(count.getDescription(), getItemStack().getHoverName());
    }

    @Override
    public boolean isMet(ActionData actionData) {
        ItemStack itemStack = target.getItemStack(actionData, actionData.getPlayer().arc$getPlayer());

        if (itemStack == null || itemStack.isEmpty()) {
            return false;
        }

        if (!ItemStack.isSameItem(getItemStack(), itemStack)) {
            return false;
        }

        if (!componentMatchType.matches(getItemStack(), itemStack)) {
            return false;
        }

        return !checkCount || comparisonType.compare(itemStack.getCount(), count.resolve(actionData));
    }

    @Override
    public IConditionType<?> getType() {
        return IConditionType.ITEM;
    }

    public ItemStack getItemStack() {
        return itemStack;
    }

    public ComparisonType getComparisonType() {
        return comparisonType;
    }

    public INumberProvider getCount() {
        return count;
    }

    public ComponentMatchType getComponentMatchType() {
        return componentMatchType;
    }

    public boolean shouldCheckCount() {
        return checkCount;
    }

    public ArcItemTarget getTarget() {
        return target;
    }

    public static class Serializer implements IConditionSerializer<ItemCondition> {
        @Override
        public ItemCondition fromJson(ResourceLocation location, JsonObject jsonObject, boolean inverted) {
            ItemStack itemStack = getItemStack(jsonObject, "item");
            int itemStackCount = itemStack.getCount();

            return new ItemCondition(
                    inverted,
                    itemStack,
                    ComponentMatchType.fromJson(jsonObject, "check_components", ComponentMatchType.EXACT),
                    GsonHelper.getAsBoolean(jsonObject, "check_count", itemStackCount > 1),
                    getNumberProvider(jsonObject, "count", new ConstantNumberProvider(itemStackCount)),
                    getComparisonType(jsonObject, "comparison", ComparisonType.EQUAL),
                    getItemTarget(jsonObject, "target", ArcItemTarget.ACTION)
            );
        }

        @Override
        public ItemCondition fromNetwork(ResourceLocation location, FriendlyByteBuf buf, boolean inverted) {
            return new ItemCondition(
                    inverted,
                    KnotStreamCodecs.ITEM_STACK.decode(buf),
                    buf.readEnum(ComponentMatchType.class),
                    buf.readBoolean(),
                    INumberProviderSerializer.fromNetworkStatic(buf),
                    buf.readEnum(ComparisonType.class),
                    buf.readEnum(ArcItemTarget.class)
            );
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, ItemCondition type) {
            IConditionSerializer.super.toNetwork(buf, type);
            KnotStreamCodecs.ITEM_STACK.encode(buf, type.itemStack);
            buf.writeEnum(type.componentMatchType);
            buf.writeBoolean(type.checkCount);
            INumberProviderSerializer.toNetwork(type.count, buf);
            buf.writeEnum(type.comparisonType);
            buf.writeEnum(type.target);
        }
    }
}