package com.daqem.arc.data.reward.effect;

import com.daqem.arc.api.action.data.IActionDataType;
import com.daqem.arc.api.action.result.ActionResult;
import com.daqem.arc.api.player.ArcPlayer;
import com.daqem.arc.api.player.ArcServerPlayer;
import com.daqem.arc.api.reward.AbstractReward;
import com.daqem.arc.api.reward.IRewardSerializer;
import com.daqem.arc.api.reward.IRewardType;
import com.daqem.arc.data.ActionData;
import com.daqem.arc.data.codec.MobEffectInstanceCodecs;
import com.daqem.arc.mixin.MobEffectInstanceAccessor;
import com.google.gson.JsonObject;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;

public class EffectReward extends AbstractReward {

    private final MobEffectInstance effectInstance;

    public EffectReward(double chance, int priority, MobEffectInstance effectInstance) {
        super(chance, priority);
        this.effectInstance = effectInstance;
    }

    @Override
    public Component getDescription() {
        return getDescription(effectInstance.getEffect().getDisplayName(), MobEffectUtil.formatDuration(effectInstance, 1.0F), effectInstance.getAmplifier() + 1);
    }

    @Override
    public ActionResult apply(ActionData actionData) {
        ArcPlayer player = actionData.getPlayer();
        player.arc$getPlayer().addEffect(new MobEffectInstance(effectInstance));
        MobEffectInstance effect = actionData.getData(IActionDataType.MOB_EFFECT_INSTANCE);
        if (player instanceof ArcServerPlayer serverPlayer) {
            if (effect != null && effect.getEffect().equals(effectInstance.getEffect())) {
                ((MobEffectInstanceAccessor) effect).arc$setDuration(Math.max(effect.getDuration(), effectInstance.getDuration()));
                ((MobEffectInstanceAccessor) effect).arc$setAmplifier(Math.max(effect.getAmplifier(), effectInstance.getAmplifier()));
                ((MobEffectInstanceAccessor) effect).arc$setVisible(effectInstance.isVisible());
                ((MobEffectInstanceAccessor) effect).arc$setAmbient(effectInstance.isAmbient());
                ((MobEffectInstanceAccessor) effect).arc$setShowIcon(effectInstance.showIcon());
            } else {
                serverPlayer.arc$getPlayer().addEffect(new MobEffectInstance(effectInstance));
            }
        }
        return new ActionResult();
    }

    @Override
    public IRewardType<?> getType() {
        return IRewardType.EFFECT;
    }

    public MobEffect getEffect() {
        return effectInstance.getEffect();
    }

    public int getDuration() {
        return effectInstance.getDuration();
    }

    public int getAmplifier() {
        return effectInstance.getAmplifier();
    }

    public static class Serializer implements IRewardSerializer<EffectReward> {

        @Override
        public EffectReward fromJson(JsonObject jsonObject, double chance, int priority) {
            MobEffectInstance mobEffectInstance = getMobEffectInstance(jsonObject, "effect");
            return new EffectReward(
                    chance,
                    priority,
                    mobEffectInstance
            );
        }

        @Override
        public EffectReward fromNetwork(FriendlyByteBuf friendlyByteBuf, double chance, int priority) {
            return new EffectReward(
                    chance,
                    priority,
                    MobEffectInstanceCodecs.STREAM_CODEC.decode(friendlyByteBuf)
            );
        }

        @Override
        public void toNetwork(FriendlyByteBuf friendlyByteBuf, EffectReward type) {
            IRewardSerializer.super.toNetwork(friendlyByteBuf, type);
            MobEffectInstanceCodecs.STREAM_CODEC.encode(friendlyByteBuf, type.effectInstance);
        }
    }
}
