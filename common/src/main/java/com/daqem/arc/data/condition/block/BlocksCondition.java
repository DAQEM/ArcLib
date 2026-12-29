package com.daqem.arc.data.condition.block;

import com.daqem.arc.api.definition.ArcFields;
import com.daqem.arc.api.definition.ArcField.Type;
import com.daqem.arc.api.action.data.IActionDataType;
import com.daqem.arc.api.condition.AbstractCondition;
import com.daqem.arc.api.condition.IConditionSerializer;
import com.daqem.arc.api.condition.IConditionType;
import com.daqem.arc.data.ActionData;
import com.daqem.arc.model.ArcBlockState;
import com.google.gson.JsonObject;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

public class BlocksCondition extends AbstractCondition {

    private final List<ArcBlockState> blockStates;
    private final List<TagKey<Block>> blockTags;

    public BlocksCondition(boolean inverted, List<ArcBlockState> blockStates, List<TagKey<Block>> blockTags) {
        super(inverted);
        this.blockStates = blockStates;
        this.blockTags = blockTags;
    }

    public Component alternativesText() {
        List<Component> names = new ArrayList<>();
        blockStates.forEach(block -> names.add(block.block().getName()));
        blockTags.forEach(tag -> names.add(Component.literal("#" + tag.location())));
        return names.isEmpty() ? Component.translatable("arc.list.empty") : ComponentUtils.formatList(names, Component.literal(", "));
    }

    @Override
    public Component getDescription() {
        return getDescription(alternativesText());
    }

    @Override
    public ItemStack getIcon() {
        return blockStates.stream().map(state -> state.block().asItem().getDefaultInstance())
                .filter(stack -> !stack.isEmpty()).findFirst().orElseGet(super::getIcon);
    }

    @Override
    public List<ItemStack> getIcons(RegistryAccess registries) {
        var icons = getAllBlocks(registries).stream().distinct().map(block -> block.asItem().getDefaultInstance())
                .filter(stack -> !stack.isEmpty()).toList();
        return icons.isEmpty() ? super.getIcons(registries) : icons;
    }

    @Override
    public boolean isMet(ActionData actionData) {
        BlockState blockState = actionData.getData(IActionDataType.BLOCK_STATE);
        return blockState != null
                && (this.blockStates.stream().anyMatch(x -> x.matches(blockState))
                || this.blockTags.stream().anyMatch(blockState::is));
    }

    @Override
    public IConditionType<?> getType() {
        return IConditionType.BLOCKS;
    }


    public List<Block> getBlocks() {
        return blockStates.stream().map(ArcBlockState::block).toList();
    }

    public List<ArcBlockState> getBlockStates() {
        return blockStates;
    }

    public List<TagKey<Block>> getBlockTags() {
        return blockTags;
    }

    public List<Block> getAllBlocks(RegistryAccess registryAccess) {
        List<Block> allBlocks = new ArrayList<>(getBlocks());
        for (TagKey<Block> tag : blockTags) {
            registryAccess.lookupOrThrow(Registries.BLOCK)
                    .get(tag)
                    .ifPresent(x -> allBlocks.addAll(x.stream().map(Holder::value).toList()));
        }
        return allBlocks;
    }

    public static class Serializer implements IConditionSerializer<BlocksCondition> {

        @Override
        public void define(ArcFields<BlocksCondition> fields) {
            fields.field("blocks", Type.BLOCK, v -> ArcFields.tagged(v.blockStates, v.blockTags)).list().picker("block", true);
        }

        @Override
        public BlocksCondition fromJson(Identifier location, JsonObject jsonObject, boolean inverted) {
            return new BlocksCondition(
                    inverted,
                    getBlockStates(jsonObject, "blocks"),
                    getBlockTags(jsonObject, "blocks"));
        }

        @Override
        public BlocksCondition fromNetwork(Identifier location, RegistryFriendlyByteBuf friendlyByteBuf, boolean inverted) {
            List<ArcBlockState> blocks = ArcBlockState.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(friendlyByteBuf);
            List<TagKey<Block>> blockTags = new ArrayList<>();

            int tagCount = friendlyByteBuf.readVarInt();
            for (int i = 0; i < tagCount; i++) {
                blockTags.add(TagKey.create(BuiltInRegistries.BLOCK.key(), friendlyByteBuf.readIdentifier()));
            }


            return new BlocksCondition(
                    inverted,
                    blocks,
                    blockTags
            );
        }

        @Override
        public void toNetwork(RegistryFriendlyByteBuf friendlyByteBuf, BlocksCondition type) {
            IConditionSerializer.super.toNetwork(friendlyByteBuf, type);
            ArcBlockState.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(friendlyByteBuf, type.blockStates);
            friendlyByteBuf.writeVarInt(type.blockTags.size());
            type.blockTags.forEach(tag -> friendlyByteBuf.writeIdentifier(tag.location()));
        }
    }
}
