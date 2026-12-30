package tech.syren_dev.mod.vwam.data;

public final class DataKeys {
    private DataKeys() {}

    public static final class ItemRegistryFile {
        public static final String COMMENT = "_comment";
        public static final String ITEMS = "items";

        private ItemRegistryFile() {}
    }

    public static final class ItemDefinition {
        public static final String VALUE = "value";
        public static final String EXPERIENCE = "experience";
        public static final String VARIANTS = "variants";
        public static final String PRIORITY = "priority";
        public static final String MATCH = "match";
        public static final String FUNCTIONS = "functions";

        private ItemDefinition() {}
    }

    public static final class ItemExtensionsFile {
        public static final String EXTENSIONS = "extensions";

        private ItemExtensionsFile() {}
    }

    public static final class ItemMatch {
        public static final String ENCHANTED = "enchanted";
        public static final String ENCHANTMENTS = "enchantments";
        public static final String CUSTOM_NAME = "customName";
        public static final String LORE = "lore";

        private ItemMatch() {}
    }

    public static final class ProfessionRegistryFile {
        public static final String PROFESSIONS = "professions";

        private ProfessionRegistryFile() {}
    }

    public static final class ProfessionFile {
        public static final String PROFESSION = "profession";
        public static final String DISPLAY_NAME = "display_name";
        public static final String DESCRIPTION = "description";
        public static final String WORKSTATION_BLOCK = "workstation_block";
        public static final String ENABLED = "enabled";
        public static final String LEVEL = "level";
        public static final String TRADES = "trades";
        public static final String BUY_TRADES = "buy_trades";
        public static final String SELL_TRADES = "sell_trades";
        public static final String SERVICES = "services";
        public static final String MERCHANT = "merchant";
        public static final String WORKSTATION = "workstation";

        private ProfessionFile() {}
    }

    public static final class Trade {
        public static final String ID = "id";
        public static final String ITEM = "item";
        public static final String COUNT = "count";
        public static final String REPUTATION_BUY = "reputation_buy";
        public static final String REPUTATION_SELL = "reputation_sell";
        public static final String MIN_REPUTATION = "min_reputation";
        public static final String LEVEL = "level";
        public static final String OUTPUT_TYPE = "output_type";
        public static final String OUTPUT_SPELL = "output_spell";
        public static final String OUTPUT_SPELL_LEVEL = "output_spell_level";
        public static final String OUTPUT_CLASS = "output_class";
        public static final String OUTPUT_METHOD = "output_method";
        public static final String OUTPUT_ARGS = "output_args";

        private Trade() {}
    }

    public static final class Service {
        public static final String TYPE = "type";
        public static final String PRICE = "price";
        public static final String COOLDOWN_HOURS = "cooldown_hours";
        public static final String MIN_REPUTATION = "min_reputation";
        public static final String MIN_LEVEL = "min_level";
        public static final String MAX_LEVEL = "max_level";
        public static final String PARAMS = "params";

        private Service() {}
    }

    public static final class OutputType {
        public static final String IRONS_SCROLL = "irons_spellbooks_scroll";
        public static final String REFLECT_STATIC = "reflect_static";
        public static final String NBT_MERGE = "nbt_merge";

        private OutputType() {}
    }

    public static final class OutputArgs {
        public static final String SPELL_ID = "spell_id";
        public static final String LEVEL = "level";
        public static final String SNBT = "snbt";

        private OutputArgs() {}
    }

    public static final class WorkstationFile {
        public static final String BLOCK = "block";
        public static final String DISPLAY_NAME = "display_name";
        public static final String IS_POI = "is_poi";

        private WorkstationFile() {}
    }

    public static final class WorkshopDefinitionFile {
        public static final String PRIMARY_BLOCK = "primary_block";
        public static final String DISPLAY_NAME = "display_name";
        public static final String SUPPORT_WORKSTATION_COUNT = "support_workstation_count";
        public static final String STORAGE_REQUIREMENT = "storage_requirement";
        public static final String MAX_DISTANCE_TO_SUPPORT = "max_distance_to_support";
        public static final String MAX_DISTANCE_TO_STORAGE = "max_distance_to_storage";
        public static final String MIN_LIGHT_LEVEL = "min_light_level";
        public static final String CLEAR_RADIUS_REQUIRED = "clear_radius_required";
        public static final String MAX_NEARBY_WORKSTATIONS = "max_nearby_workstations";
        public static final String TRACK_QUALITY = "track_quality";
        public static final String QUALITY_TIERS = "quality_tiers";
        public static final String QUALITY_LEVEL = "quality_level";
        public static final String MAX_AVG_DISTANCE = "max_avg_distance";
        public static final String PRODUCTION_MULTIPLIER = "production_multiplier";
        public static final String TRACK_BEAUTY = "track_beauty";
        public static final String DECORATIONS = "decorations";
        public static final String BEAUTY_VALUE = "beauty_value";

        private WorkshopDefinitionFile() {}
    }

    public static final class VillageFile {
        public static final String DISPLAY_NAME = "display_name";
        public static final String BASE_STOCK_AMOUNT = "base_stock_amount";
        public static final String DEMAND_THRESHOLD = "demand_threshold";
        public static final String SURPLUS_THRESHOLD = "surplus_threshold";
        public static final String DEMAND_PRICE_MULTIPLIER = "demand_price_multiplier";
        public static final String SURPLUS_PRICE_MULTIPLIER = "surplus_price_multiplier";
        public static final String INITIAL_REPUTATION = "initial_reputation";
        public static final String MAX_REPUTATION = "max_reputation";
        public static final String MIN_REPUTATION = "min_reputation";
        public static final String TRADE_REPUTATION_GAIN = "trade_reputation_gain";
        public static final String HOSTILE_THRESHOLD = "hostile_threshold";
        public static final String FRIENDLY_THRESHOLD = "friendly_threshold";
        public static final String TRADE_DISCOUNT_PER_STEP = "trade_discount_per_step";
        public static final String HERO_BUFF_MULTIPLIER = "hero_buff_multiplier";
        public static final String HERO_BUFF_DURATION_HOURS = "hero_buff_duration_hours";
        public static final String VILLAGE_DETECTION_RADIUS = "village_detection_radius";
        public static final String ENABLE_RANDOM_VILLAGER_NAMES = "enable_random_villager_names";
        public static final String ENABLE_RANDOM_VILLAGE_NAMES = "enable_random_village_names";

        private VillageFile() {}
    }

    public static final class VillagerNamesFile {
        public static final String FIRST_NAMES = "first_names";
        public static final String LAST_NAMES = "last_names";
        public static final String SUFFIXES = "suffixes";
        public static final String BASE_SUFFIX_CHANCE = "base_suffix_chance";
        public static final String INHERITED_SUFFIX_CHANCE = "inherited_suffix_chance";

        private VillagerNamesFile() {}
    }

    public static final class VillageNamePartsFile {
        public static final String DEFAULT = "default";
        public static final String BIOME_PARTS = "biome_parts";
        public static final String FEATURE_PARTS = "feature_parts";
        public static final String PREFIXES = "prefixes";
        public static final String CORES = "cores";
        public static final String SUFFIXES = "suffixes";

        private VillageNamePartsFile() {}
    }

    public static final class VillageEntitiesFile {
        public static final String VILLAGER_ENTITIES = "villager_entities";

        private VillageEntitiesFile() {}
    }

    public static final class WorkshopSpaceFile {
        public static final String FREE_SPACE_BYPASS_BLOCKS = "free_space_bypass_blocks";

        private WorkshopSpaceFile() {}
    }

    public static final class ReputationEventsFile {
        public static final String REPUTATION_EVENTS = "reputation_events";

        private ReputationEventsFile() {}
    }

    public static final class ReputationTriggersFile {
        public static final String RULES = "rules";
        public static final String ID = "id";
        public static final String HOOK = "hook";
        public static final String REPUTATION_CHANGE = "reputation_change";
        public static final String MULTIPLIER = "multiplier";
        public static final String MULTIPLIER_CONTEXT = "multiplier_context";
        public static final String ENABLED = "enabled";

        private ReputationTriggersFile() {}
    }

    public static final class GlobalScheduleFile {
        public static final String SLEEP_START = "sleep_start";
        public static final String SLEEP_END = "sleep_end";
        public static final String WORK_START = "work_start";
        public static final String WORK_END = "work_end";
        public static final String SOCIAL_START = "social_start";
        public static final String SOCIAL_END = "social_end";

        private GlobalScheduleFile() {}
    }

    public static final class ProfessionWorkScheduleFile {
        public static final String DEFAULT_ACTIONS = "default_actions";
        public static final String PROFESSIONS = "professions";
        public static final String ID = "id";
        public static final String TYPE = "type";
        public static final String ITEM = "item";
        public static final String AMOUNT = "amount";
        public static final String INTERVAL_TICKS = "interval_ticks";
        public static final String MIN_LEVEL = "min_level";
        public static final String MAX_LEVEL = "max_level";
        public static final String WORK_WINDOW_START = "work_window_start";
        public static final String WORK_WINDOW_END = "work_window_end";
        public static final String AMOUNT_PER_LEVEL = "amount_per_level";
        public static final String INTERVAL_REDUCTION_TICKS_PER_LEVEL = "interval_reduction_ticks_per_level";
        public static final String APPLY_WORKSHOP_QUALITY = "apply_workshop_quality";
        public static final String MIN_INTERVAL_TICKS = "min_interval_ticks";

        private ProfessionWorkScheduleFile() {}
    }

    public static final class ProfessionProductionRulesFile {
        public static final String PROFESSIONS = "professions";
        public static final String EXPECTED_WORKSTATION = "expected_workstation";
        public static final String SCAN_RADIUS = "scan_radius";
        public static final String NEARBY_CROP_BLOCKS = "nearby_crop_blocks";
        public static final String MIN_NEARBY_CROPS = "min_nearby_crops";
        public static final String REQUIRED_ENTITIES = "required_entities";
        public static final String WATER_REQUIREMENT = "water_requirement";
        public static final String SIZE_X = "size_x";
        public static final String SIZE_Z = "size_z";
        public static final String DEPTH = "depth";
        public static final String MIN_WATER_BLOCKS = "min_water_blocks";
        public static final String OUTPUT_REQUIRED_ENTITY = "output_required_entity";
        public static final String OUTPUT_SEED_ITEM = "output_seed_item";

        private ProfessionProductionRulesFile() {}
    }

    public static final class MerchantIntegrationsFile {
        public static final String MERCHANTS = "merchants";
        public static final String ENTITY = "entity";
        public static final String PROFILE_PREFIX = "profile_prefix";
        public static final String PROFESSION_ID = "profession_id";
        public static final String USE_LIVE_OFFERS = "use_live_offers";

        private MerchantIntegrationsFile() {}
    }

    public static final class ProfessionMerchantFile {
        public static final String ENTITY = "entity";
        public static final String PROFILE_PREFIX = "profile_prefix";
        public static final String PROFESSION_ID = "profession_id";
        public static final String USE_LIVE_OFFERS = "use_live_offers";

        private ProfessionMerchantFile() {}
    }

    public static final class ProfessionWorkstationFile {
        public static final String DISPLAY_NAME = "display_name";
        public static final String IS_POI = "is_poi";

        private ProfessionWorkstationFile() {}
    }

    public static final class VillagerExperienceFile {
        public static final String DESCRIPTION = "description";
        public static final String MAX_LEVEL = "max_level";
        public static final String BASE_XP = "base_xp";
        public static final String EXPONENT = "exponent";
        public static final String EXPERIENCE_PER_TRADE = "experience_per_trade";

        private VillagerExperienceFile() {}
    }

    public static final class VillagerLevelRanksFile {
        public static final String LEVEL_RANKS = "level_ranks";

        private VillagerLevelRanksFile() {}
    }

    public static final class ProductionRecipeFile {
        public static final String RECIPE_ID = "recipe_id";
        public static final String MIN_LEVEL = "min_level";
        public static final String OUTPUT_ITEM = "output_item";
        public static final String OUTPUT_QUANTITY = "output_quantity";
        public static final String MAX_STOCK = "max_stock";
        public static final String PRIORITY = "priority";
        public static final String BASE_PRODUCTION_HOURS = "base_production_hours";
        public static final String GENERATION_TIME_HOURS = "generation_time_hours";
        public static final String INGREDIENTS = "ingredients";
        public static final String ITEM = "item";
        public static final String QUANTITY = "quantity";

        private ProductionRecipeFile() {}
    }
}
