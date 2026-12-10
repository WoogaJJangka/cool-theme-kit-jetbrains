package com.woogajjangka.coolthemekit;

import org.junit.Test;

import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

/** The Cool Theme Kit settings of a VS Code settings.json become the settings of the plugin. */
public class CoolVsCodeSettingsTest {
    private static final String SETTINGS = """
            {
                // comments, as VS Code writes them
                "workbench.iconTheme": "cool-theme-kit-icons",
                /* a block comment, with "quotes" */
                "a-file-icon-vscode.iconStyle": "glossy",
                "a-file-icon-vscode.roleMarks": false,
                "a-file-icon-vscode.filesAssociations": {
                    // a comment inside
                    "*.hwp": "~/.a-file-icon/hwp.svg",
                    "be.json": "json", // after a value
                    "url//not-a-comment": "a // b",
                },
                "a-file-icon-vscode.foldersAssociations": { "candles": "charts" },
                "a-file-icon-vscode.folderColor": "#e06c75",
                "a-file-icon-vscode.monochrome": true,
                "a-file-icon-vscode.opacity": 0.6,
                "a-file-icon-vscode.accentColor": "#79cb60",
                "a-file-icon-vscode.accentTargets": ["folders", "tabs", 3],
                "a-file-icon-vscode.iconThemeLayers": [],
                "a-file-icon-vscode.folderTheme": "classic",
                "settingsSync.ignoredSettings": ["a-file-icon-vscode.saturation"],
            }
            """;

    @Test
    public void readsTheSettingsOfCoolThemeKit() {
        CoolIconsSettings.State state = CoolVsCodeSettings.read(SETTINGS);
        assertEquals("glossy", state.iconStyle);
        assertFalse(state.roleMarks);
        assertEquals(Map.of("*.hwp", "~/.a-file-icon/hwp.svg", "be.json", "json", "url//not-a-comment", "a // b"), state.filesAssociations);
        assertEquals(Map.of("candles", "charts"), state.foldersAssociations);
        assertEquals("#e06c75", state.folderColor);
        assertTrue(state.monochrome);
        assertEquals(0.6, state.opacity, 0);
        assertEquals("#79cb60", state.accentColor);
        assertEquals(List.of("folders", "tabs"), state.accentTargets);
        assertFalse("an empty iconThemeLayers has no layer", state.iconThemeLayers);
        assertEquals("classic", state.folderTheme);
    }

    @Test
    public void aSettingVsCodeDoesNotHaveIsTheDefault() {
        CoolIconsSettings.State state = CoolVsCodeSettings.read(SETTINGS);
        CoolIconsSettings.State defaults = new CoolIconsSettings.State();
        assertEquals("a name in a list is no setting", defaults.saturation, state.saturation, 0);
        assertEquals(defaults.monochromeColor, state.monochromeColor);
        assertEquals(defaults.hideFileIcons, state.hideFileIcons);
        assertTrue(state.languagesAssociations.isEmpty());

        CoolIconsSettings.State empty = CoolVsCodeSettings.read("{}");
        assertEquals(defaults.iconStyle, empty.iconStyle);
        assertTrue("Material Icon Theme is the default layer", empty.iconThemeLayers);
        assertTrue(CoolVsCodeSettings.read("{\"a-file-icon-vscode.iconThemeLayers\": [{\"theme\": \"material-icon-theme\", \"files\": \"override\"}]}").iconThemeLayers);
    }

    @Test
    public void aSettingOfTheWrongTypeIsTheDefault() {
        // as Cool Theme Kit reads them (helpers/settingValues, test/unit/settingValues.test.ts)
        CoolIconsSettings.State user = CoolVsCodeSettings.read("""
                {
                    "a-file-icon-vscode.iconStyle": "glossy",
                    "a-file-icon-vscode.roleMarks": false,
                    "a-file-icon-vscode.opacity": 0.5,
                    "a-file-icon-vscode.filesAssociations": { "*.foo": "rust" },
                    "a-file-icon-vscode.activeIconPacks": ["vue"],
                    "a-file-icon-vscode.accentTargets": ["folders"],
                }""");
        CoolIconsSettings.State typed = CoolVsCodeSettings.read("""
                {
                    "a-file-icon-vscode.iconStyle": 3,
                    "a-file-icon-vscode.roleMarks": "no",
                    "a-file-icon-vscode.opacity": null,
                    "a-file-icon-vscode.filesAssociations": ["*.foo"],
                    "a-file-icon-vscode.activeIconPacks": 1,
                    "a-file-icon-vscode.accentTargets": "folders",
                }""", user);
        CoolIconsSettings.State defaults = new CoolIconsSettings.State();
        assertEquals("not the value of the user settings below", defaults.iconStyle, typed.iconStyle);
        assertTrue(typed.roleMarks);
        assertEquals(1, typed.opacity, 0);
        assertTrue("an object replaced by no object", typed.filesAssociations.isEmpty());
        assertEquals(defaults.activeIconPacks, typed.activeIconPacks);
        assertEquals(List.of(), typed.accentTargets);

        CoolIconsSettings.State outOfRange = CoolVsCodeSettings.read("""
                { "a-file-icon-vscode.opacity": -1, "a-file-icon-vscode.saturation": 2.5 }""");
        assertEquals("an opacity of -1 hid every icon", 0, outOfRange.opacity, 0);
        assertEquals(1, outOfRange.saturation, 0);
    }

    @Test
    public void notASettingsFile() {
        assertThrows(IllegalArgumentException.class, () -> CoolVsCodeSettings.read("[1, 2]"));
        assertThrows(IllegalArgumentException.class, () -> CoolVsCodeSettings.read("{ \"a\": "));
    }

    @Test
    public void theWorkspaceSettingsAreOverThoseOfTheUser() {
        CoolIconsSettings.State user = CoolVsCodeSettings.read("""
                {
                    "a-file-icon-vscode.iconStyle": "glossy",
                    "a-file-icon-vscode.filesAssociations": { "*.foo": "rust", "*.bar": "json" },
                    "a-file-icon-vscode.accentTargets": ["folders"],
                }""");
        String workspace = """
                {
                    // as the commands of Cool Theme Kit write them, in .vscode/settings.json
                    "a-file-icon-vscode.roleMarks": false,
                    "a-file-icon-vscode.filesAssociations": { "*.bar": "docker" },
                    "a-file-icon-vscode.activeIconPacks": ["vue"],
                }""";
        assertTrue(CoolVsCodeSettings.hasSettings(workspace));
        CoolIconsSettings.State project = CoolVsCodeSettings.read(workspace, user);
        assertEquals("a setting the workspace does not have", "glossy", project.iconStyle);
        assertFalse(project.roleMarks);
        assertEquals("objects merged key by key, as VS Code", Map.of("*.foo", "rust", "*.bar", "docker"), project.filesAssociations);
        assertEquals("lists replaced", List.of("vue"), project.activeIconPacks);
        assertEquals(List.of("folders"), project.accentTargets);
        assertEquals("the user settings stay as they are", Map.of("*.foo", "rust", "*.bar", "json"), user.filesAssociations);

        assertFalse(CoolVsCodeSettings.hasSettings("{ \"editor.fontSize\": 14 }"));
        assertEquals("no settings of Cool Theme Kit, no settings of the project", null,
                CoolVsCodeFollower.scopeOf("{ \"editor.fontSize\": 14 }", user, "D:/p"));
        assertEquals("not a settings.json either", null, CoolVsCodeFollower.scopeOf("{ \"a-file-icon-vscode.roleMarks\": ", user, "D:/p"));
    }

    @Test
    public void theIconsOfAProjectUseItsSettings() {
        CoolIconsSettings.State state = CoolVsCodeSettings.read("""
                {
                    "a-file-icon-vscode.iconStyle": "flat",
                    "a-file-icon-vscode.roleMarks": false,
                    "a-file-icon-vscode.filesAssociations": { "*.foo": "rust" },
                    "a-file-icon-vscode.activeIconPacks": [],
                }""");
        CoolIconsSettings.Scope scope = CoolIconsSettings.Scope.of(state);
        assertEquals("flat", CoolIconsSettings.inScope(scope, CoolIconsSettings::iconStyle));
        assertFalse(CoolIconsSettings.inScope(scope, CoolIconsSettings::roleMarks));
        assertEquals("files/rust", CoolIconsSettings.inScope(scope, () -> CoolIconResolver.fileIcon("x.foo", null,
                CoolIconsSettings.roleMarks(), CoolIconsSettings.associations())));
        assertEquals("no pack: the actions of a store have no icon of their own", null,
                CoolIconsSettings.inScope(scope, () -> CoolIcons.fileExtensionIcon("action.ts")));
        assertEquals("outside the project, the settings", CoolIconsSettings.GLASS, CoolIconsSettings.iconStyle());
        assertEquals("the default packs", "files/ngrx-actions", CoolIcons.fileExtensionIcon("action.ts"));
        assertEquals("no project, no settings of its own", null, CoolVsCodeFollower.workspace(null));
    }

    @Test
    public void withoutAFileNothingIsFollowed() {
        CoolIconsSettings.State state = new CoolIconsSettings.State();
        assertFalse(state.followVsCode);
        assertEquals("an empty path is the default profile", CoolVsCodeSettings.defaultPath(), CoolIconsSettings.vsCodeSettings(state));
        state.vsCodeSettingsPath = " D:\\profiles\\settings.json ";
        assertEquals(java.nio.file.Path.of("D:\\profiles\\settings.json"), CoolIconsSettings.vsCodeSettings(state));
        assertEquals("no application, nothing to follow", null, CoolIconsSettings.followedVsCodeSettings());
    }

    @Test
    public void classicFoldersKeepOnlyTheAssociationsOfTheUser() {
        CoolAssociations associations = new CoolAssociations(Map.of(), Map.of("candles", "charts"), Map.of());
        assertEquals("folders/charts", associations.folderIcon("candles", false, false));
        assertEquals(CoolIcons.defaultFolderIcon(false), associations.folderIcon("src", false, false));
        assertEquals(CoolIcons.defaultFolderIcon(true), associations.folderIcon("src", true, false));
        assertEquals("specific: the icon of the name", CoolIcons.folderIcon("src", false), associations.folderIcon("src", false, true));
    }
}
