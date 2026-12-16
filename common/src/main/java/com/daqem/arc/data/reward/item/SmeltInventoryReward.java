package com.daqem.arc.data.reward.item;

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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmeltingRecipe;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class SmeltInventoryReward extends AbstractReward {

    private final List<ResourceLocation> recipes;

    public SmeltInventoryReward(double chance, int priority, List<ResourceLocation> recipes) {
        super(chance, priority);
        this.recipes = recipes;
    }

    @Override
    public ActionResult apply(ActionData actionData) {
        if (actionData.getPlayer().arc$getPlayer() instanceof ServerPlayer player) {
            ServerLevel level = player.serverLevel();
            RecipeManager recipeManager = level.getRecipeManager();

            List<ItemStack> itemsToAdd = new ArrayList<>();
            List<Integer> slotsToClear = new ArrayList<>();

            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                ItemStack stack = player.getInventory().getItem(i);
                if (!stack.isEmpty()) {
                    Container container = new SimpleContainer(stack);
                    Optional<SmeltingRecipe> recipe = recipeManager.getRecipeFor(RecipeType.SMELTING, container, level);

                    if (recipe.isPresent()) {
                        if (!recipes.isEmpty() && !recipes.contains(recipe.get().getId())) {
                            continue;
                        }

                        ItemStack result = recipe.get().assemble(container, level.registryAccess());

                        if (!result.isEmpty()) {
                            ItemStack smeltedStack = result.copy();
                            smeltedStack.setCount(stack.getCount());
                            itemsToAdd.add(smeltedStack);
                            slotsToClear.add(i);
                        }
                    }
                }
            }

            for (int slot : slotsToClear) {
                player.getInventory().setItem(slot, ItemStack.EMPTY);
            }

            for (ItemStack stackToAdd : itemsToAdd) {
                player.getInventory().add(stackToAdd);
                if (!stackToAdd.isEmpty()) {
                    player.drop(stackToAdd, false);
                }
            }
        }
        return new ActionResult();
    }

    @Override
    public IRewardType<?> getType() {
        return IRewardType.SMELT_INVENTORY;
    }

    public static class Serializer implements IRewardSerializer<SmeltInventoryReward> {

        @Override
        public SmeltInventoryReward fromJson(JsonObject jsonObject, double chance, int priority) {
            return new SmeltInventoryReward(
                    chance,
                    priority,
                    getOptionalIdentifiers(jsonObject, "recipes")
            );
        }

        @Override
        public SmeltInventoryReward fromNetwork(FriendlyByteBuf friendlyByteBuf, double chance, int priority) {
            return new SmeltInventoryReward(
                    chance,
                    priority,
                    KnotStreamCodecs.RESOURCE_LOCATION.apply(ByteBufCodecs.list()).decode(friendlyByteBuf)
            );
        }

        @Override
        public void toNetwork(FriendlyByteBuf friendlyByteBuf, SmeltInventoryReward type) {
            IRewardSerializer.super.toNetwork(friendlyByteBuf, type);
            KnotStreamCodecs.RESOURCE_LOCATION.apply(ByteBufCodecs.list()).encode(friendlyByteBuf, type.recipes);
        }
    }
}
