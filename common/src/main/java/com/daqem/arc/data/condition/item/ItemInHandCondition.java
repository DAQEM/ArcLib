package com.daqem.arc.data.condition.item;

import com.daqem.arc.api.definition.ArcFields;
import com.daqem.arc.api.definition.ArcField.Type;
import com.daqem.arc.Arc;
import com.daqem.arc.api.ComponentMatchType;
import com.daqem.arc.api.condition.AbstractCondition;
import com.daqem.arc.api.condition.IConditionSerializer;
import com.daqem.arc.api.condition.IConditionType;
import com.daqem.arc.data.ActionData;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class ItemInHandCondition extends AbstractCondition {

    @Nullable
    private final ItemStackTemplate itemStackTemplate;
    private ItemStack cachedItemStack;
    @Nullable
    private final InteractionHand hand;
    /** Item IDs, stack templates and tags. Null for the legacy single-item form. */
    @Nullable
    private final ItemsCondition alternatives;

    public ItemInHandCondition(boolean inverted, ItemStackTemplate itemStackTemplate, @Nullable InteractionHand hand) {
        super(inverted);
        this.itemStackTemplate = itemStackTemplate;
        this.cachedItemStack = null;
        this.hand = hand;
        this.alternatives = null;
    }

    public ItemInHandCondition(boolean inverted, ItemsCondition alternatives, @Nullable InteractionHand hand) {
        super(inverted);
        if (alternatives.getItems().isEmpty() && alternatives.getItemTags().isEmpty()) {
            throw new JsonParseException("Expected at least one item or tag");
        }
        this.itemStackTemplate = null;
        this.hand = hand;
        this.alternatives = alternatives;
    }

    @Override
    public Component getDescription() {
        Component items = alternatives == null ? getItemStack().getHoverName() : alternatives.alternativesText();
        return getDescription(items, hand == null ? Arc.API.translatable("hand.any") : Arc.API.translatable("hand." + hand.name().toLowerCase()));
    }

    @Override
    public ItemStack getIcon() {
        return alternatives == null ? getItemStack().copy() : alternatives.getIcon();
    }

    @Override
    public List<ItemStack> getIcons(RegistryAccess registries) {
        return alternatives == null ? super.getIcons(registries) : alternatives.getIcons(registries);
    }

    @Override
    public boolean isMet(ActionData actionData) {
        Player player = actionData.getPlayer().arc$getPlayer();
        if (hand == null) {
            // Check both hands when no specific hand is defined
            return matches(player.getMainHandItem()) || matches(player.getOffhandItem());
        }
        // Check only the specified hand
        return matches(player.getItemInHand(hand));
    }

    public boolean matches(ItemStack stack) {
        if (alternatives != null) return alternatives.matches(stack, false);
        Item targetItem = getItemStack().getItem();
        return stack.getItem() == targetItem;
    }

    @Override
    public IConditionType<?> getType() {
        return IConditionType.ITEM_IN_HAND;
    }

    public ItemStack getItemStack() {
        if (alternatives != null) {
            return alternatives.getItems().isEmpty() ? ItemStack.EMPTY : alternatives.getItems().getFirst().getItemStack();
        }
        if (cachedItemStack != null) {
            return cachedItemStack;
        }
        this.cachedItemStack = itemStackTemplate.create();
        return cachedItemStack;
    }

    /** Null when the condition lists alternatives. */
    @Nullable
    public ItemStackTemplate getItemStackTemplate() {
        return itemStackTemplate;
    }

    /** Null for the single-item form. */
    @Nullable
    public ItemsCondition getAlternatives() {
        return alternatives;
    }

    @Nullable
    public InteractionHand getHand() {
        return hand;
    }

    public static class Serializer implements IConditionSerializer<ItemInHandCondition> {

        @Override
        public void define(ArcFields<ItemInHandCondition> fields) {
            fields.field("item", Type.ITEM, v -> v.itemStackTemplate).picker("item", true).optional();
            fields.field("items", Type.ITEM, v -> v.alternatives == null ? null
                    : ArcFields.tagged(v.alternatives.getItems(), v.alternatives.getItemTags())).list().picker("item", true).optional();
            fields.field("check_components", Type.ENUM, v -> v.alternatives == null ? null : v.alternatives.getComponentMatchType())
                    .choices(ComponentMatchType.class).optional(ComponentMatchType.NONE);
            fields.field("hand", Type.ENUM, v -> v.hand).choices(InteractionHand.class).optional();
        }

        @Override
        public ItemInHandCondition fromJson(Identifier location, JsonObject jsonObject, boolean inverted) {
            InteractionHand hand = getOptionalHand(jsonObject, "hand");
            if (jsonObject.has("items") || (jsonObject.has("item") && jsonObject.get("item").isJsonPrimitive()
                    && jsonObject.get("item").getAsString().startsWith("#"))) {
                if (jsonObject.has("item") && jsonObject.has("items")) throw new JsonParseException("Use item or items");
                if (!jsonObject.has("items")) {
                    jsonObject = jsonObject.deepCopy();
                    JsonArray entries = new JsonArray();
                    entries.add(jsonObject.remove("item"));
                    jsonObject.add("items", entries);
                }
                return new ItemInHandCondition(inverted, new ItemsCondition.Serializer().fromJson(location, jsonObject, false), hand);
            }
            return new ItemInHandCondition(inverted, getItemStackTemplate(jsonObject, "item"), hand);
        }

        @Override
        public ItemInHandCondition fromNetwork(Identifier location, RegistryFriendlyByteBuf friendlyByteBuf, boolean inverted) {
            // The legacy payload starts with a nonnegative item registry id (VarInt).
            int start = friendlyByteBuf.readerIndex();
            ItemsCondition alternatives = null;
            ItemStackTemplate itemStackTemplate = null;
            if (friendlyByteBuf.readVarInt() == -1) {
                alternatives = new ItemsCondition.Serializer().fromNetwork(location, friendlyByteBuf);
            } else {
                friendlyByteBuf.readerIndex(start);
                itemStackTemplate = ItemStackTemplate.STREAM_CODEC.decode(friendlyByteBuf);
            }
            InteractionHand hand = friendlyByteBuf.readBoolean() ? friendlyByteBuf.readEnum(InteractionHand.class) : null;
            return alternatives == null ? new ItemInHandCondition(inverted, itemStackTemplate, hand)
                    : new ItemInHandCondition(inverted, alternatives, hand);
        }

        @Override
        public void toNetwork(RegistryFriendlyByteBuf friendlyByteBuf, ItemInHandCondition type) {
            IConditionSerializer.super.toNetwork(friendlyByteBuf, type);
            if (type.alternatives != null) {
                friendlyByteBuf.writeVarInt(-1);
                new ItemsCondition.Serializer().toNetwork(friendlyByteBuf, type.alternatives);
            } else {
                ItemStackTemplate.STREAM_CODEC.encode(friendlyByteBuf, type.itemStackTemplate);
            }
            friendlyByteBuf.writeBoolean(type.hand != null);
            if (type.hand != null) {
                friendlyByteBuf.writeEnum(type.hand);
            }
        }
    }
}
