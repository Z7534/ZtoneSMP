package de.Z7534.ztonesmp.clansystem.models;

import java.util.UUID;

public class ClanActivityLog {

    public enum Category {
        CHEST("Truhe"),
        MEMBER("Mitglieder"),
        SETTINGS("Einstellungen"),
        RANKS("Ränge"),
        DIPLOMACY("Diplomatie"),
        LOCATIONS("Homes & Warps"),
        BANK("Clankasse"),
        QUEST("Quests"),
        OTHER("Sonstiges");

        private final String displayName;

        Category(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }

        public static Category fromString(String raw) {
            if (raw == null) return OTHER;
            try {
                return Category.valueOf(raw.trim().toUpperCase());
            } catch (IllegalArgumentException e) {
                return OTHER;
            }
        }
    }

    private final int id;
    private final int clanId;
    private final UUID actorUuid;
    private final String actorName;
    private final Category category;
    private final String action;
    private final String details;
    private final long timestamp;

    public ClanActivityLog(int id, int clanId, UUID actorUuid, String actorName,
                           Category category, String action, String details, long timestamp) {
        this.id = id;
        this.clanId = clanId;
        this.actorUuid = actorUuid;
        this.actorName = actorName != null ? actorName : "System";
        this.category = category != null ? category : Category.OTHER;
        this.action = action != null ? action : "INFO";
        this.details = details != null ? details : "";
        this.timestamp = timestamp;
    }

    public int getId() { return id; }
    public int getClanId() { return clanId; }
    public UUID getActorUuid() { return actorUuid; }
    public String getActorName() { return actorName; }
    public Category getCategory() { return category; }
    public String getAction() { return action; }
    public String getDetails() { return details; }
    public long getTimestamp() { return timestamp; }
}
