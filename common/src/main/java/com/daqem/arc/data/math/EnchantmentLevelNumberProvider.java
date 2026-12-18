package com.daqem.arc.data.math;

import com.daqem.arc.Arc;
import com.daqem.arc.api.math.INumberProvider;
import com.daqem.arc.api.math.INumberProviderSerializer;
import com.daqem.arc.api.math.INumberProviderType;
import com.daqem.arc.data.ActionData;
import com.daqem.arc.model.target.ArcItemTarget;
import com.google.gson.JsonObject;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

public class EnchantmentLevelNumberProvider implements INumberProvider {

    private final ResourceLocation enchantmentId;
    private final ArcItemTarget target;

    public EnchantmentLevelNumberProvider(ResourceLocation enchantmentId, ArcItemTarget target) {
        this.enchantmentId = enchantmentId;
        this.target = target;
    }

    @Override
    public double resolve(ActionData actionData) {
        ItemStack stack = target.getItemStack(actionData, actionData.getPlayer().arc$getPlayer());
        if (stack != null && !stack.isEmpty()) {
            Enchantment enchantment = BuiltInRegistries.ENCHANTMENT.get(enchantmentId);
            if (enchantment != null) {
                return EnchantmentHelper.getItemEnchantmentLevel(enchantment, stack);
            }
        }
        return 0.0;
    }

    @Override
    public Component getDescription() {
        return Arc.API.translatable("number_provider.enchantment_level",
                enchantmentId.getPath(),
                Arc.API.translatable("item_target." + target.name().toLowerCase())
        );
    }

    @Override
    public INumberProviderType<?> getType() {
        return INumberProviderType.ENCHANTMENT_LEVEL;
    }

    @Override
    public INumberProviderSerializer<? extends INumberProvider> getSerializer() {
        return getType().getSerializer();
    }

    public static class Serializer implements INumberProviderSerializer<EnchantmentLevelNumberProvider> {
        @Override
        public EnchantmentLevelNumberProvider fromJson(JsonObject jsonObject) {
            return new EnchantmentLevelNumberProvider(
                    getIdentifier(jsonObject, "enchantment"),
                    getItemTarget(jsonObject, "target", ArcItemTarget.ACTION)
            );
        }

        @Override
        public EnchantmentLevelNumberProvider fromNetwork(FriendlyByteBuf buf) {
            return new EnchantmentLevelNumberProvider(buf.readResourceLocation(), buf.readEnum(ArcItemTarget.class));
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, EnchantmentLevelNumberProvider type) {
            INumberProviderSerializer.super.toNetwork(buf, type);
            buf.writeResourceLocation(type.enchantmentId);
            buf.writeEnum(type.target);
        }
    }
}
