package com.daqem.arc.model;

import com.daqem.arc.data.ActionData;
import com.daqem.knot.api.codec.KnotStreamCodecs;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

public enum PositionDataProperty implements StringRepresentable {
    X("x") {
        @Override
        public double getValue(ActionData data, Vec3 pos) { return pos.x(); }
    },
    Y("y") {
        @Override
        public double getValue(ActionData data, Vec3 pos) { return pos.y(); }
    },
    Z("z") {
        @Override
        public double getValue(ActionData data, Vec3 pos) { return pos.z(); }
    },
    LIGHT_LEVEL("light_level") {
        @Override
        public double getValue(ActionData data, Vec3 pos) {
            Level level = data.getPlayer().arc$getLevel();
            // Only the server keeps the sky darkening of the level up to date
            int skyDarken = level.isClientSide() ? calculateSkyDarken(level) : level.getSkyDarken();
            return level.getMaxLocalRawBrightness(BlockPos.containing(pos), skyDarken);
        }
    },
    TIME_OF_DAY("time_of_day") {
        @Override
        public double getValue(ActionData data, Vec3 pos) {
            return data.getPlayer().arc$getLevel().getDayTime() % 24000;
        }
    },
    MOON_PHASE("moon_phase") {
        @Override
        public double getValue(ActionData data, Vec3 pos) {
            return data.getPlayer().arc$getLevel().getMoonPhase();
        }
    };

    public static final StringRepresentable.EnumCodec<@NotNull PositionDataProperty> CODEC = StringRepresentable.fromEnum(PositionDataProperty::values);
    public static final StreamCodec<RegistryFriendlyByteBuf, PositionDataProperty> STREAM_CODEC = KnotStreamCodecs.enumCodec(PositionDataProperty.class);

    private final String name;

    PositionDataProperty(String name) {
        this.name = name;
    }

    public abstract double getValue(ActionData data, Vec3 pos);

    /**
     * Calculates the sky darkening the same way as {@link Level#updateSkyBrightness()}, without changing the level.
     */
    private static int calculateSkyDarken(Level level) {
        double rain = 1.0 - level.getRainLevel(1.0F) * 5.0F / 16.0;
        double thunder = 1.0 - level.getThunderLevel(1.0F) * 5.0F / 16.0;
        double sun = 0.5 + 2.0 * Mth.clamp(Mth.cos(level.getTimeOfDay(1.0F) * (float) (Math.PI * 2)), -0.25, 0.25);
        return (int) ((1.0 - sun * rain * thunder) * 11.0);
    }

    @Override
    public @NotNull String getSerializedName() {
        return name;
    }
}