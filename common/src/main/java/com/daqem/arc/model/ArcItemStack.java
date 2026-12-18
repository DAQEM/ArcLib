package com.daqem.arc.model;

import com.daqem.arc.api.ComponentMatchType;
import com.daqem.arc.data.codec.StrictOptionalField;
import com.daqem.knot.api.codec.KnotStreamCodecs;
import com.daqem.knot.api.codec.StreamCodec;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Optional;
import java.util.function.Function;

public class ArcItemStack {

    private final ItemStack itemStack;

    private static final Codec<Item> ITEM_CODEC = ExtraCodecs.validate(
            BuiltInRegistries.ITEM.byNameCodec(),
            item -> item == Items.AIR ? DataResult.error(() -> "Item must not be minecraft:air") : DataResult.success(item)
    );

    /**
     * Accepts an object, or a string in the format that commands use. Only a string can give a number a type, like the
     * {@code 5s} of an enchantment level.
     */
    private static final Codec<CompoundTag> TAG_CODEC = Codec.either(
            CompoundTag.CODEC,
            Codec.STRING.comapFlatMap(ArcItemStack::parseTag, CompoundTag::toString)
    ).xmap(either -> either.map(Function.identity(), Function.identity()), Either::right);

    private static final Codec<ItemStack> ITEM_STACK_CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    ITEM_CODEC.fieldOf("id").forGetter(ItemStack::getItem),
                    StrictOptionalField.of("count", ExtraCodecs.intRange(1, 99), 1).forGetter(ItemStack::getCount),
                    StrictOptionalField.of("tag", TAG_CODEC).forGetter(itemStack -> Optional.ofNullable(itemStack.getTag()))
            ).apply(instance, ArcItemStack::createItemStack)
    );

    /**
     * Accepts an item stack object, or only the id of an item.
     */
    public static final Codec<ArcItemStack> CODEC = Codec.either(ITEM_STACK_CODEC, ITEM_CODEC).xmap(
            either -> new ArcItemStack(either.map(Function.identity(), ItemStack::new)),
            arcItemStack -> Either.left(arcItemStack.getItemStack())
    );

    public static final StreamCodec<FriendlyByteBuf, ArcItemStack> STREAM_CODEC = KnotStreamCodecs.ITEM_STACK.map(ArcItemStack::new, ArcItemStack::getItemStack);

    public ArcItemStack(ItemStack itemStack) {
        if (itemStack.isEmpty()) {
            throw new IllegalArgumentException("Item must be non-empty");
        }
        this.itemStack = itemStack;
    }

    private static ItemStack createItemStack(Item item, int count, Optional<CompoundTag> tag) {
        ItemStack itemStack = new ItemStack(item, count);
        tag.ifPresent(value -> itemStack.setTag(value.copy()));
        return itemStack;
    }

    private static DataResult<CompoundTag> parseTag(String tag) {
        try {
            return DataResult.success(TagParser.parseTag(tag));
        } catch (CommandSyntaxException e) {
            return DataResult.error(() -> "Invalid item tag '" + tag + "': " + e.getMessage());
        }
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
