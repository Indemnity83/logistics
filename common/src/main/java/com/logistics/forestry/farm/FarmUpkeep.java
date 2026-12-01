package com.logistics.forestry.farm;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * The RF/t a farm type pays for each Plot it maintains, Empty Plots included, one config key each
 * in {@code forestry/farm.json}. Fractions build up and are paid in whole RF.
 */
public enum FarmUpkeep {
    CROP_FARM("rf_upkeep_crop_farm", 0.3, "RF per tick for each Plot the Crop Farm maintains"),
    ARBORETUM("rf_upkeep_arboretum", 1.8, "RF per tick for each Plot the Arboretum maintains"),
    NETHER_WART_FARM("rf_upkeep_nether_wart_farm", 0.3, "RF per tick for each Plot the Nether Wart Farm maintains"),
    ORCHARD("rf_upkeep_orchard", 1.8, "RF per tick for each tree the Orchard picks from"),
    PLANTATION("rf_upkeep_plantation", 0.45, "RF per tick for each Plot the Plantation maintains"),
    GOURD_FARM("rf_upkeep_gourd_farm", 0.9, "RF per tick for each stem the Gourd Farm maintains"),
    COCOA_PLANTATION(
            "rf_upkeep_cocoa_plantation", 0.24, "RF per tick for each Plot the Cocoa Plantation maintains");

    private final String configName;
    private final double defaultRfPerTick;
    private final String description;

    FarmUpkeep(String configName, double defaultRfPerTick, String description) {
        this.configName = configName;
        this.defaultRfPerTick = defaultRfPerTick;
        this.description = description;
    }

    /** The config key's name in {@code forestry/farm.json}. */
    public String configName() {
        return configName;
    }

    public double defaultRfPerTick() {
        return defaultRfPerTick;
    }

    public String description() {
        return description;
    }

    /** Every rate at its shipped default. */
    public static Map<FarmUpkeep, Double> defaults() {
        Map<FarmUpkeep, Double> rates = new EnumMap<>(FarmUpkeep.class);
        for (FarmUpkeep upkeep : values()) {
            rates.put(upkeep, upkeep.defaultRfPerTick);
        }
        return Collections.unmodifiableMap(rates);
    }
}
