package net.masuno.spear;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Manages spear upgrades, playtime tracking, and data persistence
 */
public class SpearUpgradeManager {
    private static final String DATA_FILE = "spear_player_data.json";
    private static SpearUpgradeManager INSTANCE;

    private final Map<UUID, PlayerSpearData> playerDataMap = new HashMap<>();
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private Path dataFilePath;
    private int tickCounter = 0;

    private SpearUpgradeManager() {
        registerEvents();
    }

    public static SpearUpgradeManager getInstance() {
        if (INSTANCE == null) {
            INSTANCE = new SpearUpgradeManager();
        }
        return INSTANCE;
    }

    private void registerEvents() {
        ServerLifecycleEvents.SERVER_STARTED.register(this::onServerStart);
        ServerLifecycleEvents.SERVER_STOPPING.register(this::onServerStop);
    }

    private void onServerStart(MinecraftServer server) {
        // Get the world save directory
        dataFilePath = server.getRunDirectory()
            .toPath()
            .resolve("world")
            .resolve(DATA_FILE);
        loadData();
    }

    private void onServerStop(MinecraftServer server) {
        saveData();
    }

    /**
     * Gets or creates player data
     */
    public PlayerSpearData getPlayerData(UUID playerUuid) {
        return playerDataMap.computeIfAbsent(playerUuid, PlayerSpearData::new);
    }

    /**
     * Handles player joining the server
     */
    public void onPlayerJoin(ServerPlayerEntity player) {
        PlayerSpearData data = getPlayerData(player.getUuid());

        // Give starter spear on first join
        if (!data.hasReceivedStarterSpear()) {
            giveSpear(player, PlayerSpearData.SpearTier.WOODEN);
            data.setReceivedStarterSpear(true);
            player.sendMessage(
                Text.literal("Welcome! You've received a ")
                    .formatted(Formatting.GREEN)
                    .append(Text.literal("Wooden Spear")
                        .formatted(Formatting.GOLD))
                    .append(Text.literal(". It will upgrade as you play!")
                        .formatted(Formatting.GREEN)),
                false
            );
            saveData();
        }
    }

    /**
     * Updates playtime for all online players (called every tick)
     */
    public void tick(MinecraftServer server) {
        tickCounter++;

        // Update playtime every second (20 ticks)
        if (tickCounter % 20 == 0) {
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                PlayerSpearData data = getPlayerData(player.getUuid());
                data.addPlaytimeTicks(20);

                checkAndApplyUpgrades(player, data);
            }
        }

        // Save data every 5 minutes (6000 ticks)
        if (tickCounter % 6000 == 0) {
            saveData();
        }
    }

    /**
     * Checks if player is eligible for upgrades and applies them
     */
    private void checkAndApplyUpgrades(ServerPlayerEntity player, PlayerSpearData data) {
        // Check for automatic upgrades (all except Netherite)
        if (data.shouldAutoUpgrade()) {
            PlayerSpearData.SpearTier newTier = data.getEligibleTier();
            upgradePlayerSpear(player, data, newTier);
            data.setCurrentTier(newTier);
            data.setNotifiedForCurrentTier(true);
            saveData();
        }
        // Check if player reached Netherite threshold
        else if (data.shouldBeNotifiedForNetherite()) {
            data.setNetheriteReady(true);
            player.sendMessage(
                Text.literal("⚡ Your spear is ready for ")
                    .formatted(Formatting.GOLD)
                    .append(Text.literal("Netherite Upgrade")
                        .formatted(Formatting.DARK_PURPLE, Formatting.BOLD))
                    .append(Text.literal("! Use a Smithing Table with a Netherite Upgrade Template.")
                        .formatted(Formatting.GOLD)),
                false
            );
            saveData();
        }
    }

    /**
     * Upgrades a player's spear by replacing it in their inventory
     */
    private void upgradePlayerSpear(ServerPlayerEntity player, PlayerSpearData data,
                                    PlayerSpearData.SpearTier newTier) {
        // Remove old spear from inventory
        removeSpearFromInventory(player, getTierItem(data.getCurrentTier()));

        // Give new spear
        giveSpear(player, newTier);

        // Send upgrade notification
        player.sendMessage(
            Text.literal("⬆ Your spear has been upgraded to ")
                .formatted(Formatting.GREEN)
                .append(Text.literal(newTier.getDisplayName() + " Spear")
                    .formatted(Formatting.GOLD, Formatting.BOLD))
                .append(Text.literal("!")
                    .formatted(Formatting.GREEN)),
            false
        );
    }

    /**
     * Gives a spear of the specified tier to the player
     */
    private void giveSpear(ServerPlayerEntity player, PlayerSpearData.SpearTier tier) {
        Item spearItem = getTierItem(tier);
        ItemStack spear = new ItemStack(spearItem);

        // Try to add to inventory, if full drop at player's location
        if (!player.getInventory().insertStack(spear)) {
            player.dropItem(spear, false);
        }
    }

    /**
     * Removes a specific spear from player's inventory
     */
    private void removeSpearFromInventory(ServerPlayerEntity player, Item spearItem) {
        for (int i = 0; i < player.getInventory().size(); i++) {
            ItemStack stack = player.getInventory().getStack(i);
            if (stack.getItem() == spearItem) {
                player.getInventory().removeStack(i);
                return;
            }
        }
    }

    /**
     * Gets the Item for a specific tier
     */
    private Item getTierItem(PlayerSpearData.SpearTier tier) {
        return switch (tier) {
            case WOODEN -> ModItems.WOODEN_SPEAR;
            case GOLDEN -> ModItems.GOLDEN_SPEAR;
            case STONE -> ModItems.STONE_SPEAR;
            case IRON -> ModItems.IRON_SPEAR;
            case DIAMOND -> ModItems.DIAMOND_SPEAR;
            case NETHERITE -> ModItems.NETHERITE_SPEAR;
        };
    }

    /**
     * Called when a player upgrades to Netherite at smithing table
     */
    public void onNetheriteUpgrade(ServerPlayerEntity player) {
        PlayerSpearData data = getPlayerData(player.getUuid());

        if (data.isNetheriteReady() && data.getCurrentTier() == PlayerSpearData.SpearTier.DIAMOND) {
            data.setCurrentTier(PlayerSpearData.SpearTier.NETHERITE);
            data.setNetheriteReady(false);

            player.sendMessage(
                Text.literal("✨ Congratulations! Your spear is now ")
                    .formatted(Formatting.GOLD)
                    .append(Text.literal("Netherite")
                        .formatted(Formatting.DARK_PURPLE, Formatting.BOLD))
                    .append(Text.literal("!")
                        .formatted(Formatting.GOLD)),
                false
            );

            saveData();
        }
    }

    /**
     * Saves all player data to JSON file
     */
    private void saveData() {
        if (dataFilePath == null) return;

        try (Writer writer = new FileWriter(dataFilePath.toFile())) {
            JsonObject root = new JsonObject();

            for (Map.Entry<UUID, PlayerSpearData> entry : playerDataMap.entrySet()) {
                JsonObject playerJson = new JsonObject();
                PlayerSpearData data = entry.getValue();

                playerJson.addProperty("playtimeMinutes", data.getPlaytimeMinutes());
                playerJson.addProperty("currentTier", data.getCurrentTier().name());
                playerJson.addProperty("hasReceivedStarterSpear", data.hasReceivedStarterSpear());
                playerJson.addProperty("netheriteReady", data.isNetheriteReady());
                playerJson.addProperty("notifiedForCurrentTier", data.hasBeenNotifiedForCurrentTier());

                root.add(entry.getKey().toString(), playerJson);
            }

            gson.toJson(root, writer);
        } catch (IOException e) {
            System.err.println("Failed to save spear player data: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Loads player data from JSON file
     */
    private void loadData() {
        if (dataFilePath == null || !Files.exists(dataFilePath)) {
            return;
        }

        try (Reader reader = new FileReader(dataFilePath.toFile())) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();

            for (String uuidString : root.keySet()) {
                UUID uuid = UUID.fromString(uuidString);
                JsonObject playerJson = root.getAsJsonObject(uuidString);

                int playtimeMinutes = playerJson.get("playtimeMinutes").getAsInt();
                PlayerSpearData.SpearTier currentTier = PlayerSpearData.SpearTier.valueOf(
                    playerJson.get("currentTier").getAsString()
                );
                boolean hasReceivedStarterSpear = playerJson.get("hasReceivedStarterSpear").getAsBoolean();
                boolean netheriteReady = playerJson.get("netheriteReady").getAsBoolean();
                boolean notifiedForCurrentTier = playerJson.get("notifiedForCurrentTier").getAsBoolean();

                PlayerSpearData data = new PlayerSpearData(
                    uuid, playtimeMinutes, currentTier,
                    hasReceivedStarterSpear, netheriteReady, notifiedForCurrentTier
                );

                playerDataMap.put(uuid, data);
            }

            System.out.println("Loaded spear data for " + playerDataMap.size() + " players");
        } catch (IOException e) {
            System.err.println("Failed to load spear player data: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Gets player's current playtime in minutes (for debugging/commands)
     */
    public int getPlaytimeMinutes(UUID playerUuid) {
        return getPlayerData(playerUuid).getPlaytimeMinutes();
    }

    /**
     * Gets player's current spear tier (for debugging/commands)
     */
    public PlayerSpearData.SpearTier getCurrentTier(UUID playerUuid) {
        return getPlayerData(playerUuid).getCurrentTier();
    }
}
