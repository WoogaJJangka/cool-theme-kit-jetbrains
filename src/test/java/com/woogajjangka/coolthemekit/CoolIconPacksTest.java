package com.woogajjangka.coolthemekit;

import org.junit.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * {@code activeIconPacks}: with any choice of packs, the names get the icon VS Code gives them ({@code packs.tsv}: what
 * the themes Cool Theme Kit generates with other choices change from the default packs).
 */
public class CoolIconPacksTest {
    private record Sample(List<String> packs, Map<String, String> changes) {
    }

    private static List<Sample> samples() throws IOException {
        Map<String, Sample> samples = new LinkedHashMap<>();
        try (InputStream in = CoolIconPacksTest.class.getResourceAsStream("/coolthemekit/packs.tsv")) {
            assertNotNull("packs.tsv is missing: run `gradlew syncIcons`", in);
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] parts = line.split("\t", -1);
                if (parts[0].equals("packs")) {
                    samples.put(parts[1], new Sample(parts[2].isEmpty() ? List.of() : List.of(parts[2].split(",")), new LinkedHashMap<>()));
                } else {
                    samples.get(parts[0]).changes().put(parts[1] + "\t" + parts[2], "-".equals(parts[3]) ? null : parts[3]);
                }
            }
        }
        return List.copyOf(samples.values());
    }

    /** The names whose icon is not the one VS Code gives with the packs of the sample */
    private static List<String> wrong(Sample sample) {
        List<String> wrong = new ArrayList<>();
        for (Map.Entry<String, String> change : sample.changes().entrySet()) {
            String[] key = change.getKey().split("\t", 2);
            String icon = CoolIcons.mapped(key[0], key[1], sample.packs());
            if (!Objects.equals(icon, change.getValue())) wrong.add(change.getKey() + ": " + icon + " instead of " + change.getValue());
        }
        // a name VS Code does not change keeps its icon of the default packs
        for (String key : CoolIcons.packChanges(sample.packs()).keySet()) {
            if (sample.changes().containsKey(key)) continue;
            String[] parts = key.split("\t", 2);
            String icon = CoolIcons.mapped(parts[0], parts[1], sample.packs());
            String before = CoolIcons.mapped(parts[0], parts[1], CoolIcons.defaultIconPacks());
            if (!Objects.equals(icon, before)) wrong.add(key + ": " + icon + " instead of " + before + " (not changed in VS Code)");
        }
        return wrong.stream().sorted().limit(30).toList();
    }

    @Test
    public void everyChoiceOfPacksGivesWhatVsCodeGives() throws IOException {
        List<Sample> samples = samples();
        assertTrue("the samples, every pack and no pack", samples.size() >= 3);
        for (Sample sample : samples) assertEquals("packs " + sample.packs(), List.of(), wrong(sample));
        assertTrue("every pack changes names", samples.stream().anyMatch(s -> s.packs().size() == 16 && !s.changes().isEmpty()));
        assertTrue("no pack changes names", samples.stream().anyMatch(s -> s.packs().isEmpty() && !s.changes().isEmpty()));
    }

    @Test
    public void theDefaultPacksAreThoseOfVsCode() {
        assertEquals(List.of("angular2", "nest", "next", "ngrx", "pycharm", "rails", "recoil", "redux", "tests"), CoolIcons.defaultIconPacks());
        assertEquals(16, CoolIcons.iconPacks().size());
        assertEquals("the settings without an application", CoolIcons.defaultIconPacks(), CoolIconsSettings.activeIconPacks());
        assertFalse("some names depend on the packs", CoolIcons.packChanges(List.of()).isEmpty());
    }

    @Test
    public void namesThatTwoPacksGiveAnIcon() {
        // redux and ngrx both give the actions of a store an icon: either is enough, without both the name has none
        List<String> ngrxAlone = List.of("ngrx");
        List<String> reduxAlone = List.of("redux");
        String name = "action.ts";
        assertEquals("files/redux-action", CoolIcons.mapped("fileExtensions", name, reduxAlone));
        assertEquals(null, CoolIcons.mapped("fileExtensions", name, List.of()));
        assertNotNull(CoolIcons.mapped("fileExtensions", name, ngrxAlone));
    }

    @Test
    public void thePackNamesOfVsCodeSettings() {
        assertEquals(List.of("vue", "pycharm"), CoolVsCodeSettings.read("{\"a-file-icon-vscode.activeIconPacks\": [\"vue\", \"pycharm\"]}").activeIconPacks);
        assertEquals("\"none\" is no pack", List.of(), CoolIconsSettings.knownPacks(
                CoolVsCodeSettings.read("{\"a-file-icon-vscode.activeIconPacks\": [\"none\"]}").activeIconPacks));
        assertEquals("in the order of VS Code", List.of("pycharm", "vue"), CoolIconsSettings.knownPacks(List.of("vue", "pycharm", "nope")));
        assertEquals("missing: the default", CoolIcons.defaultIconPacks(), CoolVsCodeSettings.read("{}").activeIconPacks);
        assertEquals("not a list: the default", CoolIcons.defaultIconPacks(),
                CoolVsCodeSettings.read("{\"a-file-icon-vscode.activeIconPacks\": \"vue\"}").activeIconPacks);
    }
}
