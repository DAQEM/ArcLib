package com.daqem.arc.data.condition.combat;

import com.daqem.arc.api.definition.ArcFields;
import com.daqem.arc.api.definition.ArcField.Type;
import com.daqem.arc.api.action.data.IActionDataType;
import com.daqem.arc.api.condition.AbstractCondition;
import com.daqem.arc.api.condition.IConditionSerializer;
import com.daqem.arc.api.condition.IConditionType;
import com.daqem.arc.data.ActionData;
import com.daqem.arc.data.RegistryOpsContext;
import com.google.gson.JsonObject;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.JsonOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import org.jetbrains.annotations.Nullable;

public class DamageSourceCondition extends AbstractCondition {

    private final String source;
    @Nullable
    private final EntityType<?> directEntityType;
    @Nullable
    private final EntityType<?> causingEntityType;

    public DamageSourceCondition(boolean inverted, String source, @Nullable EntityType<?> directEntityType, @Nullable EntityType<?> causingEntityType) {
        super(inverted);
        this.source = source;
        this.directEntityType = directEntityType;
        this.causingEntityType = causingEntityType;
    }

    @Override
    public Component getDescription() {
        return getDescription(source);
    }

    @Override
    public boolean isMet(ActionData actionData) {
        DamageSource damageSource = actionData.getData(IActionDataType.DAMAGE_SOURCE);
        if (damageSource != null) {
            if (!source.equals("any") && !damageSource.getMsgId().equals(source)) {
                return false;
            }
            if (directEntityType != null && (damageSource.getDirectEntity() == null || damageSource.getDirectEntity().getType() != directEntityType)) {
                return false;
            }
            if (causingEntityType != null && (damageSource.getEntity() == null || damageSource.getEntity().getType() != causingEntityType)) {
                return false;
            }
            return true;
        }
        return false;
    }

    @Override
    public IConditionType<?> getType() {
        return IConditionType.DAMAGE_SOURCE;
    }

    public String getSource() {
        return source;
    }

    @Nullable
    public EntityType<?> getDirectEntityType() {
        return directEntityType;
    }

    @Nullable
    public EntityType<?> getCausingEntityType() {
        return causingEntityType;
    }

    public static class Serializer implements IConditionSerializer<DamageSourceCondition> {

        @Override
        public void define(ArcFields<DamageSourceCondition> fields) {
            fields.field("source", Type.STRING, v -> v.source).optional("any");
            fields.field("direct_entity_type", Type.IDENTIFIER, v -> v.directEntityType).picker("entity_type", false).optional();
            fields.field("causing_entity_type", Type.IDENTIFIER, v -> v.causingEntityType).picker("entity_type", false).optional();
        }

        @Override
        public DamageSourceCondition fromJson(Identifier location, JsonObject jsonObject, boolean inverted) {
            return new DamageSourceCondition(
                    inverted,
                    GsonHelper.getAsString(jsonObject, "source", "any"),
                    EntityType.CODEC.decode(RegistryOpsContext.getOps(JsonOps.INSTANCE), jsonObject.get("direct_entity_type")).result().orElse(new Pair<>(null, null)).getFirst(),
                    EntityType.CODEC.decode(RegistryOpsContext.getOps(JsonOps.INSTANCE), jsonObject.get("causing_entity_type")).result().orElse(new Pair<>(null, null)).getFirst()
            );
        }

        @Override
        public DamageSourceCondition fromNetwork(Identifier location, RegistryFriendlyByteBuf friendlyByteBuf, boolean inverted) {
            return new DamageSourceCondition(
                    inverted,
                    friendlyByteBuf.readUtf(),
                    friendlyByteBuf.readBoolean() ? EntityType.STREAM_CODEC.decode(friendlyByteBuf) : null,
                    friendlyByteBuf.readBoolean() ? EntityType.STREAM_CODEC.decode(friendlyByteBuf) : null
            );
        }

        @Override
        public void toNetwork(RegistryFriendlyByteBuf friendlyByteBuf, DamageSourceCondition type) {
            IConditionSerializer.super.toNetwork(friendlyByteBuf, type);
            friendlyByteBuf.writeUtf(type.source);
            friendlyByteBuf.writeBoolean(type.directEntityType != null);
            if (type.directEntityType != null) {
                EntityType.STREAM_CODEC.encode(friendlyByteBuf, type.directEntityType);
            }
            friendlyByteBuf.writeBoolean(type.causingEntityType != null);
            if (type.causingEntityType != null) {
                EntityType.STREAM_CODEC.encode(friendlyByteBuf, type.causingEntityType);
            }
        }
    }
}
