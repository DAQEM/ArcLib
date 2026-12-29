package com.daqem.arc.data.condition.world;

import com.daqem.arc.api.condition.AbstractCondition;
import com.daqem.arc.api.condition.IConditionType;
import com.daqem.arc.api.definition.*;
import com.daqem.arc.data.ActionData;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import static com.daqem.arc.api.definition.ArcField.Type.*;

public final class InAreaCondition extends AbstractCondition {
    private final Identifier dimension;
    private final Vec3 origin, end;
    private final Double radius;

    public InAreaCondition(boolean inverted, Identifier dimension, Vec3 origin, Vec3 end, Double radius) {
        super(inverted);
        if ((end == null) == (radius == null) || (radius != null && (!Double.isFinite(radius) || radius < 0))) {
            throw new JsonParseException("Specify either an end point or a nonnegative radius");
        }
        this.dimension = dimension;
        this.origin = origin;
        this.end = end;
        this.radius = radius;
    }

    @Override public IConditionType<?> getType() { return IConditionType.IN_AREA; }
    @Override public Component getDescription() { return getDescription(origin.toString(), String.valueOf(end == null ? radius : end)); }
    @Override public ItemStack getIcon() { return Items.COMPASS.getDefaultInstance(); }

    @Override public boolean isMet(ActionData data) {
        var player = data.getPlayer().arc$getPlayer();
        if (dimension != null && !player.level().dimension().identifier().equals(dimension)) return false;
        var pos = player.position();
        if (radius != null) return origin.distanceToSqr(pos) <= radius * radius;
        return between(pos.x, origin.x, end.x) && between(pos.y, origin.y, end.y) && between(pos.z, origin.z, end.z);
    }

    private static boolean between(double value, double a, double b) {
        return value >= Math.min(a, b) && value <= Math.max(a, b);
    }

    public static final class Serializer implements FieldSerializer.Condition<InAreaCondition> {
        @Override public void define(ArcFields<InAreaCondition> fields) {
            fields.field("dimension", IDENTIFIER, c -> c.dimension).picker("dimension", false).optional();
            fields.field("x", NUMBER, c -> c.origin.x);
            fields.field("y", NUMBER, c -> c.origin.y);
            fields.field("z", NUMBER, c -> c.origin.z);
            fields.field("radius", NUMBER, c -> c.radius).range(0, Double.MAX_VALUE).optional();
            fields.field("end_x", NUMBER, c -> c.end == null ? null : c.end.x).optional();
            fields.field("end_y", NUMBER, c -> c.end == null ? null : c.end.y).optional();
            fields.field("end_z", NUMBER, c -> c.end == null ? null : c.end.z).optional();
        }

        private Vec3 point(JsonObject json, String prefix) {
            return new Vec3(GsonHelper.getAsDouble(json, prefix + "x"), GsonHelper.getAsDouble(json, prefix + "y"),
                    GsonHelper.getAsDouble(json, prefix + "z"));
        }

        @Override public InAreaCondition fromJson(Identifier location, JsonObject json, boolean inverted) {
            boolean box = json.has("end_x") || json.has("end_y") || json.has("end_z");
            return new InAreaCondition(inverted, getOptionalIdentifier(json, "dimension"), point(json, ""),
                    box ? point(json, "end_") : null, json.has("radius") ? GsonHelper.getAsDouble(json, "radius") : null);
        }
    }
}
