package com.biblestudy;

import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;

import javax.imageio.ImageIO;
import javax.swing.JOptionPane;
import java.awt.AWTException;
import java.awt.Desktop;
import java.awt.Image;
import java.awt.MenuItem;
import java.awt.PopupMenu;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;

/**
 * Runs the app as a double-click desktop program (the Windows "Jot & Tittle" app built by
 * {@code build-desktop.ps1}): no console window; an icon in the notification area (by the clock) with
 * Open and Quit; the browser opens on the home page once the app is ready. Data lives in
 * {@code %LOCALAPPDATA%\Jot & Tittle}, and the log in its {@code logs} folder. (Until 2026-12-11 the app was
 * called "Bible Study"; {@code build-desktop.ps1} moves the old data folder over.)
 *
 * <p>Only one copy runs at a time. Double-clicking the program while it is starting or running just opens the
 * browser (once it is ready); a lock file in the data folder makes sure a second copy never starts.
 */
final class DesktopMode {

    static final String NAME = "Jot & Tittle";
    private static final int PORT = 8080;
    private static final String URL = "http://localhost:" + PORT + "/";

    /** Held for as long as this copy runs, so a second copy knows to wait instead of starting. */
    private static FileLock instanceLock;
    private static Path errorLog;

    private DesktopMode() {
    }

    /** True when started from the packaged program (its launcher sets this property) or with --desktop. */
    static boolean isDesktop(String[] args) {
        if (System.getProperty("jpackage.app-path") != null) {
            return true;
        }
        for (String a : args) {
            if (a.equals("--desktop")) {
                return true;
            }
        }
        return false;
    }

    static void run(String[] args) {
        Path home = homeFolder();
        Path log = home.resolve("logs").resolve("jot-and-tittle.log");
        errorLog = home.resolve("logs").resolve("startup-errors.log");
        try {
            Files.createDirectories(home.resolve("data"));
            Files.createDirectories(log.getParent());
        } catch (IOException e) {
            fail("Couldn't create the data folder " + home + ":\n" + e.getMessage(), null, e);
        }
        System.setProperty("bible.home", home.toString());
        System.setProperty("logging.file.name", log.toString());
        System.setProperty("spring.thymeleaf.cache", "true");
        System.setProperty("spring.main.banner-mode", "off");
        System.setProperty("server.port", String.valueOf(PORT));

        if (!lockSingleInstance(home)) {
            // Another copy is starting or running: wait until it answers, then just open the browser.
            if (waitUntilRunning(180)) {
                openBrowser();
                System.exit(0);
            }
            fail(NAME + " is already starting but hasn't opened yet. Please wait a moment and try again.\n\n"
                    + "If this keeps happening, restart the computer.", null, null);
        }
        if (alreadyRunning()) {
            openBrowser(); // e.g. the app is also running from PowerShell
            System.exit(0);
        }

        Tray tray = Tray.create();
        boolean firstStart = !Files.exists(home.resolve("data").resolve("bible.db"));
        tray.status(NAME + " is starting...");
        tray.message(firstStart
                ? "Setting up the Bible database. The first start takes a minute or two."
                : "Starting... your browser will open in a few seconds.");

        ConfigurableApplicationContext context;
        try {
            SpringApplication app = new SpringApplication(BibleStudyAppApplication.class);
            app.setHeadless(false); // the tray icon needs a desktop
            context = app.run(args);
        } catch (Throwable e) {
            String reason = rootMessage(e);
            if (reason.contains("Port " + PORT) || reason.contains("Address already in use")) {
                reason = "Another program is using port " + PORT + ". If the app is running from PowerShell "
                        + "(.\\mvnw.cmd spring-boot:run), stop it with Ctrl+C and try again.";
            }
            fail(NAME + " couldn't start.\n\n" + reason + "\n\nDetails are in " + errorLog, tray, e);
            return;
        }

        tray.ready(() -> {
            tray.remove();
            System.exit(SpringApplication.exit(context));
        });
        openBrowser();
    }

    /** %LOCALAPPDATA%\Jot & Tittle (or ~/.jot-and-tittle elsewhere). */
    private static Path homeFolder() {
        String local = System.getenv("LOCALAPPDATA");
        return local != null && !local.isBlank()
                ? Path.of(local, NAME)
                : Path.of(System.getProperty("user.home"), ".jot-and-tittle");
    }

    /** Takes the single-instance lock (a lock on a file in the data folder). False if another copy holds it. */
    private static boolean lockSingleInstance(Path home) {
        try {
            FileChannel channel = FileChannel.open(home.resolve("app.lock"),
                    StandardOpenOption.CREATE, StandardOpenOption.WRITE);
            instanceLock = channel.tryLock();
            return instanceLock != null; // released by Windows when this copy exits, even if it crashes
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    private static boolean waitUntilRunning(int seconds) {
        for (int i = 0; i < seconds; i++) {
            if (alreadyRunning()) {
                return true;
            }
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return false;
    }

    /** Is this app already answering on the port? (Checks the page title, so another program doesn't count.) */
    private static boolean alreadyRunning() {
        try {
            HttpURLConnection c = (HttpURLConnection) URI.create(URL).toURL().openConnection();
            c.setConnectTimeout(1000);
            c.setReadTimeout(3000);
            try (InputStream in = c.getInputStream()) {
                String page = new String(in.readNBytes(4000), StandardCharsets.UTF_8);
                return page.contains("Jot &amp; Tittle");
            } finally {
                c.disconnect();
            }
        } catch (IOException e) {
            return false;
        }
    }

    static void openBrowser() {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI.create(URL));
                return;
            }
        } catch (IOException | RuntimeException e) {
            // fall through to the Windows command
        }
        try {
            new ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", URL).start();
        } catch (IOException e) {
            // nothing else to try; the address is in the tray tooltip
        }
    }

    private static void fail(String message, Tray tray, Throwable error) {
        if (tray != null) {
            tray.remove();
        }
        writeErrorLog(message, error);
        try {
            JOptionPane.showMessageDialog(null, message, NAME, JOptionPane.ERROR_MESSAGE);
        } catch (RuntimeException ignored) {
            System.err.println(message);
        }
        System.exit(1);
    }

    /** Saves the error to logs\startup-errors.log (even if the normal log never started). */
    private static void writeErrorLog(String message, Throwable error) {
        if (errorLog == null) {
            return;
        }
        StringWriter text = new StringWriter();
        PrintWriter out = new PrintWriter(text);
        out.println("==== " + LocalDateTime.now());
        out.println(message);
        if (error != null) {
            error.printStackTrace(out);
        }
        out.flush();
        try {
            Files.writeString(errorLog, text.toString(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {
            // nowhere left to report it
        }
    }

    private static String rootMessage(Throwable e) {
        Throwable t = e;
        while (t.getCause() != null && t.getCause() != t) {
            t = t.getCause();
        }
        return t.getMessage() == null ? t.toString() : t.getMessage();
    }

    /** The notification-area icon. Does nothing on a system without one. */
    private static final class Tray {
        private final TrayIcon icon;

        private Tray(TrayIcon icon) {
            this.icon = icon;
        }

        static Tray create() {
            if (!SystemTray.isSupported()) {
                return new Tray(null);
            }
            try (InputStream in = DesktopMode.class.getResourceAsStream("/desktop/icon.png")) {
                Image image = ImageIO.read(in);
                TrayIcon icon = new TrayIcon(image, NAME);
                icon.setImageAutoSize(true);
                SystemTray.getSystemTray().add(icon);
                return new Tray(icon);
            } catch (IOException | AWTException | RuntimeException e) {
                return new Tray(null);
            }
        }

        void status(String text) {
            if (icon != null) {
                icon.setToolTip(text);
            }
        }

        void message(String text) {
            if (icon != null) {
                icon.displayMessage(NAME, text, TrayIcon.MessageType.INFO);
            }
        }

        /** Running: tooltip, menu with Open and Quit, double-click to open. */
        void ready(Runnable quit) {
            if (icon == null) {
                return;
            }
            PopupMenu menu = new PopupMenu();
            MenuItem open = new MenuItem("Open " + NAME);
            open.addActionListener(e -> openBrowser());
            MenuItem exit = new MenuItem("Quit " + NAME);
            exit.addActionListener(e -> new Thread(quit, "quit").start());
            menu.add(open);
            menu.addSeparator();
            menu.add(exit);
            icon.setPopupMenu(menu);
            icon.addActionListener(e -> openBrowser()); // double-click
            icon.setToolTip(NAME + " is running (" + URL + ")");
        }

        void remove() {
            if (icon != null) {
                SystemTray.getSystemTray().remove(icon);
            }
        }
    }
}
