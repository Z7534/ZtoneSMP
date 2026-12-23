package de.Z7534.ztonesmp.clansystem.managers;

import de.Z7534.ztonesmp.ZtoneSMP;
import de.Z7534.ztonesmp.clansystem.utils.ColorUtils;
import de.Z7534.ztonesmp.util.ConfigUtil;
import de.Z7534.ztonesmp.util.SmallCapsUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

public class MessageManager {

    private final ZtoneSMP plugin;
    private FileConfiguration messagesConfig;
    private FileConfiguration defaultMessages;
    private String prefix;

    public MessageManager(ZtoneSMP plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        File messagesFile = new File(plugin.getDataFolder(), "clansystem/messages.yml");
        messagesConfig = ConfigUtil.loadAndSync(plugin, messagesFile, "clansystem/messages.yml");

        defaultMessages = null;
        InputStream bundled = plugin.getResource("clansystem/messages.yml");
        if (bundled != null) {
            defaultMessages = YamlConfiguration.loadConfiguration(
                    new InputStreamReader(bundled, StandardCharsets.UTF_8));
        }
        prefix = messagesConfig.getString("prefix", "&b&lᴄʟᴀɴꜱʏꜱᴛᴇᴍ &8>> &r");
    }

    public String getPrefix() {
        return prefix;
    }

    public String getRawOrNull(String path) {
        if (messagesConfig != null && messagesConfig.contains(path)) {
            return messagesConfig.getString(path);
        }
        if (defaultMessages != null && defaultMessages.contains(path)) {
            return defaultMessages.getString(path);
        }
        return null;
    }

    public String getRaw(String path) {
        String missing = "&cNachricht nicht gefunden: " + path;
        String fallback = defaultMessages != null ? defaultMessages.getString(path, missing) : missing;
        return messagesConfig.getString(path, fallback);
    }

    public String get(String path) {
        String full = prefix + getRaw(path);
        return SmallCapsUtil.toSmallCaps(full);
    }

    public String get(String path, Map<String, String> placeholders) {
        String message = applyPlaceholders(getRaw(path), placeholders);
        String full = prefix + message;
        return SmallCapsUtil.toSmallCaps(full);
    }

    public String applyPlaceholders(String text, Map<String, String> placeholders) {
        if (text == null) return "";
        if (placeholders == null || placeholders.isEmpty()) return text;
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            String key = entry.getKey();
            String val = entry.getValue() != null ? entry.getValue() : "";
            text = replaceTokenPreservingColor(text, "%" + key + "%", val);
            text = replaceTokenPreservingColor(text, "{" + key + "}", val);
        }
        return text;
    }

    private static String replaceTokenPreservingColor(String text, String token, String replacement) {
        int idx = text.indexOf(token);
        if (idx < 0) return text;
        boolean hasColorCodes = replacement.indexOf('&') >= 0 || replacement.indexOf('\u00A7') >= 0;
        if (!hasColorCodes) {
            return text.replace(token, replacement);
        }
        StringBuilder out = new StringBuilder(text.length() + replacement.length() + 16);
        int cursor = 0;
        while (idx >= 0) {
            out.append(text, cursor, idx);
            out.append(replacement);
            int afterIdx = idx + token.length();
            if (!startsWithColorOrResetAfterSpaces(text, afterIdx)) {
                String activeBefore = extractActiveLegacyStyle(out.substring(0, out.length() - replacement.length()));
                if (!replacement.endsWith("&r") && !replacement.endsWith("&R") && !replacement.endsWith("\u00A7r")) {
                    out.append("&r");
                }
                if (!activeBefore.isEmpty()) {
                    out.append(activeBefore);
                }
            } else if (!replacement.endsWith("&r") && !replacement.endsWith("&R") && !replacement.endsWith("\u00A7r")) {
                out.append("&r");
            }
            cursor = afterIdx;
            idx = text.indexOf(token, cursor);
        }
        out.append(text, cursor, text.length());
        return out.toString();
    }

    private static boolean startsWithColorOrResetAfterSpaces(String text, int start) {
        int i = start;
        while (i < text.length() && text.charAt(i) == ' ') {
            i++;
        }
        if (i + 1 >= text.length()) return false;
        char c = text.charAt(i);
        if (c != '&' && c != '\u00A7') return false;
        char code = Character.toLowerCase(text.charAt(i + 1));
        return (code >= '0' && code <= '9') || (code >= 'a' && code <= 'f') || code == 'r' || code == 'x' || code == '#';
    }

    private static String extractActiveLegacyStyle(String prefix) {
        String lastColor = "";
        StringBuilder formats = new StringBuilder();
        for (int i = 0; i < prefix.length() - 1; i++) {
            char c = prefix.charAt(i);
            if (c != '&' && c != '\u00A7') continue;
            char code = Character.toLowerCase(prefix.charAt(i + 1));
            if (code == '#' && i + 7 < prefix.length()) {
                lastColor = prefix.substring(i, i + 8);
                formats.setLength(0);
                i += 7;
            } else if (code == 'x' && i + 13 < prefix.length()) {
                lastColor = prefix.substring(i, i + 14);
                formats.setLength(0);
                i += 13;
            } else if ((code >= '0' && code <= '9') || (code >= 'a' && code <= 'f')) {
                lastColor = "&" + code;
                formats.setLength(0);
                i++;
            } else if (code == 'r') {
                lastColor = "";
                formats.setLength(0);
                i++;
            } else if (code == 'k' || code == 'l' || code == 'm' || code == 'n' || code == 'o') {
                String fmt = "&" + code;
                if (formats.indexOf(fmt) < 0) {
                    formats.append(fmt);
                }
                i++;
            }
        }
        return lastColor + formats;
    }

    public String getRawWithPlaceholders(String path, Map<String, String> placeholders) {
        return applyPlaceholders(getRaw(path), placeholders);
    }

    public Component getComponent(String path) {
        return ColorUtils.colorize(get(path));
    }

    public Component getComponent(String path, Map<String, String> placeholders) {
        return ColorUtils.colorize(get(path, placeholders));
    }

    public void send(CommandSender sender, String path) {
        if (sender != null) {
            sender.sendMessage(getComponent(path));
        }
    }

    public void send(CommandSender sender, String path, Map<String, String> placeholders) {
        if (sender != null) {
            sender.sendMessage(getComponent(path, placeholders));
        }
    }

    public void sendRaw(CommandSender sender, String path) {
        if (sender != null) {
            sender.sendMessage(ColorUtils.colorize(SmallCapsUtil.toSmallCaps(getRaw(path))));
        }
    }

    public void sendRaw(CommandSender sender, String path, Map<String, String> placeholders) {
        if (sender != null) {
            sender.sendMessage(ColorUtils.colorize(SmallCapsUtil.toSmallCaps(getRawWithPlaceholders(path, placeholders))));
        }
    }

    public void broadcast(String path) {
        Bukkit.broadcast(getComponent(path));
    }

    public void broadcast(String path, Map<String, String> placeholders) {
        Bukkit.broadcast(getComponent(path, placeholders));
    }

    public void broadcastExcept(String path, Player exceptPlayer, Map<String, String> placeholders) {
        Component comp = getComponent(path, placeholders);
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (exceptPlayer != null && online.getUniqueId().equals(exceptPlayer.getUniqueId())) {
                continue;
            }
            online.sendMessage(comp);
        }
    }

    public void broadcastExcept(String path, Player exceptPlayer) {
        broadcastExcept(path, exceptPlayer, Map.of());
    }

    public void sendClickableDecision(Player target, String acceptCommand, String denyCommand) {
        if (target == null || !target.isOnline()) return;
        Component prefixComp = ColorUtils.colorize(prefix);
        Component acceptBtn = Component.text(SmallCapsUtil.toSmallCaps("[✔ Annehmen]"))
                .color(NamedTextColor.GREEN)
                .decorate(TextDecoration.BOLD)
                .clickEvent(ClickEvent.runCommand(acceptCommand))
                .hoverEvent(HoverEvent.showText(Component.text(SmallCapsUtil.toSmallCaps("Klicke zum Annehmen: ") + acceptCommand, NamedTextColor.GREEN)));
        Component denyBtn = Component.text(SmallCapsUtil.toSmallCaps("[✖ Ablehnen]"))
                .color(NamedTextColor.RED)
                .decorate(TextDecoration.BOLD)
                .clickEvent(ClickEvent.runCommand(denyCommand))
                .hoverEvent(HoverEvent.showText(Component.text(SmallCapsUtil.toSmallCaps("Klicke zum Ablehnen: ") + denyCommand, NamedTextColor.RED)));

        Component line = prefixComp
                .append(acceptBtn)
                .append(Component.text("  "))
                .append(denyBtn);
        target.sendMessage(line);
    }

    public static Map<String, String> of(String... pairs) {
        Map<String, String> map = new HashMap<>();
        if (pairs == null) return map;
        for (int i = 0; i < pairs.length - 1; i += 2) {
            map.put(pairs[i], pairs[i + 1]);
        }
        return map;
    }

    public static String formatTime(long seconds) {
        if (seconds <= 0) return "0s";
        long days = seconds / 86400;
        long hours = (seconds % 86400) / 3600;
        long minutes = (seconds % 3600) / 60;
        long secs = seconds % 60;

        StringBuilder sb = new StringBuilder();
        if (days > 0) sb.append(days).append("d ");
        if (hours > 0) sb.append(hours).append("h ");
        if (minutes > 0) sb.append(minutes).append("m ");
        if (secs > 0 || sb.length() == 0) sb.append(secs).append("s");
        return sb.toString().trim();
    }
}
