package com.fatura;

import com.fatura.server.MonetraHttpServer;
import com.fatura.storage.CsvRepository;
import com.fatura.ui.MainFrame;
import com.fatura.ui.Theme;
import com.fatura.ui.components.AppIconFactory;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;

public class Main {
    private static final int DEFAULT_PORT = 8765;

    public static void main(String[] args) {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");
        System.setProperty("sun.java2d.uiScale.enabled", "true");

        boolean swingMode = hasArg(args, "--swing");
        boolean noBrowser = hasArg(args, "--no-browser");

        if (swingMode) {
            launchLegacySwing();
            return;
        }

        launchHybridWebDesktop(noBrowser);
    }

    private static boolean hasArg(String[] args, String flag) {
        if (args == null) return false;
        for (String a : args) {
            if (flag.equalsIgnoreCase(a)) return true;
        }
        return false;
    }

    private static void launchLegacySwing() {
        Theme.applyGlobalTheme();
        SwingUtilities.invokeLater(() -> {
            try {
                MainFrame frame = new MainFrame();
                frame.setVisible(true);
            } catch (Exception e) {
                e.printStackTrace();
                com.fatura.ui.dialog.ModernMessageDialog.show(
                        null,
                        "Başlatma Hatası",
                        "Uygulama başlatılırken bir hata oluştu:\n" + e.getMessage(),
                        com.fatura.ui.dialog.ModernMessageDialog.Type.ERROR
                );
            }
        });
    }

    private static void launchHybridWebDesktop(boolean noBrowser) {
        String existingUrl = "http://127.0.0.1:" + DEFAULT_PORT;
        if (isServerHealthy(existingUrl)) {
            if (!noBrowser) {
                openAppWindow(existingUrl);
            }
            return;
        }

        try {
            String customDir = System.getProperty("monetra.dataDir");
            CsvRepository repo = (customDir != null && !customDir.trim().isEmpty())
                    ? new CsvRepository(new File(customDir.trim()))
                    : new CsvRepository();
            try {
                repo.getExchangeRateService().refreshAsync(null);
            } catch (Exception ignored) {}

            MonetraHttpServer server = startServerWithFallback(repo);
            final String appUrl = "http://127.0.0.1:" + server.getPort();
            final java.util.concurrent.atomic.AtomicBoolean shutdownRan = new java.util.concurrent.atomic.AtomicBoolean(false);

            Runnable gracefulShutdown = () -> {
                if (!shutdownRan.compareAndSet(false, true)) return;
                try {
                    repo.flushAndBackupOnShutdown();
                } catch (Exception ignored) {}
                try {
                    server.stop();
                } catch (Exception ignored) {}
            };

            Runtime.getRuntime().addShutdownHook(new Thread(gracefulShutdown, "monetra-shutdown"));
            server.enableHeartbeatWatchdog(10_000L, gracefulShutdown);

            installSystemTray(server, appUrl, gracefulShutdown);

            if (!noBrowser) {
                openAppWindow(appUrl);
            }
        } catch (Exception e) {
            e.printStackTrace();
            Theme.applyGlobalTheme();
            JOptionPane.showMessageDialog(
                    null,
                    "Monetra yerel sunucusu başlatılamadı:\n" + e.getMessage(),
                    "Monetra Başlatma Hatası",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private static MonetraHttpServer startServerWithFallback(CsvRepository repo) throws Exception {
        Exception lastEx = null;
        for (int port = DEFAULT_PORT; port <= DEFAULT_PORT + 10; port++) {
            try {
                MonetraHttpServer server = new MonetraHttpServer(repo, port);
                server.start();
                return server;
            } catch (Exception ex) {
                lastEx = ex;
            }
        }
        throw lastEx != null ? lastEx : new IllegalStateException("Uygun port bulunamadı.");
    }

    private static boolean isServerHealthy(String baseUrl) {
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(baseUrl + "/api/health").openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(450);
            conn.setReadTimeout(450);
            int code = conn.getResponseCode();
            conn.disconnect();
            return code == 200;
        } catch (Exception ignored) {
            return false;
        }
    }

    private static void installSystemTray(final MonetraHttpServer server, final String appUrl, final Runnable gracefulShutdown) {
        if (!SystemTray.isSupported()) {
            return;
        }
        try {
            final SystemTray tray = SystemTray.getSystemTray();
            Image trayImg;
            try {
                trayImg = AppIconFactory.createAppIcon(16);
            } catch (Throwable t) {
                trayImg = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
            }

            PopupMenu menu = new PopupMenu();
            MenuItem openItem = new MenuItem("Monetra'yı Aç");
            openItem.addActionListener(e -> openAppWindow(appUrl));

            MenuItem exitItem = new MenuItem("Monetra Sunucusunu Kapat");
            exitItem.addActionListener(e -> {
                gracefulShutdown.run();
                System.exit(0);
            });

            menu.add(openItem);
            menu.addSeparator();
            menu.add(exitItem);

            final TrayIcon icon = new TrayIcon(trayImg, "Monetra • Yerel Finans Motoru", menu);
            icon.setImageAutoSize(true);
            icon.addActionListener(e -> openAppWindow(appUrl));
            tray.add(icon);
        } catch (Throwable ignored) {
        }
    }

    public static void openAppWindow(String url) {
        try {
            String browserExe = findAppModeBrowser();
            if (browserExe != null) {
                new ProcessBuilder(
                        browserExe,
                        "--app=" + url,
                        "--window-size=1400,880"
                ).start();
                return;
            }
        } catch (Exception ignored) {
        }

        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(new URI(url));
            }
        } catch (Exception ignored) {
        }
    }

    private static String findAppModeBrowser() {
        String pf = System.getenv("ProgramFiles");
        String pf86 = System.getenv("ProgramFiles(x86)");
        String localApp = System.getenv("LOCALAPPDATA");

        String[] candidates = {
                pf86 != null ? pf86 + "\\Microsoft\\Edge\\Application\\msedge.exe" : null,
                pf != null ? pf + "\\Microsoft\\Edge\\Application\\msedge.exe" : null,
                localApp != null ? localApp + "\\Microsoft\\Edge\\Application\\msedge.exe" : null,
                pf != null ? pf + "\\Google\\Chrome\\Application\\chrome.exe" : null,
                pf86 != null ? pf86 + "\\Google\\Chrome\\Application\\chrome.exe" : null,
                localApp != null ? localApp + "\\Google\\Chrome\\Application\\chrome.exe" : null
        };
        for (String p : candidates) {
            if (p != null && new File(p).isFile()) {
                return p;
            }
        }
        return null;
    }
}
