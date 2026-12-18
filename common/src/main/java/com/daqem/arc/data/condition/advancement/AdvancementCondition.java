package com.daqem.arc.data.condition.advancement;

import com.daqem.arc.api.action.data.IActionDataType;
import com.daqem.arc.api.condition.AbstractCondition;
import com.daqem.arc.api.condition.ICondition;
import com.daqem.arc.api.condition.IConditionSerializer;
import com.daqem.arc.api.condition.IConditionType;
import com.daqem.arc.data.ActionData;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.FrameType;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

public class AdvancementCondition extends AbstractCondition {

    @Nullable
    private final ResourceLocation id;
    @Nullable
    private final ResourceLocation parentId;
    @Nullable
    private final FrameType type;

    public AdvancementCondition(boolean inverted, @Nullable ResourceLocation id, @Nullable ResourceLocation parentId, @Nullable FrameType type) {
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
        Advancement advancement = actionData.getData(IActionDataType.ADVANCEMENT);
        if (advancement != null) {
            if (id != null && !advancement.getId().equals(id)) {
                return false;
            }
            if (parentId != null && advancement.getParent() != null && !advancement.getParent().getId().equals(parentId)) {
                return false;
            }
            // Advancements without a display, such as recipe unlocks, have no type
            if (type != null && (advancement.getDisplay() == null || advancement.getDisplay().getFrame() != type)) {
                return false;
            }
            return true;
        }
        return false;
    }

    public static class Serializer implements IConditionSerializer<AdvancementCondition> {

        private static @Nullable FrameType getOptionalAdvancementType(JsonObject jsonObject, String key) {
            if (!jsonObject.has(key) || jsonObject.get(key).isJsonNull()) {
                return null;
            }
            String name = GsonHelper.getAsString(jsonObject, key);
            return Arrays.stream(FrameType.values())
                    .filter(type -> type.getName().equals(name))
                    .findFirst()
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
        public AdvancementCondition fromNetwork(ResourceLocation location, FriendlyByteBuf friendlyByteBuf, boolean inverted) {
            return new AdvancementCondition(
                    inverted,
                    friendlyByteBuf.readNullable(FriendlyByteBuf::readResourceLocation),
                    friendlyByteBuf.readNullable(FriendlyByteBuf::readResourceLocation),
                    friendlyByteBuf.readNullable(buf -> buf.readEnum(FrameType.class))
            );
        }

        @Override
        public void toNetwork(FriendlyByteBuf friendlyByteBuf, AdvancementCondition type) {
            IConditionSerializer.super.toNetwork(friendlyByteBuf, type);
            friendlyByteBuf.writeNullable(type.id, FriendlyByteBuf::writeResourceLocation);
            friendlyByteBuf.writeNullable(type.parentId, FriendlyByteBuf::writeResourceLocation);
            friendlyByteBuf.writeNullable(type.type, FriendlyByteBuf::writeEnum);
        }
    }
}
