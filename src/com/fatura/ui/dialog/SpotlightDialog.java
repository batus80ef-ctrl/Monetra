package com.fatura.ui.dialog;

import com.fatura.model.Bill;
import com.fatura.model.Category;
import com.fatura.model.TurkishNlpParser;
import com.fatura.model.WalletAccount;
import com.fatura.storage.CsvRepository;
import com.fatura.storage.ExchangeRateService;
import com.fatura.ui.CategoryStyle;
import com.fatura.ui.Theme;
import com.fatura.ui.components.*;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * macOS Spotlight-style quick search & command bar opened via Ctrl+K.
 */
public class SpotlightDialog extends JDialog {
    public interface CommandHandler {
        void onNewBill();
        void onNewIncome();
        void onCopyFixedBills();
        void onImportCsv();
        void onExportCsv();
        void onExportHtmlStatement();
        void onOpenSettings();
        void onOpenDebtLedger();
        void onTogglePrivacy();
        void onToggleTheme();
        void onToggleHud();
        void onToggleDemoMode();
        void onFilterSmartQuery(String query);
        void onNavigate(String viewKey);
        void onOpenBill(String billId);
    }

    private static class SpotlightEntry {
        final String title;
        final String subtitle;
        final String badge;
        final Color accent;
        final VectorIcon.Type icon;
        final Runnable action;

        SpotlightEntry(String title, String subtitle, String badge, Color accent, VectorIcon.Type icon, Runnable action) {
            this.title = title;
            this.subtitle = subtitle;
            this.badge = badge;
            this.accent = accent;
            this.icon = icon;
            this.action = action;
        }
    }

    private final CsvRepository repository;
    private final CommandHandler handler;
    private final ModernTextField txtQuery;
    private final DefaultListModel<SpotlightEntry> listModel = new DefaultListModel<>();
    private final JList<SpotlightEntry> resultList;
    private final JPanel nlpChipPanel;
    private TurkishNlpParser.ParsedCommand activeNlpCommand;
    private String nlpSelectedAccountId = "";

    public SpotlightDialog(Frame owner, CsvRepository repository, CommandHandler handler) {
        super(owner, "Hızlı Arama & Komutlar", true);
        this.repository = repository;
        this.handler = handler;

        setUndecorated(true);
        setBackground(new Color(0, 0, 0, 0));
        setLayout(new BorderLayout());

        ModernCard card = new ModernCard(16);
        card.setCornerRadius(16);
        card.setCardBackground(Theme.MODAL_BG);
        card.setCardBorderColor(Theme.GLASS_BORDER);
        card.setBorderWidth(1);
        card.setLayout(new BorderLayout(0, 10));

        // Top Search Input Bar
        JPanel searchRow = new JPanel(new BorderLayout(10, 0));
        searchRow.setOpaque(false);
        searchRow.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.CARD_BORDER),
                BorderFactory.createEmptyBorder(0, 4, 10, 4)
        ));

        JPanel iconWrap = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 9));
        iconWrap.setOpaque(false);
        iconWrap.add(new VectorIcon(VectorIcon.Type.SEARCH, 18, Theme.PRIMARY_BLUE));
        searchRow.add(iconWrap, BorderLayout.WEST);

        txtQuery = new ModernTextField("Fatura ara, doğal dil yaz (\"dün doğalgaza 2350 tl ödedim\") veya komut...");
        txtQuery.setFont(Theme.FONT_HEADER);
        searchRow.add(txtQuery, BorderLayout.CENTER);

        JLabel lblEsc = new JLabel("ESC");
        lblEsc.setFont(Theme.FONT_SMALL_BOLD);
        lblEsc.setForeground(Theme.TEXT_MUTED);
        lblEsc.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 6));
        searchRow.add(lblEsc, BorderLayout.EAST);

        nlpChipPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                VisualKit.applyQualityHints(g2);
                g2.setColor(VisualKit.withAlpha(Theme.PRIMARY_BLUE, Theme.isLightMode() ? 16 : 26));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g2.setColor(VisualKit.withAlpha(Theme.PRIMARY_BLUE, 75));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g2.dispose();
            }
        };
        nlpChipPanel.setOpaque(false);
        nlpChipPanel.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        nlpChipPanel.setVisible(false);

        JPanel northStack = new JPanel(new BorderLayout(0, 6));
        northStack.setOpaque(false);
        northStack.add(searchRow, BorderLayout.NORTH);
        northStack.add(nlpChipPanel, BorderLayout.CENTER);

        card.add(northStack, BorderLayout.NORTH);

        // Results List
        resultList = new JList<>(listModel);
        resultList.setOpaque(false);
        resultList.setBackground(Theme.MODAL_BG);
        resultList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        resultList.setFixedCellHeight(48);
        resultList.setCellRenderer((list, value, index, isSelected, cellHasFocus) -> {
            JPanel row = new JPanel(new BorderLayout(10, 0)) {
                @Override
                protected void paintComponent(Graphics g) {
                    if (isSelected) {
                        Theme.setupAntiAliasing(g);
                        Graphics2D g2 = (Graphics2D) g.create();
                        g2.setColor(Theme.POPUP_HOVER);
                        g2.fillRoundRect(2, 2, getWidth() - 4, getHeight() - 4, 10, 10);
                        g2.setColor(Theme.PRIMARY_BLUE);
                        g2.fillRoundRect(4, 10, 3, getHeight() - 20, 2, 2);
                        g2.dispose();
                    }
                }
            };
            row.setOpaque(false);
            row.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));

            JPanel iconBox = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 8));
            iconBox.setOpaque(false);
            iconBox.add(new VectorIcon(value.icon, 18, value.accent));
            row.add(iconBox, BorderLayout.WEST);

            JPanel textStack = new JPanel(new GridLayout(2, 1, 0, 1));
            textStack.setOpaque(false);

            JLabel lblT = new JLabel(value.title);
            lblT.setFont(Theme.FONT_BODY_BOLD);
            lblT.setForeground(isSelected ? Theme.TEXT_PRIMARY : Theme.TEXT_PRIMARY);

            JLabel lblS = new JLabel(value.subtitle);
            lblS.setFont(Theme.FONT_SMALL);
            lblS.setForeground(Theme.TEXT_MUTED);

            textStack.add(lblT);
            textStack.add(lblS);
            row.add(textStack, BorderLayout.CENTER);

            JLabel badge = new JLabel(value.badge);
            badge.setFont(Theme.FONT_SMALL_BOLD);
            badge.setForeground(value.accent);
            row.add(badge, BorderLayout.EAST);

            return row;
        });

        JScrollPane scroll = new JScrollPane(resultList);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUI(new ModernScrollBarUI());
        card.add(scroll, BorderLayout.CENTER);

        // Footer Hint
        JLabel footer = new JLabel("Yukarı/Aşağı oklar ile seçin, Enter ile çalıştırın.");
        footer.setFont(Theme.FONT_SMALL);
        footer.setForeground(Theme.TEXT_MUTED);
        footer.setBorder(BorderFactory.createEmptyBorder(2, 6, 0, 6));
        card.add(footer, BorderLayout.SOUTH);

        add(card);
        setSize(620, 420);
        setLocationRelativeTo(owner);

        // Listeners
        txtQuery.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { onQueryChanged(); }
            @Override public void removeUpdate(DocumentEvent e) { onQueryChanged(); }
            @Override public void changedUpdate(DocumentEvent e) { onQueryChanged(); }
        });

        txtQuery.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_DOWN) {
                    int idx = resultList.getSelectedIndex();
                    if (idx < listModel.size() - 1) {
                        resultList.setSelectedIndex(idx + 1);
                        resultList.ensureIndexIsVisible(idx + 1);
                    }
                    e.consume();
                } else if (e.getKeyCode() == KeyEvent.VK_UP) {
                    int idx = resultList.getSelectedIndex();
                    if (idx > 0) {
                        resultList.setSelectedIndex(idx - 1);
                        resultList.ensureIndexIsVisible(idx - 1);
                    }
                    e.consume();
                } else if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                    executeSelected();
                    e.consume();
                }
            }
        });

        resultList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() >= 1 && SwingUtilities.isLeftMouseButton(e)) {
                    int idx = resultList.locationToIndex(e.getPoint());
                    if (idx >= 0) {
                        resultList.setSelectedIndex(idx);
                        if (e.getClickCount() == 2) {
                            executeSelected();
                        }
                    }
                }
            }
        });

        ModalSheetHelper.installEscapeClose(this, this::dispose);
        onQueryChanged();
    }

    private void onQueryChanged() {
        String raw = txtQuery.getText().trim();
        TurkishNlpParser.ParsedCommand parsed = TurkishNlpParser.parse(raw, LocalDate.now());
        if (parsed.isValidQuickEntry()) {
            this.activeNlpCommand = parsed;
            resolveDefaultAccountForNlp(parsed);
            rebuildNlpChips();
            nlpChipPanel.setVisible(true);
        } else {
            this.activeNlpCommand = null;
            nlpChipPanel.setVisible(false);
        }
        filterResults();
    }

    private void resolveDefaultAccountForNlp(TurkishNlpParser.ParsedCommand cmd) {
        nlpSelectedAccountId = "";
        if (repository == null) return;
        List<WalletAccount> accs = repository.getAccounts();
        if (cmd.accountPreferCard) {
            for (WalletAccount a : accs) {
                if (a.isCreditCard()) {
                    nlpSelectedAccountId = a.getId();
                    return;
                }
            }
        }
        WalletAccount bank = repository.getDefaultBankAccount();
        if (bank != null) {
            nlpSelectedAccountId = bank.getId();
        }
    }

    private void rebuildNlpChips() {
        nlpChipPanel.removeAll();
        if (activeNlpCommand == null) return;
        TurkishNlpParser.ParsedCommand cmd = activeNlpCommand;

        JLabel lblLive = new JLabel("Akıllı Giriş:");
        lblLive.setFont(Theme.FONT_SMALL_BOLD);
        lblLive.setForeground(Theme.PRIMARY_BLUE);
        nlpChipPanel.add(lblLive);

        // Category chip (click to cycle)
        nlpChipPanel.add(createEditableChip("Kategori: " + cmd.category.getDisplayName(), CategoryStyle.colorFor(cmd.category), () -> {
            Category[] vals = Category.values();
            cmd.category = vals[(cmd.category.ordinal() + 1) % vals.length];
            cmd.title = cmd.category == Category.KIRA ? "Konut Kirası" : cmd.category.getDisplayName() + " Faturası";
            rebuildNlpChips();
            filterResults();
        }));

        // Amount chip (click to edit via dark/light modal sheet)
        String curSym = ExchangeRateService.CURRENCY_USD.equals(cmd.currency) ? "$"
                : (ExchangeRateService.CURRENCY_EUR.equals(cmd.currency) ? "€" : "₺");
        nlpChipPanel.add(createEditableChip(String.format(Theme.TR_LOCALE, "Tutar: %,.2f %s", cmd.amount, curSym), Theme.ACCENT_GREEN, () -> {
            JDialog amtDlg = new JDialog(this, "Tutarı Düzenle", true);
            amtDlg.setUndecorated(true);
            amtDlg.setBackground(new Color(0, 0, 0, 0));
            ModernCard c = new ModernCard(16);
            c.setCornerRadius(14);
            c.setCardBackground(Theme.MODAL_BG);
            c.setCardBorderColor(Theme.GLASS_BORDER);
            c.setBorderWidth(1);
            c.setLayout(new BorderLayout(0, 10));
            JLabel l = new JLabel("Yeni Tutar (" + curSym + ")");
            l.setFont(Theme.FONT_HEADER);
            l.setForeground(Theme.TEXT_PRIMARY);
            ModernTextField tf = new ModernTextField(String.format(Theme.TR_LOCALE, "%.2f", cmd.amount));
            tf.setText(String.format(Theme.TR_LOCALE, "%.2f", cmd.amount));
            tf.selectAll();
            tf.setPreferredSize(new Dimension(220, 34));
            ModernButton ok = new ModernButton("Uygula", ModernButton.Style.PRIMARY, VectorIcon.Type.CHECK);
            ok.addActionListener(ev -> {
                try {
                    double v = Bill.parseFlexibleAmount(tf.getText());
                    if (v > 0) cmd.amount = v;
                    rebuildNlpChips();
                    filterResults();
                } catch (Exception ignored) {}
                amtDlg.dispose();
            });
            tf.addActionListener(ev -> ok.doClick());
            c.add(l, BorderLayout.NORTH);
            c.add(tf, BorderLayout.CENTER);
            c.add(ok, BorderLayout.SOUTH);
            amtDlg.setContentPane(c);
            amtDlg.pack();
            amtDlg.setLocationRelativeTo(this);
            ModalSheetHelper.installEscapeClose(amtDlg, amtDlg::dispose);
            amtDlg.setVisible(true);
        }));

        // Date chip (click to cycle -1 day / today / +1 day)
        nlpChipPanel.add(createEditableChip("Tarih: " + cmd.date.format(DateTimeFormatter.ofPattern("dd.MM.yyyy")), Theme.TEXT_SECONDARY, () -> {
            LocalDate today = LocalDate.now();
            if (cmd.date.equals(today)) cmd.date = today.plusDays(1);
            else if (cmd.date.equals(today.plusDays(1))) cmd.date = today.minusDays(1);
            else cmd.date = today;
            rebuildNlpChips();
            filterResults();
        }));

        // Status chip
        Color stColor = Bill.STATUS_PAID.equals(cmd.status) ? Theme.ACCENT_GREEN : Theme.ACCENT_WARNING;
        nlpChipPanel.add(createEditableChip("Durum: " + cmd.status, stColor, () -> {
            cmd.status = Bill.STATUS_PAID.equals(cmd.status) ? Bill.STATUS_PENDING : Bill.STATUS_PAID;
            rebuildNlpChips();
            filterResults();
        }));

        // Payment Method chip
        nlpChipPanel.add(createEditableChip(cmd.paymentMethod, Theme.ACCENT_PURPLE, () -> {
            String[] methods = {Bill.PAYMENT_AUTO, Bill.PAYMENT_CARD, Bill.PAYMENT_BANK, Bill.PAYMENT_CASH};
            int cur = 0;
            for (int i = 0; i < methods.length; i++) {
                if (methods[i].equals(cmd.paymentMethod)) cur = i;
            }
            cmd.paymentMethod = methods[(cur + 1) % methods.length];
            cmd.accountPreferCard = Bill.PAYMENT_CARD.equals(cmd.paymentMethod);
            resolveDefaultAccountForNlp(cmd);
            rebuildNlpChips();
            filterResults();
        }));

        // Account chip
        if (repository != null && !repository.getAccounts().isEmpty()) {
            WalletAccount acc = repository.getAccountById(nlpSelectedAccountId);
            String accName = acc != null ? acc.getName() : "Hesap Seç";
            nlpChipPanel.add(createEditableChip("Hesap: " + accName, Theme.PRIMARY_BLUE, () -> {
                List<WalletAccount> list = repository.getAccounts();
                if (list.isEmpty()) return;
                int idx = 0;
                for (int i = 0; i < list.size(); i++) {
                    if (list.get(i).getId().equals(nlpSelectedAccountId)) idx = i;
                }
                nlpSelectedAccountId = list.get((idx + 1) % list.size()).getId();
                rebuildNlpChips();
                filterResults();
            }));
        }

        ModernButton btnConfirm = new ModernButton("Enter • Kaydet", ModernButton.Style.PRIMARY, VectorIcon.Type.CHECK);
        btnConfirm.setFont(Theme.FONT_SMALL_BOLD);
        btnConfirm.setPreferredSize(new Dimension(122, 26));
        btnConfirm.addActionListener(e -> confirmQuickEntry());
        nlpChipPanel.add(btnConfirm);

        nlpChipPanel.revalidate();
        nlpChipPanel.repaint();
    }

    private JLabel createEditableChip(String text, Color accent, Runnable onClick) {
        JLabel chip = new JLabel(text + " ✎") {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                VisualKit.applyQualityHints(g2);
                g2.setColor(VisualKit.withAlpha(accent, Theme.isLightMode() ? 22 : 34));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                g2.setColor(VisualKit.withAlpha(accent, 95));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        chip.setFont(Theme.FONT_SMALL_BOLD);
        chip.setForeground(Theme.TEXT_PRIMARY);
        chip.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
        chip.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        chip.setToolTipText("Değeri değiştirmek için tıklayın");
        chip.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (onClick != null) onClick.run();
            }
        });
        return chip;
    }

    private void confirmQuickEntry() {
        if (repository == null || activeNlpCommand == null || !activeNlpCommand.isValidQuickEntry()) return;
        TurkishNlpParser.ParsedCommand cmd = activeNlpCommand;
        double orig = cmd.amount;
        double tryAmt = repository.getExchangeRateService().convertToTry(orig, cmd.currency);
        Bill newBill = new Bill(
                null,
                cmd.category,
                cmd.title,
                tryAmt,
                cmd.date,
                cmd.status,
                cmd.description,
                cmd.paymentMethod,
                0.0,
                cmd.currency,
                orig,
                nlpSelectedAccountId,
                "",
                1
        );
        repository.saveBill(newBill);
        dispose();
        if (getOwner() != null) {
            ToastManager.show(getOwner(),
                    "Hızlı Fatura Kaydedildi",
                    cmd.title + " (" + Theme.displayCurrency(tryAmt) + " • " + cmd.status + ") eklendi.",
                    ToastManager.ToastType.SUCCESS);
        }
    }

    public void showModal() {
        SwingUtilities.invokeLater(txtQuery::requestFocusInWindow);
        ModalSheetHelper.showDimmed(getOwner(), this);
    }

    private void executeSelected() {
        SpotlightEntry selected = resultList.getSelectedValue();
        if (selected != null && selected.action != null) {
            dispose();
            selected.action.run();
        }
    }

    private void filterResults() {
        String q = txtQuery.getText().trim().toLowerCase(Theme.TR_LOCALE);
        listModel.clear();

        if (activeNlpCommand != null && activeNlpCommand.isValidQuickEntry()) {
            listModel.addElement(new SpotlightEntry(
                    "Doğal Dil Hızlı Giriş: " + activeNlpCommand.title,
                    activeNlpCommand.summaryLine() + " • " + activeNlpCommand.paymentMethod + " (Çiplere tıklayarak düzenleyin)",
                    "Enter ile Kaydet",
                    Theme.ACCENT_GREEN,
                    VectorIcon.Type.ADD,
                    this::confirmQuickEntry
            ));
        }

        Double minAmountFilter = null;
        if (q.startsWith(">")) {
            try {
                minAmountFilter = Bill.parseFlexibleAmount(q.substring(1).trim());
                final String rawQuery = q;
                listModel.addElement(new SpotlightEntry(
                        "Tabloyu Filtrele: " + rawQuery + " TL Üzeri Faturalar",
                        "Fatura Yönetimi ekranında tutarı " + Theme.displayCurrency(minAmountFilter) + " üzeri olanları listele",
                        "Akıllı Filtre",
                        Theme.PRIMARY_BLUE,
                        VectorIcon.Type.SEARCH,
                        () -> handler.onFilterSmartQuery(rawQuery)
                ));
            } catch (NumberFormatException ignored) {}
        }

        if ("geciken".equals(q) || "gecikmiş".equals(q)) {
            listModel.addElement(new SpotlightEntry(
                    "Gecikmiş Faturaları Filtrele",
                    "Vadesi geçmiş ve henüz ödenmemiş faturaları göster",
                    "Akıllı Filtre",
                    Theme.ACCENT_DANGER,
                    VectorIcon.Type.WARNING,
                    () -> handler.onFilterSmartQuery("geciken")
            ));
        } else if ("bekleyen".equals(q)) {
            listModel.addElement(new SpotlightEntry(
                    "Bekleyen Faturaları Filtrele",
                    "Ödeme bekleyen aktif faturaları göster",
                    "Akıllı Filtre",
                    Theme.PRIMARY_BLUE,
                    VectorIcon.Type.BILLS,
                    () -> handler.onFilterSmartQuery("bekleyen")
            ));
        } else if ("kart".equals(q)) {
            listModel.addElement(new SpotlightEntry(
                    "Kredi Kartı İle Ödenen Faturalar",
                    "Ödeme yöntemi Kredi Kartı olan tüm faturaları listele",
                    "Akıllı Filtre",
                    Theme.ACCENT_WARNING,
                    VectorIcon.Type.CARD,
                    () -> handler.onFilterSmartQuery("kart")
            ));
        } else if ("alacak".equals(q) || "borç".equals(q) || "borc".equals(q)) {
            listModel.addElement(new SpotlightEntry(
                    "Kişi Bazlı Borç & Alacak Defterini Aç",
                    "Ortak fatura alacaklarını ve kişisel borçları yönet",
                    "Defter",
                    Theme.ACCENT_GREEN,
                    VectorIcon.Type.WALLET,
                    handler::onOpenDebtLedger
            ));
        }

        List<SpotlightEntry> commands = buildCommandEntries();
        for (SpotlightEntry cmd : commands) {
            if (q.isEmpty() || cmd.title.toLowerCase(Theme.TR_LOCALE).contains(q)
                    || cmd.subtitle.toLowerCase(Theme.TR_LOCALE).contains(q)) {
                listModel.addElement(cmd);
            }
        }

        if (repository != null) {
            for (Bill b : repository.getBills()) {
                boolean match;
                if (minAmountFilter != null) {
                    match = b.getAmount() > minAmountFilter;
                } else {
                    String haystack = (b.getId() + " " + b.getTitle() + " " + b.getCategory().getDisplayName()
                            + " " + b.getEffectiveStatus() + " " + b.getFormattedDueDate()
                            + " " + b.getPaymentMethod() + " " + b.getDescription())
                            .toLowerCase(Theme.TR_LOCALE);
                    match = q.isEmpty() || haystack.contains(q);
                }
                if (match) {
                    Color stColor = b.isPaid() ? Theme.ACCENT_GREEN : (b.isOverdue() ? Theme.ACCENT_DANGER : Theme.PRIMARY_BLUE);
                    listModel.addElement(new SpotlightEntry(
                            b.getTitle() + " (" + b.getCategory().getDisplayName() + ")",
                            b.getId() + " • Vade: " + b.getFormattedDueDate() + " • " + b.getEffectiveStatus(),
                            Theme.displayCurrency(b.getAmount()),
                            stColor,
                            VectorIcon.Type.BILLS,
                            () -> handler.onOpenBill(b.getId())
                    ));
                }
            }
        }

        if (!listModel.isEmpty()) {
            resultList.setSelectedIndex(0);
        }
    }

    private List<SpotlightEntry> buildCommandEntries() {
        List<SpotlightEntry> list = new ArrayList<>();
        list.add(new SpotlightEntry("Yeni Fatura Ekle", "Hızlı fatura oluşturma penceresini aç", "Komut", Theme.PRIMARY_BLUE, VectorIcon.Type.BILLS, handler::onNewBill));
        list.add(new SpotlightEntry("Aylık Gelir Tanımla", "Gelirler penceresini aç ve net nakit akışını güncelle", "Komut", Theme.ACCENT_GREEN, VectorIcon.Type.WALLET, handler::onNewIncome));
        list.add(new SpotlightEntry("Abonelik & Sabit Ödeme Yöneticisi", "Düzenli ödemeleri yönet ve seçilen aya aktar", "Komut", Theme.ACCENT_PURPLE, VectorIcon.Type.CALENDAR, handler::onCopyFixedBills));
        list.add(new SpotlightEntry("Aylık Ekstre (PDF / HTML)", "Yazdırılabilir aylık finansal özet ekstresi üret", "Rapor", Theme.PRIMARY_BLUE, VectorIcon.Type.BILLS, handler::onExportHtmlStatement));
        list.add(new SpotlightEntry("Borç & Alacak Defteri (alacak)", "Kişi bazlı alacakları tahsil et veya yeni kayıt ekle", "Defter", Theme.ACCENT_GREEN, VectorIcon.Type.WALLET, handler::onOpenDebtLedger));
        list.add(new SpotlightEntry("Ayarlar & Yedek Merkezi", "Hesaplar, hareket defteri, .monetra yedek ve PIN kilidi", "Ayarlar", Theme.PRIMARY_BLUE, VectorIcon.Type.WALLET, handler::onOpenSettings));
        list.add(new SpotlightEntry("Banka Ekstresi Akıllı İçe Aktar (Ctrl+I)", "Banka CSV veya internet bankacılığı satırlarını içe aktar", "Komut", Theme.PRIMARY_BLUE, VectorIcon.Type.IMPORT, handler::onImportCsv));
        list.add(new SpotlightEntry("Gizlilik Modunu Aç / Kapat (Ctrl+H)", "Ekrandaki tüm tutarları maskele veya görünür yap", "Gizlilik", Theme.ACCENT_WARNING, VectorIcon.Type.EYE, handler::onTogglePrivacy));
        list.add(new SpotlightEntry("Tema Değiştir: Açık / Koyu (Ctrl+L)", "Light Mode ve Dark Mode arasında anında geçiş yap", "Görünüm", Theme.PRIMARY_BLUE, VectorIcon.Type.SUN, handler::onToggleTheme));
        list.add(new SpotlightEntry("Mini-HUD Masaüstü Widget'ı (Ctrl+M)", "Her zaman üstte yüzen günlük limit, vade ve kur özetini aç/kapat", "Widget", Theme.ACCENT_GREEN, VectorIcon.Type.DASHBOARD, handler::onToggleHud));
        list.add(new SpotlightEntry("CSV Dışa Aktar / Rapor Al", "Tüm faturaları Excel uyumlu CSV olarak kaydet", "Komut", Theme.ACCENT_GREEN, VectorIcon.Type.EXPORT, handler::onExportCsv));
        list.add(new SpotlightEntry("Gecikmiş Faturaları Göster (geciken)", "Tabloda yalnızca gecikmiş faturaları listele", "Filtre", Theme.ACCENT_DANGER, VectorIcon.Type.WARNING, () -> handler.onFilterSmartQuery("geciken")));
        list.add(new SpotlightEntry("Bekleyen Faturaları Göster (bekleyen)", "Tabloda bekleyen faturaları listele", "Filtre", Theme.PRIMARY_BLUE, VectorIcon.Type.BILLS, () -> handler.onFilterSmartQuery("bekleyen")));
        list.add(new SpotlightEntry("Genel Bakış Ekranına Git", "KPI özet kartları ve harcama grafikleri", "Görünüm", Theme.PRIMARY_BLUE, VectorIcon.Type.DASHBOARD, () -> handler.onNavigate("DASHBOARD")));
        list.add(new SpotlightEntry("Fatura Yönetimi Ekranına Git", "Fatura tablosu, arama ve filtreleme", "Görünüm", Theme.PRIMARY_BLUE, VectorIcon.Type.BILLS, () -> handler.onNavigate("TABLE")));
        list.add(new SpotlightEntry("Akıllı Analiz Ekranına Git", "Finansal sağlık skoru, simülatör ve içgörüler", "Görünüm", Theme.ACCENT_GREEN, VectorIcon.Type.ANALYTICS, () -> handler.onNavigate("INSIGHTS")));
        list.add(new SpotlightEntry("Bütçe Limitleri Ekranına Git", "Kategori bazlı aylık harcama limitleri", "Görünüm", Theme.ACCENT_WARNING, VectorIcon.Type.BUDGET, () -> handler.onNavigate("BUDGET")));
        list.add(new SpotlightEntry("Otomasyon Kuralları Stüdyosu", "If-This-Then-That no-code finansal kuralları yönet", "Otomasyon", Theme.ACCENT_GREEN, VectorIcon.Type.COPY, () -> handler.onNavigate("AUTOMATION")));
        list.add(new SpotlightEntry("Canlı Sunum / Demo Modu (F11)", "Gerçek verileri bozmadan 12 aylık zengin demo veri setine geç", "Telemetri", Theme.ACCENT_PURPLE, VectorIcon.Type.ANALYTICS, handler::onToggleDemoMode));
        return list;
    }
}
