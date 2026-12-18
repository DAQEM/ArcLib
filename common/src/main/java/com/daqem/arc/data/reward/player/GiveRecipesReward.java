package com.daqem.arc.data.reward.player;

import com.daqem.arc.api.action.result.ActionResult;
import com.daqem.arc.api.reward.AbstractReward;
import com.daqem.arc.api.reward.IRewardSerializer;
import com.daqem.arc.api.reward.IRewardType;
import com.daqem.arc.data.ActionData;
import com.daqem.knot.api.codec.ByteBufCodecs;
import com.daqem.knot.api.codec.KnotStreamCodecs;
import com.google.gson.JsonObject;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.crafting.Recipe;

import java.util.Collection;
import java.util.List;

public class GiveRecipesReward extends AbstractReward {

    private final List<ResourceLocation> recipes;

    public GiveRecipesReward(double chance, int priority, List<ResourceLocation> recipes) {
        super(chance, priority);
        this.recipes = recipes;
    }

    @Override
    public ActionResult apply(ActionData actionData) {
        if (actionData.getPlayer().arc$getPlayer() instanceof ServerPlayer player) {
            Collection<Recipe<?>> recipesToUnlock = player.level().getServer().getRecipeManager().getRecipes().stream()
                    .filter(recipe -> this.recipes.contains(recipe.getId()))
                    .toList();
            player.awardRecipes(recipesToUnlock);
        }
        return new ActionResult();
    }

    @Override
    public IRewardType<?> getType() {
        return IRewardType.GIVE_RECIPES;
    }

    public static class Serializer implements IRewardSerializer<GiveRecipesReward> {

        @Override
        public GiveRecipesReward fromJson(JsonObject jsonObject, double chance, int priority) {
            return new GiveRecipesReward(
                    chance,
                    priority,
                    getIdentifiers(jsonObject, "recipes")
            );
        }

        @Override
        public GiveRecipesReward fromNetwork(FriendlyByteBuf friendlyByteBuf, double chance, int priority) {
            return new GiveRecipesReward(chance, priority, KnotStreamCodecs.RESOURCE_LOCATION.apply(ByteBufCodecs.list()).decode(friendlyByteBuf));
        }

        @Override
        public void toNetwork(FriendlyByteBuf friendlyByteBuf, GiveRecipesReward type) {
            IRewardSerializer.super.toNetwork(friendlyByteBuf, type);
            KnotStreamCodecs.RESOURCE_LOCATION.apply(ByteBufCodecs.list()).encode(friendlyByteBuf, type.recipes);
        }
    }
}
