package com.fatura.ui.dialog;

import com.fatura.model.Bill;
import com.fatura.storage.CsvRepository;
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

        txtQuery = new ModernTextField("Fatura ara, akıllı filtre yaz (>1000, geciken, bekleyen, kart, ekstre) veya komut çalıştır...");
        txtQuery.setFont(Theme.FONT_HEADER);
        searchRow.add(txtQuery, BorderLayout.CENTER);

        JLabel lblEsc = new JLabel("ESC");
        lblEsc.setFont(Theme.FONT_SMALL_BOLD);
        lblEsc.setForeground(Theme.TEXT_MUTED);
        lblEsc.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 6));
        searchRow.add(lblEsc, BorderLayout.EAST);

        card.add(searchRow, BorderLayout.NORTH);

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
            @Override public void insertUpdate(DocumentEvent e) { filterResults(); }
            @Override public void removeUpdate(DocumentEvent e) { filterResults(); }
            @Override public void changedUpdate(DocumentEvent e) { filterResults(); }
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
        filterResults();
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
        list.add(new SpotlightEntry("CSV Dışa Aktar / Rapor Al", "Tüm faturaları Excel uyumlu CSV olarak kaydet", "Komut", Theme.ACCENT_GREEN, VectorIcon.Type.EXPORT, handler::onExportCsv));
        list.add(new SpotlightEntry("Gecikmiş Faturaları Göster (geciken)", "Tabloda yalnızca gecikmiş faturaları listele", "Filtre", Theme.ACCENT_DANGER, VectorIcon.Type.WARNING, () -> handler.onFilterSmartQuery("geciken")));
        list.add(new SpotlightEntry("Bekleyen Faturaları Göster (bekleyen)", "Tabloda bekleyen faturaları listele", "Filtre", Theme.PRIMARY_BLUE, VectorIcon.Type.BILLS, () -> handler.onFilterSmartQuery("bekleyen")));
        list.add(new SpotlightEntry("Genel Bakış Ekranına Git", "KPI özet kartları ve harcama grafikleri", "Görünüm", Theme.PRIMARY_BLUE, VectorIcon.Type.DASHBOARD, () -> handler.onNavigate("DASHBOARD")));
        list.add(new SpotlightEntry("Fatura Yönetimi Ekranına Git", "Fatura tablosu, arama ve filtreleme", "Görünüm", Theme.PRIMARY_BLUE, VectorIcon.Type.BILLS, () -> handler.onNavigate("TABLE")));
        list.add(new SpotlightEntry("Akıllı Analiz Ekranına Git", "Finansal sağlık skoru, simülatör ve içgörüler", "Görünüm", Theme.ACCENT_GREEN, VectorIcon.Type.ANALYTICS, () -> handler.onNavigate("INSIGHTS")));
        list.add(new SpotlightEntry("Bütçe Limitleri Ekranına Git", "Kategori bazlı aylık harcama limitleri", "Görünüm", Theme.ACCENT_WARNING, VectorIcon.Type.BUDGET, () -> handler.onNavigate("BUDGET")));
        return list;
    }
}
