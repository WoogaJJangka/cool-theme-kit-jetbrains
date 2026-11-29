package com.woogajjangka.coolthemekit;

import com.intellij.ide.ui.LafManager;
import com.intellij.ide.ui.laf.UIThemeLookAndFeelInfo;
import com.intellij.notification.Notification;
import com.intellij.notification.NotificationAction;
import com.intellij.notification.NotificationType;
import com.intellij.notification.Notifications;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.application.ex.ApplicationManagerEx;
import com.intellij.openapi.options.Configurable;
import com.intellij.openapi.ui.ComboBox;
import com.intellij.ui.ColorPanel;
import com.intellij.ui.SimpleListCellRenderer;
import com.intellij.ui.TitledSeparator;
import com.intellij.ui.components.JBCheckBox;
import com.intellij.ui.components.JBLabel;
import com.intellij.util.ui.ColorIcon;
import com.intellij.util.ui.FormBuilder;
import com.intellij.util.ui.JBUI;
import com.intellij.util.ui.UIUtil;
import com.intellij.ui.scale.JBUIScale;
import org.jetbrains.annotations.Nls;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.JPanel;
import java.awt.Color;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Settings | Appearance &amp; Behavior | Cool Theme Kit. */
public final class CoolIconsConfigurable implements Configurable {
    /** The entry of the accent list for a color that is not a preset */
    private static final CoolAccent.Preset CUSTOM = new CoolAccent.Preset("custom", "", null);

    private com.intellij.openapi.ui.TextFieldWithBrowseButton vsCodeSettings;
    private javax.swing.JButton importButton;
    private JBCheckBox followVsCode;
    private JBCheckBox roleMarks;
    private JBCheckBox iconThemeLayers;
    private ComboBox<String> folderTheme;
    private JBCheckBox hideFileIcons;
    private ComboBox<String> iconStyle;
    private CoolAssociationsTable filesAssociations;
    private CoolAssociationsTable foldersAssociations;
    private CoolAssociationsTable languagesAssociations;
    private ColorPanel folderColor;
    private JBCheckBox monochrome;
    private ColorPanel monochromeColor;
    private com.intellij.ui.JBIntSpinner opacity;
    private com.intellij.ui.JBIntSpinner saturation;
    private ComboBox<CoolAccent.Preset> accentPreset;
    private ColorPanel accentColor;
    private final List<JBCheckBox> targets = new ArrayList<>();
    private final List<JBCheckBox> packs = new ArrayList<>();
    private boolean updating;

    @Override
    public @Nls String getDisplayName() {
        return CoolThemeKitBundle.message("settings.title");
    }

    private static JBLabel hint(String text) {
        JBLabel hint = new JBLabel(text);
        hint.setComponentStyle(UIUtil.ComponentStyle.SMALL);
        hint.setFontColor(UIUtil.FontColor.BRIGHTER);
        hint.setAllowAutoWrapping(true);
        return hint;
    }

    @Override
    public @Nullable JComponent createComponent() {
        vsCodeSettings = new com.intellij.openapi.ui.TextFieldWithBrowseButton();
        vsCodeSettings.setText(CoolVsCodeSettings.defaultPath().toString());
        vsCodeSettings.addBrowseFolderListener(null,
                com.intellij.openapi.fileChooser.FileChooserDescriptorFactory.singleFile());
        importButton = new javax.swing.JButton(CoolThemeKitBundle.message("settings.vscode.import"));
        importButton.addActionListener(event -> importFromVsCode());
        JPanel vsCodeRow = new JPanel(new java.awt.BorderLayout(JBUI.scale(8), 0));
        vsCodeRow.add(vsCodeSettings, java.awt.BorderLayout.CENTER);
        vsCodeRow.add(importButton, java.awt.BorderLayout.EAST);
        followVsCode = new JBCheckBox(CoolThemeKitBundle.message("settings.vscode.follow"));
        followVsCode.addActionListener(event -> {
            // the page shows what following gives at once; a file that cannot be read is not followed
            if (followVsCode.isSelected() && !importFromVsCode()) followVsCode.setSelected(false);
            updateFollowing();
        });
        roleMarks = new JBCheckBox(CoolThemeKitBundle.message("settings.roleMarks"));
        iconThemeLayers = new JBCheckBox(CoolThemeKitBundle.message("settings.iconThemeLayers"));
        folderTheme = new ComboBox<>(CoolIconsSettings.FOLDER_THEMES.toArray(String[]::new));
        folderTheme.setRenderer(new SimpleListCellRenderer<>() {
            @Override
            public void customize(@NotNull JList<? extends String> list, String theme, int index, boolean selected, boolean focused) {
                if (theme != null) setText(CoolThemeKitBundle.message("settings.folderTheme." + theme));
            }
        });
        hideFileIcons = new JBCheckBox(CoolThemeKitBundle.message("settings.hideFileIcons"));
        // the names of the packs, as the picker of VS Code shows them
        JPanel packsPanel = new JPanel(new java.awt.GridLayout(0, 6, JBUI.scale(8), 0));
        packs.clear();
        for (String pack : CoolIcons.iconPacks()) {
            JBCheckBox box = new JBCheckBox(pack);
            box.putClientProperty("pack", pack);
            packs.add(box);
            packsPanel.add(box);
        }
        iconStyle = new ComboBox<>(CoolIconsSettings.STYLES.toArray(String[]::new));
        iconStyle.setRenderer(new SimpleListCellRenderer<>() {
            @Override
            public void customize(@NotNull JList<? extends String> list, String style, int index, boolean selected, boolean focused) {
                if (style != null) setText(CoolThemeKitBundle.message("settings.iconStyle." + style));
            }
        });
        filesAssociations = new CoolAssociationsTable(CoolThemeKitBundle.message("settings.associations.files.name"),
                CoolThemeKitBundle.message("settings.associations.icon"));
        foldersAssociations = new CoolAssociationsTable(CoolThemeKitBundle.message("settings.associations.folders.name"),
                CoolThemeKitBundle.message("settings.associations.icon"));
        languagesAssociations = new CoolAssociationsTable(CoolThemeKitBundle.message("settings.associations.languages.name"),
                CoolThemeKitBundle.message("settings.associations.icon"));

        folderColor = new ColorPanel();
        folderColor.setSupportTransparency(false);
        monochrome = new JBCheckBox(CoolThemeKitBundle.message("settings.monochrome"));
        monochromeColor = new ColorPanel();
        monochromeColor.setSupportTransparency(false);
        monochrome.addActionListener(event -> monochromeColor.setEnabled(monochrome.isSelected()));
        JPanel monochromeRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        monochromeRow.add(monochrome);
        monochromeRow.add(javax.swing.Box.createHorizontalStrut(JBUI.scale(8)));
        monochromeRow.add(monochromeColor);
        opacity = new com.intellij.ui.JBIntSpinner(100, 0, 100, 5);
        saturation = new com.intellij.ui.JBIntSpinner(100, 0, 100, 5);

        List<CoolAccent.Preset> presets = new ArrayList<>(CoolAccent.PRESETS);
        presets.add(CUSTOM);
        accentPreset = new ComboBox<>(presets.toArray(CoolAccent.Preset[]::new));
        accentPreset.setRenderer(new SimpleListCellRenderer<>() {
            @Override
            public void customize(@NotNull JList<? extends CoolAccent.Preset> list, CoolAccent.Preset preset, int index,
                                  boolean selected, boolean focused) {
                if (preset == null) return;
                if (preset == CUSTOM) {
                    setText(CoolThemeKitBundle.message("settings.accent.custom"));
                    setIcon(null);
                    return;
                }
                String name = CoolThemeKitBundle.message("settings.accent.preset." + preset.id());
                setText(preset.source() == null ? name : name + "  (" + preset.source() + ")");
                setIcon(JBUIScale.scaleIcon(new ColorIcon(12, CoolAccent.toColor(preset.color()))));
            }
        });
        accentColor = new ColorPanel();
        accentColor.setSupportTransparency(false);
        accentPreset.addActionListener(event -> {
            if (updating) return;
            CoolAccent.Preset preset = (CoolAccent.Preset) accentPreset.getSelectedItem();
            if (preset != null && preset != CUSTOM) setColor(CoolAccent.toColor(preset.color()));
            accentColor.setEnabled(true);
        });
        accentColor.addActionListener(event -> {
            if (updating) return;
            selectPreset(accentColor.getSelectedColor());
        });
        JPanel accentRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        accentRow.add(accentPreset);
        accentRow.add(javax.swing.Box.createHorizontalStrut(JBUI.scale(8)));
        accentRow.add(accentColor);

        JPanel targetsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        targets.clear();
        for (String target : CoolAccent.TARGETS) {
            JBCheckBox box = new JBCheckBox(CoolThemeKitBundle.message("settings.accent.target." + target));
            box.putClientProperty("target", target);
            targets.add(box);
            targetsPanel.add(box);
            targetsPanel.add(javax.swing.Box.createHorizontalStrut(JBUI.scale(16)));
        }

        JPanel panel = FormBuilder.createFormBuilder()
                .addLabeledComponent(CoolThemeKitBundle.message("settings.vscode"), vsCodeRow)
                .addComponentToRightColumn(hint(CoolThemeKitBundle.message("settings.vscode.hint")), 0)
                .addComponentToRightColumn(followVsCode)
                .addComponentToRightColumn(hint(CoolThemeKitBundle.message("settings.vscode.follow.hint")), 0)
                .addLabeledComponent(CoolThemeKitBundle.message("settings.iconStyle"), iconStyle)
                .addComponentToRightColumn(hint(CoolThemeKitBundle.message("settings.iconStyle.hint")), 0)
                .addComponent(roleMarks)
                .addComponentToRightColumn(hint(CoolThemeKitBundle.message("settings.roleMarks.hint")), 0)
                .addComponent(iconThemeLayers)
                .addComponentToRightColumn(hint(CoolThemeKitBundle.message("settings.iconThemeLayers.hint")), 0)
                .addLabeledComponent(CoolThemeKitBundle.message("settings.folderTheme"), folderTheme)
                .addComponent(hideFileIcons)
                .addLabeledComponent(CoolThemeKitBundle.message("settings.iconPacks"), packsPanel)
                .addComponentToRightColumn(hint(CoolThemeKitBundle.message("settings.iconPacks.hint")), 0)
                .addComponent(new TitledSeparator(CoolThemeKitBundle.message("settings.colors.title")), JBUI.scale(12))
                .addLabeledComponent(CoolThemeKitBundle.message("settings.folderColor"), folderColor)
                .addComponentToRightColumn(hint(CoolThemeKitBundle.message("settings.folderColor.hint")), 0)
                .addComponent(monochromeRow)
                .addLabeledComponent(CoolThemeKitBundle.message("settings.opacity"), opacity)
                .addLabeledComponent(CoolThemeKitBundle.message("settings.saturation"), saturation)
                .addComponentToRightColumn(hint(CoolThemeKitBundle.message("settings.colors.hint")), 0)
                .addComponent(new TitledSeparator(CoolThemeKitBundle.message("settings.associations.title")), JBUI.scale(12))
                .addComponent(hint(CoolThemeKitBundle.message("settings.associations.hint")))
                .addLabeledComponent(CoolThemeKitBundle.message("settings.associations.files"), filesAssociations.getComponent(), true)
                .addLabeledComponent(CoolThemeKitBundle.message("settings.associations.folders"), foldersAssociations.getComponent(), true)
                .addLabeledComponent(CoolThemeKitBundle.message("settings.associations.languages"), languagesAssociations.getComponent(), true)
                .addComponent(new TitledSeparator(CoolThemeKitBundle.message("settings.accent.title")), JBUI.scale(12))
                .addLabeledComponent(CoolThemeKitBundle.message("settings.accent.color"), accentRow)
                .addLabeledComponent(CoolThemeKitBundle.message("settings.accent.targets"), targetsPanel)
                .addComponentToRightColumn(hint(CoolThemeKitBundle.message("settings.accent.hint")), 0)
                .addComponentFillVertically(new JPanel(), 0)
                .getPanel();
        reset();
        return panel;
    }

    private void setColor(@Nullable Color color) {
        updating = true;
        try {
            accentColor.setSelectedColor(color);
        } finally {
            updating = false;
        }
    }

    /** Selects the preset of the color, or "Custom"; no color is the Islands blue */
    private void selectPreset(@Nullable Color color) {
        String hex = color == null ? CoolAccent.DEFAULT_ACCENT : CoolAccent.toHex(color);
        CoolAccent.Preset found = CoolAccent.PRESETS.stream().filter(p -> p.color().equals(hex)).findFirst().orElse(CUSTOM);
        updating = true;
        try {
            accentPreset.setSelectedItem(found);
        } finally {
            updating = false;
        }
    }

    /** The accent of the form: null for the Islands blue */
    private @Nullable String chosenAccent() {
        Color color = accentColor.getSelectedColor();
        if (color == null) return null;
        String hex = CoolAccent.toHex(color);
        return CoolAccent.isDefault(hex) ? null : hex;
    }

    private List<String> chosenPacks() {
        List<String> chosen = new ArrayList<>();
        for (JBCheckBox box : packs) if (box.isSelected()) chosen.add((String) box.getClientProperty("pack"));
        return chosen;
    }

    private List<String> chosenTargets() {
        List<String> chosen = new ArrayList<>();
        for (JBCheckBox box : targets) if (box.isSelected()) chosen.add((String) box.getClientProperty("target"));
        return chosen;
    }

    /** The settings page while it follows VS Code: what VS Code sets is not changed here */
    private void updateFollowing() {
        boolean free = !followVsCode.isSelected();
        importButton.setEnabled(free);
        for (JComponent component : List.of(iconStyle, roleMarks, iconThemeLayers, folderTheme, hideFileIcons, folderColor, monochrome,
                opacity, saturation, filesAssociations.getComponent(), foldersAssociations.getComponent(),
                languagesAssociations.getComponent(), accentPreset, accentColor)) {
            UIUtil.setEnabled(component, free, true);
        }
        for (JBCheckBox box : targets) box.setEnabled(free);
        for (JBCheckBox box : packs) box.setEnabled(free);
        monochromeColor.setEnabled(free && monochrome.isSelected());
    }

    /** The path of the field as the settings keep it: "" for the settings.json of the default profile */
    private String chosenPath() {
        String path = vsCodeSettings.getText().trim();
        return path.equals(CoolVsCodeSettings.defaultPath().toString()) ? "" : path;
    }

    @Override
    public boolean isModified() {
        CoolIconsSettings.State state = CoolIconsSettings.getInstance().getState();
        return followVsCode.isSelected() != state.followVsCode
                || !chosenPath().equals(state.vsCodeSettingsPath == null ? "" : state.vsCodeSettingsPath.trim())
                || !chosenPacks().equals(CoolIconsSettings.knownPacks(state.activeIconPacks))
                || roleMarks.isSelected() != state.roleMarks
                || iconThemeLayers.isSelected() != state.iconThemeLayers
                || !Objects.equals(folderTheme.getSelectedItem(), CoolIconsSettings.folderTheme())
                || hideFileIcons.isSelected() != state.hideFileIcons
                || !Objects.equals(iconStyle.getSelectedItem(), CoolIconsSettings.iconStyle())
                || !filesAssociations.getValue().equals(orEmpty(state.filesAssociations))
                || !foldersAssociations.getValue().equals(orEmpty(state.foldersAssociations))
                || !languagesAssociations.getValue().equals(orEmpty(state.languagesAssociations))
                || !chosenColor(folderColor, state.folderColor).equals(state.folderColor)
                || monochrome.isSelected() != state.monochrome
                || !chosenColor(monochromeColor, state.monochromeColor).equals(state.monochromeColor)
                || percent(opacity) != state.opacity
                || percent(saturation) != state.saturation
                || !Objects.equals(chosenAccent(), CoolIconsSettings.accent())
                || !chosenTargets().equals(CoolIconsSettings.accentTargets());
    }

    @Override
    public void apply() throws com.intellij.openapi.options.ConfigurationException {
        CoolIconsSettings settings = CoolIconsSettings.getInstance();
        if (followVsCode.isSelected()) {
            // the file as it is now, not as the page was filled with it
            String path = vsCodeSettings.getText().trim();
            CoolIconsSettings.State read;
            try {
                // an invalid path is an IllegalArgumentException too
                read = CoolVsCodeSettings.read(java.nio.file.Files.readString(java.nio.file.Path.of(path)));
            } catch (java.io.IOException | IllegalArgumentException e) {
                throw new com.intellij.openapi.options.ConfigurationException(
                        CoolThemeKitBundle.message("settings.vscode.error", path, e.getMessage()));
            }
            settings.setFollowVsCode(true, vsCodeSettings.getText());
            if (settings.applyVsCode(read)) offerRestart();
            fill(settings.getState());
            CoolVsCodeFollower.sync();
            return;
        }
        settings.setFollowVsCode(false, vsCodeSettings.getText());
        settings.setIconPacks(chosenPacks());
        settings.setRoleMarks(roleMarks.isSelected());
        settings.setIconThemeLayers(iconThemeLayers.isSelected());
        settings.setFolderTheme((String) Objects.requireNonNull(folderTheme.getSelectedItem()), hideFileIcons.isSelected());
        settings.setIcons((String) Objects.requireNonNull(iconStyle.getSelectedItem()), filesAssociations.getValue(),
                foldersAssociations.getValue(), languagesAssociations.getValue());
        CoolIconsSettings.State state = settings.getState();
        settings.setFilters(chosenColor(folderColor, state.folderColor), monochrome.isSelected(),
                chosenColor(monochromeColor, state.monochromeColor), percent(opacity), percent(saturation));
        if (settings.setAccent(chosenAccent(), chosenTargets())) offerRestart();
    }

    /** The colors of the theme are read once: a restart shows them (in Islands Dark and Light) */
    static void offerRestart() {
        UIThemeLookAndFeelInfo laf = LafManager.getInstance().getCurrentUIThemeLookAndFeel();
        if (laf == null || !CoolThemeCustomizer.THEMES.containsKey(laf.getName())) return;
        Notification notification = new Notification("Cool Theme Kit",
                CoolThemeKitBundle.message("notification.accent.restart.title"),
                CoolThemeKitBundle.message("notification.accent.restart.content"), NotificationType.INFORMATION);
        notification.addAction(NotificationAction.createSimpleExpiring(
                CoolThemeKitBundle.message("notification.accent.restart.action"),
                () -> ApplicationManager.getApplication().invokeLater(() -> ApplicationManagerEx.getApplicationEx().restart(true))));
        Notifications.Bus.notify(notification);
    }

    /**
     * Fills the form with the Cool Theme Kit settings of VS Code; Apply saves them. A setting VS Code does not have gets
     * its default value, as in VS Code.
     * @return whether the file could be read
     */
    private boolean importFromVsCode() {
        String path = vsCodeSettings.getText().trim();
        try {
            fill(CoolVsCodeSettings.read(java.nio.file.Files.readString(java.nio.file.Path.of(path))));
            return true;
        } catch (java.io.IOException | IllegalArgumentException e) {
            com.intellij.openapi.ui.Messages.showErrorDialog(vsCodeSettings,
                    CoolThemeKitBundle.message("settings.vscode.error", path, e.getMessage()),
                    CoolThemeKitBundle.message("settings.vscode.import"));
            return false;
        }
    }

    @Override
    public void reset() {
        CoolIconsSettings.State state = CoolIconsSettings.getInstance().getState();
        vsCodeSettings.setText(CoolIconsSettings.vsCodeSettings(state).toString());
        followVsCode.setSelected(state.followVsCode);
        fill(state);
        updateFollowing();
    }

    /** The form with the values of a state: the saved one, or the one read from VS Code */
    private void fill(@NotNull CoolIconsSettings.State state) {
        roleMarks.setSelected(state.roleMarks);
        iconThemeLayers.setSelected(state.iconThemeLayers);
        folderTheme.setSelectedItem(CoolIconsSettings.FOLDER_THEMES.contains(state.folderTheme) ? state.folderTheme : CoolIconsSettings.FOLDERS_SPECIFIC);
        hideFileIcons.setSelected(state.hideFileIcons);
        List<String> active = CoolIconsSettings.knownPacks(state.activeIconPacks);
        for (JBCheckBox box : packs) box.setSelected(active.contains((String) box.getClientProperty("pack")));
        iconStyle.setSelectedItem(CoolIconsSettings.STYLES.contains(state.iconStyle) ? state.iconStyle : CoolIconsSettings.GLASS);
        filesAssociations.setValue(orEmpty(state.filesAssociations));
        foldersAssociations.setValue(orEmpty(state.foldersAssociations));
        languagesAssociations.setValue(orEmpty(state.languagesAssociations));
        folderColor.setSelectedColor(colorOf(state.folderColor));
        monochrome.setSelected(state.monochrome);
        monochromeColor.setSelectedColor(colorOf(state.monochromeColor));
        monochromeColor.setEnabled(state.monochrome);
        opacity.setNumber((int) Math.round(Math.max(0, Math.min(1, state.opacity)) * 100));
        saturation.setNumber((int) Math.round(Math.max(0, Math.min(1, state.saturation)) * 100));
        String accent = CoolAccent.normalize(state.accentColor);
        Color color = CoolAccent.toColor(accent != null ? accent : CoolAccent.DEFAULT_ACCENT);
        setColor(color);
        selectPreset(color);
        List<String> chosen = CoolIconsSettings.known(state.accentTargets);
        for (JBCheckBox box : targets) box.setSelected(chosen.contains((String) box.getClientProperty("target")));
    }

    /** The color of a panel as the settings keep it ({@code #rrggbb}); the saved value when it is the same color */
    private static String chosenColor(ColorPanel panel, String saved) {
        Color color = panel.getSelectedColor();
        if (color == null) return saved;
        Color before = colorOf(saved);
        return color.equals(before) ? saved : CoolAccent.toHex(color);
    }

    private static Color colorOf(String value) {
        String hex = CoolIconsSettings.hexColor(value);
        if (hex == null) hex = CoolFolderColor.DEFAULT_COLOR;
        if (hex.length() == 4) hex = "#" + hex.charAt(1) + hex.charAt(1) + hex.charAt(2) + hex.charAt(2) + hex.charAt(3) + hex.charAt(3);
        return CoolAccent.toColor(hex);
    }

    /** The value of a spinner of 0 to 100 as a value of 0 to 1 */
    private static double percent(com.intellij.ui.JBIntSpinner spinner) {
        return spinner.getNumber() / 100.0;
    }

    private static java.util.Map<String, String> orEmpty(@Nullable java.util.Map<String, String> map) {
        return map == null ? java.util.Map.of() : map;
    }

    @Override
    public void disposeUIResources() {
        vsCodeSettings = null;
        importButton = null;
        followVsCode = null;
        roleMarks = null;
        iconThemeLayers = null;
        folderTheme = null;
        hideFileIcons = null;
        iconStyle = null;
        filesAssociations = null;
        foldersAssociations = null;
        languagesAssociations = null;
        folderColor = null;
        monochrome = null;
        monochromeColor = null;
        opacity = null;
        saturation = null;
        accentPreset = null;
        accentColor = null;
        targets.clear();
        packs.clear();
    }
}
