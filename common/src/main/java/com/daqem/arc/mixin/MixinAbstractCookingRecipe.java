package com.daqem.arc.mixin;

import com.daqem.arc.api.IArcAbstractCookingRecipe;
import com.daqem.arc.api.IArcIngredient;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(AbstractCookingRecipe.class)
public abstract class MixinAbstractCookingRecipe implements IArcAbstractCookingRecipe {

    @Shadow @Final protected Ingredient ingredient;
    @Shadow @Final protected ItemStack result;

    @Override
    public ItemStack arc$getResult() {
        return this.result.copy();
    }

    @Override
    public IArcIngredient arc$getIngredient() {
        if ((Object) this.ingredient instanceof IArcIngredient arcIngredient) {
            return arcIngredient;
        }
        return null;
    }
}
