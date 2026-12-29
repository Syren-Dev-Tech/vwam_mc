package tech.syren_dev.mod.vwam.village;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tech.syren_dev.mod.vwam.data.RegistryHandler;
import tech.syren_dev.mod.vwam.data.VillageConfiguration;
import tech.syren_dev.mod.vwam.data.VillageNamePartsConfig;
import tech.syren_dev.mod.vwam.data.VillagerNameConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public final class NamingService {
    private static final Logger LOGGER = LoggerFactory.getLogger("VillageNamingService");
    private static final long SLOW_OPERATION_WARN_MS = 100L;

    private NamingService() {}

    public static void assignRandomVillagerNameIfNeeded(Villager villager) {
        if (villager.hasCustomName()) {
            LOGGER.debug("Skipped random naming for villager {}: already has custom name '{}'", villager.getId(), villager.getCustomName() != null ? villager.getCustomName().getString() : "<null>");
            return;
        }
        if (!isRandomVillagerNamingEnabled(villager)) {
            LOGGER.debug("Skipped random naming for villager {}: disabled by config", villager.getId());
            return;
        }

        VillagerNameConfig config = RegistryHandler.getInstance().getVillagerNameConfig();
        Random random = new Random(villager.getUUID().getLeastSignificantBits() ^ villager.getUUID().getMostSignificantBits());

        String name = config.randomFirstName(random) + " " + config.randomLastName(random);
        villager.setCustomName(Component.literal(name));
        LOGGER.debug("Assigned random villager name '{}' to villager {}", name, villager.getId());
    }

    public static void assignChildName(Villager child, Villager parentA, Villager parentB) {
        if (child.hasCustomName()) {
            LOGGER.debug("Skipped child naming for villager {}: already named", child.getId());
            return;
        }
        if (!isRandomVillagerNamingEnabled(parentA)) {
            LOGGER.debug("Skipped child naming for villager {}: disabled by config", child.getId());
            return;
        }

        VillagerNameConfig config = RegistryHandler.getInstance().getVillagerNameConfig();
        Random random = new Random(child.getUUID().getMostSignificantBits() ^ System.nanoTime());

        ParsedName parentAName = ParsedName.parse(parentA, config);
        ParsedName parentBName = ParsedName.parse(parentB, config);

        String childFirst = config.randomFirstName(random);
        String childLast = pickLastName(parentAName, parentBName, config, random);

        ParsedName inheritedSource = random.nextBoolean() ? parentAName : parentBName;
        String suffix = null;
        if (inheritedSource.suffixLevel > 0) {
            if (config.rollInheritedSuffix(random)) {
                suffix = toRoman(Math.min(inheritedSource.suffixLevel + 1, 10));
            }
        } else if (config.rollBaseSuffix(random)) {
            suffix = "II";
        }

        String full = suffix == null ? childFirst + " " + childLast : childFirst + " " + childLast + " " + suffix;
        child.setCustomName(Component.literal(full));
        LOGGER.debug("Assigned child villager name '{}' to villager {} (parents: {}, {})", full, child.getId(), parentA.getId(), parentB.getId());
    }

    public static void assignRandomVillageEntityNameIfNeeded(LivingEntity entity) {
        if (entity instanceof Villager villager) {
            assignRandomVillagerNameIfNeeded(villager);
            return;
        }
        if (entity.hasCustomName()) {
            return;
        }
        if (!isRandomVillageEntityNamingEnabled(entity)) {
            return;
        }

        VillagerNameConfig config = RegistryHandler.getInstance().getVillagerNameConfig();
        Random random = new Random(entity.getUUID().getLeastSignificantBits() ^ entity.getUUID().getMostSignificantBits());
        String name = config.randomFirstName(random) + " " + config.randomLastName(random);
        entity.setCustomName(Component.literal(name));
        entity.setCustomNameVisible(false);
        LOGGER.debug("Assigned random village-entity name '{}' to entity {} ({})", name, entity.getId(), entity.getType());
    }

    public static String generateVillageName(ServerLevel level, BlockPos center, String fallback) {
        VillageConfiguration defaultConfig = RegistryHandler.getInstance()
                .getVillageConfiguration(ResourceLocation.fromNamespaceAndPath("vwam", "default"))
                .orElse(null);

        if (defaultConfig != null && !defaultConfig.isRandomVillageNamesEnabled()) {
            LOGGER.debug("Random village naming disabled; using fallback '{}' at {}", fallback, center);
            return fallback;
        }

        VillageNamePartsConfig partsConfig = RegistryHandler.getInstance().getVillageNamePartsConfig();
        String biomePath = level.getBiome(center).unwrapKey().map(key -> key.location().getPath()).orElse("plains");
        String biomeKey = biomePath.toLowerCase(Locale.ROOT);

        long featureStartNs = System.nanoTime();
        List<String> features = detectNearbyFeatures(level, center, biomeKey);
        long featureMs = (System.nanoTime() - featureStartNs) / 1_000_000L;
        if (featureMs > SLOW_OPERATION_WARN_MS) {
            LOGGER.warn("Slow village feature detection: {} ms at {}", featureMs, center);
        }

        List<String> prefixes = new ArrayList<>(partsConfig.defaults().prefixes);
        List<String> cores = new ArrayList<>(partsConfig.defaults().cores);
        List<String> suffixes = new ArrayList<>(partsConfig.defaults().suffixes);

        for (var entry : partsConfig.biomeParts().entrySet()) {
            if (biomeKey.contains(entry.getKey())) {
                prefixes.addAll(entry.getValue().prefixes);
                cores.addAll(entry.getValue().cores);
                suffixes.addAll(entry.getValue().suffixes);
            }
        }

        for (String feature : features) {
            VillageNamePartsConfig.NameParts p = partsConfig.featureParts().get(feature);
            if (p != null) {
                prefixes.addAll(p.prefixes);
                cores.addAll(p.cores);
                suffixes.addAll(p.suffixes);
            }
        }

        if (prefixes.isEmpty() || cores.isEmpty() || suffixes.isEmpty()) {
            LOGGER.debug("Village name pools empty; using fallback '{}' at {}", fallback, center);
            return fallback;
        }

        Random random = new Random(center.asLong() ^ level.getSeed());
        String prefix = prefixes.get(random.nextInt(prefixes.size()));
        String core = cores.get(random.nextInt(cores.size()));
        String suffix = suffixes.get(random.nextInt(suffixes.size()));

        String name = prefix + " " + core + suffix;
        LOGGER.debug("Generated village name '{}' at {} (biome='{}', features={})", name, center, biomeKey, features);
        return name;
    }

    private static boolean isRandomVillagerNamingEnabled(Villager villager) {
        String villageId = VillageDetector.getVillageId(villager);
        VillageConfiguration config = null;
        if (villageId != null && !villageId.isEmpty()) {
            config = RegistryHandler.getInstance().getVillageConfiguration(ResourceLocation.fromNamespaceAndPath("vwam", villageId)).orElse(null);
        }
        if (config == null) {
            config = RegistryHandler.getInstance().getVillageConfiguration(ResourceLocation.fromNamespaceAndPath("vwam", "default")).orElse(null);
        }
        return config == null || config.isRandomVillagerNamesEnabled();
    }

    private static boolean isRandomVillageEntityNamingEnabled(LivingEntity entity) {
        String villageId = VillageLocationRegistry.getInstance().getVillageId(entity);
        VillageConfiguration config = null;
        if (villageId != null && !villageId.isEmpty()) {
            config = RegistryHandler.getInstance().getVillageConfiguration(ResourceLocation.fromNamespaceAndPath("vwam", villageId)).orElse(null);
        }
        if (config == null) {
            config = RegistryHandler.getInstance().getVillageConfiguration(ResourceLocation.fromNamespaceAndPath("vwam", "default")).orElse(null);
        }
        return config == null || config.isRandomVillagerNamesEnabled();
    }

    private static String pickLastName(ParsedName a, ParsedName b, VillagerNameConfig config, Random random) {
        List<String> options = new ArrayList<>();
        if (a.lastName != null && !a.lastName.isBlank()) {
            options.add(a.lastName);
        }
        if (b.lastName != null && !b.lastName.isBlank()) {
            options.add(b.lastName);
        }
        if (!options.isEmpty()) {
            return options.get(random.nextInt(options.size()));
        }
        return config.randomLastName(random);
    }

    private static List<String> detectNearbyFeatures(ServerLevel level, BlockPos center, String biomeKey) {
        List<String> features = new ArrayList<>();

        if (biomeKey.contains("river")) {
            features.add("river");
        }
        if (biomeKey.contains("mountain") || biomeKey.contains("peak") || biomeKey.contains("hills")) {
            features.add("mountain");
        }

        int water = 0;
        int leaves = 0;
        int samples = 0;
        int minH = Integer.MAX_VALUE;
        int maxH = Integer.MIN_VALUE;

        int radius = 20;
        for (int dx = -radius; dx <= radius; dx += 4) {
            for (int dz = -radius; dz <= radius; dz += 4) {
                BlockPos top = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, center.offset(dx, 0, dz));
                int y = top.getY();
                minH = Math.min(minH, y);
                maxH = Math.max(maxH, y);

                BlockState state = level.getBlockState(top.below());
                if (state.is(Blocks.WATER)) {
                    water++;
                }
                if (state.is(Blocks.OAK_LEAVES) || state.is(Blocks.BIRCH_LEAVES) || state.is(Blocks.SPRUCE_LEAVES)
                        || state.is(Blocks.JUNGLE_LEAVES) || state.is(Blocks.DARK_OAK_LEAVES) || state.is(Blocks.ACACIA_LEAVES)
                        || state.is(Blocks.MANGROVE_LEAVES) || state.is(Blocks.CHERRY_LEAVES)) {
                    leaves++;
                }
                samples++;
            }
        }

        if (samples > 0) {
            if ((double) water / samples > 0.18 && !features.contains("river")) {
                features.add("lake");
            }
            if ((double) leaves / samples > 0.20) {
                features.add("forest");
            }
        }

        if ((maxH - minH) >= 26 && !features.contains("mountain")) {
            features.add("mountain");
        }

        return features;
    }

    private static String toRoman(int value) {
        if (value < 2) {
            return "II";
        }
        return tech.syren_dev.mod.vwam.villager.RomanNumerals.toRoman(value);
    }

    private static class ParsedName {
        final String lastName;
        final int suffixLevel;

        private ParsedName(String lastName, int suffixLevel) {
            this.lastName = lastName;
            this.suffixLevel = suffixLevel;
        }

        static ParsedName parse(Villager villager, VillagerNameConfig config) {
            if (!villager.hasCustomName()) {
                return new ParsedName(null, 0);
            }
            String raw = villager.getCustomName().getString().trim();
            if (raw.isEmpty()) {
                return new ParsedName(null, 0);
            }

            String[] parts = raw.split("\\s+");
            if (parts.length < 2) {
                return new ParsedName(null, 0);
            }

            String maybeSuffix = parts[parts.length - 1];
            int suffixLevel = romanToInt(maybeSuffix);
            String lastName = suffixLevel > 0 ? parts[parts.length - 2] : parts[parts.length - 1];

            // Accept configured suffixes even if not parseable, but don't increment unknown ones.
            if (suffixLevel == 0 && config.getSuffixes().stream().anyMatch(s -> s.equalsIgnoreCase(maybeSuffix))) {
                suffixLevel = 2;
            }

            return new ParsedName(lastName, suffixLevel);
        }

        private static int romanToInt(String roman) {
            return tech.syren_dev.mod.vwam.villager.RomanNumerals.fromRoman(roman);
        }
    }
}
