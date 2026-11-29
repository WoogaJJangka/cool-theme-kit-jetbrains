package com.woogajjangka.coolthemekit;

import com.intellij.ide.projectView.ProjectView;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.components.PersistentStateComponent;
import com.intellij.openapi.components.Service;
import com.intellij.openapi.components.State;
import com.intellij.openapi.components.Storage;
import com.intellij.openapi.fileEditor.ex.FileEditorManagerEx;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.project.ProjectManager;
import com.intellij.ui.IconDeferrer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The settings of Cool Theme Kit, named and defaulted as in Cool Theme Kit for VS Code ({@code a-file-icon-vscode.*}),
 * so both editors look the same with the same choices.
 */
@Service(Service.Level.APP)
@State(name = "CoolThemeKitIcons", storages = @Storage("coolThemeKit.xml"))
public final class CoolIconsSettings implements PersistentStateComponent<CoolIconsSettings.State> {
    public static final class State {
        /** VS Code {@code roleMarks}: the mark of a role over the icon of {@code main.py}, {@code __init__.py}… */
        public boolean roleMarks = true;
        /** VS Code {@code accentColor}: {@code #rrggbb} instead of the Islands blue, "" for none */
        public String accentColor = "";
        /** VS Code {@code accentTargets}: {@code controls}, {@code tabs}, {@code folders} also take the accent */
        public List<String> accentTargets = new ArrayList<>();
        /** VS Code {@code iconStyle}: {@code glass} (the default), {@code glossy}, {@code tile} or {@code flat} */
        public String iconStyle = GLASS;
        /** VS Code {@code filesAssociations}: {@code *.ext} or a file name -> a bundled icon name or an SVG file */
        public Map<String, String> filesAssociations = new LinkedHashMap<>();
        /** VS Code {@code foldersAssociations}: a folder name -> a bundled folder icon name or an SVG file */
        public Map<String, String> foldersAssociations = new LinkedHashMap<>();
        /** VS Code {@code languagesAssociations}: a language id -> a bundled icon name or an SVG file */
        public Map<String, String> languagesAssociations = new LinkedHashMap<>();
        /** VS Code {@code folderColor}: the color of the folder icons, unless {@code accentTargets} has {@code folders} */
        public String folderColor = CoolFolderColor.DEFAULT_COLOR;
        /** VS Code {@code monochrome} and {@code monochromeColor}: every icon in one color */
        public boolean monochrome = false;
        public String monochromeColor = CoolFolderColor.DEFAULT_COLOR;
        /** VS Code {@code opacity} and {@code saturation}, from 0 to 1 */
        public double opacity = 1;
        public double saturation = 1;
        /** VS Code {@code iconThemeLayers}: the names Cool Icons has no icon for get the one of Material Icon Theme */
        public boolean iconThemeLayers = true;
        /** VS Code {@code folderTheme}: {@code specific} (the default), {@code classic} (the plain folder) or {@code none} */
        public String folderTheme = FOLDERS_SPECIFIC;
        /** VS Code {@code hideFileIcons}: no file icon at all (the folder icons are kept) */
        public boolean hideFileIcons = false;
        /** Whether the settings above follow a VS Code settings.json ({@link CoolVsCodeFollower}) */
        public boolean followVsCode = false;
        /** The VS Code settings.json to import or follow; "" for the one of the default profile */
        public String vsCodeSettingsPath = "";
        /** VS Code {@code activeIconPacks}: the packs whose icons are on (Angular, NestJS, Rails, …), the defaults of VS Code */
        public List<String> activeIconPacks = new ArrayList<>(CoolIcons.defaultIconPacks());

        /** A copy, with copies of its lists and maps */
        @NotNull State copy() {
            State copy = new State();
            copy.roleMarks = roleMarks;
            copy.accentColor = accentColor;
            copy.accentTargets = accentTargets == null ? null : new ArrayList<>(accentTargets);
            copy.iconStyle = iconStyle;
            copy.filesAssociations = filesAssociations == null ? null : new LinkedHashMap<>(filesAssociations);
            copy.foldersAssociations = foldersAssociations == null ? null : new LinkedHashMap<>(foldersAssociations);
            copy.languagesAssociations = languagesAssociations == null ? null : new LinkedHashMap<>(languagesAssociations);
            copy.folderColor = folderColor;
            copy.monochrome = monochrome;
            copy.monochromeColor = monochromeColor;
            copy.opacity = opacity;
            copy.saturation = saturation;
            copy.iconThemeLayers = iconThemeLayers;
            copy.folderTheme = folderTheme;
            copy.hideFileIcons = hideFileIcons;
            copy.followVsCode = followVsCode;
            copy.vsCodeSettingsPath = vsCodeSettingsPath;
            copy.activeIconPacks = activeIconPacks == null ? null : new ArrayList<>(activeIconPacks);
            return copy;
        }
    }

    /**
     * The icon settings of a project that has its own: the VS Code workspace settings of its folder
     * ({@code .vscode/settings.json}) over the followed settings ({@link CoolVsCodeFollower#workspace}).
     */
    record Scope(@NotNull State state, @NotNull CoolAssociations associations) {
        static @NotNull Scope of(@NotNull State state) {
            return new Scope(state, new CoolAssociations(orEmpty(state.filesAssociations), orEmpty(state.foldersAssociations),
                    orEmpty(state.languagesAssociations)));
        }
    }

    /** The scope of the icon lookups of this thread, while they are for a project that has its own settings */
    private static final ThreadLocal<Scope> SCOPE = new ThreadLocal<>();

    /** Runs the icon lookups of a file of a project with the icon settings of that project. */
    static <T> T forProject(@Nullable Project project, @NotNull java.util.function.Supplier<T> lookup) {
        return inScope(CoolVsCodeFollower.workspace(project), lookup);
    }

    /** Runs icon lookups with the settings of a scope; with these settings for none. */
    static <T> T inScope(@Nullable Scope scope, @NotNull java.util.function.Supplier<T> lookup) {
        if (scope == null) return lookup.get();
        Scope before = SCOPE.get();
        SCOPE.set(scope);
        try {
            return lookup.get();
        } finally {
            if (before == null) SCOPE.remove();
            else SCOPE.set(before);
        }
    }

    /** The settings the icons are drawn with: those of the scope, or these; null without an application (the unit tests). */
    private static @Nullable State icons() {
        Scope scope = SCOPE.get();
        if (scope != null) return scope.state();
        return ApplicationManager.getApplication() == null ? null : getInstance().state;
    }

    static final String FOLDERS_SPECIFIC = "specific";
    static final String FOLDERS_CLASSIC = "classic";
    static final String FOLDERS_NONE = "none";
    /** The values of {@code folderTheme}, in the order of VS Code */
    static final List<String> FOLDER_THEMES = List.of(FOLDERS_SPECIFIC, FOLDERS_CLASSIC, FOLDERS_NONE);

    static final String GLASS = "glass";
    static final String GLOSSY = "glossy";
    /** The glass style of Cool Theme Kit before 2026-11-29: a glyph on a tile, a glass folder */
    static final String TILE = "tile";
    static final String FLAT = "flat";
    /** The values of {@code iconStyle}, in the order of VS Code */
    static final List<String> STYLES = List.of(GLASS, GLOSSY, TILE, FLAT);

    private State state = new State();
    /** The associations of the state, read once for every icon asked for. */
    private volatile CoolAssociations associations;

    static @NotNull CoolIconsSettings getInstance() {
        return ApplicationManager.getApplication().getService(CoolIconsSettings.class);
    }

    /** The value the resolver reads; true without an application (the unit tests). */
    static boolean roleMarks() {
        State s = icons();
        return s == null || s.roleMarks;
    }

    /** The accent ({@code #rrggbb}), or null for the Islands blue; null without an application (the unit tests) */
    static @Nullable String accent() {
        if (ApplicationManager.getApplication() == null) return null;
        return CoolAccent.normalize(getInstance().state.accentColor);
    }

    /** The targets of {@code accentTargets} that are known, once each, in the order of VS Code */
    static @NotNull List<String> accentTargets() {
        if (ApplicationManager.getApplication() == null) return List.of();
        return known(getInstance().state.accentTargets);
    }

    static List<String> known(@Nullable List<String> targets) {
        return targets == null ? List.of() : CoolAccent.TARGETS.stream().filter(targets::contains).toList();
    }

    /**
     * The color of the folder icons: the accent (or the Islands blue) when {@code accentTargets} has {@code folders}, as
     * {@code effectiveFolderColor} in VS Code; null for the icons as they are drawn.
     */
    static @Nullable String folderColor() {
        if (!accentTargets().contains("folders")) {
            State s = icons();
            if (s == null) return null;
            String color = hexColor(s.folderColor);
            return color == null || color.equalsIgnoreCase(CoolFolderColor.DEFAULT_COLOR) ? null : color;
        }
        String accent = accent();
        return accent != null ? accent : CoolAccent.DEFAULT_ACCENT;
    }

    /** A color of the settings ({@code #rgb} or {@code #rrggbb}, as VS Code accepts), or null */
    static @Nullable String hexColor(@Nullable String value) {
        return value != null && value.trim().matches("#([\\dA-Fa-f]{6}|[\\dA-Fa-f]{3})") ? value.trim() : null;
    }

    /** The folder theme, one of {@link #FOLDER_THEMES}; specific in the unit tests or for an unknown value. */
    static @NotNull String folderTheme() {
        State s = icons();
        if (s == null) return FOLDERS_SPECIFIC;
        String theme = s.folderTheme;
        return FOLDER_THEMES.contains(theme) ? theme : FOLDERS_SPECIFIC;
    }

    /** Whether the file icons are hidden; false in the unit tests. */
    static boolean hideFileIcons() {
        State s = icons();
        return s != null && s.hideFileIcons;
    }

    void setFolderTheme(@NotNull String folderTheme, boolean hideFileIcons) {
        String theme = FOLDER_THEMES.contains(folderTheme) ? folderTheme : FOLDERS_SPECIFIC;
        if (theme.equals(state.folderTheme) && hideFileIcons == state.hideFileIcons) return;
        state.folderTheme = theme;
        state.hideFileIcons = hideFileIcons;
        refreshIcons();
    }

    /** Whether the icons of Material Icon Theme fill the names Cool Icons has no icon for; true in the unit tests. */
    static boolean iconThemeLayers() {
        State s = icons();
        return s == null || s.iconThemeLayers;
    }

    void setIconThemeLayers(boolean iconThemeLayers) {
        if (state.iconThemeLayers == iconThemeLayers) return;
        state.iconThemeLayers = iconThemeLayers;
        refreshIcons();
    }

    /** The filters of the icons: the folder color (or accent), monochrome, opacity, saturation; none in the unit tests. */
    static @NotNull CoolIconFilters.Settings filters() {
        State s = icons();
        if (s == null) return CoolIconFilters.Settings.NONE;
        String monochrome = s.monochrome ? hexColor(s.monochromeColor) : null;
        return new CoolIconFilters.Settings(folderColor(), monochrome, unit(s.opacity), unit(s.saturation));
    }

    /** A value of 0 to 1 (VS Code limits the settings to it); 1 for one that is not a number */
    private static double unit(double value) {
        return Double.isNaN(value) ? 1 : Math.max(0, Math.min(1, value));
    }

    /** Sets the folder color and the filters of the icons; the icons change at once. */
    void setFilters(@NotNull String folderColor, boolean monochrome, @NotNull String monochromeColor, double opacity, double saturation) {
        if (folderColor.equals(state.folderColor) && monochrome == state.monochrome && monochromeColor.equals(state.monochromeColor)
                && opacity == state.opacity && saturation == state.saturation) {
            return;
        }
        state.folderColor = folderColor;
        state.monochrome = monochrome;
        state.monochromeColor = monochromeColor;
        state.opacity = opacity;
        state.saturation = saturation;
        CoolIcons.clearRecolored();
        refreshIcons();
    }

    /** The icon style, one of {@link #STYLES}; glass without an application (the unit tests) or for an unknown value. */
    static @NotNull String iconStyle() {
        State s = icons();
        if (s == null) return GLASS;
        String style = s.iconStyle;
        return STYLES.contains(style) ? style : GLASS;
    }

    /** The associations of the user; none without an application (the unit tests). */
    static @NotNull CoolAssociations associations() {
        Scope scope = SCOPE.get();
        if (scope != null) return scope.associations();
        if (ApplicationManager.getApplication() == null) return CoolAssociations.NONE;
        CoolIconsSettings settings = getInstance();
        CoolAssociations current = settings.associations;
        if (current == null) {
            State s = settings.state;
            current = new CoolAssociations(orEmpty(s.filesAssociations), orEmpty(s.foldersAssociations), orEmpty(s.languagesAssociations));
            settings.associations = current;
        }
        return current;
    }

    private static Map<String, String> orEmpty(@Nullable Map<String, String> map) {
        return map == null ? Map.of() : map;
    }

    @Override
    public @NotNull State getState() {
        return state;
    }

    @Override
    public void loadState(@NotNull State loaded) {
        state = loaded;
        associations = null;
    }

    /** Sets the icon style and the associations; the icons change at once. */
    void setIcons(@NotNull String iconStyle, @NotNull Map<String, String> files, @NotNull Map<String, String> folders,
                  @NotNull Map<String, String> languages) {
        String style = STYLES.contains(iconStyle) ? iconStyle : GLASS;
        if (style.equals(state.iconStyle) && files.equals(orEmpty(state.filesAssociations))
                && folders.equals(orEmpty(state.foldersAssociations)) && languages.equals(orEmpty(state.languagesAssociations))) {
            return;
        }
        state.iconStyle = style;
        state.filesAssociations = new LinkedHashMap<>(files);
        state.foldersAssociations = new LinkedHashMap<>(folders);
        state.languagesAssociations = new LinkedHashMap<>(languages);
        associations = null;
        refreshIcons();
    }

    void setRoleMarks(boolean roleMarks) {
        if (state.roleMarks == roleMarks) return;
        state.roleMarks = roleMarks;
        refreshIcons();
    }

    /**
     * Sets the accent and its targets. The folder icons, the controls and the editor change at once.
     * @param accent {@code #rrggbb}, or null for the Islands blue
     * @return whether the colors of the theme change too: the IDE reads a theme once, a restart shows them
     */
    boolean setAccent(@Nullable String accent, @NotNull List<String> targets) {
        String color = CoolAccent.normalize(accent);
        List<String> chosen = known(targets);
        String before = CoolThemeCustomizer.fingerprint(accent(), accentTargets());
        if (java.util.Objects.equals(color, accent()) && chosen.equals(accentTargets())) return false;
        state.accentColor = color == null ? "" : color;
        state.accentTargets = new ArrayList<>(chosen);
        CoolIcons.clearRecolored();
        refreshIcons();
        CoolAccentApplier.apply();
        return !before.equals(CoolThemeCustomizer.fingerprint(accent(), accentTargets()));
    }

    /** Draws the file icons of every open project again: the Project view and the editor tabs. */
    static void refreshIcons() {
        IconDeferrer.getInstance().clearCache();
        for (Project project : ProjectManager.getInstance().getOpenProjects()) {
            if (project.isDisposed()) continue;
            ProjectView.getInstance(project).refresh();
            FileEditorManagerEx.getInstanceEx(project).refreshIcons();
        }
    }

    /** The packs whose icons are on, known ones only, in the order of VS Code; the defaults of VS Code in the unit tests. */
    static @NotNull List<String> activeIconPacks() {
        State s = icons();
        return s == null ? CoolIcons.defaultIconPacks() : knownPacks(s.activeIconPacks);
    }

    static @NotNull List<String> knownPacks(@Nullable List<String> packs) {
        return packs == null ? CoolIcons.defaultIconPacks() : CoolIcons.iconPacks().stream().filter(packs::contains).toList();
    }

    /** Sets the packs whose icons are on; the icons change at once. */
    void setIconPacks(@NotNull List<String> packs) {
        List<String> chosen = knownPacks(packs);
        if (chosen.equals(knownPacks(state.activeIconPacks))) return;
        state.activeIconPacks = new ArrayList<>(chosen);
        refreshIcons();
    }

    /** The VS Code settings.json of the settings: the chosen one, or the one of the default profile */
    static @NotNull java.nio.file.Path vsCodeSettings(@NotNull State state) {
        String path = state.vsCodeSettingsPath == null ? "" : state.vsCodeSettingsPath.trim();
        return path.isEmpty() ? CoolVsCodeSettings.defaultPath() : java.nio.file.Path.of(path);
    }

    /** The VS Code settings.json the settings follow, or null; null without an application (the unit tests). */
    static @Nullable java.nio.file.Path followedVsCodeSettings() {
        if (ApplicationManager.getApplication() == null) return null;
        State s = getInstance().state;
        return s.followVsCode ? vsCodeSettings(s) : null;
    }

    /** Sets whether the settings follow a VS Code settings.json, and which ("" for the default profile). */
    void setFollowVsCode(boolean follow, @NotNull String path) {
        String chosen = path.trim();
        if (chosen.equals(CoolVsCodeSettings.defaultPath().toString())) chosen = "";
        if (follow == state.followVsCode && chosen.equals(state.vsCodeSettingsPath)) return;
        boolean followed = state.followVsCode;
        state.followVsCode = follow;
        state.vsCodeSettingsPath = chosen;
        CoolVsCodeFollower.forget();
        // the projects with workspace settings of their own get these settings again
        if (followed) refreshIcons();
    }

    /**
     * Takes the settings read from a VS Code settings.json ({@link CoolVsCodeSettings#read}); the icons change at once.
     * @return whether the colors of the theme change too: a restart shows them
     */
    boolean applyVsCode(@NotNull State read) {
        setIconPacks(read.activeIconPacks == null ? CoolIcons.defaultIconPacks() : read.activeIconPacks);
        setRoleMarks(read.roleMarks);
        setIconThemeLayers(read.iconThemeLayers);
        setFolderTheme(read.folderTheme, read.hideFileIcons);
        setIcons(read.iconStyle, orEmpty(read.filesAssociations), orEmpty(read.foldersAssociations), orEmpty(read.languagesAssociations));
        setFilters(read.folderColor, read.monochrome, read.monochromeColor, read.opacity, read.saturation);
        String accent = CoolAccent.normalize(read.accentColor);
        return setAccent(CoolAccent.isDefault(accent) ? null : accent, read.accentTargets == null ? List.of() : read.accentTargets);
    }
}
