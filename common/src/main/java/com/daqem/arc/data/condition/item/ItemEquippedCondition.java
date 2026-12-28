package com.daqem.arc.data.condition.item;

import com.daqem.arc.api.definition.ArcFields;
import com.daqem.arc.api.definition.ArcField.Type;
import com.daqem.arc.api.ComparisonType;
import com.daqem.arc.api.ComponentMatchType;
import com.daqem.arc.api.condition.AbstractCondition;
import com.daqem.arc.api.condition.IConditionSerializer;
import com.daqem.arc.api.condition.IConditionType;
import com.daqem.arc.api.math.INumberProvider;
import com.daqem.arc.api.math.INumberProviderSerializer;
import com.daqem.arc.data.ActionData;
import com.daqem.arc.data.math.ConstantNumberProvider;
import com.google.gson.JsonObject;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;

public class ItemEquippedCondition extends AbstractCondition {

    private final ItemStackTemplate itemStackTemplate;
    private final ComponentMatchType componentMatchType;
    private final boolean checkCount;
    private final INumberProvider count;
    private final ComparisonType comparisonType;
    private ItemStack cachedItemStack;

    public ItemEquippedCondition(boolean inverted, ItemStackTemplate itemStackTemplate, ComponentMatchType componentMatchType, boolean checkCount, INumberProvider count, ComparisonType comparisonType) {
        super(inverted);
        this.itemStackTemplate = itemStackTemplate;
        this.componentMatchType = componentMatchType;
        this.checkCount = checkCount;
        this.count = count;
        this.comparisonType = comparisonType;
        this.cachedItemStack = null;
    }

    @Override
    public Component getDescription() {
        return getDescription(count.getDescription(), getItemStack().getHoverName());
    }

    @Override
    public net.minecraft.world.item.ItemStack getIcon() {
        return getItemStack().copy();
    }

    @Override
    public boolean isMet(ActionData actionData) {
        Player player = actionData.getPlayer().arc$getPlayer();
        ItemStack targetStack = getItemStack();

        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.isArmor()) {
                ItemStack stack = player.getItemBySlot(slot);
                if (!stack.isEmpty() && matches(stack, targetStack, actionData)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean matches(ItemStack currentStack, ItemStack targetStack, ActionData actionData) {
        if (!ItemStack.isSameItem(currentStack, targetStack)) return false;

        if (!componentMatchType.matches(targetStack, currentStack)) return false;

        return !checkCount || comparisonType.compare(currentStack.getCount(), count.resolve(actionData));
    }

    @Override
    public IConditionType<?> getType() {
        return IConditionType.ITEM_EQUIPPED;
    }

    public ItemStack getItemStack() {
        if (cachedItemStack != null) {
            return cachedItemStack;
        }
        this.cachedItemStack = itemStackTemplate.create();
        return cachedItemStack;
    }

    public ComparisonType getComparisonType() {
        return comparisonType;
    }

    public ItemStackTemplate getItemStackTemplate() {
        return itemStackTemplate;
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

    public static class Serializer implements IConditionSerializer<ItemEquippedCondition> {

        @Override
        public void define(ArcFields<ItemEquippedCondition> fields) {
            fields.field("item", Type.ITEM, v -> v.itemStackTemplate).picker("item", false);
            fields.field("check_components", Type.ENUM, v -> v.componentMatchType).choices(ComponentMatchType.class).optional(ComponentMatchType.EXACT);
            fields.field("check_count", Type.BOOLEAN, v -> v.checkCount).derived("item.count > 1");
            fields.field("count", Type.NUMBER_PROVIDER, v -> v.count).derived("item.count");
            fields.field("comparison", Type.ENUM, v -> v.comparisonType).choices(ComparisonType.class).optional(ComparisonType.GREATER_THAN_OR_EQUAL);
        }

        @Override
        public ItemEquippedCondition fromJson(Identifier location, JsonObject jsonObject, boolean inverted) {
            ItemStackTemplate template = getItemStackTemplate(jsonObject, "item");
            int templateCount = template.count();

            return new ItemEquippedCondition(
                    inverted,
                    template,
                    ComponentMatchType.fromJson(jsonObject, "check_components", ComponentMatchType.EXACT),
                    GsonHelper.getAsBoolean(jsonObject, "check_count", templateCount > 1),
                    getNumberProvider(jsonObject, "count", new ConstantNumberProvider(templateCount)),
                    getComparisonType(jsonObject, "comparison", ComparisonType.GREATER_THAN_OR_EQUAL)
            );
        }

        @Override
        public ItemEquippedCondition fromNetwork(Identifier location, RegistryFriendlyByteBuf buf, boolean inverted) {
            return new ItemEquippedCondition(
                    inverted,
                    ItemStackTemplate.STREAM_CODEC.decode(buf),
                    buf.readEnum(ComponentMatchType.class),
                    buf.readBoolean(),
                    INumberProviderSerializer.fromNetworkStatic(buf),
                    buf.readEnum(ComparisonType.class)
            );
        }

        @Override
        public void toNetwork(RegistryFriendlyByteBuf buf, ItemEquippedCondition type) {
            IConditionSerializer.super.toNetwork(buf, type);
            ItemStackTemplate.STREAM_CODEC.encode(buf, type.itemStackTemplate);
            buf.writeEnum(type.componentMatchType);
            buf.writeBoolean(type.checkCount);
            INumberProviderSerializer.toNetwork(type.count, buf);
            buf.writeEnum(type.comparisonType);
        }
    }
}