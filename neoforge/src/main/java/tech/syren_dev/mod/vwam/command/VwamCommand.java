package tech.syren_dev.mod.vwam.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import tech.syren_dev.lib.cmdit.CommandBuilders;
import tech.syren_dev.lib.cmdit.chat.ClickAction;
import tech.syren_dev.mod.vwam.data.RegistryHandler;
import tech.syren_dev.mod.vwam.village.VillageDetector;
import tech.syren_dev.mod.vwam.village.VillageLocationRegistry;
import tech.syren_dev.mod.vwam.village.VillageManager;
import tech.syren_dev.mod.vwam.villager.VillagerExperienceManager;
import tech.syren_dev.mod.vwam.villager.VillagerRoutineManager;
import tech.syren_dev.mod.vwam.villager.VillagerRoutineStatus;
import tech.syren_dev.mod.vwam.workshop.WorkshopManager;
import tech.syren_dev.mod.vwam.workshop.WorkshopState;
import tech.syren_dev.mod.vwam.workshop.WorkshopValidationResult;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class VwamCommand {
    private static final String SERVICE_COOLDOWN_PREFIX = "VWAM_Service_";

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(
                Commands.literal("vwam")
                        .requires(cs -> cs.hasPermission(2))
                        .executes(VwamCommand::openMenu)
                        .then(Commands.literal("villages")
                                .executes(ctx -> listVillages(ctx, 1))
                                .then(Commands.argument("page", IntegerArgumentType.integer(1))
                                        .executes(ctx -> listVillages(ctx, IntegerArgumentType.getInteger(ctx, "page")))))
                        .then(Commands.literal("village")
                                .then(Commands.argument("village_id", StringArgumentType.word())
                                        .executes(ctx -> showVillageInfo(ctx, StringArgumentType.getString(ctx, "village_id")))))
                        .then(Commands.literal("villager")
                                .then(Commands.argument("target", EntityArgument.entity())
                                        .executes(VwamCommand::showVillagerStats))
                                .then(Commands.literal("reset_cooldowns")
                                        .then(Commands.argument("target", EntityArgument.entity())
                                                .executes(VwamCommand::resetVillagerCooldowns)))
                                .then(Commands.literal("validate_workshop")
                                        .then(Commands.argument("target", EntityArgument.entity())
                                                .executes(VwamCommand::forceValidateWorkshop))))
                        .then(Commands.literal("stockpile")
                                .then(Commands.literal("add")
                                        .then(Commands.argument("village_id", StringArgumentType.word())
                                                .then(Commands.argument("item", ResourceLocationArgument.id())
                                                        .then(Commands.argument("amount", IntegerArgumentType.integer(1))
                                                                .executes(ctx -> adjustStockpile(ctx, true))))))
                                .then(Commands.literal("remove")
                                        .then(Commands.argument("village_id", StringArgumentType.word())
                                                .then(Commands.argument("item", ResourceLocationArgument.id())
                                                        .then(Commands.argument("amount", IntegerArgumentType.integer(1))
                                                                .executes(ctx -> adjustStockpile(ctx, false)))))))
                        .then(Commands.literal("workshop")
                                .then(Commands.literal("check")
                                        .then(Commands.argument("target", EntityArgument.entity())
                                                .executes(VwamCommand::checkWorkshop)))
                                .then(Commands.literal("validate")
                                        .then(Commands.argument("target", EntityArgument.entity())
                                                .executes(VwamCommand::forceValidateWorkshop))))
        );
    }

    private static int openMenu(CommandContext<CommandSourceStack> ctx) {
        var menu = CommandBuilders.menu()
                .title("VWAM Admin Commands")
                .option(ClickAction.runCommand("[List Villages]", "/vwam villages 1").withColor(0x55FFFF))
                .option(ClickAction.suggestCommand("[Village Info]", "/vwam village ").withColor(0xFFFF55))
                .option(ClickAction.suggestCommand("[Villager Stats]", "/vwam villager @e[type=minecraft:villager,limit=1,sort=nearest]").withColor(0xAAFFAA))
                .option(ClickAction.suggestCommand("[Add Stockpile Item]", "/vwam stockpile add ").withColor(0x55FF55))
                .option(ClickAction.suggestCommand("[Remove Stockpile Item]", "/vwam stockpile remove ").withColor(0xFFAA55))
                .option(ClickAction.suggestCommand("[Reset Service Cooldowns]", "/vwam villager reset_cooldowns @e[type=minecraft:villager,limit=1,sort=nearest]").withColor(0xFF5555))
                .option(ClickAction.suggestCommand("[Validate Workshop]", "/vwam workshop validate @e[type=minecraft:villager,limit=1,sort=nearest]").withColor(0xAAAAFF))
                .build();

        ctx.getSource().sendSuccess(() -> menu, false);
        return 1;
    }

    private static int listVillages(CommandContext<CommandSourceStack> ctx, int page) {
        Map<String, VillageLocationRegistry.VillageData> villages = VillageLocationRegistry.getInstance().getAllVillages(ctx.getSource().getServer().overworld());

        if (villages.isEmpty()) {
            ctx.getSource().sendFailure(Component.literal("No saved villages were found."));
            return 0;
        }

        var paginator = CommandBuilders.pagination()
                .title("Saved Villages")
                .pageSize(8)
                .navigationCommandTemplate("/vwam villages {page}");

        villages.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> {
                    var data = entry.getValue();
                    var row = ClickAction.runCommand("- " + data.displayName + " [" + data.villageId + "]", "/vwam village " + data.villageId)
                            .withColor(0xAAFFAA)
                            .withHover("View village details");
                    paginator.addLine(row.toComponent());
                });

        ctx.getSource().sendSuccess(() -> paginator.buildPage(page), false);
        return 1;
    }

    private static int showVillageInfo(CommandContext<CommandSourceStack> ctx, String villageId) {
        VillageLocationRegistry.VillageData data = VillageLocationRegistry.getInstance().getVillageData(ctx.getSource().getServer().overworld(), villageId);
        if (data == null) {
            ctx.getSource().sendFailure(Component.literal("Village not found: " + villageId));
            return 0;
        }

        MinecraftServer server = ctx.getSource().getServer();
        List<Villager> villagers = getVillagersForVillage(server, villageId);

        VillageManager manager = RegistryHandler.getVillageManager();
        ResourceLocation villageKey = ResourceLocation.fromNamespaceAndPath("vwam", villageId);
        VillageManager.Village village = manager.getVillage(villageKey).orElse(null);

        var info = CommandBuilders.text()
                .border('=', 36, 0x888888)
                .line(Component.literal(data.displayName).withStyle(style -> style.withColor(0xFFFF55)))
                .line("ID: " + data.villageId)
                .line("Center: " + data.centerLocation.getX() + ", " + data.centerLocation.getY() + ", " + data.centerLocation.getZ())
                .line("Secondary Locations: " + data.secondaryLocations.size())
                .line("Loaded Villagers: " + villagers.size());

        if (village == null) {
            info.line("Stockpile: Not initialized yet");
        } else {
            Map<String, Integer> stock = village.getStockpile().getAllItems();
            info.line("Stockpile Item Types: " + stock.size());
            stock.entrySet().stream()
                    .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder()))
                    .limit(10)
                    .forEach(entry -> info.line(" - " + entry.getKey() + " x" + entry.getValue()));
        }

        if (!villagers.isEmpty()) {
            info.line("Villagers (up to 8 shown):");
            villagers.stream()
                    .limit(8)
                    .forEach(v -> info.line(" - #" + v.getId() + " @ " + v.blockPosition().toShortString()));
        }

        info.actionRow("", ClickAction.runCommand("[Add Item]", "/vwam stockpile add " + villageId + " minecraft:wheat 1").withColor(0x55FF55),
                ClickAction.runCommand("[Remove Item]", "/vwam stockpile remove " + villageId + " minecraft:wheat 1").withColor(0xFFAA55));
        info.border('=', 36, 0x888888);

        ctx.getSource().sendSuccess(info::build, false);
        return 1;
    }

    private static int showVillagerStats(CommandContext<CommandSourceStack> ctx) {
        Villager villager = getVillagerFromArg(ctx, "target");
        if (villager == null) {
            return 0;
        }

        String villageId = VillageDetector.getVillageId(villager);
        String villageName = VillageDetector.getVillageName(villager);

        VillagerRoutineStatus routine = VillagerRoutineManager.getInstance().getRoutineStatus(villager);
        VillagerExperienceManager xp = new VillagerExperienceManager(villager);
        WorkshopState workshopState = WorkshopManager.getInstance().getWorkshopState(villager);

        int cooldownEntries = countServiceCooldownEntries(villager);

        var out = CommandBuilders.text()
                .border('-', 38, 0x666666)
                .line(Component.literal("Villager #" + villager.getId() + " Stats").withStyle(style -> style.withColor(0x55FFFF)))
                .line("UUID: " + villager.getUUID())
                .line("Position: " + villager.blockPosition().toShortString())
                .line("Profession: " + villager.getVillagerData().getProfession())
                .line("Villager Level: " + villager.getVillagerData().getLevel())
                .line("Village: " + (villageId == null ? "(none)" : villageName + " [" + villageId + "]"))
                .line("Routine: " + routine.getStatusString())
                .line("XP: " + xp.getStatusString())
                .line("Workshop can work: " + workshopState.canWorkToday())
                .line("Service cooldown tags: " + cooldownEntries)
                .actionRow("", ClickAction.runCommand("[Check Workshop]", "/vwam workshop check " + villager.getUUID()).withColor(0xAAAAFF),
                        ClickAction.runCommand("[Reset Cooldowns]", "/vwam villager reset_cooldowns " + villager.getUUID()).withColor(0xFF5555))
                .border('-', 38, 0x666666);

        WorkshopValidationResult lastValidation = workshopState.getLastValidation();
        if (lastValidation != null) {
            out.line("Workshop Quality: " + lastValidation.getQuality());
            out.line("Workshop Beauty: " + String.format("%.2f", lastValidation.getBeautyScore()));
        }

        ctx.getSource().sendSuccess(out::build, false);
        return 1;
    }

    private static int adjustStockpile(CommandContext<CommandSourceStack> ctx, boolean add) {
        String villageId = StringArgumentType.getString(ctx, "village_id");
        String itemId = ResourceLocationArgument.getId(ctx, "item").toString();
        int amount = IntegerArgumentType.getInteger(ctx, "amount");

        VillageManager manager = RegistryHandler.getVillageManager();
        ResourceLocation villageKey = ResourceLocation.fromNamespaceAndPath("vwam", villageId);
        VillageManager.Village village = manager.getVillage(villageKey).orElse(null);

        if (village == null) {
            ctx.getSource().sendFailure(Component.literal("Village stockpile is not initialized: " + villageId));
            return 0;
        }

        if (add) {
            village.getStockpile().addItems(itemId, amount);
        } else if (!village.getStockpile().removeItems(itemId, amount)) {
            ctx.getSource().sendFailure(Component.literal("Not enough stock to remove " + amount + " of " + itemId));
            return 0;
        }

        int current = village.getStockpile().getQuantity(itemId);
        String op = add ? "Added" : "Removed";
        ctx.getSource().sendSuccess(() -> Component.literal(op + " " + amount + " of " + itemId + " in village " + villageId + ". New quantity: " + current), false);
        return 1;
    }

    private static int resetVillagerCooldowns(CommandContext<CommandSourceStack> ctx) {
        Villager villager = getVillagerFromArg(ctx, "target");
        if (villager == null) {
            return 0;
        }

        Set<String> keys = new HashSet<>(villager.getPersistentData().getAllKeys());
        int removed = 0;
        for (String key : keys) {
            if (key.startsWith(SERVICE_COOLDOWN_PREFIX)) {
                villager.getPersistentData().remove(key);
                removed++;
            }
        }

        int finalRemoved = removed;
        ctx.getSource().sendSuccess(() -> Component.literal("Removed " + finalRemoved + " service cooldown entries from villager #" + villager.getId()), false);
        return 1;
    }

    private static int checkWorkshop(CommandContext<CommandSourceStack> ctx) {
        Villager villager = getVillagerFromArg(ctx, "target");
        if (villager == null) {
            return 0;
        }

        WorkshopValidationResult result = WorkshopManager.getInstance().validateCurrentWorkshop(villager);
        if (result == null) {
            ctx.getSource().sendFailure(Component.literal("Could not validate workshop (client-side or invalid level)."));
            return 0;
        }

        ctx.getSource().sendSuccess(() -> formatWorkshopResult(villager, result, false), false);
        return result.isValid() ? 1 : 0;
    }

    private static int forceValidateWorkshop(CommandContext<CommandSourceStack> ctx) {
        Villager villager = getVillagerFromArg(ctx, "target");
        if (villager == null) {
            return 0;
        }

        WorkshopManager manager = WorkshopManager.getInstance();
        manager.resetVillagerWorkshop(villager);
        WorkshopValidationResult result = manager.validateCurrentWorkshop(villager);

        if (result == null) {
            ctx.getSource().sendFailure(Component.literal("Could not validate workshop (client-side or invalid level)."));
            return 0;
        }

        VillagerRoutineManager.getInstance().getRoutineStatus(villager).setAbleToWork(result.isValid());
        ctx.getSource().sendSuccess(() -> formatWorkshopResult(villager, result, true), false);
        return result.isValid() ? 1 : 0;
    }

    private static Component formatWorkshopResult(Villager villager, WorkshopValidationResult result, boolean forced) {
        var out = CommandBuilders.text()
                .border('-', 36, 0x666666)
                .line(Component.literal((forced ? "Forced Workshop Validation" : "Workshop Validation") + " for Villager #" + villager.getId())
                        .withStyle(style -> style.withColor(0xAAAAFF)))
                .line("Valid: " + result.isValid());

        if (result.isValid()) {
            out.line("Quality: " + result.getQuality())
                    .line("Beauty Score: " + String.format("%.2f", result.getBeautyScore()))
                    .line("Support Stations: " + result.getSupportStations().size())
                    .line("Storage Blocks: " + result.getStorageBlocks().size());
        } else {
            out.line("Failure Reasons:");
            for (String reason : result.getFailureReasons()) {
                out.line(" - " + reason);
            }
        }

        out.border('-', 36, 0x666666);
        return out.build();
    }

    private static Villager getVillagerFromArg(CommandContext<CommandSourceStack> ctx, String argName) {
        final Entity entity;
        try {
            entity = EntityArgument.getEntity(ctx, argName);
        } catch (CommandSyntaxException e) {
            ctx.getSource().sendFailure(Component.literal("Could not resolve villager target."));
            return null;
        }

        if (!(entity instanceof Villager villager)) {
            ctx.getSource().sendFailure(Component.literal("Target must be a villager."));
            return null;
        }
        return villager;
    }

    private static int countServiceCooldownEntries(Villager villager) {
        int count = 0;
        for (String key : villager.getPersistentData().getAllKeys()) {
            if (key.startsWith(SERVICE_COOLDOWN_PREFIX)) {
                count++;
            }
        }
        return count;
    }

    private static List<Villager> getVillagersForVillage(MinecraftServer server, String villageId) {
        List<Villager> villagers = new ArrayList<>();
        AABB worldBounds = new AABB(-30000000, -64, -30000000, 30000000, 320, 30000000);

        for (var level : server.getAllLevels()) {
            for (Villager villager : level.getEntitiesOfClass(Villager.class, worldBounds)) {
                String assignedVillage = VillageDetector.getVillageId(villager);
                if (villageId.equals(assignedVillage)) {
                    villagers.add(villager);
                }
            }
        }

        return villagers;
    }
}
