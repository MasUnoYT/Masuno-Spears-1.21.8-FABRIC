package net.masuno.spear;

import java.util.UUID;

/**
 * Tracks playtime and spear upgrade status for a single player
 */
public class PlayerSpearData {
    private final UUID playerUuid;
    private int playtimeMinutes;
    private SpearTier currentTier;
    private boolean hasReceivedStarterSpear;
    private boolean netheriteReady;
    private boolean notifiedForCurrentTier;

    public enum SpearTier {
        WOODEN(0, "Wooden"),
        GOLDEN(20, "Golden"),
        STONE(40, "Stone"),
        IRON(60, "Iron"),
        DIAMOND(120, "Diamond"),
        NETHERITE(200, "Netherite");

        private final int requiredMinutes;
        private final String displayName;

        SpearTier(int requiredMinutes, String displayName) {
            this.requiredMinutes = requiredMinutes;
            this.displayName = displayName;
        }

        public int getRequiredMinutes() {
            return requiredMinutes;
        }

        public String getDisplayName() {
            return displayName;
        }

        public SpearTier getNext() {
            SpearTier[] values = values();
            int currentIndex = this.ordinal();
            if (currentIndex < values.length - 1) {
                return values[currentIndex + 1];
            }
            return null;
        }
    }

    public PlayerSpearData(UUID playerUuid) {
        this.playerUuid = playerUuid;
        this.playtimeMinutes = 0;
        this.currentTier = SpearTier.WOODEN;
        this.hasReceivedStarterSpear = false;
        this.netheriteReady = false;
        this.notifiedForCurrentTier = false;
    }

    public PlayerSpearData(UUID playerUuid, int playtimeMinutes, SpearTier currentTier,
                          boolean hasReceivedStarterSpear, boolean netheriteReady,
                          boolean notifiedForCurrentTier) {
        this.playerUuid = playerUuid;
        this.playtimeMinutes = playtimeMinutes;
        this.currentTier = currentTier;
        this.hasReceivedStarterSpear = hasReceivedStarterSpear;
        this.netheriteReady = netheriteReady;
        this.notifiedForCurrentTier = notifiedForCurrentTier;
    }

    public UUID getPlayerUuid() {
        return playerUuid;
    }

    public int getPlaytimeMinutes() {
        return playtimeMinutes;
    }

    public void setPlaytimeMinutes(int playtimeMinutes) {
        this.playtimeMinutes = playtimeMinutes;
    }

    public void addPlaytimeTicks(int ticks) {
        // 20 ticks = 1 second, 1200 ticks = 1 minute
        this.playtimeMinutes += ticks / 1200;
    }

    public SpearTier getCurrentTier() {
        return currentTier;
    }

    public void setCurrentTier(SpearTier currentTier) {
        this.currentTier = currentTier;
    }

    public boolean hasReceivedStarterSpear() {
        return hasReceivedStarterSpear;
    }

    public void setReceivedStarterSpear(boolean received) {
        this.hasReceivedStarterSpear = received;
    }

    public boolean isNetheriteReady() {
        return netheriteReady;
    }

    public void setNetheriteReady(boolean ready) {
        this.netheriteReady = ready;
    }

    public boolean hasBeenNotifiedForCurrentTier() {
        return notifiedForCurrentTier;
    }

    public void setNotifiedForCurrentTier(boolean notified) {
        this.notifiedForCurrentTier = notified;
    }

    /**
     * Checks if the player is eligible for an upgrade based on playtime
     */
    public SpearTier getEligibleTier() {
        SpearTier eligible = SpearTier.WOODEN;
        for (SpearTier tier : SpearTier.values()) {
            if (playtimeMinutes >= tier.getRequiredMinutes()) {
                eligible = tier;
            } else {
                break;
            }
        }
        return eligible;
    }

    /**
     * Checks if player should receive an automatic upgrade
     * (all tiers except Netherite are automatic)
     */
    public boolean shouldAutoUpgrade() {
        SpearTier eligible = getEligibleTier();
        return eligible != currentTier && eligible != SpearTier.NETHERITE;
    }

    /**
     * Checks if player has reached Netherite threshold but hasn't upgraded yet
     */
    public boolean shouldBeNotifiedForNetherite() {
        return playtimeMinutes >= SpearTier.NETHERITE.getRequiredMinutes()
            && currentTier == SpearTier.DIAMOND
            && !netheriteReady;
    }
}
