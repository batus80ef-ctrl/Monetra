package com.fatura.ui;

import com.fatura.analytics.SmartAnalyzer;
import com.fatura.analytics.TelemetryRegistry;
import com.fatura.model.Bill;
import com.fatura.model.SmartBillParser;
import com.fatura.storage.AppConfig;
import com.fatura.storage.CsvRepository;
import com.fatura.storage.DemoDataFactory;
import com.fatura.storage.ReceiptTextExtractor;
import com.fatura.storage.VaultCrypto;
import com.fatura.ui.components.AppIconFactory;
import com.fatura.ui.components.CustomWindowChrome;
import com.fatura.ui.components.FileDropOverlay;
import com.fatura.ui.components.ToastManager;
import com.fatura.ui.components.VisualKit;
import com.fatura.ui.dialog.BankImportDialog;
import com.fatura.ui.dialog.BillDialog;
import com.fatura.ui.dialog.DebtLedgerDialog;
import com.fatura.ui.dialog.DimmingGlassPane;
import com.fatura.ui.dialog.PinLockOverlay;
import com.fatura.ui.dialog.SettingsDialog;
import com.fatura.ui.dialog.SpotlightDialog;
import com.fatura.ui.dialog.WelcomeDialog;

import javax.swing.*;
import java.awt.*;
import java.awt.datatransfer.DataFlavor;
import java.awt.dnd.*;
import java.awt.event.*;
import java.io.File;
import java.util.List;
import java.util.Locale;

public class MainFrame extends JFrame {
    private final CsvRepository realRepository;
    private CsvRepository repository;
    private SmartAnalyzer analyzer;

    private CustomWindowChrome windowChrome;
    private SidebarPanel sidebarPanel;
    private JPanel mainContentPanel;
    private CardLayout cardLayout;

    private DashboardPanel dashboardPanel;
    private BillTablePanel billTablePanel;
    private SmartInsightsPanel smartInsightsPanel;
    private BudgetPanel budgetPanel;
    private AutomationStudioPanel automationPanel;
    private com.fatura.ui.components.AlgorithmTelemetryDrawer telemetryDrawer;
    private JLabel lblTelemetryStatus;
    private JPanel telemetryBar;
    private boolean demoModeActive = false;
    private boolean telemetryDrawerVisible = false;
    private File demoTempDir = null;
    private TrayIcon activeTrayIcon;
    private MiniHudFrame miniHudFrame;
    private PinLockOverlay pinLockOverlay;
    private FileDropOverlay fileDropOverlay;
    private boolean startupDialogsChecked = false;
    private long lastActivityMillis = System.currentTimeMillis();
    private javax.swing.Timer inactivityTimer;
    private javax.swing.Timer trayReminderTimer;
    private boolean trayMinimizeTipShown = false;
    private String lastTrayAlertSignature = "";
    public static final long INACTIVITY_LOCK_TIMEOUT_MS = 5L * 60L * 1000L;

    public MainFrame() {
        super("Monetra v5.0 Apex — Kişisel Finans İstihbarat & Algoritmik Komuta Merkezi");

        this.realRepository = new CsvRepository();
        this.repository = this.realRepository;
        this.analyzer = new SmartAnalyzer(repository);
        ThemeManager.getInstance().setModeFromString(this.repository.getConfig().getThemeMode());
        Theme.applyGlobalTheme();

        // Warm up AES-256 PBKDF2 baseline latency metric cleanly without altering disk files
        VaultCrypto.deriveKey("0000", "bW9uZXRyYV90ZWxlbWV0cnk=");

        initWindow();
        initUI();
        initGlobalShortcuts();
        initFileDropTarget();
        initInactivityAutoLock();
        installEdgeResizer();

        this.realRepository.addListener(this::onDataChanged);
    }

    private void initWindow() {
        setUndecorated(true);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        Rectangle maxBounds = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        Rectangle saved = repository.getConfig().getSavedWindowBounds();
        int targetW = (saved != null) ? Math.min(saved.width, maxBounds.width) : Math.min(1366, maxBounds.width);
        int targetH = (saved != null) ? Math.min(saved.height, maxBounds.height) : Math.min(768, maxBounds.height);
        setSize(targetW, targetH);
        setMinimumSize(new Dimension(1080, 680));
        if (saved != null) {
            int sx = Math.max(maxBounds.x, Math.min(saved.x, maxBounds.x + maxBounds.width - targetW));
            int sy = Math.max(maxBounds.y, Math.min(saved.y, maxBounds.y + maxBounds.height - targetH));
            setLocation(sx, sy);
        } else {
            setLocation(
                    maxBounds.x + (maxBounds.width - targetW) / 2,
                    maxBounds.y + (maxBounds.height - targetH) / 2
            );
        }

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                persistWindowBounds();
            }
        });

        getContentPane().setBackground(Theme.BG_DARK);
        setIconImages(AppIconFactory.createWindowIcons());
        setGlassPane(new DimmingGlassPane());
    }

    private void initUI() {
        JPanel rootFrameWrapper = new JPanel(new BorderLayout());
        rootFrameWrapper.setBackground(Theme.BG_DARK);
        rootFrameWrapper.setBorder(BorderFactory.createLineBorder(Theme.CARD_BORDER, 1));

        // 38px macOS Custom Window Chrome
        windowChrome = new CustomWindowChrome(
                this,
                "Monetra v5.0 Apex — Kişisel Finans İstihbarat & Algoritmik Komuta Merkezi",
                this::openSpotlight
        );
        windowChrome.setOnPrivacyToggled(this::togglePrivacyMode);
        windowChrome.setOnThemeToggled(this::toggleThemeMode);
        windowChrome.setOnHudToggled(this::toggleMiniHud);
        windowChrome.setOnDemoToggled(this::toggleDemoMode);
        windowChrome.setDemoActive(demoModeActive);
        windowChrome.setOnBellClicked(() -> navigateToView(SidebarPanel.VIEW_INSIGHTS));
        rootFrameWrapper.add(windowChrome, BorderLayout.NORTH);

        // Body: Sidebar + Main Content
        JPanel bodyPanel = new JPanel(new BorderLayout());
        bodyPanel.setOpaque(false);

        sidebarPanel = new SidebarPanel(this::navigateToView);
        sidebarPanel.setOnOpenSettings(this::openSettings);
        bodyPanel.add(sidebarPanel, BorderLayout.WEST);

        cardLayout = new CardLayout();
        mainContentPanel = new JPanel(cardLayout) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                VisualKit.paintAmbientBackground(g2, getWidth(), getHeight());
                g2.dispose();
            }
        };
        mainContentPanel.setOpaque(true);
        mainContentPanel.setBackground(Theme.BG_DARK);

        dashboardPanel = new DashboardPanel(analyzer, repository, this);
        dashboardPanel.setOnNavigateToInsights(() -> navigateToView(SidebarPanel.VIEW_INSIGHTS));
        billTablePanel = new BillTablePanel(repository, this);
        smartInsightsPanel = new SmartInsightsPanel(analyzer);
        budgetPanel = new BudgetPanel(analyzer, repository, this);
        budgetPanel.setOnNavigateToInsights(() -> navigateToView(SidebarPanel.VIEW_INSIGHTS));
        automationPanel = new AutomationStudioPanel(repository, analyzer, this);

        mainContentPanel.add(dashboardPanel, SidebarPanel.VIEW_DASHBOARD);
        mainContentPanel.add(billTablePanel, SidebarPanel.VIEW_TABLE);
        mainContentPanel.add(smartInsightsPanel, SidebarPanel.VIEW_INSIGHTS);
        mainContentPanel.add(budgetPanel, SidebarPanel.VIEW_BUDGET);
        mainContentPanel.add(automationPanel, SidebarPanel.VIEW_AUTOMATION);

        bodyPanel.add(mainContentPanel, BorderLayout.CENTER);

        // Bottom Live Engine Telemetry Strip (Monte Carlo + Z-Score + AES-256 PBKDF2 latencies)
        telemetryBar = new JPanel(new BorderLayout(10, 0));
        telemetryBar.setOpaque(true);
        telemetryBar.setBackground(Theme.TITLEBAR_BG);
        telemetryBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.CARD_BORDER),
                BorderFactory.createEmptyBorder(4, 14, 4, 14)
        ));
        JLabel lblMotorTag = new JLabel("MOTOR TELEMETRİSİ");
        lblMotorTag.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 10));
        lblMotorTag.setForeground(demoModeActive ? Theme.ACCENT_PURPLE : Theme.PRIMARY_BLUE);

        lblTelemetryStatus = new JLabel(TelemetryRegistry.formatCompactBanner(demoModeActive));
        lblTelemetryStatus.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 11));
        lblTelemetryStatus.setForeground(demoModeActive ? Theme.ACCENT_GREEN : Theme.TEXT_MUTED);
        lblTelemetryStatus.setHorizontalAlignment(SwingConstants.RIGHT);

        telemetryBar.add(lblMotorTag, BorderLayout.WEST);
        telemetryBar.add(lblTelemetryStatus, BorderLayout.CENTER);
        telemetryBar.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        telemetryBar.setToolTipText("Canlı Algoritma Telemetri Çekmecesini aç/kapat (F11)");
        telemetryBar.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                toggleTelemetryDrawerOnly();
            }
        });

        telemetryDrawer = new com.fatura.ui.components.AlgorithmTelemetryDrawer(() -> telemetryDrawerVisible = false);
        telemetryDrawer.setVisible(telemetryDrawerVisible);

        JPanel southStack = new JPanel(new BorderLayout(0, 6));
        southStack.setOpaque(false);
        southStack.add(telemetryDrawer, BorderLayout.CENTER);
        southStack.add(telemetryBar, BorderLayout.SOUTH);
        bodyPanel.add(southStack, BorderLayout.SOUTH);

        rootFrameWrapper.add(bodyPanel, BorderLayout.CENTER);

        setContentPane(rootFrameWrapper);
        cardLayout.show(mainContentPanel, SidebarPanel.VIEW_DASHBOARD);
        refreshAlertBadge();
        updateTelemetryStrip();
    }

    private void initGlobalShortcuts() {
        JRootPane root = getRootPane();
        InputMap im = root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = root.getActionMap();

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_K, InputEvent.CTRL_DOWN_MASK), "openSpotlight");
        am.put("openSpotlight", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                openSpotlight();
            }
        });

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_Z, InputEvent.CTRL_DOWN_MASK), "undoBillAction");
        am.put("undoBillAction", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                triggerUndo();
            }
        });

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_H, InputEvent.CTRL_DOWN_MASK), "togglePrivacyMode");
        am.put("togglePrivacyMode", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                togglePrivacyMode();
            }
        });

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_I, InputEvent.CTRL_DOWN_MASK), "openBankImport");
        am.put("openBankImport", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                openBankImportWizard();
            }
        });

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_L, InputEvent.CTRL_DOWN_MASK), "toggleThemeMode");
        am.put("toggleThemeMode", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                toggleThemeMode();
            }
        });

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_M, InputEvent.CTRL_DOWN_MASK), "toggleMiniHud");
        am.put("toggleMiniHud", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                toggleMiniHud();
            }
        });

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F11, 0), "toggleDemoMode");
        am.put("toggleDemoMode", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                toggleDemoMode();
            }
        });

        // Single-key power shortcuts (strictly guarded when focus is NOT in a text input or modal)
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(e -> {
            if (e.getID() != KeyEvent.KEY_PRESSED) return false;
            if (!MainFrame.this.isVisible() || !MainFrame.this.isActive() || pinLockOverlay != null) return false;
            if (e.getModifiersEx() != 0) return false;

            Component focus = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
            if (focus instanceof javax.swing.text.JTextComponent || focus instanceof JComboBox<?> || focus instanceof JSpinner) {
                return false;
            }
            if (focus != null && SwingUtilities.getWindowAncestor(focus) != MainFrame.this) {
                return false;
            }

            switch (e.getKeyCode()) {
                case KeyEvent.VK_N:
                    billTablePanel.openNewBillDialog();
                    return true;
                case KeyEvent.VK_T:
                    toggleThemeMode();
                    return true;
                case KeyEvent.VK_D:
                    navigateToView(SidebarPanel.VIEW_DASHBOARD);
                    if (dashboardPanel != null) dashboardPanel.setDiffMode(!dashboardPanel.isDiffMode());
                    return true;
                case KeyEvent.VK_1:
                    navigateToView(SidebarPanel.VIEW_DASHBOARD);
                    return true;
                case KeyEvent.VK_2:
                    navigateToView(SidebarPanel.VIEW_TABLE);
                    return true;
                case KeyEvent.VK_3:
                    navigateToView(SidebarPanel.VIEW_INSIGHTS);
                    return true;
                case KeyEvent.VK_4:
                    navigateToView(SidebarPanel.VIEW_BUDGET);
                    return true;
                case KeyEvent.VK_5:
                    navigateToView(SidebarPanel.VIEW_AUTOMATION);
                    return true;
                default:
                    return false;
            }
        });
    }

    public void toggleTelemetryDrawerOnly() {
        telemetryDrawerVisible = !telemetryDrawerVisible;
        if (telemetryDrawer != null) {
            telemetryDrawer.refresh();
            telemetryDrawer.setVisible(telemetryDrawerVisible);
            telemetryDrawer.revalidate();
        }
        validate();
        repaint();
    }

    public boolean isTelemetryDrawerVisible() {
        return telemetryDrawerVisible;
    }

    public void toggleDemoMode() {
        String active = (sidebarPanel != null) ? sidebarPanel.getActiveView() : SidebarPanel.VIEW_DASHBOARD;
        if (!demoModeActive) {
            try {
                demoTempDir = java.nio.file.Files.createTempDirectory("monetra_demo_v4_").toFile();
                CsvRepository demoRepo = DemoDataFactory.createIsolated12MonthDemoRepo(demoTempDir);
                demoRepo.addListener(this::onDataChanged);
                this.repository = demoRepo;
                this.analyzer = new SmartAnalyzer(this.repository);
                this.demoModeActive = true;
                this.telemetryDrawerVisible = true;
            } catch (Exception ex) {
                ToastManager.show(this, "Demo Başlatılamadı", ex.getMessage(), ToastManager.ToastType.ERROR);
                return;
            }
        } else {
            this.demoModeActive = false;
            this.telemetryDrawerVisible = false;
            this.repository = this.realRepository;
            this.analyzer = new SmartAnalyzer(this.repository);
            DemoDataFactory.deleteTempDirQuietly(demoTempDir);
            demoTempDir = null;
        }
        initUI();
        if (fileDropOverlay != null) {
            getLayeredPane().remove(fileDropOverlay);
            fileDropOverlay = new FileDropOverlay();
            fileDropOverlay.setVisible(false);
            getLayeredPane().add(fileDropOverlay, JLayeredPane.DRAG_LAYER);
        }
        navigateToView(active);
        Theme.recursivelyRepaint(this);
        if (miniHudFrame != null) {
            boolean wasVisible = miniHudFrame.isVisible();
            Point prevLoc = miniHudFrame.getLocation();
            miniHudFrame.dispose();
            miniHudFrame = new MiniHudFrame(repository, analyzer, this::restoreFromTray);
            miniHudFrame.setLocation(prevLoc);
            if (wasVisible) miniHudFrame.setVisible(true);
        }
        validate();
        repaint();
        ToastManager.show(this,
                demoModeActive ? "F11 Sunum / Demo Modu Aktif" : "Gerçek Kullanıcı Verilerine Dönüldü",
                demoModeActive
                        ? "12 aylık izole demo veri seti yüklendi; gerçek dosyalarınız güvende."
                        : "Gerçek CSV verilerinizle çalışmaya devam ediyorsunuz.",
                demoModeActive ? ToastManager.ToastType.INFO : ToastManager.ToastType.SUCCESS);
    }

    public boolean isDemoModeActive() {
        return demoModeActive;
    }

    public void updateTelemetryStrip() {
        if (lblTelemetryStatus != null) {
            lblTelemetryStatus.setText(TelemetryRegistry.formatCompactBanner(demoModeActive));
            lblTelemetryStatus.setForeground(demoModeActive ? Theme.ACCENT_GREEN : Theme.TEXT_MUTED);
        }
        if (telemetryDrawer != null && telemetryDrawerVisible) {
            telemetryDrawer.refresh();
        }
    }

    public void toggleMiniHud() {
        if (miniHudFrame == null) {
            miniHudFrame = new MiniHudFrame(repository, analyzer, this::restoreFromTray);
        }
        boolean show = !miniHudFrame.isVisible();
        if (show) {
            miniHudFrame.refresh();
            miniHudFrame.setVisible(true);
            miniHudFrame.toFront();
        } else {
            miniHudFrame.setVisible(false);
        }
    }

    public MiniHudFrame getMiniHudFrame() {
        return miniHudFrame;
    }

    public void toggleThemeMode() {
        Theme.Mode next = Theme.isLightMode() ? Theme.Mode.DARK : Theme.Mode.LIGHT;
        setThemeAndRebuild(next);
        ToastManager.show(this,
                next == Theme.Mode.LIGHT ? "Açık Tema Etkin (Light Mode)" : "Koyu Tema Etkin (Dark Mode)",
                "Tüm paneller ve grafikler yeni temaya uyarlandı (Ctrl+L).",
                ToastManager.ToastType.INFO);
    }

    public void setThemeAndRebuild(Theme.Mode mode) {
        String active = (sidebarPanel != null) ? sidebarPanel.getActiveView() : SidebarPanel.VIEW_DASHBOARD;
        ThemeManager.getInstance().setMode(mode);
        Theme.applyGlobalTheme();
        repository.getConfig().setThemeMode(mode.name());
        getContentPane().setBackground(Theme.BG_DARK);
        initUI();
        if (fileDropOverlay != null) {
            getLayeredPane().remove(fileDropOverlay);
            fileDropOverlay = new FileDropOverlay();
            fileDropOverlay.setVisible(false);
            getLayeredPane().add(fileDropOverlay, JLayeredPane.DRAG_LAYER);
        }
        navigateToView(active);
        Theme.recursivelyRepaint(this);
        if (miniHudFrame != null) {
            boolean wasVisible = miniHudFrame.isVisible();
            Point prevLoc = miniHudFrame.getLocation();
            miniHudFrame.dispose();
            miniHudFrame = new MiniHudFrame(repository, analyzer, this::restoreFromTray);
            miniHudFrame.setLocation(prevLoc);
            if (wasVisible) {
                miniHudFrame.setVisible(true);
            }
        }
        validate();
        repaint();
    }

    public void togglePrivacyMode() {
        boolean masked = Theme.togglePrivacyMode();
        if (windowChrome != null) {
            windowChrome.refreshPrivacyState();
        }
        refreshAllPanels();
        if (miniHudFrame != null) {
            miniHudFrame.refresh();
        }
        ToastManager.show(this,
                masked ? "Gizlilik Modu Açık (Ctrl+H)" : "Gizlilik Modu Kapalı",
                masked ? "Tüm finansal tutarlar omuz arkası koruması için maskelendi." : "Finansal tutarlar yeniden görünür yapıldı.",
                masked ? ToastManager.ToastType.INFO : ToastManager.ToastType.SUCCESS);
    }

    public void openBankImportWizard() {
        BankImportDialog dlg = new BankImportDialog(this, repository);
        dlg.showModal();
    }

    private void initFileDropTarget() {
        fileDropOverlay = new FileDropOverlay();
        fileDropOverlay.setVisible(false);
        getLayeredPane().add(fileDropOverlay, JLayeredPane.DRAG_LAYER);

        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                if (fileDropOverlay != null) {
                    fileDropOverlay.setBounds(0, 38, getWidth(), Math.max(200, getHeight() - 38));
                }
            }
        });

        new DropTarget(this, DnDConstants.ACTION_COPY, new DropTargetAdapter() {
            @Override
            public void dragEnter(DropTargetDragEvent dtde) {
                if (hasSupportedReceiptFlavor(dtde)) {
                    dtde.acceptDrag(DnDConstants.ACTION_COPY);
                    showDropOverlay(true);
                } else {
                    dtde.rejectDrag();
                }
            }

            @Override
            public void dragExit(DropTargetEvent dte) {
                showDropOverlay(false);
            }

            @Override
            public void drop(DropTargetDropEvent dtde) {
                showDropOverlay(false);
                try {
                    if (!dtde.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                        dtde.rejectDrop();
                        return;
                    }
                    dtde.acceptDrop(DnDConstants.ACTION_COPY);
                    @SuppressWarnings("unchecked")
                    List<File> files = (List<File>) dtde.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
                    dtde.dropComplete(true);

                    if (files != null) {
                        for (File f : files) {
                            if (isSupportedReceiptFile(f)) {
                                processDroppedReceiptFile(f);
                                break;
                            }
                        }
                    }
                } catch (Exception ex) {
                    dtde.dropComplete(false);
                    ToastManager.show(MainFrame.this, "Dosya Okunamadı", ex.getMessage(), ToastManager.ToastType.ERROR);
                }
            }
        }, true);
    }

    private boolean hasSupportedReceiptFlavor(DropTargetDragEvent dtde) {
        return dtde.isDataFlavorSupported(DataFlavor.javaFileListFlavor);
    }

    private boolean isSupportedReceiptFile(File f) {
        if (f == null || !f.isFile()) return false;
        String lower = f.getName().toLowerCase(Locale.ROOT);
        return lower.endsWith(".pdf") || lower.endsWith(".xml") || lower.endsWith(".html") || lower.endsWith(".htm")
                || lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg")
                || lower.endsWith(".csv") || lower.endsWith(".tsv") || lower.endsWith(".txt");
    }

    private void showDropOverlay(boolean show) {
        if (fileDropOverlay == null) return;
        fileDropOverlay.setBounds(0, 38, getWidth(), Math.max(200, getHeight() - 38));
        fileDropOverlay.setVisible(show);
        fileDropOverlay.repaint();
    }

    private void processDroppedReceiptFile(File droppedFile) {
        String lower = droppedFile.getName().toLowerCase(Locale.ROOT);
        if (lower.endsWith(".csv") || lower.endsWith(".tsv") || lower.endsWith(".txt")) {
            BankImportDialog dlg = new BankImportDialog(this, repository, droppedFile);
            dlg.showModal();
            return;
        }
        ToastManager.show(this, "Belge Taranıyor",
                droppedFile.getName() + " analiz ediliyor...",
                ToastManager.ToastType.INFO);

        new SwingWorker<SmartBillParser.ParseResult, Void>() {
            private String savedReceiptPath = "";

            @Override
            protected SmartBillParser.ParseResult doInBackground() {
                try {
                    savedReceiptPath = repository.copyReceiptFile(droppedFile, "DROP_" + System.currentTimeMillis());
                } catch (Exception ignored) {}
                String extractedText = ReceiptTextExtractor.extractText(droppedFile);
                if (extractedText != null && !extractedText.trim().isEmpty()) {
                    return SmartBillParser.parse(extractedText);
                }
                return null;
            }

            @Override
            protected void done() {
                SmartBillParser.ParseResult parsed = null;
                try {
                    parsed = get();
                } catch (Exception ignored) {}
                BillDialog dlg = new BillDialog(MainFrame.this, null, repository);
                dlg.prefillFromExtractedDocument(parsed, savedReceiptPath);
                dlg.showModal();
                if (dlg.isConfirmed() && dlg.getResultBill() != null) {
                    BillDialog.persistBillAndSplit(repository, dlg);
                    ToastManager.show(MainFrame.this, "Fatura & Dekont Kaydedildi",
                            "'" + dlg.getResultBill().getTitle() + "' kaydedildi.",
                            ToastManager.ToastType.SUCCESS);
                }
            }
        }.execute();
    }

    public void triggerUndo() {
        String undoneDesc = repository.undoLastBillAction();
        if (undoneDesc != null) {
            ToastManager.show(this, "İşlem Geri Alındı", undoneDesc, ToastManager.ToastType.INFO);
        } else {
            ToastManager.show(this, "Geri Alınacak İşlem Yok", "Geçmiş fatura değişikliği bulunamadı.", ToastManager.ToastType.WARNING);
        }
    }

    @Override
    public void setVisible(boolean b) {
        if (b && !Boolean.getBoolean("monetra.testMode") && !startupDialogsChecked) {
            startupDialogsChecked = true;
            AppConfig cfg = repository.getConfig();
            if (cfg.hasPin()) {
                showPinLock(() -> {
                    repository.reloadAllData();
                    notifyUpcomingBillsTrayAlert(false);
                    checkOnboardingAfterUnlock();
                });
            } else {
                SwingUtilities.invokeLater(this::checkOnboardingAfterUnlock);
            }
            // Background FX rate refresh
            repository.getExchangeRateService().refreshAsync(() -> {
                repository.recalculateForeignCurrencyBills();
                if (dashboardPanel != null) dashboardPanel.refresh();
            });
        }
        super.setVisible(b);
        if (b && !Boolean.getBoolean("monetra.testMode") && activeTrayIcon == null) {
            installStartupTrayAlert();
        }
    }

    private void checkOnboardingAfterUnlock() {
        AppConfig cfg = repository.getConfig();
        if (!cfg.isOnboardingDone()) {
            WelcomeDialog welcome = new WelcomeDialog(this, repository);
            welcome.showModal();
        }
    }

    private void showPinLock(Runnable onUnlocked) {
        if (pinLockOverlay != null) return;
        pinLockOverlay = new PinLockOverlay(repository.getConfig(), () -> {
            pinLockOverlay = null;
            if (onUnlocked != null) onUnlocked.run();
        });
        pinLockOverlay.setBounds(0, 38, getWidth(), Math.max(200, getHeight() - 38));
        getLayeredPane().add(pinLockOverlay, JLayeredPane.DRAG_LAYER);
        pinLockOverlay.focusPinInput();
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                if (pinLockOverlay != null) {
                    pinLockOverlay.setBounds(0, 38, getWidth(), Math.max(200, getHeight() - 38));
                }
            }
        });
    }

    private void persistWindowBounds() {
        if (windowChrome == null || !windowChrome.isMaximized()) {
            repository.getConfig().saveWindowBounds(getBounds());
        }
    }

    public void openSettings() {
        SettingsDialog dlg = new SettingsDialog(this, repository);
        dlg.showModal();
    }

    private void initInactivityAutoLock() {
        Toolkit.getDefaultToolkit().addAWTEventListener(event -> lastActivityMillis = System.currentTimeMillis(),
                AWTEvent.MOUSE_EVENT_MASK | AWTEvent.KEY_EVENT_MASK);
        inactivityTimer = new javax.swing.Timer(15000, e -> {
            if (!Boolean.getBoolean("monetra.testMode") && isVisible()) {
                triggerInactivityLockIfNeeded(System.currentTimeMillis(), INACTIVITY_LOCK_TIMEOUT_MS);
            }
        });
        inactivityTimer.start();
    }

    public boolean triggerInactivityLockIfNeeded(long nowMillis, long timeoutMillis) {
        if (repository.getConfig().hasPin()
                && pinLockOverlay == null
                && (nowMillis - lastActivityMillis) >= timeoutMillis) {
            showPinLock(null);
            return true;
        }
        return false;
    }

    public void setLastActivityMillisForTest(long ts) {
        this.lastActivityMillis = ts;
    }

    @Override
    public void dispose() {
        if (inactivityTimer != null) inactivityTimer.stop();
        if (trayReminderTimer != null) trayReminderTimer.stop();
        if (miniHudFrame != null) {
            miniHudFrame.dispose();
            miniHudFrame = null;
        }
        if (demoTempDir != null) {
            DemoDataFactory.deleteTempDirQuietly(demoTempDir);
            demoTempDir = null;
        }
        persistWindowBounds();
        removeTrayIcon();
        super.dispose();
    }

    private void installStartupTrayAlert() {
        if (GraphicsEnvironment.isHeadless() || !SystemTray.isSupported()) return;
        try {
            SystemTray tray = SystemTray.getSystemTray();
            Image iconImg = AppIconFactory.createAppIcon(16);
            PopupMenu menu = new PopupMenu();
            MenuItem openItem = new MenuItem("Monetra Penceresini Göster");
            openItem.addActionListener(e -> SwingUtilities.invokeLater(this::restoreFromTray));
            MenuItem checkItem = new MenuItem("48 Saat Vadeleri Kontrol Et");
            checkItem.addActionListener(e -> SwingUtilities.invokeLater(() -> notifyUpcomingBillsTrayAlert(true)));
            MenuItem hudItem = new MenuItem("Mini-HUD Masaüstü Widget'ı (Ctrl+M)");
            hudItem.addActionListener(e -> SwingUtilities.invokeLater(this::toggleMiniHud));
            MenuItem minItem = new MenuItem("Arka Plana Küçült");
            minItem.addActionListener(e -> SwingUtilities.invokeLater(() -> {
                if (repository.getConfig().isMinimizeToTray()) {
                    setVisible(false);
                    if (miniHudFrame == null) {
                        miniHudFrame = new MiniHudFrame(repository, analyzer, this::restoreFromTray);
                    }
                    miniHudFrame.refresh();
                    miniHudFrame.setVisible(true);
                } else {
                    setState(Frame.ICONIFIED);
                }
            }));
            MenuItem exitItem = new MenuItem("Çıkış");
            exitItem.addActionListener(e -> {
                dispose();
                System.exit(0);
            });
            menu.add(openItem);
            menu.add(hudItem);
            menu.add(checkItem);
            menu.add(minItem);
            menu.addSeparator();
            menu.add(exitItem);

            activeTrayIcon = new TrayIcon(iconImg, "Monetra — Kişisel Finans", menu);
            activeTrayIcon.setImageAutoSize(true);
            activeTrayIcon.addActionListener(e -> SwingUtilities.invokeLater(this::restoreFromTray));
            tray.add(activeTrayIcon);

            addWindowListener(new WindowAdapter() {
                @Override
                public void windowIconified(WindowEvent e) {
                    if (!Boolean.getBoolean("monetra.testMode")
                            && repository.getConfig().isMinimizeToTray()
                            && activeTrayIcon != null) {
                        setVisible(false);
                        if (miniHudFrame == null) {
                            miniHudFrame = new MiniHudFrame(repository, analyzer, MainFrame.this::restoreFromTray);
                        }
                        miniHudFrame.refresh();
                        miniHudFrame.setVisible(true);
                        if (!trayMinimizeTipShown) {
                            trayMinimizeTipShown = true;
                            activeTrayIcon.displayMessage("Monetra Arka Planda",
                                    "Uygulama sistem tepsisine küçültüldü ve Mini-HUD açıldı.",
                                    TrayIcon.MessageType.INFO);
                        }
                    }
                }
            });

            if (!repository.isVaultLocked()) {
                notifyUpcomingBillsTrayAlert(false);
            }
            trayReminderTimer = new javax.swing.Timer(15 * 60 * 1000, e -> {
                if (!repository.isVaultLocked()) {
                    notifyUpcomingBillsTrayAlert(false);
                }
            });
            trayReminderTimer.start();
        } catch (Throwable ignored) {}
    }

    private void restoreFromTray() {
        setVisible(true);
        setExtendedState(getExtendedState() & ~Frame.ICONIFIED);
        toFront();
        requestFocus();
    }

    public void notifyUpcomingBillsTrayAlert(boolean forceNotify) {
        if (activeTrayIcon == null || repository.isVaultLocked()) return;
        java.time.LocalDate today = java.time.LocalDate.now();
        java.time.LocalDate horizon = today.plusDays(2);
        int due48h = 0;
        double due48hAmount = 0.0;
        int overdue = 0;
        StringBuilder names = new StringBuilder();
        for (Bill b : repository.getBills()) {
            if (b.isPaid() || b.getDueDate() == null) continue;
            if (b.getDueDate().isBefore(today)) {
                overdue++;
            } else if (!b.getDueDate().isAfter(horizon)) {
                due48h++;
                due48hAmount += b.getAmount();
                if (names.length() > 0) names.append(", ");
                names.append(b.getTitle());
            }
        }
        String signature = overdue + "|" + due48h + "|" + Math.round(due48hAmount);
        if (!forceNotify && signature.equals(lastTrayAlertSignature)) {
            return;
        }
        lastTrayAlertSignature = signature;

        if (overdue > 0 || due48h > 0) {
            String msg;
            if (due48h > 0 && overdue > 0) {
                msg = overdue + " gecikmiş fatura + 48 saat içinde " + due48h + " vade (" + Theme.formatCurrency(due48hAmount) + "): " + names;
            } else if (due48h > 0) {
                msg = "Önümüzdeki 48 saat içinde " + due48h + " faturanızın vadesi doluyor (" + Theme.formatCurrency(due48hAmount) + "): " + names;
            } else {
                msg = overdue + " adet gecikmiş bekleyen faturanız bulunuyor.";
            }
            activeTrayIcon.displayMessage("Monetra 48 Saat Vade Hatırlatıcısı", msg,
                    overdue > 0 ? TrayIcon.MessageType.WARNING : TrayIcon.MessageType.INFO);
        } else if (forceNotify) {
            activeTrayIcon.displayMessage("Monetra Vade Kontrolü",
                    "Önümüzdeki 48 saat içinde gecikmiş veya yaklaşan bekleyen fatura yok.",
                    TrayIcon.MessageType.INFO);
        }
    }

    private void removeTrayIcon() {
        if (activeTrayIcon != null) {
            try {
                if (SystemTray.isSupported()) {
                    SystemTray.getSystemTray().remove(activeTrayIcon);
                }
            } catch (Throwable ignored) {}
            activeTrayIcon = null;
        }
    }

    public void openSpotlight() {
        SpotlightDialog dlg = new SpotlightDialog(this, repository, new SpotlightDialog.CommandHandler() {
            @Override
            public void onNewBill() {
                billTablePanel.openNewBillDialog();
            }

            @Override
            public void onNewIncome() {
                navigateToView(SidebarPanel.VIEW_DASHBOARD);
                dashboardPanel.openIncomeDialog();
            }

            @Override
            public void onCopyFixedBills() {
                navigateToView(SidebarPanel.VIEW_TABLE);
                billTablePanel.triggerCopyFixedBills();
            }

            @Override
            public void onImportCsv() {
                navigateToView(SidebarPanel.VIEW_TABLE);
                billTablePanel.triggerImportCsv();
            }

            @Override
            public void onExportCsv() {
                billTablePanel.triggerExportReport();
            }

            @Override
            public void onExportHtmlStatement() {
                navigateToView(SidebarPanel.VIEW_TABLE);
                billTablePanel.triggerExportHtmlStatement();
            }

            @Override
            public void onOpenSettings() {
                openSettings();
            }

            @Override
            public void onOpenDebtLedger() {
                new DebtLedgerDialog(MainFrame.this, repository).showModal();
            }

            @Override
            public void onTogglePrivacy() {
                togglePrivacyMode();
            }

            @Override
            public void onToggleTheme() {
                toggleThemeMode();
            }

            @Override
            public void onToggleHud() {
                toggleMiniHud();
            }

            @Override
            public void onToggleDemoMode() {
                toggleDemoMode();
            }

            @Override
            public void onFilterSmartQuery(String query) {
                navigateToView(SidebarPanel.VIEW_TABLE);
                billTablePanel.applySpotlightFilter(query);
            }

            @Override
            public void onNavigate(String viewKey) {
                navigateToView(viewKey);
            }

            @Override
            public void onOpenBill(String billId) {
                navigateToView(SidebarPanel.VIEW_TABLE);
                billTablePanel.selectAndOpenBill(billId);
            }
        });
        dlg.showModal();
    }

    public void navigateToView(String viewKey) {
        sidebarPanel.setActiveView(viewKey);
        cardLayout.show(mainContentPanel, viewKey);
        if (SidebarPanel.VIEW_INSIGHTS.equals(viewKey) && smartInsightsPanel != null) {
            smartInsightsPanel.scrollToTop();
        }
    }

    private void onDataChanged() {
        SwingUtilities.invokeLater(this::refreshAllPanels);
    }

    public void refreshAllPanels() {
        refreshAlertBadge();
        if (windowChrome != null) windowChrome.refreshPrivacyState();
        if (dashboardPanel != null) dashboardPanel.refresh();
        if (billTablePanel != null) billTablePanel.refresh();
        if (smartInsightsPanel != null) smartInsightsPanel.refresh();
        if (budgetPanel != null) budgetPanel.refresh();
        if (automationPanel != null) automationPanel.refresh();
        if (miniHudFrame != null) miniHudFrame.refresh();
        updateTelemetryStrip();
    }

    private void refreshAlertBadge() {
        if (windowChrome == null || analyzer == null) return;
        int alerts = analyzer.getOverdueBillsCount();
        for (com.fatura.analytics.Insight ins : analyzer.generateInsightsForPeriod(analyzer.getCurrentYearMonth())) {
            if (ins.getSeverity() == com.fatura.analytics.Insight.Severity.DANGER) alerts++;
        }
        windowChrome.setAlertBadgeCount(alerts);
    }

    private int activeResizeDir = Cursor.DEFAULT_CURSOR;
    private Point resizeStartScreen = null;
    private Rectangle resizeStartBounds = null;

    private void installEdgeResizer() {
        final int BORDER_DRAG = 6;
        Toolkit.getDefaultToolkit().addAWTEventListener(event -> {
            if (!(event instanceof MouseEvent)) return;
            MouseEvent me = (MouseEvent) event;
            if (!isVisible() || (windowChrome != null && windowChrome.isMaximized())) return;

            Window win = SwingUtilities.windowForComponent(me.getComponent());
            if (win != MainFrame.this) return;

            Point screenPt = me.getLocationOnScreen();
            Rectangle bounds = getBounds();
            int relX = screenPt.x - bounds.x;
            int relY = screenPt.y - bounds.y;

            if (me.getID() == MouseEvent.MOUSE_MOVED) {
                int cursor = resolveResizeCursor(relX, relY, bounds.width, bounds.height, BORDER_DRAG);
                setCursor(Cursor.getPredefinedCursor(cursor));
            } else if (me.getID() == MouseEvent.MOUSE_PRESSED && SwingUtilities.isLeftMouseButton(me)) {
                int dir = resolveResizeCursor(relX, relY, bounds.width, bounds.height, BORDER_DRAG);
                if (dir != Cursor.DEFAULT_CURSOR) {
                    activeResizeDir = dir;
                    resizeStartScreen = screenPt;
                    resizeStartBounds = bounds;
                }
            } else if (me.getID() == MouseEvent.MOUSE_RELEASED) {
                activeResizeDir = Cursor.DEFAULT_CURSOR;
                resizeStartScreen = null;
                resizeStartBounds = null;
            } else if (me.getID() == MouseEvent.MOUSE_DRAGGED && activeResizeDir != Cursor.DEFAULT_CURSOR && resizeStartScreen != null && resizeStartBounds != null) {
                int dx = screenPt.x - resizeStartScreen.x;
                int dy = screenPt.y - resizeStartScreen.y;

                Dimension min = getMinimumSize();
                int x = resizeStartBounds.x;
                int y = resizeStartBounds.y;
                int w = resizeStartBounds.width;
                int h = resizeStartBounds.height;

                if (activeResizeDir == Cursor.E_RESIZE_CURSOR || activeResizeDir == Cursor.NE_RESIZE_CURSOR || activeResizeDir == Cursor.SE_RESIZE_CURSOR) {
                    w = Math.max(min.width, resizeStartBounds.width + dx);
                }
                if (activeResizeDir == Cursor.S_RESIZE_CURSOR || activeResizeDir == Cursor.SE_RESIZE_CURSOR || activeResizeDir == Cursor.SW_RESIZE_CURSOR) {
                    h = Math.max(min.height, resizeStartBounds.height + dy);
                }
                if (activeResizeDir == Cursor.W_RESIZE_CURSOR || activeResizeDir == Cursor.NW_RESIZE_CURSOR || activeResizeDir == Cursor.SW_RESIZE_CURSOR) {
                    int newW = Math.max(min.width, resizeStartBounds.width - dx);
                    x = resizeStartBounds.x + (resizeStartBounds.width - newW);
                    w = newW;
                }
                if (activeResizeDir == Cursor.N_RESIZE_CURSOR || activeResizeDir == Cursor.NE_RESIZE_CURSOR || activeResizeDir == Cursor.NW_RESIZE_CURSOR) {
                    int newH = Math.max(min.height, resizeStartBounds.height - dy);
                    y = resizeStartBounds.y + (resizeStartBounds.height - newH);
                    h = newH;
                }
                setBounds(x, y, w, h);
            }
        }, AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_MOTION_EVENT_MASK);
    }

    private int resolveResizeCursor(int x, int y, int w, int h, int margin) {
        boolean left = x >= 0 && x < margin;
        boolean right = x <= w && x > w - margin;
        boolean top = y >= 0 && y < margin;
        boolean bottom = y <= h && y > h - margin;

        if (top && left) return Cursor.NW_RESIZE_CURSOR;
        if (top && right) return Cursor.NE_RESIZE_CURSOR;
        if (bottom && left) return Cursor.SW_RESIZE_CURSOR;
        if (bottom && right) return Cursor.SE_RESIZE_CURSOR;
        if (left) return Cursor.W_RESIZE_CURSOR;
        if (right) return Cursor.E_RESIZE_CURSOR;
        if (top) return Cursor.N_RESIZE_CURSOR;
        if (bottom) return Cursor.S_RESIZE_CURSOR;
        return Cursor.DEFAULT_CURSOR;
    }
}
