package com.biblestudy;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.nio.file.Files;
import java.nio.file.Path;

@SpringBootApplication
public class BibleStudyAppApplication {

	public static void main(String[] args) {
		useShortSocketFolderOnWindows();
		if (DesktopMode.isDesktop(args)) {
			DesktopMode.run(args); // the double-click Windows app: tray icon, opens the browser
			return;
		}
		SpringApplication.run(BibleStudyAppApplication.class, args);
	}

	/**
	 * Workaround for a bug in older Java 17 builds on Windows: the web server fails with
	 * "Unable to establish loopback connection" when the user's temp folder path is long or contains
	 * a space or a short "~1" name (e.g. C:\Users\ANDREW~1\...). Pointing Java's internal socket
	 * files at C:\Windows\Temp avoids it. Updating Java 17 to the latest patch also fixes it.
	 */
	private static void useShortSocketFolderOnWindows() {
		if (!System.getProperty("os.name", "").startsWith("Windows")
				|| System.getProperty("jdk.net.unixdomain.tmpdir") != null) {
			return;
		}
		String windir = System.getenv().getOrDefault("SystemRoot", "C:\\Windows");
		Path temp = Path.of(windir, "Temp");
		// (No isWritable check: it reports false for C:\Windows\Temp even though users may create files there.)
		if (Files.isDirectory(temp)) {
			System.setProperty("jdk.net.unixdomain.tmpdir", temp.toString());
		}
	}

}
