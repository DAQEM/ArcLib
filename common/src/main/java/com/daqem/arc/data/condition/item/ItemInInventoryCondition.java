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
import com.google.gson.JsonArray;
import com.google.gson.JsonParseException;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;

public class ItemInInventoryCondition extends AbstractCondition {

    private final ItemStackTemplate itemStackTemplate;
    private final ComponentMatchType componentMatchType;
    private final boolean checkCount;
    private final INumberProvider count;
    private final ComparisonType comparisonType;
    private ItemStack cachedItemStack;
    private final ItemsCondition alternatives;

    public ItemInInventoryCondition(boolean inverted, ItemStackTemplate itemStackTemplate, ComponentMatchType componentMatchType, boolean checkCount, INumberProvider count, ComparisonType comparisonType) {
        super(inverted);
        this.itemStackTemplate = itemStackTemplate;
        this.componentMatchType = componentMatchType;
        this.checkCount = checkCount;
        this.count = count;
        this.comparisonType = comparisonType;
        this.alternatives = null;
    }

    public ItemInInventoryCondition(boolean inverted, ItemsCondition alternatives, boolean checkCount,
                                    INumberProvider count, ComparisonType comparisonType) {
        super(inverted);
        if (alternatives.getItems().isEmpty() && alternatives.getItemTags().isEmpty()) {
            throw new JsonParseException("Expected at least one item or tag");
        }
        this.alternatives = alternatives;
        this.itemStackTemplate = null;
        this.componentMatchType = alternatives.getComponentMatchType();
        this.checkCount = checkCount;
        this.count = count;
        this.comparisonType = comparisonType;
    }

    public List<?> entries() {
        return alternatives == null ? List.of(itemStackTemplate)
                : ArcFields.tagged(alternatives.getItems(), alternatives.getItemTags());
    }

    public boolean matches(ItemStack stack) {
        if (alternatives != null) return alternatives.matches(stack, false);
        return !stack.isEmpty() && ItemStack.isSameItem(stack, getItemStack())
                && componentMatchType.matches(getItemStack(), stack);
    }

    @Override
    public Component getDescription() {
        Component quantity = checkCount
                ? Component.literal(comparisonType.getSymbol() + " ").append(count.getDescription())
                : Component.literal("≥ 1");
        return getDescription(quantity, alternativesText());
    }

    public Component alternativesText() {
        return alternatives == null ? getItemStack().getHoverName() : alternatives.alternativesText();
    }

    @Override
    public List<ItemStack> getIcons(net.minecraft.core.RegistryAccess registries) {
        return alternatives == null ? super.getIcons(registries) : alternatives.getIcons(registries);
    }

    @Override
    public net.minecraft.world.item.ItemStack getIcon() {
        return alternatives == null ? getItemStack().copy() : alternatives.getIcon();
    }

    @Override
    public boolean isMet(ActionData actionData) {
        Player player = actionData.getPlayer().arc$getPlayer();

        int totalFound = 0;
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
            if (matches(stack)) totalFound += stack.getCount();
        }

        if (totalFound == 0) return false;

        return !checkCount || comparisonType.compare(totalFound, count.resolve(actionData));
    }

    @Override
    public IConditionType<?> getType() {
        return IConditionType.ITEM_IN_INVENTORY;
    }

    public ItemStack getItemStack() {
        if (alternatives != null) return alternatives.getItems().isEmpty() ? ItemStack.EMPTY : alternatives.getItems().getFirst().getItemStack();
        if (cachedItemStack != null) {
            return cachedItemStack;
        }
        this.cachedItemStack = itemStackTemplate.create();
        return cachedItemStack;
    }

    public ItemStackTemplate getItemStackTemplate() {
        return itemStackTemplate;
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

    public static class Serializer implements IConditionSerializer<ItemInInventoryCondition> {

        @Override
        public void define(ArcFields<ItemInInventoryCondition> fields) {
            fields.field("item", Type.ITEM, v -> v.itemStackTemplate).picker("item", true).optional();
            fields.field("items", Type.ITEM, v -> v.alternatives == null ? null : v.entries()).list().picker("item", true).optional();
            fields.field("check_components", Type.ENUM, v -> v.componentMatchType).choices(ComponentMatchType.class).optional(ComponentMatchType.NONE);
            fields.field("check_count", Type.BOOLEAN, v -> v.checkCount).derived("item.count > 1");
            fields.field("count", Type.NUMBER_PROVIDER, v -> v.count).derived("item.count");
            fields.field("comparison", Type.ENUM, v -> v.comparisonType).choices(ComparisonType.class).optional(ComparisonType.GREATER_THAN_OR_EQUAL);
        }

        @Override
        public ItemInInventoryCondition fromJson(Identifier location, JsonObject jsonObject, boolean inverted) {
            if (jsonObject.has("items") || (jsonObject.has("item") && jsonObject.get("item").isJsonPrimitive()
                    && jsonObject.get("item").getAsString().startsWith("#"))) {
                if (jsonObject.has("item") && jsonObject.has("items")) throw new JsonParseException("Use item or items");
                if (!jsonObject.has("items")) {
                    jsonObject = jsonObject.deepCopy();
                    JsonArray entries = new JsonArray();
                    entries.add(jsonObject.remove("item"));
                    jsonObject.add("items", entries);
                }
                var alternatives = new ItemsCondition.Serializer().fromJson(location, jsonObject, false);
                return new ItemInInventoryCondition(inverted, alternatives,
                        GsonHelper.getAsBoolean(jsonObject, "check_count", jsonObject.has("count")),
                        getNumberProvider(jsonObject, "count", new ConstantNumberProvider(1)),
                        getComparisonType(jsonObject, "comparison", ComparisonType.GREATER_THAN_OR_EQUAL));
            }
            ItemStackTemplate template = getItemStackTemplate(jsonObject, "item");
            int templateCount = template.count();

            return new ItemInInventoryCondition(
                    inverted,
                    template,
                    ComponentMatchType.fromJson(jsonObject, "check_components", ComponentMatchType.NONE),
                    GsonHelper.getAsBoolean(jsonObject, "check_count", templateCount > 1),
                    getNumberProvider(jsonObject, "count", new ConstantNumberProvider(templateCount)),
                    getComparisonType(jsonObject, "comparison", ComparisonType.GREATER_THAN_OR_EQUAL)
            );
        }

        @Override
        public ItemInInventoryCondition fromNetwork(Identifier location, RegistryFriendlyByteBuf buf, boolean inverted) {
            // The first legacy field is a nonnegative item registry id (VarInt).
            int start = buf.readerIndex();
            if (buf.readVarInt() == -1) {
                ItemsCondition alternatives = new ItemsCondition.Serializer().fromNetwork(location, buf);
                return new ItemInInventoryCondition(inverted, alternatives, buf.readBoolean(),
                        INumberProviderSerializer.fromNetworkStatic(buf), buf.readEnum(ComparisonType.class));
            }
            buf.readerIndex(start);
            return new ItemInInventoryCondition(
                    inverted,
                    ItemStackTemplate.STREAM_CODEC.decode(buf),
                    buf.readEnum(ComponentMatchType.class),
                    buf.readBoolean(),
                    INumberProviderSerializer.fromNetworkStatic(buf),
                    buf.readEnum(ComparisonType.class)
            );
        }

        @Override
        public void toNetwork(RegistryFriendlyByteBuf buf, ItemInInventoryCondition type) {
            IConditionSerializer.super.toNetwork(buf, type);
            if (type.alternatives != null) {
                buf.writeVarInt(-1);
                new ItemsCondition.Serializer().toNetwork(buf, type.alternatives);
            } else {
                ItemStackTemplate.STREAM_CODEC.encode(buf, type.itemStackTemplate);
                buf.writeEnum(type.componentMatchType);
            }
            buf.writeBoolean(type.checkCount);
            INumberProviderSerializer.toNetwork(type.count, buf);
            buf.writeEnum(type.comparisonType);
        }
    }
}