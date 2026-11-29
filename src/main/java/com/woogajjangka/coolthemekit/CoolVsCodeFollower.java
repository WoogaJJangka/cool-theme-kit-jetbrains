package com.woogajjangka.coolthemekit;

import com.intellij.notification.Notification;
import com.intellij.notification.NotificationType;
import com.intellij.notification.Notifications;
import com.intellij.openapi.application.ApplicationActivationListener;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.application.ModalityState;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.project.Project;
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
 */
public final class CoolVsCodeFollower implements ApplicationActivationListener {
    private static final Logger LOG = Logger.getInstance(CoolVsCodeFollower.class);
    static final int CHECK_SECONDS = 2;
    private static final AtomicBoolean CHECKING = new AtomicBoolean();
    /** The path, time and size last seen: an unchanged file is not read again */
    private static volatile @Nullable String lastSeen;
    /** The path and text last read, applied or not: the same text again does nothing */
    private static volatile @Nullable String lastRead;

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

    /** Forgets the file last read: the next {@link #sync} applies it even if it did not change. */
    static void forget() {
        lastSeen = null;
        lastRead = null;
    }

    /** Looks at the time and size of the followed file from now on, while the IDE runs (once). */
    private static void startChecking() {
        if (!CHECKING.compareAndSet(false, true)) return;
        AppExecutorUtil.getAppScheduledExecutorService().scheduleWithFixedDelay(() -> {
            if (CoolIconsSettings.followedVsCodeSettings() != null) Reader.EXECUTOR.execute(() -> read(false));
        }, CHECK_SECONDS, CHECK_SECONDS, TimeUnit.SECONDS);
    }

    /** @param always read the text even when the time and size of the file did not change */
    private static void read(boolean always) {
        Path path = CoolIconsSettings.followedVsCodeSettings();
        if (path == null) return;
        String seen;
        try {
            BasicFileAttributes attributes = Files.readAttributes(path, BasicFileAttributes.class);
            seen = path + "\n" + attributes.lastModifiedTime().toMillis() + "\n" + attributes.size();
        } catch (IOException e) {
            seen = path + "\nmissing";
        }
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
