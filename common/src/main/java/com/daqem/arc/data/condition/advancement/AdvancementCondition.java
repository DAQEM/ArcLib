package com.daqem.arc.data.condition.advancement;

import com.daqem.arc.api.action.data.IActionDataType;
import com.daqem.arc.api.condition.AbstractCondition;
import com.daqem.arc.api.condition.ICondition;
import com.daqem.arc.api.condition.IConditionSerializer;
import com.daqem.arc.api.condition.IConditionType;
import com.daqem.arc.data.ActionData;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.serialization.JsonOps;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

public class AdvancementCondition extends AbstractCondition {

    @Nullable
    private final ResourceLocation id;
    @Nullable
    private final ResourceLocation parentId;
    @Nullable
    private final AdvancementType type;

    public AdvancementCondition(boolean inverted, @Nullable ResourceLocation id, @Nullable ResourceLocation parentId, @Nullable AdvancementType type) {
        super(inverted);
        this.id = id;
        this.parentId = parentId;
        this.type = type;
    }

    @Override
    public IConditionType<? extends ICondition> getType() {
        return IConditionType.ADVANCEMENT;
    }

    @SuppressWarnings("RedundantIfStatement")
    @Override
    public boolean isMet(ActionData actionData) {
        AdvancementHolder advancementHolder = actionData.getData(IActionDataType.ADVANCEMENT);
        if (advancementHolder != null) {
            if (id != null && !advancementHolder.id().equals(id)) {
                return false;
            }
            Advancement advancement = advancementHolder.value();
            if (parentId != null && advancement.parent().isPresent() && !advancement.parent().get().equals(parentId)) {
                return false;
            }
            // Advancements without a display, such as recipe unlocks, have no type
            if (type != null && advancement.display().map(DisplayInfo::getType).orElse(null) != type) {
                return false;
            }
            return true;
        }
        return false;
    }

    public static class Serializer implements IConditionSerializer<AdvancementCondition> {

        private static @Nullable AdvancementType getOptionalAdvancementType(JsonObject jsonObject, String key) {
            if (!jsonObject.has(key) || jsonObject.get(key).isJsonNull()) {
                return null;
            }
            return AdvancementType.CODEC.parse(JsonOps.INSTANCE, jsonObject.get(key)).result()
                    .orElseThrow(() -> new JsonParseException("Expected '" + jsonObject.get(key) + "' to be an advancement type, but it was invalid. Options are: task, challenge, goal."));
        }

        @Override
        public AdvancementCondition fromJson(ResourceLocation location, JsonObject jsonObject, boolean inverted) {
            return new AdvancementCondition(
                    inverted,
                    getOptionalIdentifier(jsonObject, "id"),
                    getOptionalIdentifier(jsonObject, "parent_id"),
                    getOptionalAdvancementType(jsonObject, "advancement_type")
            );
        }

        @Override
        public AdvancementCondition fromNetwork(ResourceLocation location, RegistryFriendlyByteBuf friendlyByteBuf, boolean inverted) {
            return new AdvancementCondition(
                    inverted,
                    friendlyByteBuf.readNullable(FriendlyByteBuf::readResourceLocation),
                    friendlyByteBuf.readNullable(FriendlyByteBuf::readResourceLocation),
                    friendlyByteBuf.readNullable(buf -> buf.readEnum(AdvancementType.class))
            );
        }

        @Override
        public void toNetwork(RegistryFriendlyByteBuf friendlyByteBuf, AdvancementCondition type) {
            IConditionSerializer.super.toNetwork(friendlyByteBuf, type);
            friendlyByteBuf.writeNullable(type.id, FriendlyByteBuf::writeResourceLocation);
            friendlyByteBuf.writeNullable(type.parentId, FriendlyByteBuf::writeResourceLocation);
            friendlyByteBuf.writeNullable(type.type, FriendlyByteBuf::writeEnum);
        }
    }
}
