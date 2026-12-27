package de.Z7534.ztonesmp.clansystem.models;

import de.Z7534.ztonesmp.clansystem.utils.ColorUtils;
import de.Z7534.ztonesmp.util.SmallCapsUtil;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class Clan {

    public enum JoinType {
        OPEN,
        INVITE,
        APPLY
    }

    private int id;
    private String name;
    private String suffix;
    private volatile int kills;
    private UUID leaderUuid;
    private long createdAt;
    private JoinType joinType;
    private String icon;
    private boolean glowEnabled;
    private String glowColor;
    private String nameColor;
    private boolean nameStrikethrough;
    private boolean gradientEnabled;
    private String gradientColorStart;
    private String gradientColorEnd;
    private volatile double balance = 0.0;
    private volatile boolean clanPvpEnabled = false;
    private volatile boolean allyPvpEnabled = false;
    private volatile boolean inactivityExempt = false;

    private Map<UUID, ClanMember> members;
    private Map<Integer, ClanRank> ranks;
    private Map<String, ClanHome> homes;
    private Map<String, ClanWarp> warps;

    private ItemStack[] chestContents;

    private Set<Integer> allies;

    private Map<UUID, Long> pendingInvites;
    private Map<UUID, Long> pendingApplications;

    public Clan(int id, String name, UUID leaderUuid) {
        this.id = id;
        this.name = name;
        this.suffix = "";
        this.kills = 0;
        this.leaderUuid = leaderUuid;
        this.createdAt = System.currentTimeMillis();
        this.joinType = JoinType.INVITE;

        this.icon = "SHIELD";
        this.glowEnabled = false;
        this.glowColor = "WHITE";
        this.nameColor = "&f";
        this.nameStrikethrough = false;
        this.gradientEnabled = false;
        this.gradientColorStart = "#FF0000";
        this.gradientColorEnd = "#0000FF";

        this.members = new ConcurrentHashMap<>();
        this.ranks = new ConcurrentHashMap<>();
        this.homes = new ConcurrentHashMap<>();
        this.warps = new ConcurrentHashMap<>();

        this.chestContents = new ItemStack[54];
        this.allies = ConcurrentHashMap.newKeySet();
        this.pendingInvites = new ConcurrentHashMap<>();
        this.pendingApplications = new ConcurrentHashMap<>();
    }

    public Clan(String name, UUID leaderUuid) {
        this(-1, name, leaderUuid);
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getSuffix() {
        return suffix;
    }

    public void setSuffix(String suffix) {
        this.suffix = suffix != null ? suffix : "";
    }

    public String getNameColor() {
        return nameColor;
    }

    public void setNameColor(String nameColor) {
        this.nameColor = nameColor != null ? nameColor : "&f";
    }

    public boolean isNameStrikethrough() {
        return nameStrikethrough;
    }

    public void setNameStrikethrough(boolean nameStrikethrough) {
        this.nameStrikethrough = nameStrikethrough;
    }

    public boolean isGradientEnabled() {
        return gradientEnabled;
    }

    public void setGradientEnabled(boolean gradientEnabled) {
        this.gradientEnabled = gradientEnabled;
    }

    public String getGradientColorStart() {
        return gradientColorStart;
    }

    public void setGradientColorStart(String gradientColorStart) {
        this.gradientColorStart = ColorUtils.isValidHex(gradientColorStart)
                ? ColorUtils.normalizeHex(gradientColorStart) : "#FF0000";
    }

    public String getGradientColorEnd() {
        return gradientColorEnd;
    }

    public void setGradientColorEnd(String gradientColorEnd) {
        this.gradientColorEnd = ColorUtils.isValidHex(gradientColorEnd)
                ? ColorUtils.normalizeHex(gradientColorEnd) : "#0000FF";
    }

    public String getColoredName() {
        if (gradientEnabled) {
            String formatting = nameStrikethrough ? "&m" : "";
            return ColorUtils.applyGradient(name, gradientColorStart, gradientColorEnd, formatting) + "&r";
        }
        return nameColor + (nameStrikethrough ? "&m" : "") + name + "&r";
    }

    public String getColoredSuffix() {
        if (suffix == null || suffix.isEmpty()) {
            return "";
        }
        if (gradientEnabled) {
            String formatting = ColorUtils.extractFormatCodes(suffix) + (nameStrikethrough ? "&m" : "");
            String plainText = ColorUtils.stripColors(suffix);
            return ColorUtils.applyGradient(plainText, gradientColorStart, gradientColorEnd, formatting) + "&r";
        }
        return nameColor + (nameStrikethrough ? "&m" : "") + suffix + "&r";
    }

    public int getKills() {
        return kills;
    }

    public synchronized void setKills(int kills) {
        this.kills = Math.max(0, kills);
    }

    public synchronized void addKills(int amount) {
        this.kills = Math.max(0, this.kills + amount);
    }

    public synchronized void removeKills(int amount) {
        this.kills = Math.max(0, this.kills - amount);
    }

    public UUID getLeaderUuid() {
        return leaderUuid;
    }

    public void setLeaderUuid(UUID leaderUuid) {
        this.leaderUuid = leaderUuid;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }

    public JoinType getJoinType() {
        return joinType;
    }

    public void setJoinType(JoinType joinType) {
        this.joinType = joinType;
    }

    public String getIcon() {
        return icon;
    }

    public void setIcon(String icon) {
        this.icon = icon;
    }

    public boolean isGlowEnabled() {
        return glowEnabled;
    }

    public void setGlowEnabled(boolean glowEnabled) {
        this.glowEnabled = glowEnabled;
    }

    public String getGlowColor() {
        return glowColor;
    }

    public void setGlowColor(String glowColor) {
        this.glowColor = glowColor != null ? glowColor : "WHITE";
    }

    public Map<UUID, ClanMember> getMembers() {
        return members;
    }

    public ClanMember getMember(UUID uuid) {
        return members.get(uuid);
    }

    public void addMember(ClanMember member) {
        members.put(member.getUuid(), member);
    }

    public void removeMember(UUID uuid) {
        members.remove(uuid);
    }

    public boolean isMember(UUID uuid) {
        return members.containsKey(uuid);
    }

    public boolean isLeader(UUID uuid) {
        return leaderUuid != null && leaderUuid.equals(uuid);
    }

    public int getMemberCount() {
        return members.size();
    }

    public List<ClanMember> getOnlineMembers() {
        List<ClanMember> online = new ArrayList<>();
        for (ClanMember member : members.values()) {
            if (member.isOnline()) {
                online.add(member);
            }
        }
        return online;
    }

    public void broadcastMessage(String message) {
        broadcastMessage(message, null);
    }

    public void broadcastMessage(String message, UUID excludeUuid) {
        net.kyori.adventure.text.Component component = ColorUtils.colorize(SmallCapsUtil.toSmallCaps(message));
        for (ClanMember member : members.values()) {
            if (excludeUuid != null && member.getUuid().equals(excludeUuid)) {
                continue;
            }
            Player player = member.getPlayer();
            if (player != null) {
                player.sendMessage(component);
            }
        }
    }

    public Map<Integer, ClanRank> getRanks() {
        return ranks;
    }

    public ClanRank getRank(int id) {
        return ranks.get(id);
    }

    public ClanRank getRankByName(String name) {
        for (ClanRank rank : ranks.values()) {
            if (rank.getName().equalsIgnoreCase(name)) {
                return rank;
            }
        }
        return null;
    }

    public void addRank(ClanRank rank) {
        ranks.put(rank.getId(), rank);
    }

    public void removeRank(int id) {
        ranks.remove(id);
    }

    public ClanRank getHighestRank() {
        ClanRank highest = null;
        for (ClanRank rank : ranks.values()) {
            if (highest == null || rank.getPriority() > highest.getPriority()) {
                highest = rank;
            }
        }
        return highest;
    }

    public ClanRank getLowestRank() {
        ClanRank lowest = null;
        for (ClanRank rank : ranks.values()) {
            if (lowest == null || rank.getPriority() < lowest.getPriority()) {
                lowest = rank;
            }
        }
        return lowest;
    }

    public List<ClanRank> getSortedRanks() {
        List<ClanRank> sorted = new ArrayList<>(ranks.values());
        sorted.sort((a, b) -> Integer.compare(b.getPriority(), a.getPriority()));
        return sorted;
    }

    public Map<String, ClanHome> getHomes() {
        return homes;
    }

    public ClanHome getHome(String name) {
        return homes.get(name.toLowerCase());
    }

    public void addHome(ClanHome home) {
        homes.put(home.getName().toLowerCase(), home);
    }

    public void removeHome(String name) {
        homes.remove(name.toLowerCase());
    }

    public int getHomeCount() {
        return homes.size();
    }

    public Map<String, ClanWarp> getWarps() {
        return warps;
    }

    public ClanWarp getWarp(String name) {
        return warps.get(name.toLowerCase());
    }

    public void addWarp(ClanWarp warp) {
        warps.put(warp.getName().toLowerCase(), warp);
    }

    public void removeWarp(String name) {
        warps.remove(name.toLowerCase());
    }

    public int getWarpCount() {
        return warps.size();
    }

    public ItemStack[] getChestContents() {
        return chestContents;
    }

    public void setChestContents(ItemStack[] contents) {
        this.chestContents = contents;
    }

    public int getChestSize() {
        return chestContents != null ? chestContents.length : 0;
    }

    public void resizeChest(int newSize) {
        if (chestContents == null) {
            chestContents = new ItemStack[newSize];
            return;
        }

        ItemStack[] newContents = new ItemStack[newSize];
        int copyLength = Math.min(chestContents.length, newSize);
        System.arraycopy(chestContents, 0, newContents, 0, copyLength);
        chestContents = newContents;
    }

    public Set<Integer> getAllies() {
        return allies;
    }

    public boolean isAlliedWith(int clanId) {
        return allies.contains(clanId);
    }

    public void addAlly(int clanId) {
        allies.add(clanId);
    }

    public void removeAlly(int clanId) {
        allies.remove(clanId);
    }

    public Map<UUID, Long> getPendingInvites() {
        return pendingInvites;
    }

    public boolean hasInvite(UUID uuid) {
        Long time = pendingInvites.get(uuid);
        if (time == null) return false;

        if (System.currentTimeMillis() - time > 300000) {
            pendingInvites.remove(uuid);
            return false;
        }
        return true;
    }

    public void addInvite(UUID uuid) {
        pendingInvites.put(uuid, System.currentTimeMillis());
    }

    public void removeInvite(UUID uuid) {
        pendingInvites.remove(uuid);
    }

    public Map<UUID, Long> getPendingApplications() {
        return pendingApplications;
    }

    public boolean hasApplication(UUID uuid) {
        return pendingApplications.containsKey(uuid);
    }

    public void addApplication(UUID uuid) {
        pendingApplications.put(uuid, System.currentTimeMillis());
    }

    public void removeApplication(UUID uuid) {
        pendingApplications.remove(uuid);
    }

    public boolean hasPermission(UUID uuid, Permission permission) {
        ClanMember member = getMember(uuid);
        if (member == null) return false;
        return member.hasPermission(permission);
    }

    public double getBalance() {
        return balance;
    }

    public synchronized void setBalance(double balance) {
        this.balance = balance;
    }

    public boolean isInDebt() {
        return this.balance < 0;
    }

    public double getDebt() {
        return this.balance < 0 ? -this.balance : 0.0;
    }

    public boolean hasAnyMemberWithPermission(Permission permission) {
        for (ClanMember member : members.values()) {
            if (member.hasPermission(permission)) {
                return true;
            }
        }
        return false;
    }

    public boolean hasBalance(double amount) {
        return amount > 0 && this.balance >= amount;
    }

    public synchronized boolean deposit(double amount) {
        if (amount > 0) {
            boolean wasInDebt = isInDebt();
            this.balance += amount;
            return wasInDebt && !isInDebt();
        }
        return false;
    }

    public synchronized boolean withdraw(double amount) {
        if (amount > 0 && this.balance >= amount) {
            this.balance -= amount;
            return true;
        }
        return false;
    }

    public boolean isClanPvpEnabled() {
        return clanPvpEnabled;
    }

    public void setClanPvpEnabled(boolean clanPvpEnabled) {
        this.clanPvpEnabled = clanPvpEnabled;
    }

    public boolean isAllyPvpEnabled() {
        return allyPvpEnabled;
    }

    public void setAllyPvpEnabled(boolean allyPvpEnabled) {
        this.allyPvpEnabled = allyPvpEnabled;
    }

    /**
     * Prüft, ob Clan-internes Friendly Fire blockiert werden soll.
     * Blockiert, wenn global disableFriendlyFire aktiv ist und der Clan Clan-PvP NICHT aktiviert hat.
     */
    public static boolean shouldBlockClanFriendlyFire(boolean globalDisableFriendlyFire, Clan clan) {
        if (!globalDisableFriendlyFire || clan == null) {
            return false;
        }
        return !clan.isClanPvpEnabled();
    }

    /**
     * Prüft, ob Schaden zwischen zwei verbündeten Clans blockiert werden soll.
     * Allianz-PvP ist nur erlaubt, wenn BEIDE verbündeten Clans Allianz-PvP aktiviert haben.
     */
    public static boolean shouldBlockAllyFriendlyFire(boolean globalDisableAllyFire, Clan clanA, Clan clanB) {
        if (!globalDisableAllyFire || clanA == null || clanB == null) {
            return false;
        }
        if (!clanA.isAlliedWith(clanB.getId())) {
            return false;
        }
        return !(clanA.isAllyPvpEnabled() && clanB.isAllyPvpEnabled());
    }

    public boolean isInactivityExempt() {
        return inactivityExempt;
    }

    public void setInactivityExempt(boolean inactivityExempt) {
        this.inactivityExempt = inactivityExempt;
    }
}
