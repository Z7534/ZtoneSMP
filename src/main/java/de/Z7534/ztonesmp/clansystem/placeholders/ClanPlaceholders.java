package de.Z7534.ztonesmp.clansystem.placeholders;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.clansystem.models.Clan;
import de.Z7534.ztonesmp.clansystem.models.ClanMember;
import de.Z7534.ztonesmp.clansystem.utils.ColorUtils;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;

public class ClanPlaceholders extends PlaceholderExpansion {

    private final ZtoneSMP plugin;
    private final String identifier;

    public ClanPlaceholders(ZtoneSMP plugin) {
        this(plugin, "clansystem");
    }

    public ClanPlaceholders(ZtoneSMP plugin, String identifier) {
        this.plugin = plugin;
        this.identifier = (identifier != null && !identifier.isBlank()) ? identifier : "clansystem";
    }

    @Override
    public @NotNull String getIdentifier() {
        return identifier;
    }

    @Override
    public @NotNull String getAuthor() {
        return "Z7534";
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public boolean canRegister() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer offlinePlayer, @NotNull String params) {
        if (offlinePlayer == null) {
            return "";
        }

        String lower = params.toLowerCase();
        Clan clan = plugin.getClanManager() != null
                ? plugin.getClanManager().getClanByPlayer(offlinePlayer.getUniqueId())
                : null;

        return switch (lower) {
            case "clan_suffix", "suffix", "clan_tag", "tag",
                 "suffix_colored", "clan_suffix_colored", "tag_colored", "clan_tag_colored" -> {
                if (clan == null || clan.getSuffix() == null || clan.getSuffix().isEmpty()) {
                    yield "";
                }
                yield ColorUtils.translateColors(clan.getColoredSuffix());
            }

            case "suffix_formatted", "clan_suffix_formatted", "tag_formatted", "clan_tag_formatted" -> {
                if (clan == null || clan.getSuffix() == null || clan.getSuffix().isEmpty()) {
                    yield "";
                }
                yield ColorUtils.translateColors("&8[&r" + clan.getColoredSuffix() + "&8] ");
            }

            case "clan_suffix_raw", "suffix_raw", "clan_tag_raw", "tag_raw" -> {
                if (clan == null || clan.getSuffix() == null) {
                    yield "";
                }
                yield clan.getSuffix();
            }

            case "clan_name", "name", "clan",
                 "clan_name_colored", "name_colored", "clan_colored" -> {
                if (clan == null) {
                    yield "";
                }
                yield ColorUtils.translateColors(clan.getColoredName());
            }

            case "clan_name_raw", "name_raw", "clan_raw" -> {
                if (clan == null) {
                    yield "";
                }
                yield clan.getName();
            }

            case "clan_kills", "kills" -> {
                yield clan != null ? String.valueOf(clan.getKills()) : "0";
            }

            case "clan_rank", "rank", "clan_rank_colored", "rank_colored" -> {
                if (clan == null) {
                    yield "";
                }
                ClanMember member = clan.getMember(offlinePlayer.getUniqueId());
                yield member != null ? ColorUtils.translateColors(member.getDisplayRankName()) : "";
            }

            case "clan_rank_raw", "rank_raw" -> {
                if (clan == null) {
                    yield "";
                }
                ClanMember member = clan.getMember(offlinePlayer.getUniqueId());
                yield member != null ? member.getDisplayRankName() : "";
            }

            case "clan_membercount", "membercount", "members", "clan_members" -> {
                yield clan != null ? String.valueOf(clan.getMemberCount()) : "0";
            }

            case "clan_maxmembers", "maxmembers", "max_members" -> {
                if (clan == null) {
                    yield "0";
                }
                yield String.valueOf(plugin.getConfigManager().getMaxMembers());
            }

            case "balance", "clan_balance", "kasse", "clankasse" -> {
                if (clan == null) {
                    yield "0.00";
                }
                yield String.format(Locale.US, "%.2f", clan.getBalance());
            }

            case "debt", "clan_debt", "schulden", "clan_schulden" -> {
                if (clan == null) {
                    yield "0.00";
                }
                yield String.format(Locale.US, "%.2f", clan.getDebt());
            }

            case "in_clan", "has_clan" -> {
                yield clan != null ? "true" : "false";
            }

            case "leader", "clan_leader" -> {
                if (clan == null || clan.getLeaderUuid() == null) {
                    yield "";
                }
                ClanMember leaderMember = clan.getMember(clan.getLeaderUuid());
                if (leaderMember != null) {
                    yield leaderMember.getName();
                }
                String offlineName = Bukkit.getOfflinePlayer(clan.getLeaderUuid()).getName();
                yield offlineName != null ? offlineName : "";
            }

            case "allies", "allies_count", "clan_allies" -> {
                yield clan != null ? String.valueOf(clan.getAllies().size()) : "0";
            }

            case "color", "clan_color" -> {
                yield clan != null ? clan.getNameColor() : "";
            }

            default -> null;
        };
    }
}
