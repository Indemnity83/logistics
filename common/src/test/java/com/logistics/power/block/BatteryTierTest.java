package com.logistics.power.block;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Pins each tier's shipped storage numbers, which the config defaults supply. */
@DisplayName("Battery tiers")
class BatteryTierTest {

    @Test
    @DisplayName("capacity steps x4 and throughput x2 per tier")
    void tiersUseExpectedNumbers() {
        assertThat(BatteryTier.BASIC.capacity()).isEqualTo(500_000);
        assertThat(BatteryTier.CONDUCTIVE.capacity()).isEqualTo(2_000_000);
        assertThat(BatteryTier.RESONANT.capacity()).isEqualTo(8_000_000);
        assertThat(BatteryTier.DEEP.capacity()).isEqualTo(32_000_000);

        assertThat(BatteryTier.BASIC.maxIo()).isEqualTo(2_000);
        assertThat(BatteryTier.CONDUCTIVE.maxIo()).isEqualTo(4_000);
        assertThat(BatteryTier.RESONANT.maxIo()).isEqualTo(8_000);
        assertThat(BatteryTier.DEEP.maxIo()).isEqualTo(16_000);

        assertThat(BatteryTier.BASIC.outputPerSide()).isEqualTo(400);
        assertThat(BatteryTier.CONDUCTIVE.outputPerSide()).isEqualTo(800);
        assertThat(BatteryTier.RESONANT.outputPerSide()).isEqualTo(1_600);
        assertThat(BatteryTier.DEEP.outputPerSide()).isEqualTo(3_200);
    }

    /**
     * The pre-tier Battery shipped at 100,000 RF / 1,000 RF-t / 200 RF-t, and
     * {@code logistics:power/battery} aliases to Basic — so Basic must never fall below those numbers,
     * or every saved battery in every existing world loses charge to the capacity clamp.
     */
    @Test
    @DisplayName("Basic never holds less than the untiered Battery, which the alias depends on")
    void basicCoversThePreTierBattery() {
        assertThat(BatteryTier.BASIC.capacity()).isGreaterThanOrEqualTo(100_000);
        assertThat(BatteryTier.BASIC.maxIo()).isGreaterThanOrEqualTo(1_000);
        assertThat(BatteryTier.BASIC.outputPerSide()).isGreaterThanOrEqualTo(200);
    }
}
