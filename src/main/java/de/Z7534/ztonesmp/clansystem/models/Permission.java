package de.Z7534.ztonesmp.clansystem.models;

public enum Permission {

    INVITE("Mitglieder einladen"),
    KICK("Mitglieder kicken"),
    PROMOTE("Mitglieder befördern"),
    DEMOTE("Mitglieder degradieren"),

    SET_HOME("Homes setzen"),
    DEL_HOME("Homes löschen"),
    SET_WARP("Warps setzen"),
    DEL_WARP("Warps löschen"),

    CHEST_ACCESS("Truhen-Zugriff"),
    CHEST_WITHDRAW("Aus Truhe entnehmen"),

    BANK_DEPOSIT("In Clankasse einzahlen"),
    BANK_WITHDRAW("Aus Clankasse auszahlen"),
    BANK_VIEW_TRANSACTIONS("Transaktionen einsehen"),

    ALLY_MANAGE("Allianzen verwalten"),

    SETTINGS("Einstellungen ändern"),
    VIEW_LOGS("Aktivitäts-Log einsehen"),
    RANK_MANAGE("Ränge verwalten"),
    SET_SUFFIX("Suffix ändern"),
    DISBAND("Clan auflösen");

    private final String displayName;

    Permission(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static Permission fromString(String name) {
        try {
            return Permission.valueOf(name.toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
