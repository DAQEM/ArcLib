package com.daqem.arc.api.action;

import com.daqem.arc.api.action.holder.IActionHolder;
import com.daqem.arc.api.action.holder.IActionHolderType;
import com.daqem.arc.api.player.ArcPlayer;
import net.minecraft.resources.Identifier;

import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/** Player-owned, game-thread index. Buckets are snapshots, so rewards may change subscriptions. */
public final class ActionIndex {
    public record Entry(IActionHolder holder, IAction action) {}
    private record Key(IActionHolderType<?> type, Identifier id) {}
    private static final List<Route> ROUTES = new CopyOnWriteArrayList<>();
    private static final AtomicLong GENERATION = new AtomicLong();
    private final Map<IActionType<?>, List<Entry>> buckets = new IdentityHashMap<>();
    private long generation = -1;

    /** Supply shared holders, never additional recipients. Invalidate affected players on membership changes. */
    @FunctionalInterface
    public interface Route {
        Iterable<? extends IActionHolder> holders(ArcPlayer player);
    }

    public static AutoCloseable route(Route route) {
        ROUTES.add(Objects.requireNonNull(route));
        invalidateAll();
        return () -> {
            ROUTES.remove(route);
            invalidateAll();
        };
    }

    public static void invalidateAll() {
        GENERATION.incrementAndGet();
    }

    public void invalidate() {
        generation = -1;
    }

    public List<Entry> actions(ArcPlayer player, IActionType<?> type) {
        long current = GENERATION.get();
        if (generation != current) {
            buckets.clear();
            generation = current;
            Set<Key> seen = new HashSet<>();
            add(player.arc$getActionHolders(), seen);
            if (!ROUTES.isEmpty() && !player.arc$getLevel().isClientSide()) {
                for (Route route : ROUTES) add(route.holders(player), seen);
            }
            buckets.replaceAll((key, entries) -> List.copyOf(entries));
        }
        return buckets.getOrDefault(type, List.of());
    }

    private void add(Iterable<? extends IActionHolder> holders, Set<Key> seen) {
        for (IActionHolder holder : holders) {
            if (holder == null || !seen.add(new Key(holder.getType(), holder.getIdentifier()))) continue;
            // Legacy holders without change notifications remain correct even if mutated directly.
            if (!holder.watchActions(this)) invalidate();
            for (IAction action : holder.getActions()) {
                if (holder.getType() == action.getActionHolderType()
                        && holder.getIdentifier().equals(action.getActionHolderLocation())) {
                    buckets.computeIfAbsent(action.getType(), ignored -> new ArrayList<>()).add(new Entry(holder, action));
                }
            }
        }
    }
}
