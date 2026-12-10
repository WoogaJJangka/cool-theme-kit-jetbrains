import groovy.json.JsonSlurper
import java.text.Normalizer

plugins {
    id("java")
    id("org.jetbrains.intellij.platform") version "2.20.1"
}

group = "com.woogajjangka"
version = providers.gradleProperty("pluginVersion").get()

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

dependencies {
    intellijPlatform {
        val localIde = providers.gradleProperty("localIdePath").orNull
        if (localIde != null && file(localIde).isDirectory) {
            local(localIde)
        } else {
            pycharm(providers.gradleProperty("platformVersion"))
        }
    }
    testImplementation("junit:junit:4.13.2")
}

tasks.withType<JavaCompile>().configureEach {
    options.release = 21
    options.encoding = "UTF-8"
}

// ./gradlew runIde -PrunIdeProject=<folder> opens that folder in the sandbox IDE.
tasks.runIde {
    providers.gradleProperty("runIdeProject").orNull?.let { args(it) }
}

intellijPlatform {
    instrumentCode = false
    pluginConfiguration {
        ideaVersion {
            sinceBuild = providers.gradleProperty("sinceBuild")
            untilBuild = provider { null }
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// syncIcons: copies the Cool Icons of Cool Theme Kit (VS Code) into the plugin resources.
//
// The input is the file icon theme Cool Theme Kit generates (dist/a-file-icon-vscode-icon-theme.json and the SVGs next
// to it), so which icon a name gets is exactly what Cool Theme Kit gives it in VS Code (the PyCharm + Atom Material Icons
// choice, with the role marks, the common names and the exceptions of the fork).
//
// The output is committed (src/main/resources/coolicons). Run it again when Cool Theme Kit changes:
//   (in ../cool-theme-kit) bun run build && bun run export:jetbrains && VSCODE_PROFILE=<vscodeProfile> bun run export:jetbrains-icons
//   ./gradlew syncIcons
//
// The VS Code profile: the names Material Icon Theme fills depend on the languages the extensions of a VS Code window
// declare, and each profile has its own extensions and turns some off (Copilot Chat, which makes `.copilotmd` Markdown,
// is off in the profiles the projects of this computer open in). The export says which profile it read
// (vscode-profile.txt), and the task fails unless it is vscodeProfile of gradle.properties.
//
// The accent: out/jetbrains of Cool Theme Kit (bun run export:jetbrains) lists the icons the folder color changes
// (accentTargets: folders paints them with the accent) -> coolicons/folder-color.txt, and gives what VS Code draws for
// the accent -> the test fixtures src/test/resources/coolthemekit/ (CoolAccentTest, CoolFolderColorTest).
//
// Dark and light: the VS Code theme gives the dark icon by default and the light one in its "light" section. The light
// icon of a name is always <x>.svg and the dark one <x>.svg or <x>_dark.svg, the convention of the JetBrains IDEs, so a
// name refers to <x>.svg and the IDE picks <x>_dark.svg in a dark theme by itself. The task fails if that ever stops
// being true.
// ---------------------------------------------------------------------------------------------------------------------
abstract class SyncCoolIcons : DefaultTask() {
    @get:InputDirectory
    abstract val distDir: DirectoryProperty

    @get:InputDirectory
    abstract val exportDir: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @get:OutputDirectory
    abstract val fixturesDir: DirectoryProperty

    @get:InputDirectory
    abstract val iconsDir: DirectoryProperty

    /** The icon styles besides glass, each copied into <stylesDir>/coolicons-<style> */
    @get:Input
    abstract val iconStyles: ListProperty<String>

    @get:Internal
    abstract val stylesDir: DirectoryProperty

    /** The VS Code profile the icons follow: the one the export must have read (empty for the default profile) */
    @get:Input
    abstract val vscodeProfile: Property<String>

    @get:OutputDirectories
    val styleDirs get() = iconStyles.get().map { stylesDir.get().dir("coolicons-$it") }

    /** The text with LF line ends, as git keeps the icons (.gitattributes); VS Code writes them with CRLF on Windows. */
    private fun lf(text: String) = text.replace("\r\n", "\n")

    private fun copySvg(source: File, target: File) {
        target.parentFile.mkdirs()
        target.writeText(lf(source.readText(Charsets.UTF_8)), Charsets.UTF_8)
    }

    @TaskAction
    fun sync() {
        val dist = distDir.get().asFile
        val themeFile = dist.resolve("a-file-icon-vscode-icon-theme.json")
        check(themeFile.isFile) { "$themeFile not found: run `bun run build` and `bun run export:jetbrains-icons` in Cool Theme Kit first" }

        @Suppress("UNCHECKED_CAST")
        val theme = JsonSlurper().parse(themeFile, "UTF-8") as Map<String, Any?>

        @Suppress("UNCHECKED_CAST")
        fun section(map: Map<String, Any?>?, key: String) = (map?.get(key) as Map<String, String>?) ?: emptyMap()

        @Suppress("UNCHECKED_CAST")
        val definitions = theme["iconDefinitions"] as Map<String, Map<String, String>>

        @Suppress("UNCHECKED_CAST")
        val light = theme["light"] as Map<String, Any?>?

        // A theme that is not the default one (other settings) has the hash of its settings in its file names: <stem>~<n>.svg
        val hash = Regex("~-?\\d+$")

        // icon id -> <dir>/<stem>.svg of a theme (the default one unless given), without the hash of the settings
        fun pathOf(id: String, of: Map<String, Map<String, String>> = definitions): Pair<String, String> {
            val iconPath = of[id]?.get("iconPath") ?: error("no iconDefinition for $id")
            val parts = iconPath.split('/')
            return parts[parts.size - 2] to parts.last().removeSuffix(".svg").replace(hash, "")
        }

        // "<dir>/<stem>" -> the svg of a generated theme folder
        fun indexOf(folder: File): Map<String, File> {
            val files = mutableMapOf<String, File>()
            for (dir in listOf("files", "folders", "foldersOpen", "layers")) {
                folder.resolve(dir).listFiles()?.filter { it.name.endsWith(".svg") }?.forEach {
                    files.putIfAbsent("$dir/${it.name.removeSuffix(".svg").replace(hash, "")}", it)
                }
            }
            return files
        }

        // activeIconPacks: the themes with every pack and no pack have the icons of any choice of packs, besides dist
        val iconsExport = iconsDir.get().asFile
        val profileFile = iconsExport.resolve("vscode-profile.txt")
        val exportedProfile = if (profileFile.isFile) profileFile.readText().trim() else null
        check(exportedProfile == vscodeProfile.get().trim()) {
            "$iconsExport was exported for the VS Code profile ${exportedProfile?.ifEmpty { "(default)" } ?: "(unknown, an older export)"}, " +
                "not ${vscodeProfile.get().ifEmpty { "(default)" }}: run `VSCODE_PROFILE=${vscodeProfile.get()} bun run export:jetbrains-icons` in Cool Theme Kit"
        }
        val packsExport = iconsExport.resolve("packs")
        fun packThemes(style: String) = listOf("all-$style", "none-$style").map { packsExport.resolve(it) }
        check(packThemes("glass").all { it.resolve("a-file-icon-vscode-icon-theme.json").isFile }) {
            "$packsExport is incomplete: run `bun run export:jetbrains-icons` in Cool Theme Kit first"
        }
        // the icons of dist first, then those of the themes with every pack and no pack
        val sources = (packThemes("glass").reversed() + dist).map(::indexOf).reduce { found, first -> found + first }

        val out = outputDir.get().asFile
        out.deleteRecursively()
        val copied = mutableSetOf<String>()
        // "<dir>/<stem>" copied under another name -> the icon of the theme it is a copy of (see resolve)
        val copiedFrom = mutableMapOf<String, String>()
        fun copy(dir: String, stem: String, from: String = stem) {
            val key = "$dir/$stem"
            if (!copied.add(key)) return
            if (from != stem) copiedFrom[key] = "$dir/$from"
            val src = sources["$dir/$from"] ?: error("$dir/$from.svg not found in $dist nor $packsExport")
            copySvg(src, out.resolve("$dir/$stem.svg"))
        }

        // Resolves the icon of one key for both themes and returns "<dir>/<stem>" (the light/base name).
        fun resolve(darkId: String, lightId: String, of: Map<String, Map<String, String>> = definitions): String {
            val (darkDir, darkStem) = pathOf(darkId, of)
            val (lightDir, lightStem) = pathOf(lightId, of)
            check(darkDir == lightDir) { "$darkId and $lightId are in different folders" }
            copy(lightDir, lightStem)
            when {
                darkStem == lightStem -> Unit
                darkStem == "${lightStem}_dark" -> copy(darkDir, darkStem)
                // an icon of another theme (iconThemeLayers) names its light variant otherwise (<x>_light.svg for <x>.svg):
                // its dark icon is copied as <light>_dark, where the IDE looks for it
                darkDir == "layers" -> copy(darkDir, "${lightStem}_dark", from = darkStem)
                else -> error("dark icon $darkStem is neither $lightStem nor ${lightStem}_dark")
            }
            return "$lightDir/$lightStem"
        }

        fun norm(name: String) = Normalizer.normalize(name, Normalizer.Form.NFC).lowercase()

        val lines = sortedSetOf<String>()
        val withoutDark = mutableSetOf<String>() // "<dir>/<stem>" used with the same icon in both themes
        val withDark = mutableSetOf<String>()

        // The icon of one name, "<kind>\t<name>" -> "<dir>/<stem>", copying the icon
        fun refOf(darkId: String, lightId: String, of: Map<String, Map<String, String>> = definitions): String {
            val darkStem = pathOf(darkId, of).second
            val ref = resolve(darkId, lightId, of)
            if (darkStem == ref.substringAfter('/')) withoutDark += ref else withDark += ref
            return ref
        }

        fun add(kind: String, key: String, darkId: String, lightId: String) {
            lines += "$kind\t${norm(key)}\t${refOf(darkId, lightId)}"
        }

        // The names of a theme: "<kind>\t<name>" -> icon (the kinds of the names, and "default" for the default icons).
        // VS Code shows the "expanded" icon of a folder while it is open in the tree (CoolFolderIcon does the same).
        fun namesOf(json: Map<String, Any?>): Map<String, String> {
            @Suppress("UNCHECKED_CAST")
            val of = json["iconDefinitions"] as Map<String, Map<String, String>>

            @Suppress("UNCHECKED_CAST")
            val jsonLight = json["light"] as Map<String, Any?>?
            val names = sortedMapOf<String, String>()
            for (kind in listOf("fileNames", "fileExtensions", "languageIds", "folderNames", "folderNamesExpanded")) {
                val lightSection = section(jsonLight, kind)
                for ((key, id) in section(json, kind)) names["$kind\t${norm(key)}"] = refOf(id, lightSection[key] ?: id, of)
            }
            for (kind in listOf("file", "folder", "folderExpanded", "rootFolder", "rootFolderExpanded")) {
                val id = json[kind] as String
                names["default\t${norm(kind)}"] = refOf(id, jsonLight?.get(kind) as String? ?: id, of)
            }
            return names
        }

        val names = namesOf(theme)
        for ((name, ref) in names) lines += "$name\t$ref"

        // activeIconPacks: a name some pack changes gets its icon from the few packs it depends on (packs.json "names"):
        // "packIcon <kind> <name> <the packs of those that are on, comma separated> <icon, or - for none>" for every
        // choice of them, from the themes of those choices (packs.json "sets"). "packName <pack> <n>": every pack, in the
        // order of VS Code; "packDefault <pack> on": those VS Code enables by default. The fixtures of CoolIconPacksTest:
        // what other choices of packs change from the default ones in VS Code (the samples, every pack, no pack).
        fun changes(from: Map<String, String>, to: Map<String, String>) =
            (from.keys + to.keys).filter { from[it] != to[it] }.sorted().map { "$it\t${to[it] ?: "-"}" }

        @Suppress("UNCHECKED_CAST")
        fun readTheme(folder: File) = JsonSlurper().parse(folder.resolve("a-file-icon-vscode-icon-theme.json"), "UTF-8") as Map<String, Any?>

        @Suppress("UNCHECKED_CAST")
        val packsJson = JsonSlurper().parse(iconsExport.resolve("packs.json"), "UTF-8") as Map<String, Any?>

        @Suppress("UNCHECKED_CAST")
        val allPacks = packsJson["packs"] as List<String>

        @Suppress("UNCHECKED_CAST")
        val sets = packsJson["sets"] as List<Map<String, Any?>>
        val setNames = sets.associate { set ->
            @Suppress("UNCHECKED_CAST")
            (set["packs"] as List<String>).joinToString(",") to namesOf(readTheme(packsExport.resolve(set["folder"] as String)))
        }
        for ((index, pack) in allPacks.withIndex()) lines += "packName\t$pack\t$index"

        @Suppress("UNCHECKED_CAST")
        for (pack in packsJson["default"] as List<String>) lines += "packDefault\t$pack\ton"

        @Suppress("UNCHECKED_CAST")
        for ((name, packs) in packsJson["names"] as Map<String, List<String>>) {
            val choices = packs.fold(listOf(listOf<String>())) { found, pack -> found + found.map { it + pack } }
            for (choice in choices) {
                val key = allPacks.filter { it in choice }.joinToString(",")
                val choiceNames = setNames[key] ?: error("no theme of the packs [$key] in $packsExport: run `bun run export:jetbrains-icons` again")
                lines += "packIcon\t$name\t$key\t${choiceNames[name] ?: "-"}"
            }
        }
        // The language VS Code gives a file name (the languages the extensions of the VS Code profile declare), for a file
        // the IDE knows no language of: "languageFileName <name> <language id>", "languageExtension <extension> <id>".
        // Only the languages the theme has an icon for, with any choice of packs.
        val languagesFile = iconsExport.resolve("languages.json")
        check(languagesFile.isFile) { "$languagesFile not found: run `bun run export:jetbrains-icons` in Cool Theme Kit again" }

        @Suppress("UNCHECKED_CAST")
        val languageLookup = JsonSlurper().parse(languagesFile, "UTF-8") as Map<String, Map<String, String>>

        @Suppress("UNCHECKED_CAST")
        val iconLanguages = (names.keys + (packsJson["names"] as Map<String, Any?>).keys)
            .filter { it.startsWith("languageIds\t") }.map { it.substringAfter('\t') }.toSet()
        for ((kind, section) in listOf("languageFileName" to "fileNames", "languageExtension" to "extensions")) {
            for ((name, language) in languageLookup[section].orEmpty().toSortedMap()) {
                if (norm(language) in iconLanguages) lines += "$kind\t${norm(name)}\t${norm(language)}"
            }
        }

        val packFixtures = mutableListOf(
            "# Generated by `gradlew syncIcons` from Cool Theme Kit (bun run export:jetbrains-icons). Do not edit.",
            "# packs <n> <the packs, comma separated> | <n> <kind> <name> <icon, or - for none>: what changes from the default packs",
        )

        @Suppress("UNCHECKED_CAST")
        val samples = (packsJson["samples"] as List<Map<String, Any?>>).map { (it["packs"] as List<String>) to packsExport.resolve(it["folder"] as String) } +
            listOf(allPacks to packsExport.resolve("all-glass"), listOf<String>() to packsExport.resolve("none-glass"))
        for ((index, sample) in samples.withIndex()) {
            packFixtures += "packs\t$index\t${sample.first.joinToString(",")}"
            for (change in changes(names, namesOf(readTheme(sample.second)))) packFixtures += "$index\t$change"
        }

        // Every bundled icon by its VS Code name, for the associations of the user, which may give a name any of them:
        // files/<id> is the file icon <id>, folders/<x> and foldersOpen/<x> the folder icon <x> (folder-<x>, folder-<x>-open).
        // The icons of the packs too: VS Code gives any of them.
        for (json in listOf(theme, readTheme(packsExport.resolve("all-glass")))) {
            @Suppress("UNCHECKED_CAST")
            val of = json["iconDefinitions"] as Map<String, Map<String, String>>
            for (id in of.keys.sorted()) {
                if (id.endsWith("_dark")) continue
                val darkId = if ("${id}_dark" in of) "${id}_dark" else id
                val dir = pathOf(id, of).first
                val entry = when {
                    dir == "files" -> "fileIcon\t${norm(id)}"
                    dir == "folders" && id.startsWith("folder-") -> "folderIcon\t${norm(id.removePrefix("folder-"))}"
                    dir == "foldersOpen" && id.startsWith("folder-") && id.endsWith("-open") ->
                        "folderIconExpanded\t${norm(id.removePrefix("folder-").removeSuffix("-open"))}"
                    else -> null
                } ?: continue
                if (lines.none { it.startsWith("$entry\t") }) lines += "$entry\t${refOf(darkId, id, of)}"
            }
        }

        // The names with a role, and the icon of those that have one of their own (without the marks): a file association
        // of the user can change the icon under the mark of the others (CoolAssociations).
        val roleNamesFile = iconsExport.resolve("role-names.json")
        val noMarksFile = iconsExport.resolve("no-role-marks/a-file-icon-vscode-icon-theme.json")
        check(roleNamesFile.isFile && noMarksFile.isFile) {
            "$iconsExport is incomplete: run `bun run export:jetbrains-icons` in Cool Theme Kit first"
        }

        @Suppress("UNCHECKED_CAST")
        val roleNames = JsonSlurper().parse(roleNamesFile, "UTF-8") as List<Map<String, String>>

        @Suppress("UNCHECKED_CAST")
        val noMarks = JsonSlurper().parse(noMarksFile, "UTF-8") as Map<String, Any?>

        @Suppress("UNCHECKED_CAST")
        val noMarksLight = noMarks["light"] as Map<String, Any?>?
        for (roleName in roleNames) {
            val name = roleName.getValue("name")
            lines += "roleName\t${norm(name)}\t${roleName.getValue("role")}"
            val own = section(noMarks, "fileNames")[name] ?: continue
            add("roleOwn", name, own, section(noMarksLight, "fileNames")[name] ?: own)
        }

        // An icon used without a dark variant must not get one by accident (the IDE would pick it in a dark theme).
        val clash = withoutDark.intersect(withDark)
        check(clash.isEmpty()) { "icons used both with and without a dark variant: $clash" }

        out.resolve("mapping.tsv").writeText(
            "# Generated by `gradlew syncIcons` from Cool Theme Kit. Do not edit.\n" +
                "# kind\tname (NFC, lower case)\ticon (<dir>/<stem>, the IDE adds _dark in dark themes)\n" +
                lines.joinToString("\n", postfix = "\n"),
            Charsets.UTF_8,
        )
        logger.lifecycle("Cool Icons: ${lines.size} names, ${copied.size} SVG files -> $out")

        // The license of each other theme mixed in (iconThemeLayers), next to its icons
        val licenses = iconsDir.get().asFile.resolve("licenses").listFiles()?.filter { it.name.endsWith(".txt") }.orEmpty()
        check(licenses.isNotEmpty() || copied.none { it.startsWith("layers/") }) {
            "the icons of other themes have no license: run `bun run export:jetbrains-icons` again"
        }
        for (license in licenses) license.copyTo(out.resolve("layers/LICENSE-${license.name}"), overwrite = true)

        // The accent: the icons that take the folder color, and what VS Code draws (the fixtures of the tests)
        val export = exportDir.get().asFile
        val folderColorFile = export.resolve("folder-color.json")
        val accentFile = export.resolve("accent.json")
        check(folderColorFile.isFile && accentFile.isFile) {
            "$export is incomplete: run `bun run export:jetbrains` in Cool Theme Kit first"
        }

        @Suppress("UNCHECKED_CAST")
        val folderColor = JsonSlurper().parse(folderColorFile, "UTF-8") as Map<String, Any?>

        @Suppress("UNCHECKED_CAST")
        val icons = folderColor["icons"] as Map<String, Map<String, String>>
        val used = icons.filterKeys { it in copied }.toSortedMap()
        for ((icon, svgs) in used) {
            check(out.resolve("$icon.svg").readText(Charsets.UTF_8) == lf(svgs.getValue("default"))) {
                "$icon differs from out/jetbrains: run `bun run build` and `bun run export:jetbrains` again"
            }
            check("${icon}_dark" !in copied) { "$icon takes the folder color but has a dark variant" }
        }
        out.resolve("folder-color.txt").writeText(
            "# Generated by `gradlew syncIcons` from Cool Theme Kit. Do not edit.\n" +
                "# The icons the folder color changes (<dir>/<stem>), drawn here with ${folderColor["defaultColor"]}\n" +
                used.keys.joinToString("\n", postfix = "\n"),
            Charsets.UTF_8,
        )
        val fixtures = fixturesDir.get().asFile
        fixtures.deleteRecursively()
        fixtures.mkdirs()
        accentFile.copyTo(fixtures.resolve("accent.json"), overwrite = true)
        fixtures.resolve("packs.tsv").writeText(packFixtures.joinToString("\n", postfix = "\n"), Charsets.UTF_8)
        logger.lifecycle("Accent: ${used.size} icons take the folder color, fixtures -> $fixtures")

        // The other icon styles (iconStyles in gradle.properties: flat, glossy): the svg of that style of every icon copied
        // above, into coolicons-<style>/. Each theme points every name to the same icons, only drawn otherwise (checked
        // here); its files carry the hash of the settings (<stem>~<n>.svg). Then the icons of the style the folder color
        // changes, as for the glass ones (folder-color.txt, and the fixtures of CoolFolderColorTest).
        fun stemOf(definitions: Map<String, Map<String, String>>, id: String?): String? =
            id?.let { definitions[it]?.get("iconPath")?.split('/')?.takeLast(2)?.joinToString("/")?.removeSuffix(".svg")?.replace(hash, "") }

        val styleFixtures = mutableMapOf<String, Any>()
        val stylesOut = stylesDir.get().asFile
        for (style in iconStyles.get()) {
            val styleExport = iconsExport.resolve(style)
            val styleTheme = styleExport.resolve("a-file-icon-vscode-icon-theme.json")
            check(styleTheme.isFile) {
                "$styleTheme not found: run `bun run export:jetbrains-icons` in a Cool Theme Kit that has iconStyle $style"
            }

            @Suppress("UNCHECKED_CAST")
            val styleJson = JsonSlurper().parse(styleTheme, "UTF-8") as Map<String, Any?>

            @Suppress("UNCHECKED_CAST")
            val styleDefinitions = styleJson["iconDefinitions"] as Map<String, Map<String, String>>

            @Suppress("UNCHECKED_CAST")
            val styleLight = styleJson["light"] as Map<String, Any?>?
            for (kind in listOf("fileNames", "fileExtensions", "languageIds", "folderNames", "folderNamesExpanded")) {
                for ((sections, styleSections) in listOf(theme to styleJson, light to styleLight)) {
                    val styleSection = section(styleSections, kind)
                    for ((key, id) in section(sections, kind)) {
                        check(stemOf(definitions, id) == stemOf(styleDefinitions, styleSection[key])) {
                            "$kind $key is not the same icon in the $style theme: run `bun run export:jetbrains-icons` again"
                        }
                    }
                }
            }
            // the icons of the style, then those of its themes with every pack and no pack (activeIconPacks)
            val styleFiles = (packThemes(style).reversed() + styleExport).map(::indexOf).reduce { found, first -> found + first }
            val styleOut = stylesOut.resolve("coolicons-$style")
            styleOut.deleteRecursively()
            for (key in copied.sorted()) {
                val src = styleFiles[copiedFrom[key] ?: key] ?: error("no $style icon for $key: run `bun run export:jetbrains-icons` again")
                copySvg(src, styleOut.resolve("$key.svg"))
            }

            @Suppress("UNCHECKED_CAST")
            val styleColored = (folderColor[style] as Map<String, Map<String, String>>?)
                ?: error("$folderColorFile has no $style icons: run `bun run export:jetbrains` again")
            val usedStyle = styleColored.filterKeys { it in copied }.toSortedMap()
            for ((icon, svgs) in usedStyle) {
                check(styleOut.resolve("$icon.svg").readText(Charsets.UTF_8) == lf(svgs.getValue("default"))) {
                    "$style $icon differs from out/jetbrains: run `bun run export:jetbrains` and `bun run export:jetbrains-icons` again"
                }
            }
            styleOut.resolve("folder-color.txt").writeText(
                "# Generated by `gradlew syncIcons` from Cool Theme Kit. Do not edit.\n" +
                    "# The $style icons the folder color changes (<dir>/<stem>), drawn here with ${folderColor["defaultColor"]}\n" +
                    usedStyle.keys.joinToString("\n", postfix = "\n"),
                Charsets.UTF_8,
            )
            styleFixtures[style] = usedStyle
            logger.lifecycle("Icon style $style: ${copied.size} SVG files, ${usedStyle.size} take the folder color -> $styleOut")
        }
        val json = groovy.json.JsonOutput.toJson(folderColor + mapOf("icons" to used) + styleFixtures)
        fixtures.resolve("folder-color.json").writeText(groovy.json.JsonOutput.prettyPrint(json) + "\n", Charsets.UTF_8)

        // The associations: sample settings and the icons VS Code gives with them (CoolAssociationsParityTest)
        @Suppress("UNCHECKED_CAST")
        val associations = JsonSlurper().parse(iconsExport.resolve("associations.json"), "UTF-8") as Map<String, Any?>

        @Suppress("UNCHECKED_CAST")
        val settings = associations["settings"] as Map<String, Map<String, String>>
        val rows = mutableListOf(
            "# Generated by `gradlew syncIcons` from Cool Theme Kit (bun run export:jetbrains-icons). Do not edit.",
            "# setting <files|folders|languages> <key> <value> | file <name> <language> <icon> | folder <name> <closed> <open>",
        )
        for ((kind, key) in listOf("files" to "filesAssociations", "folders" to "foldersAssociations", "languages" to "languagesAssociations")) {
            for ((name, value) in settings.getValue(key)) rows += "setting\t$kind\t$name\t$value"
        }
        fun refOf(icon: Map<String, String>): String {
            val lightRef = icon.getValue("light")
            val darkRef = icon.getValue("dark")
            check(darkRef == lightRef || darkRef == "${lightRef}_dark") { "dark icon $darkRef is neither $lightRef nor ${lightRef}_dark" }
            return lightRef
        }

        @Suppress("UNCHECKED_CAST")
        for (file in associations["files"] as List<Map<String, String>>) {
            rows += "file\t${file.getValue("name")}\t${file["language"] ?: ""}\t${refOf(file)}"
        }

        @Suppress("UNCHECKED_CAST")
        for (folder in associations["folders"] as List<Map<String, Any>>) {
            rows += "folder\t${folder["name"]}\t${refOf(folder["closed"] as Map<String, String>)}\t${refOf(folder["open"] as Map<String, String>)}"
        }
        fixtures.resolve("associations.tsv").writeText(rows.joinToString("\n", postfix = "\n"), Charsets.UTF_8)

        // The filters: sample icons as VS Code draws them with folderColor, monochrome, opacity and saturation (CoolIconFiltersTest)
        val filtersFile = iconsExport.resolve("filters.json")
        check(filtersFile.isFile) { "$filtersFile not found: run `bun run export:jetbrains-icons` in Cool Theme Kit again" }
        filtersFile.copyTo(fixtures.resolve("filters.json"), overwrite = true)
    }
}

tasks.register<SyncCoolIcons>("syncIcons") {
    group = "cool theme kit"
    description = "Copies the Cool Icons generated by Cool Theme Kit (VS Code) into src/main/resources/coolicons."
    distDir = layout.projectDirectory.dir(providers.gradleProperty("coolThemeKitDir").map { "$it/out/jetbrains-icons/glass" })
    outputDir = layout.projectDirectory.dir("src/main/resources/coolicons")
    exportDir = layout.projectDirectory.dir(providers.gradleProperty("coolThemeKitDir").map { "$it/out/jetbrains" })
    fixturesDir = layout.projectDirectory.dir("src/test/resources/coolthemekit")
    iconsDir = layout.projectDirectory.dir(providers.gradleProperty("coolThemeKitDir").map { "$it/out/jetbrains-icons" })
    iconStyles = providers.gradleProperty("iconStyles").map { it.split(',').map(String::trim).filter(String::isNotEmpty) }
    stylesDir = layout.projectDirectory.dir("src/main/resources")
    vscodeProfile = providers.gradleProperty("vscodeProfile").orElse("")
}

// syncIcons writes into the sources: `./gradlew syncIcons test` copies the resources once they are written
tasks.processResources { mustRunAfter("syncIcons") }
tasks.processTestResources { mustRunAfter("syncIcons") }
