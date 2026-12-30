package mca.core;

import net.minecraftforge.common.config.ConfigElement;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.fml.client.config.IConfigElement;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Config implements Serializable {
    private transient final Configuration config;

    public boolean overwriteOriginalVillagers;
    public boolean enableDiminishingReturns;
    public boolean enableInfection;
    public int infectionChance;
    public boolean allowGrimReaper;
    public int guardSpawnRate;
    public int procreationCooldown;
    public int chanceToHaveTwins;
    public int marriageHeartsRequirement;
    public int bouquetHeartsRequirement;
    public int trackVillagerPositionEveryNTicks;
    public boolean showNameTags;
    public float nameTagDistance;
    public boolean enableBoobs;
    public int babyGrowUpTime;
    public int childGrowUpTime;
    public int villagerSpawnerCap;
    public int villagerSpawnerRateMinutes;
    public int villagerMaxHealth;
    public boolean allowTrading;
    public boolean logVillagerDeaths;
    public boolean enableRevivals;
    public String villagerChatPrefix;
    public boolean allowPlayerMarriage;
    public boolean enableAdminCommands;
    public boolean allowRoseGoldGeneration;
    public boolean giveCrystalBall;
    public boolean enableStructureSpawning;
    public boolean serverEnableStructureSpawning;
    public boolean enableGraveyardBurial;
    public String defaultHeadstoneType;
    public boolean enableMourning;
    public float giftMoodEffect;
    public float baseGiftMoodEffect;
    public float traitChance;
    public float traitInheritChance;
    public String[] disabledTraits;
    public float geneticImmigrantChance;
    public int giftDesaturationQueueLength;
    public float giftDesaturationFactor;
    public double giftDesaturationExponent;
    public double giftSatisfactionFactor;
    public int giftDesaturationReset;
    public int greetHeartsThreshold;
    public int greetAfterDays;
    public boolean allowAnyNightOwl;
    public float nightOwlChance;
    public int villageRadius;
    public int villageScanRadius;
    public int villageScanInterval;
    public boolean enableVillageAutoScan;
    public float marriageChancePerMinute;
    public float villagerProcreationChancePerMinute;
    public float villagePopulationThreshold;
    public float villageMarriageThreshold;
    public boolean villagerMarriageNotification;
    public boolean villagerBirthNotification;
    public boolean enterVillageNotification;
    public float adventurerAtInnChancePerMinute;
    public int adventurerStayTime;
    public boolean innSpawnsAdventurers;
    public boolean innSpawnsCultists;
    public boolean innSpawnsWanderingTraders;
    public boolean innArrivalNotification;
    public float taxesFactor;
    public int taxSeason;
    public Map<String, Float> taxesMap = new LinkedHashMap<>();
    public String[] unsafeBlocksToTeleportOn;

    public Config(FMLPreInitializationEvent event) {
        config = new Configuration(event.getSuggestedConfigurationFile());
        addConfigValues();
    }

    private void addConfigValues() {
        overwriteOriginalVillagers = config.get("General", "Overwrite Original Villagers?", true, "Should original villagers be overwritten by MCA villagers?").getBoolean();
        enableDiminishingReturns = config.get("General", "Enable Interaction Fatigue?", true, "Should interactions yield diminishing returns over time?").getBoolean();
        enableInfection = config.get("General", "Enable Zombie Infection?", true, "Should zombies be able to infect villagers?").getBoolean();
        infectionChance = config.get("General", "Chance of Infection", 5, "Chance that a villager will be infected on hit from a zombie. Default is 5 for 5%.").getInt();
        allowGrimReaper = config.get("General", "Allow Grim Reaper?", true, "Should the Grim Reaper boss be enabled?").getBoolean();
        guardSpawnRate = config.get("General", "Guard Spawn Rate", 6, "How many villagers that should be in a village before a guard spawns.").getInt();
        procreationCooldown = config.get("General", "Procreation Cooldown", 72000, "Time in ticks before villagers or players can procreate again. High-version MCA defaults to 72000 ticks.").getInt();
        chanceToHaveTwins = config.get("General", "Chance to Have Twins", 2, "Chance that you will have twins. Default is 2 for 2%.").getInt();
        marriageHeartsRequirement = config.get("General", "Marriage Hearts Requirement", 100, "Number of hearts required to get married.").getInt();
        bouquetHeartsRequirement = config.get("General", "Bouquet Hearts Requirement", 10, "Number of hearts required to give a villager a bouquet.").getInt();
        trackVillagerPositionEveryNTicks = config.get("General", "Tracker Update Interval", 200, "Number of ticks between villager tracker position updates.").getInt();
        showNameTags = config.get("General", "Show Name Tags", true, "Show villager name tags above their heads.").getBoolean();
        nameTagDistance = (float) config.get("General", "Name Tag Distance", 5.0D, "Maximum distance at which villager name tags are visible.").getDouble();
        enableBoobs = config.get("General", "Enable Breast Morphology", true, "Render female breast morphology based on genetics.").getBoolean();
        babyGrowUpTime = config.get("General", "Baby Grow Up Time (Minutes)", 30, "Minutes it takes for a baby to be ready to grow up.").getInt();
        childGrowUpTime = config.get("General", "Child Grow Up Time (Minutes)", 60, "Minutes it takes for a child to grow into an adult.").getInt();
        villagerSpawnerCap = config.get("General", "Villager Spawner Cap", 5, "Maximum number of villagers that a spawner will create in the area before it stops.").getInt();
        villagerSpawnerRateMinutes = config.get("General", "Villager Spawner Rate", 30, "The spawner will spawn 1 villager per this many minutes.").getInt();
        allowTrading = config.get("General", "Enable Trading?", true, "Is trading with villagers enabled?").getBoolean();
        logVillagerDeaths = config.get("General", "Log Villager Deaths?", true, "Should villager deaths be logged?").getBoolean();
        enableRevivals = config.get("General", "Enable Revivals?", true, "Should reviving dead villagers be enabled?").getBoolean();
        villagerChatPrefix = config.get("General", "Villager Chat Prefix", "", "Formatting prefix used for all chat with villagers.").getString();
        allowPlayerMarriage = config.get("General", "Allow Player Marriage?", true, "Enables or disables player marriage.").getBoolean();
        enableAdminCommands = config.get("General", "Enable Admin Commands?", true, "Enables or disables MCA admin commands for ops.").getBoolean();
        allowRoseGoldGeneration = config.get("General", "Allow Rose Gold World Generation", true, "If enabled, generates rose gold in your world. If disabled, generates stone instead.").getBoolean();
        giveCrystalBall = config.get("General", "Give Crystal Ball", true, "Give each player a crystal ball until their destiny is chosen.").getBoolean();
        enableStructureSpawning = config.get("General", "Enable Destiny Structures", true, "Allow crystal ball destiny structures in single-player and LAN worlds.").getBoolean();
        serverEnableStructureSpawning = config.get("server", "Enable Destiny Structures", false, "Allow crystal ball destiny structures on dedicated servers.").getBoolean();
        enableGraveyardBurial = config.get("General", "Enable Graveyard Burial?", true, "Should dead villagers be buried in the nearest empty gravestone? Lingering graves can be revived with the Staff of Life or a charged Scythe.").getBoolean();
        defaultHeadstoneType = config.get("General", "Default Headstone Type", "cross_headstone", "Block ID (without namespace) of the headstone placed for remembered villagers when no empty grave is nearby.").getString();
        enableMourning = config.get("General", "Enable Mourning?", true, "Should villagers hold flowers and grieve at the graves of deceased family members and occasionally mourn occupied graves?").getBoolean();
        giftMoodEffect = (float) config.get("General", "Gift Mood Effect", 0.5D, "How much a gift influences a villager's mood.").getDouble();
        baseGiftMoodEffect = config.get("General", "Base Gift Mood Effect", 2, "Base mood effect of a gift, independent of previous gifts.").getInt();
        traitChance = (float) config.get("General", "Trait Chance", 0.25D, "Chance multiplier (0-1) of a villager having a trait. High-version MCA defaults to 0.25.").getDouble();
        traitInheritChance = (float) config.get("General", "Trait Inherit Chance", 0.5D, "Chance multiplier (0-1) of a child inheriting a parent's trait. High-version MCA defaults to 0.5.").getDouble();
        disabledTraits = config.getStringList("Disabled Traits", "General", new String[0], "Trait ids (e.g. 'sirben' or 'mca:sirben') that will not be randomly assigned. Existing traits are kept.");
        geneticImmigrantChance = (float) config.get("General", "Genetic Immigrant Chance", 0.2D, "Chance that a newly spawned villager ignores local climate for its skin pigmentation genes.").getDouble();
        giftDesaturationQueueLength = config.get("General", "Gift Desaturation Queue Length", 16, "Number of entries in the gift desaturation queue.").getInt();
        giftDesaturationFactor = (float) config.get("General", "Gift Desaturation Factor", 0.5D, "Factor controlling how much repeated gifts lose effectiveness.").getDouble();
        giftDesaturationExponent = config.get("General", "Gift Desaturation Exponent", 0.85D, "Exponent applied to desaturation formula; reduces impact of expensive gifts.").getDouble();
        giftSatisfactionFactor = config.get("General", "Gift Satisfaction Factor", 0.33D, "Factor multiplying the satisfaction value to determine heart impact from gifts.").getDouble();
        giftDesaturationReset = config.get("General", "Gift Desaturation Reset", 24000, "Time (in ticks) after which one gift desaturation entry is popped.").getInt();
        greetHeartsThreshold = config.get("General", "Greet Hearts Threshold", 75, "Minimum absolute hearts for a villager to greet a returning player.").getInt();
        greetAfterDays = config.get("General", "Greet After Days", 1, "Days a player must be away before a friendly villager greets them.").getInt();
        allowAnyNightOwl = config.get("General", "Allow Any Night Owl", false, "Allow villagers to use the night-owl schedule like high-version MCA.").getBoolean();
        nightOwlChance = (float) config.get("General", "Night Owl Chance", 0.5D, "Chance that a villager uses the night-owl or night-guard schedule when night owls are enabled.").getDouble();
        villageRadius = config.get("Village", "Village Radius", 64, "Default radius of an MCA village.").getInt();
        villageScanRadius = config.get("Village", "Building Scan Radius", 32, "Radius scanned around the village center for buildings.").getInt();
        villageScanInterval = config.get("Village", "Building Scan Interval", 6000, "Ticks between automatic building scans.").getInt();
        enableVillageAutoScan = config.get("Village", "Enable Village Auto Scan", true, "Automatically scan villages for buildings.").getBoolean();
        marriageChancePerMinute = (float) config.get("Village", "Marriage Chance Per Minute", 0.05D, "Chance (0-1) per minute that a villager marriage event occurs in the village.").getDouble();
        villagerProcreationChancePerMinute = (float) config.get("Village", "Villager Procreation Chance Per Minute", 0.05D, "Chance (0-1) per minute that a married couple in the village will procreate.").getDouble();
        villagePopulationThreshold = (float) config.get("Village", "Population Threshold", 0.75D, "Villagers stop procreating when the population reaches this fraction of the village bed capacity.").getDouble();
        villageMarriageThreshold = (float) config.get("Village", "Marriage Threshold", 0.5D, "Marriage events only occur when the fraction of unmarried adults is above this threshold.").getDouble();
        villagerMarriageNotification = config.get("Village", "Villager Marriage Notification", true, "Notify players in the village when two villagers marry.").getBoolean();
        villagerBirthNotification = config.get("Village", "Villager Birth Notification", true, "Notify players in the village when a villager gives birth.").getBoolean();
        enterVillageNotification = config.get("Village", "Enter Village Notification", true, "Show a chat message when entering or leaving an MCA village.").getBoolean();
        adventurerAtInnChancePerMinute = (float) config.get("Village", "Adventurer At Inn Chance Per Minute", 0.05D, "Chance (0-1) per minute that an inn attracts a visitor.").getDouble();
        adventurerStayTime = config.get("Village", "Adventurer Stay Time", 48000, "Ticks a visitor stays at an inn before leaving (reserved for despawn-aware visitors).").getInt();
        innSpawnsAdventurers = config.get("Village", "Inn Spawns Adventurers", true, "Allow random adventurer visitors at inns.").getBoolean();
        innSpawnsCultists = config.get("Village", "Inn Spawns Cultists", true, "Allow sinister visitors at inns.").getBoolean();
        innSpawnsWanderingTraders = config.get("Village", "Inn Spawns Wandering Traders", true, "Allow travelling merchant visitors at inns.").getBoolean();
        innArrivalNotification = config.get("Village", "Inn Arrival Notification", true, "Notify players in the village when a visitor arrives at an inn.").getBoolean();
        taxesFactor = (float) config.get("Village", "Taxes Factor", 0.5D, "Multiplier applied to village taxes collected each tax season.").getDouble();
        taxSeason = config.get("Village", "Tax Season", 168000, "Ticks between village tax seasons. High-version MCA defaults to 168000.").getInt();
        taxesMap.clear();
        String[] taxEntries = config.get("Village", "Taxes Map", new String[]{"minecraft:emerald=1.0"},
                "Item id and value pairs separated by '=', e.g. minecraft:emerald=1.0.").getStringList();
        for (String entry : taxEntries) {
            if (entry == null) {
                continue;
            }
            int split = entry.indexOf('=');
            if (split <= 0 || split >= entry.length() - 1) {
                continue;
            }
            String id = entry.substring(0, split).trim();
            String priceText = entry.substring(split + 1).trim();
            try {
                float price = Float.parseFloat(priceText);
                if (id.length() > 0 && Float.isFinite(price) && price > 0.0F) {
                    taxesMap.put(id, price);
                }
            } catch (NumberFormatException ignored) {
            }
        }
        if (taxesMap.isEmpty()) {
            taxesMap.put("minecraft:emerald", 1.0F);
        }
        unsafeBlocksToTeleportOn = config.getStringList("Unsafe Blocks To Teleport On", "General",
                new String[]{"#climbable", "#fence_gates", "#fences", "#fire", "#portals", "#slabs", "#stairs", "#trapdoors", "#walls"},
                "Blocks or tags villagers will not teleport onto.");
        villagerMaxHealth = config.get("General", "Villager Max Health", 20, "Each villager's maximum health. 1 point equals 1 heart.").getInt();
        config.save();
    }

    public Configuration getInstance() {
        return config;
    }

    /** 配置界面保存后重新读取全部字段。 */
    public void reload() {
        addConfigValues();
    }

    public List<IConfigElement> getCategories() {
        List<IConfigElement> elements = new ArrayList<>();

        for (String s : config.getCategoryNames()) {
            if (s.equals("server")) continue;

            IConfigElement element = new ConfigElement(config.getCategory(s));
            elements.addAll(element.getChildElements());
        }

        return elements;
    }
}
