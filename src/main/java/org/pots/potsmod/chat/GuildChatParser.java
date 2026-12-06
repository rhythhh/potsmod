package org.pots.potsmod.chat;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class GuildChatParser {
    public static final int GUILD_CHAT_COLOR = 0x55FFFF;
    public static final int GUILD_CHAT_COLOR_DARK = 0x00AAAA;
    private static final String GUILD_BADGE_1 = "\udaff\udffc\ue006\udaff\udfff\ue002\udaff\udffe";
    private static final String GUILD_BADGE_2 = "\udaff\udffc\ue001\udb00\udc06";
    private static final Pattern CHAT_PATTERN = Pattern.compile(
            "^(?:<\\d+>\\s*)?([a-zA-Z0-9_]{3,16}(?:/[a-zA-Z0-9_ ]{1,32})?|[a-zA-Z0-9_][a-zA-Z0-9_ ]*[a-zA-Z0-9_]|[a-zA-Z0-9_]{1,16})\\s*:\\s*(.*)$",
            Pattern.DOTALL
    );
    private static final Pattern HOVER_NICK_PATTERN = Pattern.compile(
            "([a-zA-Z0-9_]{3,16})'s nickname is",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern HOVER_REAL_NAME_PATTERN = Pattern.compile(
            "(?:'(?:s)? real (?:user)?name is\\s+|Real Username:\\s*)([a-zA-Z0-9_]{3,16})",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern IGN = Pattern.compile("[a-zA-Z0-9_]{3,16}");

    private GuildChatParser() {
    }

    public static boolean looksLikeGuildChat(Component message) {
        if (!hasLeadingGuildChatColor(message)) {
            return false;
        }
        String raw = message.getString();
        return raw.contains(GUILD_BADGE_1) || raw.contains(GUILD_BADGE_2);
    }

    public static Optional<Component> extractMessageBody(Component message) {
        if (message == null) {
            return Optional.empty();
        }
        var body = Component.empty();
        boolean[] foundColon = new boolean[]{false};
        message.visit((style, text) -> {
            if (text == null || text.isEmpty()) {
                return Optional.empty();
            }
            if (!foundColon[0]) {
                int idx = text.indexOf(':');
                if (idx >= 0) {
                    foundColon[0] = true;
                    String rest = text.substring(idx);
                    if (!rest.isEmpty()) {
                        body.append(Component.literal(rest).setStyle(style));
                    }
                }
            } else {
                body.append(Component.literal(text).setStyle(style));
            }
            return Optional.empty();
        }, Style.EMPTY);
        return foundColon[0] ? Optional.of(body) : Optional.empty();
    }

    public static Optional<CapturedMessage> parse(Component message) {
        Optional<CapturedMessage> captured = parseSender(message);
        return captured.filter(line -> !line.message().isEmpty());
    }

    public static Optional<CapturedMessage> parseSender(Component message) {
        if (!hasLeadingGuildChatColor(message)) {
            return Optional.empty();
        }
        List<Segment> segments = collect(message);
        String cleaned = ChatText.normalizeWhitespace(concat(segments));
        String normalized = org.pots.potsmod.features.GuildWebhookFeature.normalize(cleaned);
        String target = (normalized.isEmpty() ? cleaned : normalized)
                .replaceFirst("^[^a-zA-Z0-9_<]*(?:(?:OWNER|CHIEF|STRATEGIST|CAPTAIN|RECRUITER|RECRUIT)\\s+)?", "");
        Matcher matcher = CHAT_PATTERN.matcher(target);
        if (!matcher.find()) {
            return Optional.empty();
        }
        String displayed = matcher.group(1).trim();
        String content = matcher.group(2).trim();

        // Handle slash formatted sender (e.g. RealName/Nickname)
        if (displayed.contains("/")) {
            String[] parts = displayed.split("/", 2);
            if (parts.length == 2 && IGN.matcher(parts[0].trim()).matches()) {
                String realIgn = parts[0].trim();
                String nick = parts[1].trim();
                org.pots.potsmod.utils.PlayerResolver.learnFromComponent(message);
                return Optional.of(new CapturedMessage(realIgn, nick, content));
            }
        }

        String real = findRealUsername(segments, displayed);
        if (real == null) {
            real = org.pots.potsmod.utils.PlayerResolver.resolveRealName(message, displayed);
        }
        String username = resolveAvatarUsername(displayed, real);
        if (username == null || username.isBlank()) {
            username = displayed;
        }
        String nickname = username.equalsIgnoreCase(displayed) ? username : displayed;
        return Optional.of(new CapturedMessage(username, nickname, content));
    }

    private static String findRealUsername(List<Segment> segments, String displayed) {
        LinkedHashSet<String> candidates = new LinkedHashSet<>();
        for (Segment seg : segments) {
            String fromHover = hoverUsername(seg.hover());
            if (fromHover != null) {
                candidates.add(fromHover);
            }
        }
        for (Segment seg : segments) {
            String insertion = seg.style().getInsertion();
            if (insertion != null && IGN.matcher(insertion).matches()) {
                candidates.add(insertion);
            }
        }
        if (candidates.isEmpty()) {
            return null;
        }
        if (displayed == null || displayed.isBlank()) {
            return candidates.iterator().next();
        }
        String displayedLower = displayed.trim().toLowerCase(Locale.ROOT);
        String bestPrefix = null;
        for (String candidate : candidates) {
            String lower = candidate.toLowerCase(Locale.ROOT);
            if (lower.equals(displayedLower) || !lower.startsWith(displayedLower) || candidate.length() <= displayed.trim().length() || (bestPrefix != null && candidate.length() <= bestPrefix.length())) {
                continue;
            }
            bestPrefix = candidate;
        }
        if (bestPrefix != null) {
            return bestPrefix;
        }
        for (String candidate : candidates) {
            if (!candidate.equalsIgnoreCase(displayed.trim())) {
                return candidate;
            }
        }
        return candidates.iterator().next();
    }

    private static String hoverUsername(String hover) {
        if (hover == null || hover.isBlank()) {
            return null;
        }
        String text = hover.replace('\u2019', '\'').replace('\u2018', '\'');
        Matcher nickMatcher = HOVER_NICK_PATTERN.matcher(text);
        if (nickMatcher.find()) {
            return nickMatcher.group(1);
        }
        Matcher matcher = HOVER_REAL_NAME_PATTERN.matcher(text);
        return matcher.find() ? matcher.group(1) : null;
    }

    private static String resolveAvatarUsername(String displayed, String real) {
        if (real != null && IGN.matcher(real).matches()) {
            return real;
        }
        if (displayed != null && IGN.matcher(displayed).matches()) {
            return displayed;
        }
        String normalized = displayed == null ? "" : displayed.replaceAll("[^a-zA-Z0-9_]", "");
        if (IGN.matcher(normalized).matches()) {
            return normalized;
        }
        return displayed;
    }

    private static List<Segment> collect(Component message) {
        ArrayList<Segment> segments = new ArrayList<>();
        message.visit((style, text) -> {
            if (!text.isEmpty()) {
                segments.add(new Segment(text, style, hoverText(style)));
            }
            return Optional.empty();
        }, Style.EMPTY);
        return segments;
    }

    private static String hoverText(Style style) {
        if (style == null) return null;
        HoverEvent hover = style.getHoverEvent();
        if (hover instanceof HoverEvent.ShowText showText) {
            return showText.value().getString();
        }
        return null;
    }

    public static boolean isGuildChatColor(int color) {
        return color == GUILD_CHAT_COLOR || color == GUILD_CHAT_COLOR_DARK;
    }

    public static boolean hasLeadingGuildChatColor(Component message) {
        if (message == null) {
            return false;
        }
        TextColor rootColor = message.getStyle().getColor();
        if (rootColor != null && isGuildChatColor(rootColor.getValue())) {
            return true;
        }
        // In Wynncraft 2.1+, rank glyphs at the start have custom colors (black/dark).
        // Check if ANY text fragment before or around the colon has guild chat aqua.
        boolean[] hasAqua = new boolean[]{false};
        message.visit((style, text) -> {
            if (text != null && !text.isBlank()) {
                TextColor color = style.getColor();
                if (color != null && isGuildChatColor(color.getValue())) {
                    hasAqua[0] = true;
                    return Optional.of(true);
                }
            }
            return Optional.empty();
        }, Style.EMPTY);
        return hasAqua[0];
    }

    private static String concat(List<Segment> segments) {
        StringBuilder builder = new StringBuilder();
        for (Segment segment : segments) {
            builder.append(segment.text());
        }
        return ChatText.unwrapWynncraftSoftWraps(builder.toString());
    }

    private record Segment(String text, Style style, String hover) {
    }
}
