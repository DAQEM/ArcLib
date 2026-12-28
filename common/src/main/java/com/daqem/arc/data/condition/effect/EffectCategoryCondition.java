package com.daqem.arc.data.condition.effect;

import com.daqem.arc.api.definition.ArcFields;
import com.daqem.arc.api.definition.ArcField.Type;
import com.daqem.arc.api.action.data.IActionDataType;
import com.daqem.arc.api.condition.AbstractCondition;
import com.daqem.arc.api.condition.IConditionSerializer;
import com.daqem.arc.api.condition.IConditionType;
import com.daqem.arc.data.ActionData;
import com.google.gson.JsonObject;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;

public class EffectCategoryCondition extends AbstractCondition {

    private final MobEffectCategory effectCategory;

    public EffectCategoryCondition(boolean inverted, MobEffectCategory effectCategory) {
        super(inverted);
        this.effectCategory = effectCategory;
    }

    @Override
    public Component getDescription() {
        return getDescription(effectCategory.name().toLowerCase());
    }

    @Override
    public boolean isMet(ActionData actionData) {
        MobEffectInstance effectInstance = actionData.getData(IActionDataType.MOB_EFFECT_INSTANCE);
        return effectInstance != null && effectInstance.getEffect().value().getCategory() == this.effectCategory;
    }

    @Override
    public IConditionType<?> getType() {
        return IConditionType.EFFECT_CATEGORY;
    }

    public MobEffectCategory getEffectCategory() {
        return effectCategory;
    }

    public static class Serializer implements IConditionSerializer<EffectCategoryCondition> {

        @Override
        public void define(ArcFields<EffectCategoryCondition> fields) {
            fields.field("category", Type.ENUM, v -> v.effectCategory).choices(MobEffectCategory.class);
        }

        @Override
        public EffectCategoryCondition fromJson(Identifier location, JsonObject jsonObject, boolean inverted) {
            return new EffectCategoryCondition(
                    inverted,
                    getMobEffectCategory(jsonObject, "category"));
        }

        @Override
        public EffectCategoryCondition fromNetwork(Identifier location, RegistryFriendlyByteBuf friendlyByteBuf, boolean inverted) {
            return new EffectCategoryCondition(
                    inverted,
                    friendlyByteBuf.readEnum(MobEffectCategory.class));
        }

        @Override
        public void toNetwork(RegistryFriendlyByteBuf friendlyByteBuf, EffectCategoryCondition type) {
            IConditionSerializer.super.toNetwork(friendlyByteBuf, type);
            friendlyByteBuf.writeEnum(type.effectCategory);
        }
    }
}
