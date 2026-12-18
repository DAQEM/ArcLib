package com.daqem.arc.mixin;

import com.daqem.arc.api.IArcIngredient;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.Arrays;
import java.util.List;

@Mixin(Ingredient.class)
public abstract class MixinIngredient implements IArcIngredient {

    @Shadow public abstract ItemStack[] getItems();

    @Override
    public List<Item> arc$getItems() {
        // The item stacks of an ingredient are resolved on the first call to getItems
        return Arrays.stream(this.getItems()).map(ItemStack::getItem).toList();
    }
}
