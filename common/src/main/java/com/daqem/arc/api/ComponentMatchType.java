package com.daqem.arc.api;

import com.daqem.knot.api.codec.KnotStreamCodecs;
import com.daqem.knot.api.codec.StreamCodec;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.nbt.CollectionTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Objects;
import java.util.stream.IntStream;

/**
 * How the extra data of an item, like its name or enchantments, is compared. Minecraft only has components since 1.20.5,
 * before that this data is in the tag of the item.
 */
public enum ComponentMatchType implements StringRepresentable {
    NONE("none"),
    EXACT("exact"),
    CONTAINS("contains");

    public static final StringRepresentable.EnumCodec<@NotNull ComponentMatchType> CODEC = StringRepresentable.fromEnum(ComponentMatchType::values);
    public static final StreamCodec<FriendlyByteBuf, ComponentMatchType> STREAM_CODEC = KnotStreamCodecs.enumCodec(ComponentMatchType.class);

    private final String name;

    ComponentMatchType(String name) {
        this.name = name;
    }

    public boolean matches(ItemStack targetStack, ItemStack currentStack) {
        return switch (this) {
            case NONE -> true;
            case EXACT -> ItemStack.isSameItem(targetStack, currentStack)
                    && isEqual(getData(targetStack), getData(currentStack));
            case CONTAINS -> contains(getData(currentStack), getData(targetStack));
        };
    }

    /**
     * The tag of the item stack. Minecraft adds {@code Damage: 0} to every damageable item, so that is left out.
     */
    private static CompoundTag getData(ItemStack itemStack) {
        CompoundTag tag = itemStack.getTag();
        if (tag == null) {
            return new CompoundTag();
        }
        if (tag.contains(ItemStack.TAG_DAMAGE, Tag.TAG_ANY_NUMERIC) && tag.getInt(ItemStack.TAG_DAMAGE) == 0) {
            tag = tag.copy();
            tag.remove(ItemStack.TAG_DAMAGE);
        }
        return tag;
    }

    /**
     * Whether every entry of the target is in the current tag with the same value. The name, lore and color of an item
     * are all in the {@code display} entry, so its entries are checked one by one too.
     */
    private static boolean contains(CompoundTag current, CompoundTag target) {
        for (String key : target.getAllKeys()) {
            Tag targetValue = target.get(key);
            Tag currentValue = current.get(key);
            boolean matches = key.equals(ItemStack.TAG_DISPLAY) && targetValue instanceof CompoundTag targetDisplay && currentValue instanceof CompoundTag currentDisplay
                    ? contains(currentDisplay, targetDisplay)
                    : isEqual(targetValue, currentValue);
            if (!matches) {
                return false;
            }
        }
        return true;
    }

    /**
     * Like {@link Tag#equals}, but a number only has to have the same value. JSON numbers have no type, while the level
     * of an enchantment is a short.
     */
    private static boolean isEqual(@Nullable Tag first, @Nullable Tag second) {
        if (first instanceof NumericTag firstNumber && second instanceof NumericTag secondNumber) {
            return firstNumber.getAsDouble() == secondNumber.getAsDouble() && firstNumber.getAsLong() == secondNumber.getAsLong();
        }
        if (first instanceof CompoundTag firstCompound && second instanceof CompoundTag secondCompound) {
            return firstCompound.getAllKeys().equals(secondCompound.getAllKeys())
                    && firstCompound.getAllKeys().stream().allMatch(key -> isEqual(firstCompound.get(key), secondCompound.get(key)));
        }
        if (first instanceof CollectionTag<?> firstList && second instanceof CollectionTag<?> secondList) {
            return firstList.size() == secondList.size()
                    && IntStream.range(0, firstList.size()).allMatch(index -> isEqual(firstList.get(index), secondList.get(index)));
        }
        return Objects.equals(first, second);
    }

    public static ComponentMatchType fromJson(JsonObject jsonObject, String key, ComponentMatchType defaultValue) {
        if (jsonObject.has(key)) {
            JsonElement element = jsonObject.get(key);
            if (element.isJsonPrimitive()) {
                if (element.getAsJsonPrimitive().isBoolean()) {
                    return element.getAsBoolean() ? EXACT : NONE;
                } else if (element.getAsJsonPrimitive().isString()) {
                    String str = element.getAsString().toLowerCase(Locale.ROOT);
                    return switch (str) {
                        case "exact", "true" -> EXACT;
                        case "contains" -> CONTAINS;
                        case "none", "false" -> NONE;
                        default -> defaultValue;
                    };
                }
            }
        }
        return defaultValue;
    }

    @Override
    public @NotNull String getSerializedName() {
        return name;
    }
}
