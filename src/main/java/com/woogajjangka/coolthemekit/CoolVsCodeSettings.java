package com.woogajjangka.coolthemekit;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The settings of Cool Theme Kit in VS Code ({@code a-file-icon-vscode.*} of a {@code settings.json}), read into the
 * settings of the plugin, so both editors show the same icons and accent without typing them twice. A setting VS Code
 * does not have gets its default value, as in VS Code.
 *
 * <p>Pure: reads text, no platform service.
 */
final class CoolVsCodeSettings {
    private static final String PREFIX = "a-file-icon-vscode.";

    private CoolVsCodeSettings() {
    }

    /** The user settings of VS Code (the default profile) on this system */
    static @NotNull Path defaultPath() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String home = System.getProperty("user.home");
        if (os.contains("win")) {
            String appData = System.getenv("APPDATA");
            return Path.of(appData != null ? appData : home + "\\AppData\\Roaming", "Code", "User", "settings.json");
        }
        if (os.contains("mac")) return Path.of(home, "Library", "Application Support", "Code", "User", "settings.json");
        String config = System.getenv("XDG_CONFIG_HOME");
        return Path.of(config != null && !config.isEmpty() ? config : home + "/.config", "Code", "User", "settings.json");
    }

    /**
     * The settings of the plugin that a VS Code {@code settings.json} gives (JSON with comments and trailing commas).
     *
     * @throws IllegalArgumentException when the text is no JSON object
     */
    static @NotNull CoolIconsSettings.State read(@NotNull String jsonc) {
        return read(jsonc, new CoolIconsSettings.State());
    }

    /**
     * The settings of a {@code settings.json} over others, as VS Code puts the settings of a workspace
     * ({@code .vscode/settings.json}) over those of the user: a setting the file has wins, an object (the associations)
     * is merged key by key, and a setting it does not have keeps its value.
     *
     * @throws IllegalArgumentException when the text is no JSON object
     */
    static @NotNull CoolIconsSettings.State read(@NotNull String jsonc, @NotNull CoolIconsSettings.State base) {
        JsonObject json = parse(jsonc);
        CoolIconsSettings.State state = base.copy();

        // a value of the wrong type is read as not set, as Cool Theme Kit does (helpers/settingValues): the default of
        // the setting, not the value of the file below, since VS Code gives the value of the workspace as it is typed
        CoolIconsSettings.State defaults = new CoolIconsSettings.State();
        state.iconStyle = string(json, "iconStyle", state.iconStyle, defaults.iconStyle);
        state.roleMarks = bool(json, "roleMarks", state.roleMarks, defaults.roleMarks);
        state.filesAssociations = map(json, "filesAssociations", state.filesAssociations);
        state.foldersAssociations = map(json, "foldersAssociations", state.foldersAssociations);
        state.languagesAssociations = map(json, "languagesAssociations", state.languagesAssociations);
        state.folderColor = string(json, "folderColor", state.folderColor, defaults.folderColor);
        state.folderTheme = string(json, "folderTheme", state.folderTheme, defaults.folderTheme);
        state.hideFileIcons = bool(json, "hideFileIcons", state.hideFileIcons, defaults.hideFileIcons);
        state.monochrome = bool(json, "monochrome", state.monochrome, defaults.monochrome);
        state.monochromeColor = string(json, "monochromeColor", state.monochromeColor, defaults.monochromeColor);
        // kept between 0 and 1 (the minimum and maximum of the settings)
        state.opacity = unit(json, "opacity", state.opacity, defaults.opacity);
        state.saturation = unit(json, "saturation", state.saturation, defaults.saturation);
        state.accentColor = string(json, "accentColor", state.accentColor, defaults.accentColor);
        state.accentTargets = list(json, "accentTargets", state.accentTargets, defaults.accentTargets);
        // "none" (or any name of no pack) is no pack
        state.activeIconPacks = list(json, "activeIconPacks", state.activeIconPacks, defaults.activeIconPacks);
        JsonElement layers = json.get(PREFIX + "iconThemeLayers");
        if (layers != null) state.iconThemeLayers = hasMaterialIconTheme(layers);
        return state;
    }

    /** Whether a {@code settings.json} has a setting of Cool Theme Kit at all */
    static boolean hasSettings(@NotNull String jsonc) {
        return parse(jsonc).keySet().stream().anyMatch(key -> key.startsWith(PREFIX));
    }

    private static JsonObject parse(String jsonc) {
        JsonElement root;
        try {
            root = JsonParser.parseString(withoutComments(jsonc));
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("not a settings.json: " + e.getMessage(), e);
        }
        if (!root.isJsonObject()) throw new IllegalArgumentException("not a settings.json: no object");
        return root.getAsJsonObject();
    }

    /** {@code iconThemeLayers}: the plugin has the layer of Material Icon Theme, its default, or none */
    private static boolean hasMaterialIconTheme(JsonElement layers) {
        if (!layers.isJsonArray()) return true; // VS Code takes a value that is no list as the default
        for (JsonElement layer : layers.getAsJsonArray()) {
            JsonElement theme = layer.isJsonObject() ? layer.getAsJsonObject().get("theme") : layer;
            if (theme instanceof JsonPrimitive primitive && primitive.isString() && "material-icon-theme".equals(primitive.getAsString().trim())) {
                return true;
            }
        }
        return false;
    }

    /**
     * The value of a setting the file has, as VS Code gives it: {@code null} when the file does not have it (the value
     * below stays), else the value as it is typed, also of the wrong type ({@code JsonNull} for {@code null}).
     */
    private static @Nullable JsonElement value(JsonObject json, String key) {
        return json.get(PREFIX + key);
    }

    private static String string(JsonObject json, String key, String base, String fallback) {
        JsonElement value = value(json, key);
        if (value == null) return base;
        return value instanceof JsonPrimitive primitive && primitive.isString() ? primitive.getAsString() : fallback;
    }

    private static boolean bool(JsonObject json, String key, boolean base, boolean fallback) {
        JsonElement value = value(json, key);
        if (value == null) return base;
        return value instanceof JsonPrimitive primitive && primitive.isBoolean() ? primitive.getAsBoolean() : fallback;
    }

    /** A number from 0 to 1 ({@code numberInRange} of Cool Theme Kit) */
    private static double unit(JsonObject json, String key, double base, double fallback) {
        JsonElement value = value(json, key);
        if (value == null) return base;
        if (!(value instanceof JsonPrimitive primitive) || !primitive.isNumber()) return fallback;
        double number = primitive.getAsDouble();
        return Double.isFinite(number) ? Math.min(1, Math.max(0, number)) : fallback;
    }

    /**
     * An object of the file merged over the one of the base, key by key. A value that is no object replaces the object
     * below, as in VS Code, and is read as not set: no associations.
     */
    private static Map<String, String> map(JsonObject json, String key, @Nullable Map<String, String> base) {
        JsonElement value = value(json, key);
        if (value == null) return base == null ? new LinkedHashMap<>() : new LinkedHashMap<>(base);
        Map<String, String> result = new LinkedHashMap<>();
        if (!value.isJsonObject()) return result;
        if (base != null) result.putAll(base);
        for (Map.Entry<String, JsonElement> entry : value.getAsJsonObject().entrySet()) {
            if (entry.getValue() instanceof JsonPrimitive primitive && primitive.isString()) result.put(entry.getKey(), primitive.getAsString());
        }
        return result;
    }

    /** A list of the file instead of the one of the base (VS Code does not merge lists), its strings only */
    private static List<String> list(JsonObject json, String key, @Nullable List<String> base, List<String> fallback) {
        JsonElement value = value(json, key);
        if (value == null) return base == null ? new ArrayList<>() : new ArrayList<>(base);
        if (!(value instanceof JsonArray array)) return new ArrayList<>(fallback);
        List<String> result = new ArrayList<>();
        for (JsonElement item : array) {
            if (item instanceof JsonPrimitive primitive && primitive.isString()) result.add(primitive.getAsString());
        }
        return result;
    }

    /** JSON with comments ({@code //}, {@code /* *}{@code /}) and trailing commas made plain JSON, strings kept as they are */
    static @NotNull String withoutComments(@NotNull String text) {
        StringBuilder out = new StringBuilder(text.length());
        int length = text.length();
        for (int i = 0; i < length; i++) {
            char c = text.charAt(i);
            if (c == '"') {
                int end = i + 1;
                while (end < length && text.charAt(end) != '"') end += text.charAt(end) == '\\' ? 2 : 1;
                out.append(text, i, Math.min(end + 1, length));
                i = end;
            } else if (c == '/' && i + 1 < length && text.charAt(i + 1) == '/') {
                while (i < length && text.charAt(i) != '\n') i++;
                out.append('\n');
            } else if (c == '/' && i + 1 < length && text.charAt(i + 1) == '*') {
                int end = text.indexOf("*/", i + 2);
                i = end < 0 ? length : end + 1;
                out.append(' ');
            } else if (c == ',') {
                int next = i + 1;
                while (next < length && Character.isWhitespace(text.charAt(next))) next++;
                // a comment between the comma and the end is removed on its own; only a comma right before } or ] goes
                if (next < length && (text.charAt(next) == '}' || text.charAt(next) == ']')) continue;
                if (next + 1 < length && text.charAt(next) == '/' && (text.charAt(next + 1) == '/' || text.charAt(next + 1) == '*')
                        && closesAfterComments(text, next)) {
                    continue;
                }
                out.append(c);
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    /** Whether only comments and spaces come before the next {@code }} or {@code ]} from {@code index} */
    private static boolean closesAfterComments(String text, int index) {
        int i = index;
        int length = text.length();
        while (i < length) {
            char c = text.charAt(i);
            if (Character.isWhitespace(c)) {
                i++;
            } else if (c == '/' && i + 1 < length && text.charAt(i + 1) == '/') {
                while (i < length && text.charAt(i) != '\n') i++;
            } else if (c == '/' && i + 1 < length && text.charAt(i + 1) == '*') {
                int end = text.indexOf("*/", i + 2);
                if (end < 0) return false;
                i = end + 2;
            } else {
                return c == '}' || c == ']';
            }
        }
        return false;
    }
}
