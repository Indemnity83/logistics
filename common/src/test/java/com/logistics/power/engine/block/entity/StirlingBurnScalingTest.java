package com.logistics.power.engine.block.entity;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class StirlingBurnScalingTest {
    @Test
    void coalAtFullOutputYieldsRfPerBurnTickForEveryFurnaceTick() {
        int ticks = StirlingEngineBlockEntity.scaledBurnTicks(1600, 15.0, 40.0);

        assertThat(ticks).isEqualTo(600);
        assertThat(ticks * 40L).isEqualTo(1600L * 15);
    }

    @Test
    void shortFuelStillBurnsForAtLeastOneTick() {
        assertThat(StirlingEngineBlockEntity.scaledBurnTicks(1, 15.0, 40.0)).isEqualTo(1);
    }

    @Test
    void anExtremeConfigCapsTheDurationInsteadOfOverflowing() {
        assertThat(StirlingEngineBlockEntity.scaledBurnTicks(20_000, 15.0, 0.0001)).isEqualTo(Integer.MAX_VALUE);
    }

    @Test
    void nonPositiveMaxOutputKeepsTheFurnaceDuration() {
        assertThat(StirlingEngineBlockEntity.scaledBurnTicks(1600, 15.0, 0.0)).isEqualTo(1600);
    }
}
