package com.daqem.arc.model;

import com.daqem.arc.api.ComponentMatchType;
import com.mojang.serialization.Codec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class ArcItemStack {

    private final ItemStack itemStack;

    /**
     * Accepts an item stack object, or only the id of an item.
     */
    public static final Codec<ArcItemStack> CODEC = Codec.withAlternative(ItemStack.CODEC, ItemStack.SIMPLE_ITEM_CODEC).xmap(ArcItemStack::new, ArcItemStack::getItemStack);

    public static final StreamCodec<RegistryFriendlyByteBuf, ArcItemStack> STREAM_CODEC = ItemStack.STREAM_CODEC.map(ArcItemStack::new, ArcItemStack::getItemStack);

    public ArcItemStack(ItemStack itemStack) {
        if (itemStack.isEmpty()) {
            throw new IllegalArgumentException("Item must be non-empty");
        }
        this.itemStack = itemStack;
    }

    public ItemStack getItemStack() {
        return itemStack;
    }

    public Item getItem() {
        return getItemStack().getItem();
    }

    public Component getDisplayName() {
        return getItemStack().getHoverName();
    }

    public boolean matches(ItemStack other, ComponentMatchType matchType) {
        boolean sameItem = ItemStack.isSameItem(getItemStack(), other);
        boolean hasCount = getItemStack().getCount() > 1;
        boolean sameCount = other.getCount() == getItemStack().getCount();
        boolean passOnCount = !hasCount || sameCount;
        boolean passOnComponents = matchType.matches(getItemStack(), other);
        return sameItem && passOnCount && passOnComponents;
    }
}