package com.daqem.arc.api.action.data;

import com.daqem.arc.Arc;
import com.daqem.knot.events.common.entity.player.PlayerChanges;
import net.minecraft.stats.Stat;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.Structure;
import java.util.List;
import java.util.Set;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public interface IActionDataType<T> {

    Map<Identifier, IActionDataType<?>> TYPES = new ConcurrentHashMap<>();

    IActionDataType<BlockState> BLOCK_STATE = register(Arc.API.getId("block_state"));
    IActionDataType<BlockPos> BLOCK_POSITION = register(Arc.API.getId("block_position"));
    IActionDataType<Integer> EXP_DROP = register(Arc.API.getId("exp_drop"));
    IActionDataType<Integer> EXP_COST = register(Arc.API.getId("exp_cost"));
    IActionDataType<Level> WORLD = register(Arc.API.getId("world"));
    IActionDataType<DamageSource> DAMAGE_SOURCE = register(Arc.API.getId("damage_source"));
    IActionDataType<Entity> ENTITY = register(Arc.API.getId("entity"));
    IActionDataType<Float> DAMAGE_AMOUNT = register(Arc.API.getId("damage_amount"));
    IActionDataType<Double> DISTANCE_IN_CM = register(Arc.API.getId("distance_in_cm"));
    IActionDataType<ItemStack> ITEM_STACK = register(Arc.API.getId("item_stack"));
    IActionDataType<Item> ITEM = register(Arc.API.getId("item"));
    IActionDataType<AdvancementHolder> ADVANCEMENT = register(Arc.API.getId("advancement"));
    IActionDataType<MobEffectInstance> MOB_EFFECT_INSTANCE = register(Arc.API.getId("mob_effect_instance"));
    IActionDataType<Recipe<?>> RECIPE = register(Arc.API.getId("recipe"));
    IActionDataType<InteractionHand> HAND = register(Arc.API.getId("hand"));
    IActionDataType<Double> FALL_DISTANCE = register(Arc.API.getId("fall_distance"));
    IActionDataType<ResourceKey<Level>> FROM_DIMENSION = register(Arc.API.getId("from_dimension"));
    IActionDataType<ResourceKey<Level>> TO_DIMENSION = register(Arc.API.getId("to_dimension"));
    IActionDataType<MerchantOffer> TRADE_OFFER = register(Arc.API.getId("trade_offer"));
    IActionDataType<Boolean> IS_CRITICAL_HIT = register(Arc.API.getId("is_critical_hit"));

    IActionDataType<List<PlayerChanges.Slot>> CHANGED_SLOTS = register(Arc.API.getId("changed_slots"));
    IActionDataType<Stat<?>> STAT = register(Arc.API.getId("stat"));
    IActionDataType<Integer> STAT_BEFORE = register(Arc.API.getId("stat_before"));
    IActionDataType<Integer> STAT_AFTER = register(Arc.API.getId("stat_after"));
    IActionDataType<PlayerChanges.Xp> XP_BEFORE = register(Arc.API.getId("xp_before"));
    IActionDataType<PlayerChanges.Xp> XP_AFTER = register(Arc.API.getId("xp_after"));
    IActionDataType<Integer> XP_LEVEL = register(Arc.API.getId("xp_level"));
    IActionDataType<Integer> XP_TOTAL = register(Arc.API.getId("xp_total"));
    IActionDataType<ResourceKey<Biome>> BIOME = register(Arc.API.getId("biome"));
    IActionDataType<Set<ResourceKey<Structure>>> ENTERED_STRUCTURES = register(Arc.API.getId("entered_structures"));

    static <T> IActionDataType<T> register(Identifier location) {
        IActionDataType<T> type = () -> location;
        TYPES.put(location, type);
        return type;
    }

    Identifier getIdentifier();
}