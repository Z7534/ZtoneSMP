package de.Z7534.ztonesmp.clansystem.models;

import org.bukkit.Material;

public class ClanQuestProgress {

    public enum QuestType {
        BREAK_BLOCKS("Blöcke abbauen", "Baut gemeinsam Blöcke ab.", Material.IRON_PICKAXE),
        KILL_MOBS("Monster besiegen", "Besiegt gemeinsam Monster und Mobs.", Material.DIAMOND_SWORD),
        PLAYTIME_MINUTES("Gemeinsame Spielzeit", "Sammelt gemeinsam aktive Clan-Spielzeit (Minuten).", Material.CLOCK),
        MINE_ORES("Erze abbauen", "Baut gemeinsam Erze unter Tage ab.", Material.DIAMOND_ORE),
        FISH_ITEMS("Angeln", "Fangt gemeinsam Fische und Schätze.", Material.FISHING_ROD);

        private final String displayName;
        private final String description;
        private final Material icon;

        QuestType(String displayName, String description, Material icon) {
            this.displayName = displayName;
            this.description = description;
            this.icon = icon;
        }

        public String getDisplayName() { return displayName; }
        public String getDescription() { return description; }
        public Material getIcon() { return icon; }

        public static QuestType fromString(String raw) {
            if (raw == null) return null;
            try {
                return QuestType.valueOf(raw.trim().toUpperCase());
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
    }

    private final int clanId;
    private final String weekKey;
    private final QuestType type;
    private final long target;
    private long progress;
    private boolean completed;
    private long completedAt;
    private volatile boolean dirty;

    public ClanQuestProgress(int clanId, String weekKey, QuestType type, long target,
                             long progress, boolean completed, long completedAt) {
        this.clanId = clanId;
        this.weekKey = weekKey;
        this.type = type;
        this.target = Math.max(1L, target);
        this.progress = Math.max(0L, Math.min(this.target, progress));
        this.completed = completed;
        this.completedAt = completedAt;
        this.dirty = false;
    }

    public int getClanId() { return clanId; }
    public String getWeekKey() { return weekKey; }
    public QuestType getType() { return type; }
    public long getTarget() { return target; }
    public synchronized long getProgress() { return progress; }
    public synchronized boolean isCompleted() { return completed; }
    public synchronized long getCompletedAt() { return completedAt; }
    public boolean isDirty() { return dirty; }
    public void setDirty(boolean dirty) { this.dirty = dirty; }

    public synchronized boolean addProgress(long amount) {
        if (completed || amount <= 0L) {
            return false;
        }
        this.progress = Math.min(target, this.progress + amount);
        this.dirty = true;
        if (this.progress >= target) {
            this.completed = true;
            this.completedAt = System.currentTimeMillis();
            return true;
        }
        return false;
    }
}
