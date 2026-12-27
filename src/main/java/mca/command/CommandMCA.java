package mca.command;

import com.google.common.base.Optional;
import mca.core.Constants;
import mca.core.MCA;
import mca.core.MCAServer;
import mca.core.minecraft.ItemsMCA;
import mca.entity.EntityGrimReaper;
import mca.entity.EntityVillagerMCA;
import mca.entity.data.PlayerSaveData;
import mca.items.ItemBaby;
import mca.util.Util;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class CommandMCA extends CommandBase {
    private enum Subcommand {
        HELP("help", 0, false, "/mca help", "Shows this list of commands."),
        PROPOSE("propose", 1, true, "/mca propose <PlayerName>", "Proposes marriage to the given player."),
        PROPOSALS("proposals", 0, false, "/mca proposals", "Shows all active proposals."),
        ACCEPT("accept", 1, true, "/mca accept <PlayerName>", "Accepts the player's marriage request."),
        REJECT("reject", 1, true, "/mca reject <PlayerName>", "Rejects the player's marriage request."),
        PROCREATE("procreate", 0, false, "/mca procreate", "Starts procreation."),
        SEPARATE("separate", 0, false, "/mca separate", "Ends your marriage."),
        APPEARANCE("appearance", 0, false, "/mca appearance", "Customizes your modern MCA appearance."),
        MAIL("mail", 0, false, "/mca mail", "Receives your mail."),
        BUILDING("building", 1, false, "/mca building <type>", "Changes the type of the nearest MCA village building."),
        ADMIN("admin", -1, false, "/mca admin <subcommand>", "Runs an administrative MCA subcommand.");

        private final String name;
        private final int argumentCount;
        private final boolean playerArgument;
        private final String usage;
        private final String description;

        Subcommand(String name, int argumentCount, boolean playerArgument, String usage, String description) {
            this.name = name;
            this.argumentCount = argumentCount;
            this.playerArgument = playerArgument;
            this.usage = usage;
            this.description = description;
        }

        private static Subcommand byName(String name) {
            for (Subcommand command : values()) {
                if (command.name.equalsIgnoreCase(name)) {
                    return command;
                }
            }
            return null;
        }

        private static String[] names() {
            Subcommand[] commands = values();
            String[] names = new String[commands.length];
            for (int i = 0; i < commands.length; i++) {
                names[i] = commands[i].name;
            }
            return names;
        }

        private void validate(String[] arguments) throws WrongUsageException {
            if (argumentCount >= 0 && arguments.length != argumentCount) {
                throw new WrongUsageException(usage);
            }
        }
    }

    private enum AdminSubcommand {
        HELP("help", 0, "/mca admin help", "Shows this list of commands."),
        FFH("ffh", 0, "/mca admin ffh", "Force all hearts on all villagers."),
        FBG("fbg", 0, "/mca admin fbg", "Force your baby to grow up."),
        FCG("fcg", 0, "/mca admin fcg", "Force nearby children to grow."),
        CLV("clv", 0, "/mca admin clv", "Clear all loaded villagers."),
        INH("inh", 0, "/mca admin inh", "Increase hearts by 10."),
        DEH("deh", 0, "/mca admin deh", "Decrease hearts by 10."),
        SGR("sgr", 0, "/mca admin sgr", "Spawn a Grim Reaper."),
        KGR("kgr", 0, "/mca admin kgr", "Kill all Grim Reapers in the world."),
        DPD("dpd", 0, "/mca admin dpd", "Dump player data to chat."),
        RVD("rvd", 1, "/mca admin rvd <UUID>", "Reset the given villager."),
        RPD("rpd", 1, "/mca admin rpd <PlayerName>", "Reset the given player's MCA data."),
        CVE("cve", 0, "/mca admin cve", "Remove all villager editors from the game."),
        VIL("vil", 0, "/mca admin vil", "Shows the nearest MCA village and its buildings."),
        VSR("vsr", 0, "/mca admin vsr", "Rescans the nearest MCA village for buildings."),
        ROOMS("rooms", 0, "/mca admin rooms", "Shows detected rooms and floors of the nearest village."),
        BUILD("build", 1, "/mca admin build <structureId>", "Places an MCA blueprint layer by layer in front of you."),
        QUEST("quest", 1, "/mca admin quest <explore|patrol|scout|hunt|story>", "Assigns a quest to the nearest adventurer."),
        CULTIST("cultist", 0, "/mca admin cultist", "Spawns an Ancient Cultist."),
        RELOADGIFT("reloadgift", 0, "/mca admin reloadgift", "Reloads data-driven gift preferences."),
        PREVIEW("preview", 1, "/mca admin preview <structureId> [rotation] [mirror]", "Previews an MCA blueprint with particles."),
        CONFIRM("confirm", 0, "/mca admin confirm", "Places the last previewed MCA blueprint."),
        UNDO("undo", 0, "/mca admin undo", "Undoes your last MCA blueprint placement."),
        SPAWN("spawn", 1, "/mca admin spawn <profession> [count]", "Spawns MCA villagers with the given profession."),
        SETPROF("setprof", 1, "/mca admin setprof <profession>", "Sets the nearest villager's profession."),
        HEARTS("hearts", 1, "/mca admin hearts <value>", "Sets your hearts with nearby villagers."),
        MOOD("mood", 1, "/mca admin mood <value>", "Sets mood value of nearby villagers."),
        GIVEJOURNAL("journal", 0, "/mca admin journal", "Gives you an Adventurer Journal.");

        private final String name;
        private final int argumentCount;
        private final String usage;
        private final String description;

        AdminSubcommand(String name, int argumentCount, String usage, String description) {
            this.name = name;
            this.argumentCount = argumentCount;
            this.usage = usage;
            this.description = description;
        }

        private static AdminSubcommand byName(String name) {
            for (AdminSubcommand command : values()) {
                if (command.name.equalsIgnoreCase(name)) {
                    return command;
                }
            }
            return null;
        }

        private static String[] names() {
            AdminSubcommand[] commands = values();
            String[] names = new String[commands.length];
            for (int i = 0; i < commands.length; i++) {
                names[i] = commands[i].name;
            }
            return names;
        }

        private void validate(String[] arguments) throws WrongUsageException {
            // build/preview/quest/spawn 支持可选旋转、镜像或数量参数
            int maxArguments = (this == BUILD || this == PREVIEW || this == QUEST || this == SPAWN)
                    ? argumentCount + 2 : argumentCount;
            if (arguments.length < argumentCount || arguments.length > maxArguments) {
                throw new WrongUsageException(usage);
            }
        }
    }

    @Override
    public String getName() {
        return "mca";
    }

    @Override
    public String getUsage(ICommandSender commandSender) {
        return "/mca <subcommand> <arguments>";
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender commandSender, String[] input) throws CommandException {
        try {
            if (input.length == 0) {
                throw new WrongUsageException("");
            }

            String subcommandName = input[0].toLowerCase(Locale.ROOT);
            Subcommand subcommand = Subcommand.byName(subcommandName);
            if (subcommand == null) {
                throw new WrongUsageException("");
            }

            if (subcommand == Subcommand.ADMIN) {
                executeAdmin(server, commandSender, Arrays.copyOfRange(input, 1, input.length));
                return;
            }

            if (!MCA.getConfig().allowPlayerMarriage) {
                sendMessage(commandSender, "MCA commands have been disabled by the server administrator.");
                return;
            }

            final EntityPlayer player = (EntityPlayer) commandSender;
            String[] arguments = Arrays.copyOfRange(input, 1, input.length);
            MCA.getLog().info(player.getName() + " entered command " + Arrays.toString(input));
            subcommand.validate(arguments);

            switch (subcommand) {
                case HELP:
                    displayHelp(commandSender);
                    break;
                case PROPOSE:
                    EntityPlayer target = server.getPlayerList().getPlayerByUsername(arguments[0]);
                    if (target != null) {
                        MCAServer.get().sendProposal(player, target);
                    } else {
                        player.sendMessage(new TextComponentString("Player not found on the server."));
                    }
                    break;
                case ACCEPT:
                    target = server.getPlayerList().getPlayerByUsername(arguments[0]);
                    if (target != null) {
                        MCAServer.get().acceptProposal(player, target);
                    } else {
                        player.sendMessage(new TextComponentString("Player not found on the server."));
                    }
                    break;
                case PROPOSALS:
                    MCAServer.get().listProposals(player);
                    break;
                case PROCREATE:
                    MCAServer.get().procreate(player);
                    break;
                case SEPARATE:
                    MCAServer.get().endMarriage(player);
                    break;
                case APPEARANCE:
                    player.openGui(MCA.getInstance(), Constants.GUI_ID_PLAYER_APPEARANCE, player.world, 0, 0, 0);
                    break;
                case MAIL:
                    PlayerSaveData mailData = PlayerSaveData.get(player);
                    if (!mailData.hasMail()) {
                        sendMessage(player, "You have no mail.");
                    } else {
                        while (mailData.hasMail()) {
                            ItemStack letter = mailData.getMail();
                            if (letter != null && !player.inventory.addItemStackToInventory(letter)) {
                                player.dropItem(letter, false);
                            }
                        }
                    }
                    break;
                case BUILDING:
                    String buildingType = arguments[0].toLowerCase(Locale.ROOT);
                    if (mca.village.BuildingTypes.getByName(buildingType) == null) {
                        sendMessage(player, "Unknown building type: " + buildingType);
                        break;
                    }
                    mca.village.Building changedBuilding = mca.village.VillageManager.get(player.world)
                            .retypeNearestBuilding(player.world, player.getPosition(), buildingType);
                    if (changedBuilding == null) {
                        sendMessage(player, "No MCA village building found nearby.");
                    } else {
                        sendMessage(player, "Building #" + changedBuilding.getId() + " is now " + changedBuilding.getType() + ".");
                    }
                    break;
                case REJECT:
                    target = server.getPlayerList().getPlayerByUsername(arguments[0]);
                    if (target != null) {
                        MCAServer.get().rejectProposal(player, target);
                    } else {
                        player.sendMessage(new TextComponentString("Player not found on the server."));
                    }
                    break;
                default:
                    throw new WrongUsageException("");
            }
        } catch (ClassCastException e) {
            throw new CommandException("MCA commands cannot be used through rcon.");
        } catch (WrongUsageException e) {
            throw new CommandException("Your command was invalid or improperly formatted. Usage: " + getUsage(commandSender));
        }
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 0;
    }

    @Override
    public boolean checkPermission(MinecraftServer server, ICommandSender sender) {
        return true;
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos targetPos) {
        if (args.length == 0) {
            return Arrays.asList(Subcommand.names());
        }

        if (args.length == 1) {
            return getListOfStringsMatchingLastWord(args, Subcommand.names());
        }

        if (Subcommand.ADMIN.name.equalsIgnoreCase(args[0])) {
            return getAdminTabCompletions(server, Arrays.copyOfRange(args, 1, args.length));
        }

        Subcommand subcommand = Subcommand.byName(args[0]);
        if (subcommand != null && subcommand.playerArgument && args.length == 2) {
            return getListOfStringsMatchingLastWord(args, server.getOnlinePlayerNames());
        }
        if (subcommand == Subcommand.BUILDING && args.length == 2) {
            List<String> types = new ArrayList<>();
            for (mca.village.BuildingType type : mca.village.BuildingTypes.getTypes()) {
                types.add(type.getName());
            }
            return getListOfStringsMatchingLastWord(args, types);
        }

        return Collections.emptyList();
    }

    @Override
    public boolean isUsernameIndex(String[] args, int index) {
        if (index == 1 && args.length > 0) {
            Subcommand subcommand = Subcommand.byName(args[0]);
            return subcommand != null && subcommand.playerArgument;
        }

        if (index >= 2 && args.length > 0 && Subcommand.ADMIN.name.equalsIgnoreCase(args[0])) {
            String[] adminArgs = Arrays.copyOfRange(args, 1, args.length);
            return index - 1 == 1 && adminArgs.length > 0 && AdminSubcommand.RPD.name.equalsIgnoreCase(adminArgs[0]);
        }

        return false;
    }

    private void executeAdmin(MinecraftServer server, ICommandSender commandSender, String[] input) throws CommandException {
        try {
            if (!commandSender.canUseCommand(4, getName())) {
                throw new CommandException("You do not have permission to use MCA admin commands.");
            }

            if (!MCA.getConfig().enableAdminCommands) {
                sendMessage(commandSender, "MCA admin commands have been disabled by the server administrator.");
                return;
            }

            if (input.length == 0) {
                throw new WrongUsageException("/mca admin <subcommand> <arguments>");
            }

            final EntityPlayer player = (EntityPlayer) commandSender;
            AdminSubcommand subcommand = AdminSubcommand.byName(input[0]);
            if (subcommand == null) {
                throw new WrongUsageException("/mca admin <subcommand> <arguments>");
            }

            String[] arguments = Arrays.copyOfRange(input, 1, input.length);
            MCA.getLog().info(player.getName() + " entered admin command " + Arrays.toString(input));
            subcommand.validate(arguments);

            switch (subcommand) {
                case HELP:
                    displayAdminHelp(commandSender);
                    break;
                case FFH:
                    forceFullHearts(player);
                    break;
                case FBG:
                    forceBabyGrow(player);
                    break;
                case FCG:
                    forceChildGrow(player);
                    break;
                case CLV:
                    clearLoadedVillagers(player);
                    break;
                case INH:
                    incrementHearts(player);
                    break;
                case DEH:
                    decrementHearts(player);
                    break;
                case SGR:
                    spawnGrimReaper(player);
                    break;
                case KGR:
                    killGrimReaper(player);
                    break;
                case DPD:
                    dumpPlayerData(player);
                    break;
                case RVD:
                    resetVillagerData(player, arguments);
                    break;
                case RPD:
                    resetPlayerData(server, player, arguments);
                    break;
                case CVE:
                    clearVillagerEditors(player);
                    break;
                case VIL:
                    showVillageInfo(player);
                    break;
                case VSR:
                    rescanVillage(player);
                    break;
                case ROOMS:
                    showRooms(player);
                    break;
                case BUILD:
                    buildStructure(player, arguments);
                    break;
                case QUEST:
                    assignAdventurerQuest(player, arguments);
                    break;
                case CULTIST:
                    spawnAncientCultist(player);
                    break;
                case RELOADGIFT:
                    mca.entity.interaction.gifts.GiftPreferences.reload();
                    sendMessage(player, Constants.Color.GREEN + "Reloaded gift preferences.");
                    break;
                case PREVIEW:
                    previewStructure(player, arguments);
                    break;
                case CONFIRM:
                    confirmPreview(player);
                    break;
                case UNDO:
                    undoBlueprint(player);
                    break;
                case SPAWN:
                    spawnProfessionVillagers(player, arguments);
                    break;
                case SETPROF:
                    setNearestVillagerProfession(player, arguments);
                    break;
                case HEARTS:
                    setNearbyHearts(player, arguments);
                    break;
                case MOOD:
                    setNearbyMood(player, arguments);
                    break;
                case GIVEJOURNAL:
                    giveAdventurerJournal(player);
                    break;
                default:
                    throw new WrongUsageException("/mca admin <subcommand> <arguments>");
            }
        } catch (ClassCastException e) {
            throw new CommandException("MCA commands cannot be used through rcon.");
        } catch (WrongUsageException e) {
            throw new CommandException("Your admin command was invalid or improperly formatted. Usage: /mca admin <subcommand> <arguments>");
        }
    }

    private void showVillageInfo(EntityPlayer player) {
        mca.village.VillageManager manager = mca.village.VillageManager.get(player.world);
        mca.village.Village village = manager.findNearestVillage(player.getPosition(), 128);
        if (village == null) {
            sendMessage(player, "No MCA village found nearby.");
            return;
        }
        sendMessage(player, "Village #" + village.getId() + " '" + village.getName() + "' center="
                + village.getCenter().getX() + "," + village.getCenter().getY() + "," + village.getCenter().getZ()
                + " residents=" + village.getResidents().size() + " beds=" + village.getBeds()
                + " buildings=" + village.getBuildings().size()
                + " rank=" + mca.village.VillageTasks.getRank(village, player).name()
                + " reputation=" + village.getReputation(player)
                + " taxes=" + village.getTaxes()
                + " pendingTaxes=" + village.getStorageBuffer().size());
        for (mca.village.Building building : village.getBuildings().values()) {
            sendMessage(player, "- #" + building.getId() + " " + building.getType()
                    + " at " + building.getAnchor().getX() + "," + building.getAnchor().getY() + ","
                    + building.getAnchor().getZ() + " beds=" + building.getBeds());
        }
    }

    private void rescanVillage(EntityPlayer player) {
        mca.village.VillageManager manager = mca.village.VillageManager.get(player.world);
        mca.village.Village village = manager.findNearestVillage(player.getPosition(), 128);
        if (village == null) {
            sendMessage(player, "No MCA village found nearby.");
            return;
        }
        manager.scanVillage(player.world, village);
        showVillageInfo(player);
    }

    private void showRooms(EntityPlayer player) {
        mca.village.VillageManager manager = mca.village.VillageManager.get(player.world);
        mca.village.Village village = manager.findNearestVillage(player.getPosition(), 128);
        if (village == null) {
            sendMessage(player, "No MCA village found nearby.");
            return;
        }
        int total = 0;
        for (mca.village.Building building : village.getBuildings().values()) {
            sendMessage(player, "- Building #" + building.getId() + " " + building.getType()
                    + " floors=" + building.getFloorCount() + " rooms=" + building.getRooms().size());
            for (mca.village.Room room : building.getRooms()) {
                StringBuilder poi = new StringBuilder();
                for (java.util.Map.Entry<String, Integer> entry : room.getPoiCounts().entrySet()) {
                    if (poi.length() > 0) {
                        poi.append(", ");
                    }
                    poi.append(entry.getKey()).append("=").append(entry.getValue());
                    if (poi.length() > 120) {
                        poi.append("...");
                        break;
                    }
                }
                sendMessage(player, "  * " + room.getType() + " floor=" + room.getFloor()
                        + ".." + room.getTopFloor() + " cells=" + room.getCellArea()
                        + " connectors=" + room.getConnectors().size()
                        + " min=" + room.getMin().getX() + "," + room.getMin().getY() + "," + room.getMin().getZ()
                        + " max=" + room.getMax().getX() + "," + room.getMax().getY() + "," + room.getMax().getZ()
                        + (poi.length() > 0 ? " poi=[" + poi + "]" : ""));
                total++;
            }
        }
        sendMessage(player, "Total detected rooms: " + total);
    }

    private void buildStructure(EntityPlayer player, String[] arguments) {
        mca.structure.McaStructure structure = mca.structure.McaStructureRegistry.get(arguments[0]);
        if (structure == null) {
            StringBuilder ids = new StringBuilder();
            for (mca.structure.McaStructure candidate : mca.structure.McaStructureRegistry.all()) {
                if (ids.length() > 0) {
                    ids.append(", ");
                }
                ids.append(candidate.getId());
            }
            sendMessage(player, "Unknown structure '" + arguments[0] + "'. Available: " + ids);
            return;
        }
        BlockPos anchor = player.getPosition().offset(player.getHorizontalFacing(), 4);
        mca.structure.McaBlueprintPlacer.Rotation rotation = arguments.length > 1
                ? mca.structure.McaBlueprintPlacer.Rotation.parse(arguments[1])
                : mca.structure.McaBlueprintPlacer.Rotation.NONE;
        boolean mirror = arguments.length > 2 && (arguments[2].equalsIgnoreCase("true")
                || arguments[2].equalsIgnoreCase("mirror") || arguments[2].equalsIgnoreCase("1"));
        mca.structure.McaBlueprintPlacer.PlaceResult result = mca.structure.McaBlueprintPlacer.place(
                player.world, structure, anchor, rotation, mirror, true);
        storeBlueprintUndo(player, result);
        sendMessage(player, Constants.Color.GREEN + "Placed blueprint '" + structure.getId() + "' at "
                + anchor.getX() + "," + anchor.getY() + "," + anchor.getZ() + " (" + result.getPlaced()
                + " blocks, " + structure.getLayers().size() + " layers, rotation=" + rotation
                + ", mirror=" + mirror + "). Use /mca admin undo to revert.");
    }

    private void storeBlueprintUndo(EntityPlayer player, mca.structure.McaBlueprintPlacer.PlaceResult result) {
        net.minecraft.nbt.NBTTagCompound persisted = player.getEntityData()
                .getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        persisted.setTag("mca:lastBlueprintUndo", mca.structure.McaBlueprintPlacer.writeUndo(result));
        player.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
    }

    private void previewStructure(EntityPlayer player, String[] arguments) {
        mca.structure.McaStructure structure = mca.structure.McaStructureRegistry.get(arguments[0]);
        if (structure == null) {
            sendMessage(player, "Unknown structure '" + arguments[0] + "'.");
            return;
        }
        BlockPos anchor = player.getPosition().offset(player.getHorizontalFacing(), 4);
        mca.structure.McaBlueprintPlacer.Rotation rotation = arguments.length > 1
                ? mca.structure.McaBlueprintPlacer.Rotation.parse(arguments[1])
                : mca.structure.McaBlueprintPlacer.Rotation.NONE;
        boolean mirror = arguments.length > 2 && (arguments[2].equalsIgnoreCase("true")
                || arguments[2].equalsIgnoreCase("mirror") || arguments[2].equalsIgnoreCase("1"));
        int particles = mca.structure.McaBlueprintPlacer.preview(player.world, structure, anchor, rotation, mirror);
        net.minecraft.nbt.NBTTagCompound pending = new net.minecraft.nbt.NBTTagCompound();
        pending.setString("id", structure.getId());
        pending.setInteger("x", anchor.getX());
        pending.setInteger("y", anchor.getY());
        pending.setInteger("z", anchor.getZ());
        pending.setString("rotation", rotation.name());
        pending.setBoolean("mirror", mirror);
        net.minecraft.nbt.NBTTagCompound persisted = player.getEntityData()
                .getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        persisted.setTag("mca:bpPreview", pending);
        player.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
        sendMessage(player, Constants.Color.GREEN + "Previewing '" + structure.getId() + "' (" + particles
                + " particle points). Run /mca admin confirm to place or preview again to change.");
    }

    private void confirmPreview(EntityPlayer player) {
        net.minecraft.nbt.NBTTagCompound persisted = player.getEntityData()
                .getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        if (!persisted.hasKey("mca:bpPreview", 10)) {
            sendMessage(player, "No pending blueprint preview. Use /mca admin preview <structureId> first.");
            return;
        }
        net.minecraft.nbt.NBTTagCompound pending = persisted.getCompoundTag("mca:bpPreview");
        mca.structure.McaStructure structure = mca.structure.McaStructureRegistry.get(pending.getString("id"));
        if (structure == null) {
            sendMessage(player, "Previewed structure no longer exists.");
            return;
        }
        BlockPos anchor = new BlockPos(pending.getInteger("x"), pending.getInteger("y"), pending.getInteger("z"));
        mca.structure.McaBlueprintPlacer.Rotation rotation = mca.structure.McaBlueprintPlacer.Rotation.parse(
                pending.getString("rotation"));
        mca.structure.McaBlueprintPlacer.PlaceResult result = mca.structure.McaBlueprintPlacer.place(
                player.world, structure, anchor, rotation, pending.getBoolean("mirror"), true);
        storeBlueprintUndo(player, result);
        sendMessage(player, Constants.Color.GREEN + "Placed previewed blueprint '" + structure.getId()
                + "' (" + result.getPlaced() + " blocks).");
    }

    private void undoBlueprint(EntityPlayer player) {
        net.minecraft.nbt.NBTTagCompound persisted = player.getEntityData()
                .getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        if (!persisted.hasKey("mca:lastBlueprintUndo", 10)) {
            sendMessage(player, "No blueprint placement to undo.");
            return;
        }
        int restored = mca.structure.McaBlueprintPlacer.undo(player.world,
                persisted.getCompoundTag("mca:lastBlueprintUndo"));
        persisted.removeTag("mca:lastBlueprintUndo");
        player.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
        sendMessage(player, Constants.Color.GREEN + "Undid blueprint placement (" + restored + " blocks restored).");
    }

    private net.minecraftforge.fml.common.registry.VillagerRegistry.VillagerProfession resolveProfession(String raw) {
        String id = raw.indexOf(':') >= 0 ? raw : "mca:" + raw;
        if ("mca:bandit".equalsIgnoreCase(id)) {
            id = "mca:outlaw";
        }
        return mca.core.minecraft.ProfessionsMCA.registry.getValue(new net.minecraft.util.ResourceLocation(id));
    }

    private void spawnProfessionVillagers(EntityPlayer player, String[] arguments) {
        net.minecraftforge.fml.common.registry.VillagerRegistry.VillagerProfession profession =
                resolveProfession(arguments[0]);
        if (profession == null) {
            sendMessage(player, "Unknown profession '" + arguments[0] + "'.");
            return;
        }
        int count = 1;
        if (arguments.length > 1) {
            try {
                count = Math.max(1, Math.min(20, Integer.parseInt(arguments[1])));
            } catch (NumberFormatException ignored) {
            }
        }
        for (int i = 0; i < count; i++) {
            EntityVillagerMCA villager = new EntityVillagerMCA(player.world);
            villager.setPosition(player.posX + 1.5D + i, player.posY, player.posZ + 1.5D);
            villager.setProfession(profession);
            villager.setVanillaCareer(profession.getRandomCareer(player.world.rand));
            villager.refreshSpecialAI();
            player.world.spawnEntity(villager);
        }
        sendMessage(player, Constants.Color.GREEN + "Spawned " + count + " villager(s) with profession "
                + profession.getRegistryName() + ".");
    }

    private void setNearestVillagerProfession(EntityPlayer player, String[] arguments) {
        net.minecraftforge.fml.common.registry.VillagerRegistry.VillagerProfession profession =
                resolveProfession(arguments[0]);
        if (profession == null) {
            sendMessage(player, "Unknown profession '" + arguments[0] + "'.");
            return;
        }
        EntityVillagerMCA nearest = findNearestVillager(player, 32.0D);
        if (nearest == null) {
            sendMessage(player, "No villager found within 32 blocks.");
            return;
        }
        nearest.setProfession(profession);
        nearest.setVanillaCareer(profession.getRandomCareer(player.world.rand));
        nearest.refreshSpecialAI();
        sendMessage(player, Constants.Color.GREEN + "Set " + nearest.getName() + " profession to "
                + profession.getRegistryName() + ".");
    }

    private void setNearbyHearts(EntityPlayer player, String[] arguments) {
        int value;
        try {
            value = Math.max(0, Math.min(100, Integer.parseInt(arguments[0])));
        } catch (NumberFormatException e) {
            sendMessage(player, "Hearts value must be a number between 0 and 100.");
            return;
        }
        int changed = 0;
        for (Entity entity : player.world.loadedEntityList) {
            if (entity instanceof EntityVillagerMCA) {
                ((EntityVillagerMCA) entity).getPlayerHistoryFor(player.getUniqueID()).setHearts(value);
                changed++;
            }
        }
        sendMessage(player, Constants.Color.GREEN + "Set hearts to " + value + " for " + changed + " villager(s).");
    }

    private void setNearbyMood(EntityPlayer player, String[] arguments) {
        int value;
        try {
            value = Integer.parseInt(arguments[0]);
        } catch (NumberFormatException e) {
            sendMessage(player, "Mood value must be a number.");
            return;
        }
        int changed = 0;
        for (Entity entity : player.world.loadedEntityList) {
            if (entity instanceof EntityVillagerMCA) {
                EntityVillagerMCA villager = (EntityVillagerMCA) entity;
                villager.setMoodValue(value);
                changed++;
            }
        }
        sendMessage(player, Constants.Color.GREEN + "Set mood value to " + value + " for " + changed + " villager(s).");
    }

    private void giveAdventurerJournal(EntityPlayer player) {
        ItemStack journal = new ItemStack(mca.core.minecraft.ItemsMCA.ADVENTURER_JOURNAL, 1);
        if (!player.inventory.addItemStackToInventory(journal)) {
            player.entityDropItem(journal, 0.5F);
        }
        sendMessage(player, Constants.Color.GREEN + "Given an Adventurer Journal.");
    }

    private EntityVillagerMCA findNearestVillager(EntityPlayer player, double range) {
        net.minecraft.util.math.AxisAlignedBB area = new net.minecraft.util.math.AxisAlignedBB(
                player.posX - range, player.posY - 16.0D, player.posZ - range,
                player.posX + range, player.posY + 16.0D, player.posZ + range);
        EntityVillagerMCA nearest = null;
        double best = Double.MAX_VALUE;
        for (Entity entity : player.world.getEntitiesWithinAABB(EntityVillagerMCA.class, area)) {
            EntityVillagerMCA villager = (EntityVillagerMCA) entity;
            double distance = villager.getDistanceSq(player);
            if (distance < best) {
                best = distance;
                nearest = villager;
            }
        }
        return nearest;
    }

    private void assignAdventurerQuest(EntityPlayer player, String[] arguments) {
        net.minecraft.util.math.AxisAlignedBB area = new net.minecraft.util.math.AxisAlignedBB(
                player.posX - 32.0D, player.posY - 16.0D, player.posZ - 32.0D,
                player.posX + 32.0D, player.posY + 16.0D, player.posZ + 32.0D);
        EntityVillagerMCA nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (Entity entity : player.world.getEntitiesWithinAABB(EntityVillagerMCA.class, area)) {
            EntityVillagerMCA villager = (EntityVillagerMCA) entity;
            if (mca.adventurer.AdventurerQuestManager.isAdventurer(villager)) {
                double distance = villager.getDistanceSq(player);
                if (distance < nearestDistance) {
                    nearestDistance = distance;
                    nearest = villager;
                }
            }
        }
        if (nearest == null) {
            sendMessage(player, "No adventurer found within 32 blocks.");
            return;
        }
        boolean assigned = mca.adventurer.AdventurerQuestManager.assignQuest(nearest, player, arguments[0]);
        sendMessage(player, assigned ? Constants.Color.GREEN + "Assigned quest '" + arguments[0] + "' to "
                + nearest.getName() + "." : "Could not assign quest.");
    }

    private void spawnAncientCultist(EntityPlayer player) {
        mca.entity.EntityAncientCultist cultist = new mca.entity.EntityAncientCultist(player.world);
        cultist.setPosition(player.posX + 2.0D, player.posY, player.posZ + 2.0D);
        player.world.spawnEntity(cultist);
        sendMessage(player, Constants.Color.GREEN + "Spawned an Ancient Cultist.");
    }

    private List<String> getAdminTabCompletions(MinecraftServer server, String[] args) {
        if (args.length == 0) {
            return Arrays.asList(AdminSubcommand.names());
        }

        if (args.length == 1) {
            return getListOfStringsMatchingLastWord(args, AdminSubcommand.names());
        }

        if (args.length == 2 && AdminSubcommand.RPD.name.equalsIgnoreCase(args[0])) {
            return getListOfStringsMatchingLastWord(args, server.getOnlinePlayerNames());
        }
        if (args.length == 2 && (AdminSubcommand.BUILD.name.equalsIgnoreCase(args[0])
                || AdminSubcommand.PREVIEW.name.equalsIgnoreCase(args[0]))) {
            List<String> ids = new java.util.ArrayList<>();
            for (mca.structure.McaStructure structure : mca.structure.McaStructureRegistry.all()) {
                ids.add(structure.getId());
            }
            return getListOfStringsMatchingLastWord(args, ids);
        }
        if (args.length == 3 && (AdminSubcommand.BUILD.name.equalsIgnoreCase(args[0])
                || AdminSubcommand.PREVIEW.name.equalsIgnoreCase(args[0]))) {
            return getListOfStringsMatchingLastWord(args, Arrays.asList("none", "90", "180", "270"));
        }
        if (args.length == 4 && (AdminSubcommand.BUILD.name.equalsIgnoreCase(args[0])
                || AdminSubcommand.PREVIEW.name.equalsIgnoreCase(args[0]))) {
            return getListOfStringsMatchingLastWord(args, Arrays.asList("false", "true"));
        }
        if (args.length == 2 && AdminSubcommand.QUEST.name.equalsIgnoreCase(args[0])) {
            return getListOfStringsMatchingLastWord(args, Arrays.asList("explore", "patrol", "scout", "hunt", "story", "story_ruins", "story_cult"));
        }
        if (args.length == 2 && (AdminSubcommand.SPAWN.name.equalsIgnoreCase(args[0])
                || AdminSubcommand.SETPROF.name.equalsIgnoreCase(args[0]))) {
            List<String> professions = new java.util.ArrayList<>();
            for (net.minecraft.util.ResourceLocation key : mca.core.minecraft.ProfessionsMCA.registry.getKeys()) {
                professions.add(key.toString());
            }
            return getListOfStringsMatchingLastWord(args, professions);
        }

        return Collections.emptyList();
    }

    private void forceFullHearts(EntityPlayer player) {
        for (Entity entity : player.world.loadedEntityList) {
            if (entity instanceof EntityVillagerMCA) {
                EntityVillagerMCA villager = (EntityVillagerMCA) entity;
                villager.getPlayerHistoryFor(player.getUniqueID()).setHearts(100);
            }
        }
        sendMessage(player, Constants.Color.GREEN + "Forced full hearts on all villagers.");
    }

    private void forceBabyGrow(EntityPlayer player) {
        for (ItemStack stack : player.inventory.mainInventory) {
            if (stack.getItem() instanceof ItemBaby) {
                stack.getTagCompound().setInteger("age", MCA.getConfig().babyGrowUpTime);
            }
        }
        sendMessage(player, Constants.Color.GREEN + "Forced any held babies to grow up age.");
    }

    private void forceChildGrow(EntityPlayer player) {
        player.world.loadedEntityList.stream()
                .filter(e -> e instanceof EntityVillagerMCA && ((EntityVillagerMCA) e).isChild())
                .forEach(e -> ((EntityVillagerMCA) e).addGrowth(999999));
        sendMessage(player, Constants.Color.GREEN + "Forced any children to grow to adults.");
    }

    private void clearLoadedVillagers(EntityPlayer player) {
        int count = 0;
        for (Entity entity : player.world.loadedEntityList) {
            if (entity instanceof EntityVillagerMCA) {
                entity.setDead();
                count++;
            }
        }
        sendMessage(player, Constants.Color.GREEN + "Cleared " + count + " villagers from the world.");
    }

    private void incrementHearts(EntityPlayer player) {
        for (Entity entity : player.world.loadedEntityList) {
            if (entity instanceof EntityVillagerMCA) {
                ((EntityVillagerMCA) entity).getPlayerHistoryFor(player.getUniqueID()).changeHearts(10);
            }
        }
        sendMessage(player, Constants.Color.GREEN + "Increased hearts for all villagers by 10.");
    }

    private void decrementHearts(EntityPlayer player) {
        for (Entity entity : player.world.loadedEntityList) {
            if (entity instanceof EntityVillagerMCA) {
                ((EntityVillagerMCA) entity).getPlayerHistoryFor(player.getUniqueID()).changeHearts(-10);
            }
        }
        sendMessage(player, Constants.Color.GREEN + "Decreased hearts for all villagers by 10.");
    }

    private void spawnGrimReaper(EntityPlayer player) {
        EntityGrimReaper reaper = new EntityGrimReaper(player.world);
        reaper.setPosition(player.posX, player.posY, player.posZ);
        player.world.spawnEntity(reaper);
    }

    private void killGrimReaper(EntityPlayer player) {
        player.world.loadedEntityList.stream()
                .filter(e -> e instanceof EntityGrimReaper)
                .forEach(Entity::setDead);
    }

    private void dumpPlayerData(EntityPlayer player) {
        PlayerSaveData.get(player).dump(player);
    }

    private void resetVillagerData(EntityPlayer sender, String[] arguments) {
        Optional<EntityVillagerMCA> target = Util.getEntityByUUID(sender.world, UUID.fromString(arguments[0]), EntityVillagerMCA.class);
        if (!target.isPresent()) {
            sendMessage(sender, "Target villager was not found.");
        } else {
            target.get().reset();
            sendMessage(sender, target.get().getDisplayName().getUnformattedText() + " has been reset successfully.");
        }
    }

    private void resetPlayerData(MinecraftServer server, EntityPlayer sender, String[] arguments) {
        EntityPlayer target = server.getPlayerList().getPlayerByUsername(arguments[0]);
        if (target == null) {
            sendMessage(sender, "Player not found on the server.");
        } else {
            PlayerSaveData.get(target).reset();
            sendMessage(sender, "Player data for " + target.getName() + " has been reset successfully.");
            sendMessage(target, "Your player data has been reset by " + sender.getName() + ".");
        }
    }

    private void clearVillagerEditors(EntityPlayer sender) {
        ItemStack editorStack = new ItemStack(ItemsMCA.VILLAGER_EDITOR);
        sender.world.playerEntities.stream()
                .filter(player -> player.inventory.hasItemStack(editorStack))
                .forEach(player -> {
                    int slot = 0;
                    while (slot < player.inventory.getSizeInventory() - 1) {
                        if (player.inventory.getStackInSlot(slot).getItem() == ItemsMCA.VILLAGER_EDITOR) {
                            player.inventory.setInventorySlotContents(slot, ItemStack.EMPTY);
                        }
                        slot++;
                    }
                });
        sendMessage(sender, "All villager editors cleared from inventories.");
    }

    private void sendMessage(ICommandSender commandSender, String message) {
        commandSender.sendMessage(new TextComponentString(Constants.Color.GOLD + "[MCA] " + Constants.Format.RESET + message));
    }

    private void sendMessage(ICommandSender commandSender, String message, boolean noPrefix) {
        if (noPrefix) {
            commandSender.sendMessage(new TextComponentString(message));
        } else {
            sendMessage(commandSender, message);
        }
    }

    private void displayHelp(ICommandSender commandSender) {
        sendMessage(commandSender, Constants.Color.DARKRED + "--- " + Constants.Color.GOLD + "PLAYER COMMANDS" + Constants.Color.DARKRED + " ---", true);
        for (Subcommand command : Subcommand.values()) {
            if (command == Subcommand.ADMIN || command == Subcommand.HELP) {
                continue;
            }
            sendMessage(commandSender, Constants.Color.WHITE + " " + command.usage + Constants.Color.GOLD + " - " + command.description, true);
        }
        sendMessage(commandSender, Constants.Color.DARKRED + "--- " + Constants.Color.GOLD + "GLOBAL COMMANDS" + Constants.Color.DARKRED + " ---", true);
        sendMessage(commandSender, Constants.Color.WHITE + " /mca admin <subcommand> " + Constants.Color.GOLD + " - Runs an administrative MCA command.", true);
        sendMessage(commandSender, Constants.Color.WHITE + " /mca help " + Constants.Color.GOLD + " - " + Subcommand.HELP.description, true);
    }

    private void displayAdminHelp(ICommandSender commandSender) {
        sendMessage(commandSender, Constants.Color.DARKRED + "--- " + Constants.Color.GOLD + "OP COMMANDS" + Constants.Color.DARKRED + " ---", true);
        for (AdminSubcommand command : AdminSubcommand.values()) {
            if (command == AdminSubcommand.HELP) {
                continue;
            }
            String warning = command == AdminSubcommand.CLV ? " " + Constants.Color.RED + "(IRREVERSIBLE)" : "";
            sendMessage(commandSender, Constants.Color.WHITE + " " + command.usage + Constants.Color.GOLD + " - " + command.description + warning, true);
        }
        sendMessage(commandSender, Constants.Color.DARKRED + "--- " + Constants.Color.GOLD + "GLOBAL COMMANDS" + Constants.Color.DARKRED + " ---", true);
        sendMessage(commandSender, Constants.Color.WHITE + " " + AdminSubcommand.HELP.usage + Constants.Color.GOLD + " - " + AdminSubcommand.HELP.description, true);
    }
}
