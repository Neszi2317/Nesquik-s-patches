package local.reddit.filter;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

final class HiddenPostIds {
    private HiddenPostIds() {}

    static String canonical(String input) {
        if (input == null || input.length() > 35) return null;
        String id = input.regionMatches(true, 0, "t3_", 0, 3) ? input.substring(3) : input;
        if (id.isEmpty() || id.length() > 32) return null;
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            if (!(c >= '0' && c <= '9') && !(c >= 'a' && c <= 'z') && !(c >= 'A' && c <= 'Z')) return null;
        }
        return "t3_" + id.toLowerCase(Locale.ROOT);
    }

    static Set<String> parse(String text) {
        if (text.length() > 2_000_000) throw new IllegalArgumentException("Liste trop volumineuse.");
        Set<String> ids = new LinkedHashSet<>();
        String[] lines = text.split("\\R");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (i == 0 && line.startsWith("\ufeff")) line = line.substring(1).trim();
            if (line.isEmpty()) continue;
            String id = canonical(line);
            if (id == null) throw new IllegalArgumentException("Identifiant invalide à la ligne " + (i + 1) + ".");
            ids.add(id);
        }
        return ids;
    }
}
