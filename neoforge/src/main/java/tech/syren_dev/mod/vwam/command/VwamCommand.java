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
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
import tech.syren_dev.mod.vwam.village.VillageSavedData;
import tech.syren_dev.mod.vwam.villager.VillagerExperienceManager;
import tech.syren_dev.mod.vwam.villager.VillagerRoutineManager;
import tech.syren_dev.mod.vwam.villager.VillagerRoutineStatus;
import tech.syren_dev.mod.vwam.workshop.WorkshopManager;
import tech.syren_dev.mod.vwam.workshop.WorkshopState;
import tech.syren_dev.mod.vwam.workshop.WorkshopValidationResult;
import tech.syren_dev.mod.vwam.workshop.WorkshopVisualizationManager;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class VwamCommand {
    private static final String SERVICE_COOLDOWN_PREFIX = "VWAM_Service_";

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher()
                .register(Commands.literal("vwam").requires(cs -> cs.hasPermission(2)).executes(VwamCommand::openMenu).then(Commands.literal("villages").executes(ctx -> listVillages(ctx, 1)).then(Commands.argument("page", IntegerArgumentType.integer(1)).executes(ctx -> listVillages(ctx, IntegerArgumentType.getInteger(ctx, "page")))))
                        .then(Commands.literal("village").then(Commands.argument("village_id", StringArgumentType.word()).executes(ctx -> showVillageInfo(ctx, StringArgumentType.getString(ctx, "village_id"))).then(Commands.literal("tp").executes(VwamCommand::teleportToVillage)).then(Commands.literal("inventory").executes(ctx -> showVillageInventory(ctx, StringArgumentType.getString(ctx, "village_id"), 1)).then(Commands.argument("page", IntegerArgumentType.integer(1)).executes(ctx -> showVillageInventory(ctx, StringArgumentType.getString(ctx, "village_id"), IntegerArgumentType.getInteger(ctx, "page")))).then(Commands.literal("adjust").then(Commands.argument("item", ResourceLocationArgument.id()).then(Commands.argument("delta", IntegerArgumentType.integer(-4096, 4096)).then(Commands.argument("page", IntegerArgumentType.integer(1)).executes(VwamCommand::adjustStockpileAndRefresh))))))))
                        .then(Commands.literal("villager").then(Commands.argument("target", EntityArgument.entity()).executes(VwamCommand::showVillagerStats).then(Commands.literal("tp").executes(VwamCommand::teleportToVillager)).then(Commands.literal("tp_workshop").executes(VwamCommand::teleportToVillagerWorkshop)).then(Commands.literal("check_workshop").executes(VwamCommand::checkWorkshop))).then(Commands.literal("reset_cooldowns").then(Commands.argument("target", EntityArgument.entity()).executes(VwamCommand::resetVillagerCooldowns))).then(Commands.literal("validate_workshop").then(Commands.argument("target", EntityArgument.entity()).executes(VwamCommand::forceValidateWorkshop))))
                        .then(Commands.literal("stockpile").then(Commands.literal("add").then(Commands.argument("village_id", StringArgumentType.word()).then(Commands.argument("item", ResourceLocationArgument.id()).then(Commands.argument("amount", IntegerArgumentType.integer(1)).executes(ctx -> adjustStockpile(ctx, true)))))).then(Commands.literal("remove").then(Commands.argument("village_id", StringArgumentType.word()).then(Commands.argument("item", ResourceLocationArgument.id()).then(Commands.argument("amount", IntegerArgumentType.integer(1)).executes(ctx -> adjustStockpile(ctx, false))))))).then(Commands.literal("workshop").then(Commands.literal("check").then(Commands.argument("target", EntityArgument.entity()).executes(VwamCommand::checkWorkshop))).then(Commands.literal("validate").then(Commands.argument("target", EntityArgument.entity()).executes(VwamCommand::forceValidateWorkshop)))));
    }

    private static int openMenu(CommandContext<CommandSourceStack> ctx) {
        var menu = CommandBuilders.menu().title("VWAM Admin Commands").option(ClickAction.runCommand("[List Villages]", "/vwam villages 1").withColor(0x55FFFF)).option(ClickAction.suggestCommand("[Village Info]", "/vwam village ").withColor(0xFFFF55)).option(ClickAction.suggestCommand("[Village Inventory]", "/vwam village village_1 inventory 1").withColor(0xFFDD55)).option(ClickAction.suggestCommand("[Villager Stats]", "/vwam villager @e[type=minecraft:villager,limit=1,sort=nearest]").withColor(0xAAFFAA)).option(ClickAction.suggestCommand("[TP to Villager]", "/vwam villager @e[type=minecraft:villager,limit=1,sort=nearest] tp").withColor(0x77CCFF)).option(ClickAction.suggestCommand("[Reset Service Cooldowns]", "/vwam villager reset_cooldowns @e[type=minecraft:villager,limit=1,sort=nearest]").withColor(0xFF5555)).option(ClickAction.suggestCommand("[Validate Workshop]", "/vwam workshop validate @e[type=minecraft:villager,limit=1,sort=nearest]").withColor(0xAAAAFF)).build();

        ctx.getSource().sendSuccess(() -> menu, false);
        return 1;
    }

    private static int listVillages(CommandContext<CommandSourceStack> ctx, int page) {
        ServerLevel overworld = ctx.getSource().getServer().overworld();
        Map<String, VillageLocationRegistry.VillageData> villages = VillageLocationRegistry.getInstance().getAllVillages(overworld);

        if (villages.isEmpty()) {
            ctx.getSource().sendFailure(Component.literal("No saved villages were found."));
            return 0;
        }

        var paginator = CommandBuilders.pagination().title("Saved Villages").pageSize(8).navigationCommandTemplate("/vwam villages {page}");

        villages.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
            var data = entry.getValue();
            MutableComponent row = ClickAction.runCommand("- " + data.displayName + " [" + data.villageId + "]", "/vwam village " + data.villageId).withColor(0xAAFFAA).withHover("View village details").toComponent();
            row.append(Component.literal(" "));
            row.append(ClickAction.runCommand("[Inv]", "/vwam village " + data.villageId + " inventory 1").withColor(0xFFFF55).withHover("View inventory").toComponent());
            row.append(Component.literal(" "));
            row.append(ClickAction.runCommand("[TP]", "/vwam village " + data.villageId + " tp").withColor(0x77CCFF).withHover("Teleport to village center").toComponent());
            paginator.addLine(row);
        });

        ctx.getSource().sendSuccess(() -> paginator.buildPage(page), false);
        return 1;
    }

    private static int showVillageInfo(CommandContext<CommandSourceStack> ctx, String villageId) {
        ServerLevel overworld = ctx.getSource().getServer().overworld();
        VillageLocationRegistry.VillageData data = VillageLocationRegistry.getInstance().getVillageData(overworld, villageId);
        if (data == null) {
            ctx.getSource().sendFailure(Component.literal("Village not found: " + villageId));
            return 0;
        }

        MinecraftServer server = ctx.getSource().getServer();
        List<Villager> villagers = getVillagersForVillage(server, villageId);

        VillageSavedData savedData = VillageSavedData.get(overworld);
        VillageSavedData.StoredVillage storedVillage = savedData.getStoredVillage(villageId);

        var info = CommandBuilders.text().border('=', 44, 0x888888).line(Component.literal(data.displayName).withStyle(style -> style.withColor(0xFFFF55))).line("ID: " + data.villageId).line("Center: " + data.centerLocation.getX() + ", " + data.centerLocation.getY() + ", " + data.centerLocation.getZ()).line("Secondary Locations: " + data.secondaryLocations.size()).line("Associated Villagers: " + (storedVillage != null ? storedVillage.memberVillagers.size() : villagers.size())).line("Loaded Villagers: " + villagers.size()).actionRow("", ClickAction.runCommand("[<- Villages]", "/vwam villages 1").withColor(0xAAAAAA), ClickAction.runCommand("[Open Inventory]", "/vwam village " + villageId + " inventory 1").withColor(0xFFFF55), ClickAction.runCommand("[Teleport]", "/vwam village " + villageId + " tp").withColor(0x77CCFF));

        List<MemberView> members = getVillageMembers(server, overworld, villageId);
        if (!members.isEmpty()) {
            info.line("Villagers (* valid workshop, ! invalid, - none/unknown):");
            members.stream().limit(16).forEach(member -> info.line(buildVillageMemberLine(member)));
            if (members.size() > 16) {
                info.line("...and " + (members.size() - 16) + " more");
            }
        }

        info.border('=', 44, 0x888888);
        ctx.getSource().sendSuccess(info::build, false);
        return 1;
    }

    private static int showVillageInventory(CommandContext<CommandSourceStack> ctx, String villageId, int page) {
        VillageManager manager = RegistryHandler.getVillageManager();
        ResourceLocation villageKey = ResourceLocation.fromNamespaceAndPath("vwam", villageId);
        VillageManager.Village village = manager.getVillage(villageKey).orElse(null);

        if (village == null) {
            ctx.getSource().sendFailure(Component.literal("Village stockpile is not initialized: " + villageId));
            return 0;
        }

        String villageName = village.getDisplayName();
        Map<String, Integer> stock = village.getStockpile().getAllItems();
        if (stock.isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.literal("Village " + villageName + " inventory is empty."), false);
            return 1;
        }

        var paginator = CommandBuilders.pagination().title("Inventory: " + villageName + " [" + villageId + "]").pageSize(8).navigationCommandTemplate("/vwam village " + villageId + " inventory {page}");

        paginator.addLine(Component.literal("").append(ClickAction.runCommand("[<- Villages]", "/vwam villages 1").withColor(0xAAAAAA).toComponent()).append(Component.literal(" ")).append(ClickAction.runCommand("[Village Details]", "/vwam village " + villageId).withColor(0x77CCFF).toComponent()));

        stock.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> paginator.addLine(buildInventoryRow(villageId, entry.getKey(), entry.getValue(), page)));

        ctx.getSource().sendSuccess(() -> paginator.buildPage(page), false);
        return 1;
    }

    private static MutableComponent buildInventoryRow(String villageId, String itemId, int qty, int page) {
        MutableComponent row = Component.literal(itemId + " x" + qty + " ");
        row.append(ClickAction.runCommand("[+1]", "/vwam village " + villageId + " inventory adjust " + itemId + " 1 " + page).withColor(0x55FF55).toComponent());
        row.append(Component.literal(" "));
        row.append(ClickAction.runCommand("[+16]", "/vwam village " + villageId + " inventory adjust " + itemId + " 16 " + page).withColor(0x33DD33).toComponent());
        row.append(Component.literal(" "));
        row.append(ClickAction.runCommand("[-1]", "/vwam village " + villageId + " inventory adjust " + itemId + " -1 " + page).withColor(0xFFAA55).toComponent());
        row.append(Component.literal(" "));
        row.append(ClickAction.runCommand("[-16]", "/vwam village " + villageId + " inventory adjust " + itemId + " -16 " + page).withColor(0xFF5555).toComponent());
        return row;
    }

    private static int adjustStockpileAndRefresh(CommandContext<CommandSourceStack> ctx) {
        String villageId = StringArgumentType.getString(ctx, "village_id");
        String itemId = ResourceLocationArgument.getId(ctx, "item").toString();
        int delta = IntegerArgumentType.getInteger(ctx, "delta");
        int page = IntegerArgumentType.getInteger(ctx, "page");

        VillageManager manager = RegistryHandler.getVillageManager();
        ResourceLocation villageKey = ResourceLocation.fromNamespaceAndPath("vwam", villageId);
        VillageManager.Village village = manager.getVillage(villageKey).orElse(null);

        if (village == null) {
            ctx.getSource().sendFailure(Component.literal("Village stockpile is not initialized: " + villageId));
            return 0;
        }

        if (delta > 0) {
            village.getStockpile().addItems(itemId, delta);
        } else if (delta < 0) {
            int remove = Math.abs(delta);
            if (!village.getStockpile().removeItems(itemId, remove)) {
                ctx.getSource().sendFailure(Component.literal("Not enough stock to remove " + remove + " of " + itemId));
                return 0;
            }
        }

        return showVillageInventory(ctx, villageId, page);
    }

    private static int teleportToVillage(CommandContext<CommandSourceStack> ctx) {
        String villageId = StringArgumentType.getString(ctx, "village_id");
        VillageLocationRegistry.VillageData data = VillageLocationRegistry.getInstance().getVillageData(ctx.getSource().getServer().overworld(), villageId);
        if (data == null) {
            ctx.getSource().sendFailure(Component.literal("Village not found: " + villageId));
            return 0;
        }

        if (!(ctx.getSource().getEntity() instanceof ServerPlayer player)) {
            ctx.getSource().sendFailure(Component.literal("This command requires a player source."));
            return 0;
        }

        ServerLevel targetLevel = ctx.getSource().getServer().overworld();
        BlockPos center = data.centerLocation;
        player.teleportTo(targetLevel, center.getX() + 0.5D, center.getY() + 1.0D, center.getZ() + 0.5D, player.getYRot(), player.getXRot());
        ctx.getSource().sendSuccess(() -> Component.literal("Teleported to village " + data.displayName + " [" + villageId + "]"), false);
        return 1;
    }

    private static int teleportToVillager(CommandContext<CommandSourceStack> ctx) {
        Villager villager = getVillagerFromArg(ctx, "target");
        if (villager == null) {
            return 0;
        }
        if (!(ctx.getSource().getEntity() instanceof ServerPlayer player)) {
            ctx.getSource().sendFailure(Component.literal("This command requires a player source."));
            return 0;
        }

        if (!(villager.level() instanceof ServerLevel villagerLevel)) {
            ctx.getSource().sendFailure(Component.literal("Villager is not in a server level."));
            return 0;
        }

        player.teleportTo(villagerLevel, villager.getX(), villager.getY() + 0.5D, villager.getZ(), player.getYRot(), player.getXRot());
        String vName = villager.hasCustomName() && villager.getCustomName() != null ? villager.getCustomName().getString() : ("Villager #" + villager.getId());
        ctx.getSource().sendSuccess(() -> Component.literal("Teleported to " + vName), false);
        return 1;
    }

    private static int teleportToVillagerWorkshop(CommandContext<CommandSourceStack> ctx) {
        Villager villager = getVillagerFromArg(ctx, "target");
        if (villager == null) {
            return 0;
        }
        if (!(ctx.getSource().getEntity() instanceof ServerPlayer player)) {
            ctx.getSource().sendFailure(Component.literal("This command requires a player source."));
            return 0;
        }
        if (!(villager.level() instanceof ServerLevel villagerLevel)) {
            ctx.getSource().sendFailure(Component.literal("Villager is not in a server level."));
            return 0;
        }

        WorkshopState state = WorkshopManager.getInstance().getWorkshopState(villager);
        BlockPos workshop = state.getWorkshopPosition();
        if (workshop == null) {
            WorkshopValidationResult result = WorkshopManager.getInstance().validateCurrentWorkshop(villager);
            if (result != null) {
                workshop = result.getWorkstationPos();
            }
        }

        if (workshop == null) {
            ctx.getSource().sendFailure(Component.literal("No workshop location found for villager #" + villager.getId()));
            return 0;
        }

        BlockPos target = workshop;
        player.teleportTo(villagerLevel, target.getX() + 0.5D, target.getY() + 1.0D, target.getZ() + 0.5D, player.getYRot(), player.getXRot());
        ctx.getSource().sendSuccess(() -> Component.literal("Teleported to workshop at " + target.toShortString()), false);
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
        String villagerName = villager.hasCustomName() && villager.getCustomName() != null ? villager.getCustomName().getString() : ("Villager #" + villager.getId());

        var out = CommandBuilders.text().border('-', 42, 0x666666).line(Component.literal(villagerName + " Stats").withStyle(style -> style.withColor(0x55FFFF))).line("UUID: " + villager.getUUID()).line("Position: " + villager.blockPosition().toShortString()).line("Profession: " + villager.getVillagerData().getProfession()).line("Villager Level: " + villager.getVillagerData().getLevel()).line("Village: " + (villageId == null ? "(none)" : villageName + " [" + villageId + "]")).line("Routine: " + routine.getStatusString()).line("XP: " + xp.getStatusString()).line("Workshop can work: " + workshopState.canWorkToday()).line("Service cooldown tags: " + cooldownEntries)
                .actionRow("", ClickAction.runCommand("[TP]", "/vwam villager " + villager.getUUID() + " tp").withColor(0x77CCFF), ClickAction.runCommand("[TP Workshop]", "/vwam villager " + villager.getUUID() + " tp_workshop").withColor(0x66AAFF), ClickAction.runCommand("[Check Workshop]", "/vwam villager " + villager.getUUID() + " check_workshop").withColor(0xAAAAFF), ClickAction.runCommand("[Reset Cooldowns]", "/vwam villager reset_cooldowns " + villager.getUUID()).withColor(0xFF5555)).border('-', 42, 0x666666);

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

        visualizeLowLightBlocks(villager, result);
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
        visualizeLowLightBlocks(villager, result);
        ctx.getSource().sendSuccess(() -> formatWorkshopResult(villager, result, true), false);
        return result.isValid() ? 1 : 0;
    }

    private static Component formatWorkshopResult(Villager villager, WorkshopValidationResult result, boolean forced) {
        var out = CommandBuilders.text().border('-', 36, 0x666666).line(Component.literal((forced ? "Forced Workshop Validation" : "Workshop Validation") + " for Villager #" + villager.getId()).withStyle(style -> style.withColor(0xAAAAFF))).line("Valid: " + result.isValid());

        if (result.isValid()) {
            out.line("Quality: " + result.getQuality()).line("Beauty Score: " + String.format("%.2f", result.getBeautyScore())).line("Support Stations: " + result.getSupportStations().size()).line("Storage Blocks: " + result.getStorageBlocks().size());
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

    private record MemberView(UUID uuid, Villager villager) {
    }

    private static List<MemberView> getVillageMembers(MinecraftServer server, ServerLevel overworld, String villageId) {
        List<MemberView> members = new ArrayList<>();
        VillageSavedData savedData = VillageSavedData.get(overworld);
        VillageSavedData.StoredVillage stored = savedData.getStoredVillage(villageId);

        Map<UUID, Villager> loadedByUuid = new java.util.HashMap<>();
        for (Villager v : getVillagersForVillage(server, villageId)) {
            loadedByUuid.put(v.getUUID(), v);
        }

        if (stored != null) {
            for (UUID uuid : stored.memberVillagers) {
                members.add(new MemberView(uuid, loadedByUuid.get(uuid)));
            }
        } else {
            for (Villager v : loadedByUuid.values()) {
                members.add(new MemberView(v.getUUID(), v));
            }
        }

        members.sort(Comparator.comparing(m -> m.villager != null ? (m.villager.hasCustomName() && m.villager.getCustomName() != null ? m.villager.getCustomName().getString() : "Villager") : m.uuid.toString()));
        return members;
    }

    private static Component buildVillageMemberLine(MemberView member) {
        if (member.villager == null) {
            return Component.literal("- [unloaded] " + member.uuid);
        }

        Villager v = member.villager;
        String name = v.hasCustomName() && v.getCustomName() != null ? v.getCustomName().getString() : ("Villager #" + v.getId());
        String marker = workshopMarker(v);

        MutableComponent line = Component.literal(marker + " ");
        line.append(ClickAction.runCommand(name, "/vwam villager " + v.getUUID()).withColor(0xAAFFAA).withHover("View villager stats").toComponent());
        line.append(Component.literal(" "));
        line.append(ClickAction.runCommand("[TP]", "/vwam villager " + v.getUUID() + " tp").withColor(0x77CCFF).toComponent());
        line.append(Component.literal(" "));
        if (v.getVillagerData().getProfession() == net.minecraft.world.entity.npc.VillagerProfession.NONE) {
            line.append(Component.literal("[TP WS]").withStyle(s -> s.withColor(0x777777)));
        } else {
            line.append(ClickAction.runCommand("[TP WS]", "/vwam villager " + v.getUUID() + " tp_workshop").withColor(0x66AAFF).toComponent());
        }
        line.append(Component.literal(" "));
        if (v.getVillagerData().getProfession() == net.minecraft.world.entity.npc.VillagerProfession.NONE) {
            line.append(Component.literal("[Check WS]").withStyle(s -> s.withColor(0x777777)));
        } else {
            line.append(ClickAction.runCommand("[Check WS]", "/vwam villager " + v.getUUID() + " check_workshop").withColor(0xAAAAFF).toComponent());
        }
        return line;
    }

    private static void visualizeLowLightBlocks(Villager villager, WorkshopValidationResult result) {
        if (result == null || result.isValid() || result.getLowLightBlocks().isEmpty()) {
            return;
        }
        if (villager.level() instanceof ServerLevel serverLevel) {
            WorkshopVisualizationManager.markLowLightBlocks(serverLevel, result.getLowLightBlocks(), 20 * 5);
        }
    }

    private static String workshopMarker(Villager v) {
        if (v.getVillagerData().getProfession() == net.minecraft.world.entity.npc.VillagerProfession.NONE) {
            return "-";
        }

        WorkshopState state = WorkshopManager.getInstance().getWorkshopState(v);
        WorkshopValidationResult last = state.getLastValidation();
        if (last == null) {
            last = WorkshopManager.getInstance().validateCurrentWorkshop(v);
            if (last == null) {
                return "-";
            }
        }
        return last.isValid() ? "*" : "!";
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
