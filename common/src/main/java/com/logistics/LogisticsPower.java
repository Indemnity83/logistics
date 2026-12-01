package com.logistics;

import com.indemnity83.configory.Config;
import com.indemnity83.configory.ConfigEntries;
import com.indemnity83.configory.ConfigKey;
import com.logistics.core.LogisticsConfigMigrator;
import com.logistics.core.bootstrap.DomainBootstrap;
import com.logistics.core.lib.platform.CreativeTabRegistrar;
import com.logistics.core.lib.platform.LogisticsCreativeTab;
import com.logistics.core.lib.resource.ResourceId;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import com.logistics.power.block.BatteryBlock;
import com.logistics.power.block.BatteryBlockItem;
import com.logistics.power.block.BatteryTier;
import com.logistics.power.block.CreativeSinkBlock;
import com.logistics.power.block.entity.BatteryBlockEntity;
import com.logistics.power.block.entity.CreativeSinkBlockEntity;
import com.logistics.power.cable.CableBlock;
import com.logistics.power.cable.CableBlockEntity;
import com.logistics.power.cable.CableTier;
import com.logistics.power.engine.block.CreativeEngineBlock;
import com.logistics.power.engine.block.ReactionEngineBlock;
import com.logistics.power.engine.block.StirlingEngineBlock;
import com.logistics.power.engine.block.entity.CreativeEngineBlockEntity;
import com.logistics.power.engine.block.entity.ReactionEngineBlockEntity;
import com.logistics.power.engine.block.entity.StirlingEngineBlockEntity;
import com.logistics.power.engine.reaction.ReactionRecipe;
import com.logistics.power.engine.reaction.ReactionRecipeSerializer;
import com.logistics.power.engine.ui.ReactionEngineScreenHandler;
import com.logistics.power.engine.block.MagmaticEngineBlock;
import com.logistics.power.engine.block.entity.MagmaticEngineBlockEntity;
import com.logistics.power.engine.ui.MagmaticEngineScreenHandler;
import com.logistics.power.engine.block.SteamEngineBlock;
import com.logistics.power.engine.block.entity.SteamEngineBlockEntity;
import com.logistics.power.engine.ui.SteamEngineScreenHandler;
import com.logistics.power.engine.block.FuelEngineBlock;
import com.logistics.power.engine.block.entity.FuelEngineBlockEntity;
import com.logistics.power.engine.ui.FuelEngineScreenHandler;
import com.logistics.power.engine.ui.StirlingEngineScreenHandler;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class LogisticsPower extends LogisticsMod implements DomainBootstrap {
    private static final LogisticsPower INSTANCE = new LogisticsPower();

    @Override
    protected String domain() {
        return "power";
    }

    public static ResourceId resource(String name) {
        return INSTANCE.domainResource(name);
    }

    public static ResourceId model(String name) {
        return INSTANCE.domainModelResource(name);
    }

    @Override
    public int order() {
        return 10;
    }

    @Override
    public void registerConfig() {
        CONFIG.register();
    }

    @Override
    public void initCommon() {
        LOGGER.info("Registering {}", domain());

        BLOCK.register();
        ENTITY.register();
        SCREEN.register();
        RECIPE.register();
        CREATIVE.register();
        ALIAS.register();
    }

    /**
     * Engine + power tuning — one file per unit under {@code config/logistics/engines/} and
     * {@code config/logistics/power/}. Every engine shares a {@code buffer_capacity} knob; defaults
     * match the historical hardcoded values, so this is a pure "make it configurable" surface.
     */
    public static final class CONFIG extends ConfigEntries {
        private static final Config stirling = configFor(LogisticsConfigHost.MOD_ID, "engines.stirling");
        private static final Config reaction = configFor(LogisticsConfigHost.MOD_ID, "engines.reaction");
        private static final Config magmatic = configFor(LogisticsConfigHost.MOD_ID, "engines.magmatic");
        private static final Config steam = configFor(LogisticsConfigHost.MOD_ID, "engines.steam");
        private static final Config fuel = configFor(LogisticsConfigHost.MOD_ID, "engines.fuel");
        private static final Config creative = configFor(LogisticsConfigHost.MOD_ID, "engines.creative");
        private static final Config batteryBasic = configFor(LogisticsConfigHost.MOD_ID, "power.battery.basic");
        private static final Config batteryConductive = configFor(LogisticsConfigHost.MOD_ID, "power.battery.conductive");
        private static final Config batteryResonant = configFor(LogisticsConfigHost.MOD_ID, "power.battery.resonant");
        private static final Config batteryDeep = configFor(LogisticsConfigHost.MOD_ID, "power.battery.deep");
        private static final Config cables = configFor(LogisticsConfigHost.MOD_ID, "power.cables");

        private CONFIG() {}


        // Stirling engine
        public static final ConfigKey<Double> STIRLING_MIN_OUTPUT = stirling.defineDouble("min_output", 12.0)
                .min(0.0)
                .finite()
                .maxValueOf(() -> CONFIG.STIRLING_MAX_OUTPUT)
                .describe("Minimum RF/t output")
                .register();
        public static final ConfigKey<Double> STIRLING_MAX_OUTPUT = stirling.defineDouble("max_output", 40.0)
                .min(0.0)
                .finite()
                .minValueOf(() -> CONFIG.STIRLING_MIN_OUTPUT)
                .describe("Maximum RF/t output")
                .register();
        public static final ConfigKey<Double> STIRLING_RF_PER_BURN_TICK = stirling.defineDouble("rf_per_burn_tick", 15.0)
                .greaterThan(0.0)
                .finite()
                .describe("RF per furnace burn tick of fuel at maximum output (fuel burns faster to match)")
                .register();
        public static final ConfigKey<Long> STIRLING_BUFFER_CAPACITY = stirling.defineLong("buffer_capacity", 10_000L)
                .min(1L)
                .describe("Internal RF buffer capacity")
                .register();

        // Reaction engine — bufferless: a liquid reactant + solid reagent produce a huge burst pushed
        // straight to the network (no buffer_capacity knob; unaccepted RF is discarded). Reactant, reagent,
        // energy, and duration are datapack recipe values; only the tank size is a machine property.
        public static final ConfigKey<Long> REACTION_TANK_CAPACITY = reaction.defineLong("reactant_tank_capacity_mb", 4_000L)
                .min(100L)
                .describe("Reactant tank capacity in mB")
                .register();
        // Steam engine — a thermal-mass boiler: fuel -> boiler heat -> steam -> pressure -> RF.
        public static final ConfigKey<Long> STEAM_MAX_OUTPUT = steam.defineLong("max_output", 80L)
                .min(1L)
                .describe("Maximum RF/t generated (flat at/above operating pressure)")
                .register();
        public static final ConfigKey<Long> STEAM_WATER_TANK_CAPACITY = steam.defineLong("water_tank_capacity_mb", 4_000L)
                .min(100L)
                .describe("Water tank capacity (mB)")
                .register();
        public static final ConfigKey<Long> STEAM_FIRING_RATE = steam.defineLong("firing_rate", 27L)
                .min(1L)
                .max((long) Integer.MAX_VALUE)
                .describe("Furnace burn ticks consumed per game tick while a committed reserve is firing")
                .register();
        public static final ConfigKey<Double> STEAM_MAX_PRESSURE = steam.defineDouble("max_pressure", 1000.0)
                .min(1.0)
                .finite()
                .describe("Safety pressure ceiling (clamp); the boiler never targets this")
                .register();
        public static final ConfigKey<Double> STEAM_OPERATING_PRESSURE = steam.defineDouble("operating_pressure", 400.0)
                .min(0.0)
                .finite()
                .describe("Pressure at/above which the engine outputs full RF/t")
                .register();
        public static final ConfigKey<Double> STEAM_TARGET_PRESSURE = steam.defineDouble("target_pressure", 800.0)
                .min(1.0)
                .finite()
                .describe("Pressure the boiler produces steam up to before pausing")
                .register();
        public static final ConfigKey<Double> STEAM_STEAM_RATE = steam.defineDouble("steam_rate", 12.0)
                .min(0.0)
                .finite()
                .describe("Maximum pressure produced per tick, at full steam quality (target heat)")
                .register();
        public static final ConfigKey<Double> STEAM_PRESSURE_PER_RF = steam.defineDouble("pressure_per_rf", 0.1)
                .greaterThan(0.0)
                .finite()
                .describe("Pressure consumed per RF generated")
                .register();
        public static final ConfigKey<Double> STEAM_WATER_CONVERSION = steam.defineDouble("water_conversion", 6.0)
                .min(0.0)
                .finite()
                .describe("Pressure produced per mB of water boiled")
                .register();
        public static final ConfigKey<Double> STEAM_CONDENSATION_RATE = steam.defineDouble("condensation_rate", 0.5)
                .min(0.0)
                .finite()
                .describe("Pressure lost per tick while the boiler is below the boiling point (steam condensing)")
                .register();
        public static final ConfigKey<Double> STEAM_MAX_BOILER_HEAT = steam.defineDouble("max_boiler_heat", 20_000.0)
                .min(1.0)
                .finite()
                .describe("Boiler thermal capacity (abstract heat units); heat past this is discarded")
                .register();
        public static final ConfigKey<Double> STEAM_BOILING_HEAT = steam.defineDouble("boiling_heat", 8_000.0)
                .min(0.0)
                .finite()
                .describe("Boiler heat at/above which steam begins to form")
                .register();
        public static final ConfigKey<Double> STEAM_REFUEL_HEAT = steam.defineDouble("refuel_heat", 14_000.0)
                .min(0.0)
                .finite()
                .describe("Commit the next fuel item once boiler heat falls to/below this")
                .register();
        public static final ConfigKey<Double> STEAM_TARGET_HEAT = steam.defineDouble("target_heat", 16_000.0)
                .min(1.0)
                .finite()
                .describe("Boiler heat at which steam reaches full quality (nominal operating temperature)")
                .register();
        public static final ConfigKey<Double> STEAM_HEAT_PER_BURN_TICK = steam.defineDouble("heat_per_burn_tick", 0.6)
                .min(0.0)
                .finite()
                .describe("Boiler heat added per furnace burn tick consumed")
                .register();
        public static final ConfigKey<Double> STEAM_PASSIVE_HEAT_LOSS = steam.defineDouble("passive_heat_loss", 0.1)
                .min(0.0)
                .finite()
                .describe("Boiler heat lost per tick in every state (keeps idle cheap, cooldown slow)")
                .register();
        public static final ConfigKey<Double> STEAM_LATENT_HEAT = steam.defineDouble("latent_heat", 0.5)
                .min(0.0)
                .finite()
                .describe("Boiler heat consumed per unit of pressure (steam) produced")
                .register();

        // Creative engine
        public static final ConfigKey<Long> CREATIVE_BUFFER_CAPACITY = creative.defineLong("buffer_capacity", 10_000L)
                .min(1L)
                .describe("Internal RF buffer capacity")
                .register();

        // Magmatic engine — burns liquid lava as a fixed-duration heat source; output rises with heat soak.
        public static final ConfigKey<Long> MAGMATIC_OUTPUT = magmatic.defineLong("base_output", 40L)
                .min(1L)
                .describe("Warm (furnace-parity) RF/t; cold is 50% and fully heat-soaked is 150% of this")
                .register();
        public static final ConfigKey<Long> MAGMATIC_BUFFER_CAPACITY = magmatic.defineLong("buffer_capacity", 40_000L)
                .min(1L)
                .describe("Internal RF buffer capacity (holds one full hot batch plus headroom)")
                .register();
        public static final ConfigKey<Long> MAGMATIC_TANK_CAPACITY = magmatic.defineLong("lava_tank_capacity_mb", 4_000L)
                .min(100L)
                .describe("Lava tank capacity (mB)")
                .register();
        public static final ConfigKey<Long> MAGMATIC_BUCKET_BURN_TICKS = magmatic.defineLong("bucket_burn_ticks", 2_500L)
                .min(1L)
                .describe("Powered burn ticks a full bucket (1,000 mB) of lava lasts")
                .register();
        // Fuel engine
        public static final ConfigKey<Long> FUEL_MIN_OUTPUT = fuel.defineLong("min_output", 20L)
                .min(0L)
                .maxValueOf(() -> CONFIG.FUEL_MAX_OUTPUT)
                .describe("Minimum RF/t generated while a fuel batch is burning")
                .register();
        public static final ConfigKey<Long> FUEL_MAX_OUTPUT = fuel.defineLong("max_output", 80L)
                .min(1L)
                .minValueOf(() -> CONFIG.FUEL_MIN_OUTPUT)
                .describe("Maximum RF/t generated")
                .register();
        public static final ConfigKey<Long> FUEL_BUFFER_CAPACITY = fuel.defineLong("buffer_capacity", 10_000L)
                .min(1L)
                .minValueOf(() -> CONFIG.FUEL_MAX_OUTPUT)
                .describe("Internal RF buffer capacity")
                .register();
        public static final ConfigKey<Double> FUEL_MAX_TEMPERATURE = fuel.defineDouble("max_temperature", 250.0)
                .min(1.0)
                .finite()
                .describe("Temperature at which the engine overheats and thermally shuts down")
                .register();
        public static final ConfigKey<Double> FUEL_WASTE_HEAT_PER_RF = fuel.defineDouble("waste_heat_per_rf", 0.25)
                .min(0.0)
                .finite()
                .describe("Heat added per RF of generation that cannot fit into the buffer")
                .register();
        public static final ConfigKey<Long> FUEL_TANK_CAPACITY = fuel.defineLong("fuel_tank_capacity_mb", 4_000L)
                .min(100L)
                .describe("Fuel tank capacity (mB)")
                .register();
        public static final ConfigKey<Long> COOLANT_TANK_CAPACITY = fuel.defineLong("coolant_tank_capacity_mb", 4_000L)
                .min(100L)
                .describe("Coolant tank capacity (mB)")
                .register();

        // Battery
        public static final ConfigKey<Long> BATTERY_BASIC_CAPACITY = batteryBasic.defineLong("capacity", 500_000L)
                .min(1L)
                .describe("Basic battery total RF storage")
                .register();
        public static final ConfigKey<Long> BATTERY_BASIC_MAX_IO = batteryBasic.defineLong("max_io", 2_000L)
                .min(1L)
                .minValueOf(() -> CONFIG.BATTERY_BASIC_OUTPUT_PER_SIDE)
                .describe("Basic battery max RF/t inserted or extracted per side")
                .register();
        public static final ConfigKey<Long> BATTERY_BASIC_OUTPUT_PER_SIDE = batteryBasic.defineLong("output_per_side", 400L)
                .min(0L)
                .maxValueOf(() -> CONFIG.BATTERY_BASIC_MAX_IO)
                .describe("Basic battery max RF/t actively pushed into each adjacent machine")
                .register();
        public static final ConfigKey<Long> BATTERY_CONDUCTIVE_CAPACITY = batteryConductive.defineLong("capacity", 2_000_000L)
                .min(1L)
                .describe("Conductive battery total RF storage")
                .register();
        public static final ConfigKey<Long> BATTERY_CONDUCTIVE_MAX_IO = batteryConductive.defineLong("max_io", 4_000L)
                .min(1L)
                .minValueOf(() -> CONFIG.BATTERY_CONDUCTIVE_OUTPUT_PER_SIDE)
                .describe("Conductive battery max RF/t inserted or extracted per side")
                .register();
        public static final ConfigKey<Long> BATTERY_CONDUCTIVE_OUTPUT_PER_SIDE = batteryConductive.defineLong("output_per_side", 800L)
                .min(0L)
                .maxValueOf(() -> CONFIG.BATTERY_CONDUCTIVE_MAX_IO)
                .describe("Conductive battery max RF/t actively pushed into each adjacent machine")
                .register();
        public static final ConfigKey<Long> BATTERY_RESONANT_CAPACITY = batteryResonant.defineLong("capacity", 8_000_000L)
                .min(1L)
                .describe("Resonant battery total RF storage")
                .register();
        public static final ConfigKey<Long> BATTERY_RESONANT_MAX_IO = batteryResonant.defineLong("max_io", 8_000L)
                .min(1L)
                .minValueOf(() -> CONFIG.BATTERY_RESONANT_OUTPUT_PER_SIDE)
                .describe("Resonant battery max RF/t inserted or extracted per side")
                .register();
        public static final ConfigKey<Long> BATTERY_RESONANT_OUTPUT_PER_SIDE = batteryResonant.defineLong("output_per_side", 1_600L)
                .min(0L)
                .maxValueOf(() -> CONFIG.BATTERY_RESONANT_MAX_IO)
                .describe("Resonant battery max RF/t actively pushed into each adjacent machine")
                .register();
        public static final ConfigKey<Long> BATTERY_DEEP_CAPACITY = batteryDeep.defineLong("capacity", 32_000_000L)
                .min(1L)
                .describe("Deep battery total RF storage")
                .register();
        public static final ConfigKey<Long> BATTERY_DEEP_MAX_IO = batteryDeep.defineLong("max_io", 16_000L)
                .min(1L)
                .minValueOf(() -> CONFIG.BATTERY_DEEP_OUTPUT_PER_SIDE)
                .describe("Deep battery max RF/t inserted or extracted per side")
                .register();
        public static final ConfigKey<Long> BATTERY_DEEP_OUTPUT_PER_SIDE = batteryDeep.defineLong("output_per_side", 3_200L)
                .min(0L)
                .maxValueOf(() -> CONFIG.BATTERY_DEEP_MAX_IO)
                .describe("Deep battery max RF/t actively pushed into each adjacent machine")
                .register();

        // Cables
        public static final ConfigKey<Long> CABLE_BASIC_TRANSFER = cables.defineLong("basic", 160L)
                .min(0L)
                .describe("Basic cable RF/t throughput")
                .register();
        public static final ConfigKey<Long> CABLE_CONDUCTIVE_TRANSFER = cables.defineLong("conductive", 320L)
                .min(0L)
                .describe("Conductive cable RF/t throughput")
                .register();
        public static final ConfigKey<Long> CABLE_RESONANT_TRANSFER = cables.defineLong("resonant", 640L)
                .min(0L)
                .describe("Resonant cable RF/t throughput")
                .register();
        public static final ConfigKey<Long> CABLE_DEEP_TRANSFER = cables.defineLong("deep", 1_280L)
                .min(0L)
                .describe("Deep cable RF/t throughput")
                .register();

        static void register() {
            stirling.registerSanitizeHook(() -> stirling.repairMinMax(STIRLING_MIN_OUTPUT, STIRLING_MAX_OUTPUT));
            steam.registerSanitizeHook(() -> {
                steam.repairMinMax(STEAM_OPERATING_PRESSURE, STEAM_TARGET_PRESSURE);
                steam.repairMinMax(STEAM_TARGET_PRESSURE, STEAM_MAX_PRESSURE);
                steam.repairMinMax(STEAM_BOILING_HEAT, STEAM_REFUEL_HEAT);
                steam.repairMinMax(STEAM_REFUEL_HEAT, STEAM_TARGET_HEAT);
                steam.repairMinMax(STEAM_TARGET_HEAT, STEAM_MAX_BOILER_HEAT);
            });
            fuel.registerSanitizeHook(() -> fuel.repairMinMax(FUEL_MIN_OUTPUT, FUEL_MAX_OUTPUT));
            LogisticsConfigMigrator.mapLegacyPair(
                    "engine", "stirlingMinOutput", "stirlingMaxOutput", STIRLING_MIN_OUTPUT, STIRLING_MAX_OUTPUT);

            // The single untiered battery's config became four per-tier sections. Basic carries the
            // old numbers, so the old file's values belong to it -- and a raised capacity has to
            // arrive before any battery loads, or EnergyComponent clamps the saved charge away.
            LogisticsConfigMigrator.mapSplitField("power/battery.json", "capacity", BATTERY_BASIC_CAPACITY);
            LogisticsConfigMigrator.mapSplitPair("power/battery.json", "output_per_side", "max_io",
                    BATTERY_BASIC_OUTPUT_PER_SIDE, BATTERY_BASIC_MAX_IO);

            // 0.9.0 rescaled energy to Ender IO's figures; untouched configs follow the new defaults.
            String pass = LogisticsConfigMigrator.ENERGY_RESCALE_0_9_0;
            LogisticsConfigMigrator.mapRetunedDefault(pass, STIRLING_MAX_OUTPUT, 10.0);
            LogisticsConfigMigrator.mapRetunedDefault(pass, STIRLING_MIN_OUTPUT, 3.0);
            LogisticsConfigMigrator.mapRetunedDefault(pass, STEAM_MAX_OUTPUT, 40L);
            LogisticsConfigMigrator.mapRetunedDefault(pass, STEAM_PRESSURE_PER_RF, 0.25);
            LogisticsConfigMigrator.mapRetunedDefault(pass, STEAM_HEAT_PER_BURN_TICK, 1.0);
            LogisticsConfigMigrator.mapRetunedDefault(pass, STEAM_FIRING_RATE, 16L);
            LogisticsConfigMigrator.mapRetunedDefault(pass, MAGMATIC_OUTPUT, 10L);
            LogisticsConfigMigrator.mapRetunedDefault(pass, MAGMATIC_BUCKET_BURN_TICKS, 20_000L);
            LogisticsConfigMigrator.mapRetunedDefault(pass, FUEL_MAX_OUTPUT, 40L);
            LogisticsConfigMigrator.mapRetunedDefault(pass, FUEL_MIN_OUTPUT, 10L);
            LogisticsConfigMigrator.mapRetunedDefault(pass, BATTERY_BASIC_CAPACITY, 100_000L);
            LogisticsConfigMigrator.mapRetunedDefault(pass, BATTERY_BASIC_MAX_IO, 1_000L);
            LogisticsConfigMigrator.mapRetunedDefault(pass, BATTERY_BASIC_OUTPUT_PER_SIDE, 200L);
            LogisticsConfigMigrator.mapRetunedDefault(pass, BATTERY_CONDUCTIVE_CAPACITY, 400_000L);
            LogisticsConfigMigrator.mapRetunedDefault(pass, BATTERY_CONDUCTIVE_MAX_IO, 2_000L);
            LogisticsConfigMigrator.mapRetunedDefault(pass, BATTERY_CONDUCTIVE_OUTPUT_PER_SIDE, 400L);
            LogisticsConfigMigrator.mapRetunedDefault(pass, BATTERY_RESONANT_CAPACITY, 1_600_000L);
            LogisticsConfigMigrator.mapRetunedDefault(pass, BATTERY_RESONANT_MAX_IO, 4_000L);
            LogisticsConfigMigrator.mapRetunedDefault(pass, BATTERY_RESONANT_OUTPUT_PER_SIDE, 800L);
            LogisticsConfigMigrator.mapRetunedDefault(pass, BATTERY_DEEP_CAPACITY, 6_400_000L);
            LogisticsConfigMigrator.mapRetunedDefault(pass, BATTERY_DEEP_MAX_IO, 8_000L);
            LogisticsConfigMigrator.mapRetunedDefault(pass, BATTERY_DEEP_OUTPUT_PER_SIDE, 1_600L);
            LogisticsConfigMigrator.mapRetunedDefault(pass, CABLE_BASIC_TRANSFER, 30L);
            LogisticsConfigMigrator.mapRetunedDefault(pass, CABLE_CONDUCTIVE_TRANSFER, 60L);
            LogisticsConfigMigrator.mapRetunedDefault(pass, CABLE_RESONANT_TRANSFER, 120L);
            LogisticsConfigMigrator.mapRetunedDefault(pass, CABLE_DEEP_TRANSFER, 240L);
        }
    }

    public static final class BLOCK {
        private BLOCK() {}

        public static Block STIRLING_ENGINE;
        public static Block REACTION_ENGINE;
        public static Block MAGMATIC_ENGINE;
        public static Block STEAM_ENGINE;
        public static Block FUEL_ENGINE;
        public static Block CREATIVE_ENGINE;
        public static Block CREATIVE_SINK;
        public static Block BASIC_BATTERY;
        public static Block CONDUCTIVE_BATTERY;
        public static Block RESONANT_BATTERY;
        public static Block DEEP_BATTERY;
        public static Block BASIC_CABLE;
        public static Block CONDUCTIVE_CABLE;
        public static Block RESONANT_CABLE;
        public static Block DEEP_CABLE;

        static void register() {
            // Each engine's map color is its housing material — stone, netherite, nether brick, copper,
            // iron — except the creative pair, which stays off-color the way its texture does.
            STIRLING_ENGINE = INSTANCE.registerBlockWithItem("stirling_engine",
                props -> new StirlingEngineBlock(props.mapColor(MapColor.STONE)
                    .strength(1.5f).sound(SoundType.STONE).noOcclusion().isRedstoneConductor((s, w, p) -> false).requiresCorrectToolForDrops()));
            REACTION_ENGINE = INSTANCE.registerBlockWithItem("reaction_engine",
                props -> new ReactionEngineBlock(props.mapColor(MapColor.COLOR_BLACK)
                    .strength(50.0f).sound(SoundType.STONE).noOcclusion().isRedstoneConductor((s, w, p) -> false).requiresCorrectToolForDrops()));
            MAGMATIC_ENGINE = INSTANCE.registerBlockWithItem("magmatic_engine",
                props -> new MagmaticEngineBlock(props.mapColor(MapColor.NETHER)
                    .strength(2.0f).sound(SoundType.NETHER_BRICKS).noOcclusion().isRedstoneConductor((s, w, p) -> false).requiresCorrectToolForDrops()));
            STEAM_ENGINE = INSTANCE.registerBlockWithItem("steam_engine",
                props -> new SteamEngineBlock(props.mapColor(MapColor.COLOR_ORANGE)
                    .strength(3.0f).sound(SoundType.COPPER).noOcclusion().isRedstoneConductor((s, w, p) -> false).requiresCorrectToolForDrops()));
            FUEL_ENGINE = INSTANCE.registerBlockWithItem("fuel_engine",
                props -> new FuelEngineBlock(props.mapColor(MapColor.METAL)
                    .strength(5.0f).sound(SoundType.METAL).noOcclusion().isRedstoneConductor((s, w, p) -> false).requiresCorrectToolForDrops()));
            CREATIVE_ENGINE = INSTANCE.registerBlockWithItem("creative_engine",
                props -> new CreativeEngineBlock(props.mapColor(MapColor.COLOR_MAGENTA)
                    .strength(5.0f).sound(SoundType.STONE).noOcclusion().isRedstoneConductor((s, w, p) -> false)));
            CREATIVE_SINK = INSTANCE.registerBlockWithItem("creative_sink",
                props -> new CreativeSinkBlock(props.mapColor(MapColor.COLOR_PURPLE)
                    .strength(5.0f).sound(SoundType.STONE)));
            BASIC_BATTERY = registerBattery("basic_battery", BatteryTier.BASIC);
            CONDUCTIVE_BATTERY = registerBattery("conductive_battery", BatteryTier.CONDUCTIVE);
            RESONANT_BATTERY = registerBattery("resonant_battery", BatteryTier.RESONANT);
            DEEP_BATTERY = registerBattery("deep_battery", BatteryTier.DEEP);
            BASIC_CABLE = registerCable("basic_cable", CableTier.BASIC, SoundType.COPPER);
            CONDUCTIVE_CABLE = registerCable("conductive_cable", CableTier.CONDUCTIVE, SoundType.METAL);
            RESONANT_CABLE = registerCable("resonant_cable", CableTier.RESONANT, SoundType.AMETHYST);
            DEEP_CABLE = registerCable("deep_cable", CableTier.DEEP, SoundType.SCULK);
        }

        /**
         * Every tier shares one housing, so only the tier differs. The map color stays the housing's
         * blue rather than the accent material's — what a player sees from above is the shell.
         */
        private static Block registerBattery(String name, BatteryTier tier) {
            return INSTANCE.registerBlockWithItem(name,
                    props -> new BatteryBlock(props.mapColor(MapColor.TERRACOTTA_BLUE)
                        .strength(3.0f).sound(SoundType.METAL).requiresCorrectToolForDrops(), tier),
                    BatteryBlockItem::new);
        }

        /** Map color stays NONE — a cable is a thin strand, and drawing it would hide the ground. */
        private static Block registerCable(String name, CableTier tier, SoundType soundType) {
            return INSTANCE.registerBlockWithItem(name,
                    props -> new CableBlock(
                        props.mapColor(MapColor.NONE).strength(0.3f).sound(soundType).noOcclusion().dynamicShape(),
                        tier));
        }
    }

    public static final class ENTITY {
        private ENTITY() {}

        public static BlockEntityType<StirlingEngineBlockEntity> STIRLING_ENGINE_BLOCK_ENTITY;
        public static BlockEntityType<ReactionEngineBlockEntity> REACTION_ENGINE_BLOCK_ENTITY;
        public static BlockEntityType<MagmaticEngineBlockEntity> MAGMATIC_ENGINE_BLOCK_ENTITY;
        public static BlockEntityType<SteamEngineBlockEntity> STEAM_ENGINE_BLOCK_ENTITY;
        public static BlockEntityType<FuelEngineBlockEntity> FUEL_ENGINE_BLOCK_ENTITY;
        public static BlockEntityType<CreativeEngineBlockEntity> CREATIVE_ENGINE_BLOCK_ENTITY;
        public static BlockEntityType<CreativeSinkBlockEntity> CREATIVE_SINK_BLOCK_ENTITY;
        public static BlockEntityType<BatteryBlockEntity> BATTERY_BLOCK_ENTITY;
        public static BlockEntityType<CableBlockEntity> CABLE_BLOCK_ENTITY;

        static void register() {
            STIRLING_ENGINE_BLOCK_ENTITY =
                INSTANCE.registerBlockEntity("stirling_engine", StirlingEngineBlockEntity::new, BLOCK.STIRLING_ENGINE);
            REACTION_ENGINE_BLOCK_ENTITY =
                INSTANCE.registerBlockEntity("reaction_engine", ReactionEngineBlockEntity::new, BLOCK.REACTION_ENGINE);
            MAGMATIC_ENGINE_BLOCK_ENTITY =
                INSTANCE.registerBlockEntity("magmatic_engine", MagmaticEngineBlockEntity::new, BLOCK.MAGMATIC_ENGINE);
            STEAM_ENGINE_BLOCK_ENTITY =
                INSTANCE.registerBlockEntity("steam_engine", SteamEngineBlockEntity::new, BLOCK.STEAM_ENGINE);
            FUEL_ENGINE_BLOCK_ENTITY =
                INSTANCE.registerBlockEntity("fuel_engine", FuelEngineBlockEntity::new, BLOCK.FUEL_ENGINE);
            CREATIVE_ENGINE_BLOCK_ENTITY =
                INSTANCE.registerBlockEntity("creative_engine", CreativeEngineBlockEntity::new, BLOCK.CREATIVE_ENGINE);
            CREATIVE_SINK_BLOCK_ENTITY =
                INSTANCE.registerBlockEntity("creative_sink", CreativeSinkBlockEntity::new, BLOCK.CREATIVE_SINK);
            BATTERY_BLOCK_ENTITY =
                INSTANCE.registerBlockEntity("battery", BatteryBlockEntity::new,
                        BLOCK.BASIC_BATTERY, BLOCK.CONDUCTIVE_BATTERY,
                        BLOCK.RESONANT_BATTERY, BLOCK.DEEP_BATTERY);
            CABLE_BLOCK_ENTITY =
                INSTANCE.registerBlockEntity("cable", CableBlockEntity::new,
                        BLOCK.BASIC_CABLE, BLOCK.CONDUCTIVE_CABLE,
                        BLOCK.RESONANT_CABLE, BLOCK.DEEP_CABLE);
        }
    }

    public static final class ALIAS {
        private ALIAS() {}

        static void register() {
            // The cable line moved from material names onto the ladder's tier adjectives, so every
            // id changed even where the tier did not. Copper and Gold keep their rates and become
            // Basic and Conductive; Ender becomes Deep and is re-rated 120 -> 240 RF/t, which is
            // safe because a cable holds no state -- there is nothing to clamp or lose.
            //
            // The block entity type is registered as "cable" and shared by every tier, so it never
            // carried a tier-specific id and needs no alias.
            bridge("copper_cable", BLOCK.BASIC_CABLE);
            bridge("gold_cable", BLOCK.CONDUCTIVE_CABLE);
            bridge("ender_cable", BLOCK.DEEP_CABLE);

            // The single untiered Battery becomes the Basic tier, which keeps its exact capacity and
            // throughput. The alias target is chosen by *storage parity*, not recipe parity: a saved
            // battery's stored energy rides along in block_entity_data, so pointing it at a smaller
            // tier would silently clamp and destroy it.
            //
            // The block entity type keeps its own "battery" id and needs no alias -- only the block
            // and item ids moved.
            bridge("battery", BLOCK.BASIC_BATTERY);
        }

        private static void bridge(String name, Block block) {
            INSTANCE.registerBlockAlias("power/" + name, block);
            INSTANCE.registerItemAlias("power/" + name, block.asItem());
        }
    }

    public static final class SCREEN {
        private SCREEN() {}

        public static MenuType<StirlingEngineScreenHandler> STIRLING_ENGINE;
        public static MenuType<ReactionEngineScreenHandler> REACTION_ENGINE;
        public static MenuType<MagmaticEngineScreenHandler> MAGMATIC_ENGINE;
        public static MenuType<SteamEngineScreenHandler> STEAM_ENGINE;
        public static MenuType<FuelEngineScreenHandler> FUEL_ENGINE;

        static void register() {
            STIRLING_ENGINE = INSTANCE.registerMenuType("stirling_engine", StirlingEngineScreenHandler::new);
            REACTION_ENGINE = INSTANCE.registerMenuType("reaction_engine", ReactionEngineScreenHandler::new);
            MAGMATIC_ENGINE = INSTANCE.registerMenuType("magmatic_engine", MagmaticEngineScreenHandler::new);
            STEAM_ENGINE = INSTANCE.registerMenuType("steam_engine", SteamEngineScreenHandler::new);
            FUEL_ENGINE = INSTANCE.registerMenuType("fuel_engine", FuelEngineScreenHandler::new);
        }
    }

    public static final class RECIPE {
        private RECIPE() {}

        public static RecipeType<ReactionRecipe> REACTION_RECIPE_TYPE;
        public static RecipeSerializer<ReactionRecipe> REACTION_RECIPE_SERIALIZER;
        public static RecipeBookCategory REACTION_CATEGORY;

        static void register() {
            REACTION_RECIPE_TYPE = Registry.register(
                    BuiltInRegistries.RECIPE_TYPE,
                    LogisticsMod.modId("reaction").toIdentifier(),
                    new RecipeType<ReactionRecipe>() {
                        @Override
                        public String toString() {
                            return "logistics:reaction";
                        }
                    });
            REACTION_RECIPE_SERIALIZER = Registry.register(
                    BuiltInRegistries.RECIPE_SERIALIZER,
                    LogisticsMod.modId("reaction").toIdentifier(),
                    ReactionRecipeSerializer.INSTANCE);
            REACTION_CATEGORY = Registry.register(
                    BuiltInRegistries.RECIPE_BOOK_CATEGORY,
                    LogisticsMod.modId("reaction").toIdentifier(),
                    new RecipeBookCategory());
        }
    }

    public static final class CREATIVE {
        public static final LogisticsCreativeTab TAB = LogisticsCreativeTab.create(
            LogisticsMod.modId("3_power"),
            Component.translatable("itemGroup.logistics.3_power"),
            () -> new ItemStack(BLOCK.STIRLING_ENGINE)
        );

        private CREATIVE() {}

        static void register() {
            TAB.add(BLOCK.STIRLING_ENGINE);
            TAB.add(BLOCK.REACTION_ENGINE);
            TAB.add(BLOCK.MAGMATIC_ENGINE);
            TAB.add(BLOCK.STEAM_ENGINE);
            TAB.add(BLOCK.FUEL_ENGINE);
            TAB.add(BLOCK.CREATIVE_ENGINE);
            TAB.add(BLOCK.CREATIVE_SINK);
            TAB.add(BLOCK.BASIC_BATTERY);
            TAB.add(BLOCK.CONDUCTIVE_BATTERY);
            TAB.add(BLOCK.RESONANT_BATTERY);
            TAB.add(BLOCK.DEEP_BATTERY);
            TAB.add(BLOCK.BASIC_CABLE);
            TAB.add(BLOCK.CONDUCTIVE_CABLE);
            TAB.add(BLOCK.RESONANT_CABLE);
            TAB.add(BLOCK.DEEP_CABLE);
            CreativeTabRegistrar.INSTANCE.registerTab(TAB);
        }
    }
}
