package com.woogajjangka.coolthemekit;

import com.intellij.notification.Notification;
import com.intellij.notification.NotificationType;
import com.intellij.notification.Notifications;
import com.intellij.openapi.application.ApplicationActivationListener;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.application.ModalityState;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.project.ProjectManager;
import com.intellij.openapi.startup.ProjectActivity;
import com.intellij.openapi.wm.IdeFrame;
import com.intellij.util.concurrency.AppExecutorUtil;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Follows the VS Code {@code settings.json} of the settings ({@code followVsCode}): its Cool Theme Kit settings become
 * those of the plugin whenever it changes, so changing them in VS Code changes PyCharm too, as one setting for both.
 *
 * <p>The file is read when a project opens, when the IDE comes to the front again, and when its time or size changes
 * (looked at every {@link #CHECK_SECONDS} seconds: the file is outside every project, and the file watcher of the IDE
 * does not report it). A file whose text did not change is not applied again; one that cannot be read leaves the
 * settings as they are.
 *
 * <p>As in VS Code, the workspace settings of a project ({@code .vscode/settings.json} in its folder, where the commands
 * of Cool Theme Kit write most icon settings) are put over the followed ones for the icons of that project
 * ({@link #workspace}). They are looked at in the same way. The accent stays that of the followed file: the IDE has one
 * theme for every project (Cool Theme Kit writes it to the user settings too).
 */
public final class CoolVsCodeFollower implements ApplicationActivationListener {
    private static final Logger LOG = Logger.getInstance(CoolVsCodeFollower.class);
    static final int CHECK_SECONDS = 2;
    private static final AtomicBoolean CHECKING = new AtomicBoolean();
    /** The path, time and size last seen: an unchanged file is not read again */
    private static volatile @Nullable String lastSeen;
    /** The path and text last read, applied or not: the same text again does nothing */
    private static volatile @Nullable String lastRead;
    /** The workspace settings of the open projects, by their folder (replaced as a whole) */
    private static volatile Map<String, Workspace> workspaces = Map.of();

    /** The time and size of the .vscode/settings.json of a project folder, its text (null for none), and its scope */
    private record Workspace(@NotNull String seen, @Nullable String text, @Nullable CoolIconsSettings.Scope scope) {
    }

    /** One read at a time, in the order asked for (made on the first read: the unit tests have no pools) */
    private static final class Reader {
        static final ExecutorService EXECUTOR = AppExecutorUtil.createBoundedApplicationPoolExecutor("Cool Theme Kit VS Code settings", 1);
    }

    @Override
    public void applicationActivated(@NotNull IdeFrame ideFrame) {
        sync();
    }

    /** Reads the followed file and applies it if it changed; nothing when the settings follow no file. */
    static void sync() {
        if (CoolIconsSettings.followedVsCodeSettings() == null) return;
        Reader.EXECUTOR.execute(() -> read(true));
    }

    /** Forgets the files last read: the next {@link #sync} applies them even if they did not change. */
    static void forget() {
        lastSeen = null;
        lastRead = null;
        workspaces = Map.of();
    }

    /**
     * The icon settings of a project whose folder has VS Code workspace settings of Cool Theme Kit, while the settings
     * follow a file; null for the settings themselves.
     */
    static @Nullable CoolIconsSettings.Scope workspace(@Nullable Project project) {
        Map<String, Workspace> found = workspaces;
        if (project == null || found.isEmpty() || project.isDisposed() || CoolIconsSettings.followedVsCodeSettings() == null) return null;
        String folder = project.getBasePath();
        Workspace workspace = folder == null ? null : found.get(folder);
        return workspace == null ? null : workspace.scope();
    }

    /** The time and size of a file, to see whether it changed */
    private static @NotNull String seenOf(@NotNull Path path) {
        try {
            BasicFileAttributes attributes = Files.readAttributes(path, BasicFileAttributes.class);
            return path + "\n" + attributes.lastModifiedTime().toMillis() + "\n" + attributes.size();
        } catch (IOException e) {
            return path + "\nmissing";
        }
    }

    /** Reads the workspace settings of the open projects that changed; their icons change after. */
    private static void readWorkspaces() {
        Map<String, Workspace> before = workspaces;
        Map<String, Workspace> found = new HashMap<>();
        boolean changed = false;
        for (Project project : ProjectManager.getInstance().getOpenProjects()) {
            String folder = project.isDisposed() ? null : project.getBasePath();
            if (folder == null) continue;
            Path path = Path.of(folder, ".vscode", "settings.json");
            String seen = seenOf(path);
            Workspace known = before.get(folder);
            if (known != null && known.seen().equals(seen)) {
                found.put(folder, known);
                continue;
            }
            String text = null;
            try {
                if (Files.isRegularFile(path)) text = Files.readString(path);
            } catch (IOException e) {
                LOG.info("Cool Theme Kit: cannot read " + path + ": " + e);
            }
            // the scope it had until the new one is made: the next look does not read it again
            found.put(folder, new Workspace(seen, text, known == null ? null : known.scope()));
            changed |= known != null || text != null;
        }
        changed |= !found.keySet().containsAll(before.keySet());
        workspaces = Map.copyOf(found);
        if (changed) ApplicationManager.getApplication().invokeLater(() -> rescope(workspaces), ModalityState.nonModal());
    }

    /** The scopes of the workspace settings over the settings as they are now; the icons drawn again. */
    private static void rescope(@NotNull Map<String, Workspace> found) {
        if (CoolIconsSettings.followedVsCodeSettings() == null) return;
        CoolIconsSettings.State settings = CoolIconsSettings.getInstance().getState();
        Map<String, Workspace> scoped = new HashMap<>();
        for (Map.Entry<String, Workspace> entry : found.entrySet()) {
            Workspace workspace = entry.getValue();
            scoped.put(entry.getKey(), new Workspace(workspace.seen(), workspace.text(), scopeOf(workspace.text(), settings, entry.getKey())));
        }
        workspaces = Map.copyOf(scoped);
        LOG.info("Cool Theme Kit: workspace settings in " + scoped.values().stream().filter(w -> w.scope() != null).count() + " projects");
        CoolIconsSettings.refreshIcons();
    }

    /** The settings of a project: its workspace settings over the given ones; null when it has none of Cool Theme Kit. */
    static @Nullable CoolIconsSettings.Scope scopeOf(@Nullable String text, @NotNull CoolIconsSettings.State settings, @NotNull String folder) {
        if (text == null) return null;
        try {
            return CoolVsCodeSettings.hasSettings(text) ? CoolIconsSettings.Scope.of(CoolVsCodeSettings.read(text, settings)) : null;
        } catch (IllegalArgumentException e) {
            LOG.info("Cool Theme Kit: " + folder + "/.vscode/settings.json is no settings.json: " + e.getMessage());
            return null;
        }
    }

    /** Looks at the time and size of the followed file from now on, while the IDE runs (once). */
    private static void startChecking() {
        if (!CHECKING.compareAndSet(false, true)) return;
        AppExecutorUtil.getAppScheduledExecutorService().scheduleWithFixedDelay(() -> {
            if (CoolIconsSettings.followedVsCodeSettings() != null) Reader.EXECUTOR.execute(() -> read(false));
            else if (!workspaces.isEmpty()) workspaces = Map.of();
        }, CHECK_SECONDS, CHECK_SECONDS, TimeUnit.SECONDS);
    }

    /** Reads the followed file, then the workspace settings of the projects. */
    private static void read(boolean always) {
        readFollowed(always);
        if (CoolIconsSettings.followedVsCodeSettings() != null) readWorkspaces();
    }

    /** @param always read the text even when the time and size of the file did not change */
    private static void readFollowed(boolean always) {
        Path path = CoolIconsSettings.followedVsCodeSettings();
        if (path == null) return;
        String seen = seenOf(path);
        if (!always && seen.equals(lastSeen)) return;
        lastSeen = seen;
        String text;
        try {
            text = Files.readString(path);
        } catch (IOException e) {
            // no VS Code, or a file being written: the settings stay as they are, the next change is read again
            LOG.info("Cool Theme Kit: cannot read " + path + ": " + e);
            return;
        }
        String key = path + "\n" + text;
        if (key.equals(lastRead)) return;
        lastRead = key;
        CoolIconsSettings.State read;
        try {
            read = CoolVsCodeSettings.read(text);
        } catch (IllegalArgumentException e) {
            LOG.info("Cool Theme Kit: " + path + " is no settings.json: " + e.getMessage());
            Notifications.Bus.notify(new Notification("Cool Theme Kit", CoolThemeKitBundle.message("notification.vscode.error.title"),
                    CoolThemeKitBundle.message("notification.vscode.error.content", path, e.getMessage()), NotificationType.WARNING));
            return;
        }
        // after a modal dialog (the settings) closes: the page shows what it was opened with
        ApplicationManager.getApplication().invokeLater(() -> {
            if (!path.equals(CoolIconsSettings.followedVsCodeSettings())) return;
            LOG.info("Cool Theme Kit: applied the settings of " + path);
            if (CoolIconsSettings.getInstance().applyVsCode(read)) CoolIconsConfigurable.offerRestart();
            // the workspace settings are over the followed ones
            if (!workspaces.isEmpty()) rescope(workspaces);
        }, ModalityState.nonModal());
    }

    /** Reads the file when a project opens (the IDE starting with it), and looks at it from then on. */
    public static final class Startup implements ProjectActivity {
        @Override
        public @Nullable Object execute(@NotNull Project project, @NotNull Continuation<? super Unit> continuation) {
            startChecking();
            sync();
            return Unit.INSTANCE;
        }
    }
}
