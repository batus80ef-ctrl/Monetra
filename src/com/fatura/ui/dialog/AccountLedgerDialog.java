package com.fatura.ui.dialog;

import com.fatura.model.AccountTransaction;
import com.fatura.model.WalletAccount;
import com.fatura.storage.CsvRepository;
import com.fatura.ui.Theme;
import com.fatura.ui.components.*;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;

/**
 * macOS Modal Sheet displaying real bank/card transaction ledger entries from hesap_hareketleri.csv.
 */
public class AccountLedgerDialog extends JDialog {
    public AccountLedgerDialog(Window owner, WalletAccount account, CsvRepository repository) {
        super(owner, "Hesap Hareketleri Ekstresi", ModalityType.APPLICATION_MODAL);

        setUndecorated(true);
        setBackground(new Color(0, 0, 0, 0));
        setLayout(new BorderLayout());

        ModernCard shell = new ModernCard(20);
        shell.setCornerRadius(16);
        shell.setCardBackground(Theme.MODAL_BG);
        shell.setCardBorderColor(Theme.GLASS_BORDER);
        shell.setBorderWidth(1);
        shell.setLayout(new BorderLayout(0, 12));

        // Header
        JPanel header = new JPanel(new BorderLayout(10, 0));
        header.setOpaque(false);

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setOpaque(false);
        left.add(VectorIcons.createAccentBadge(account.isCreditCard() ? VectorIcon.Type.CARD : VectorIcon.Type.WALLET,
                Theme.PRIMARY_BLUE, 30));

        JPanel titleStack = new JPanel(new GridLayout(2, 1, 0, 2));
        titleStack.setOpaque(false);
        JLabel lblTitle = new JLabel(account.getName() + " — Hesap Hareketleri");
        lblTitle.setFont(Theme.FONT_TITLE);
        lblTitle.setForeground(Theme.TEXT_PRIMARY);
        JLabel lblSub = new JLabel(account.getType() + " • Güncel Bakiye / Limit: " + Theme.displayCurrency(account.getBalance()));
        lblSub.setFont(Theme.FONT_SMALL);
        lblSub.setForeground(Theme.TEXT_SECONDARY);
        titleStack.add(lblTitle);
        titleStack.add(lblSub);
        left.add(titleStack);
        header.add(left, BorderLayout.WEST);

        shell.add(header, BorderLayout.NORTH);

        // Table
        String[] cols = {"Tarih / Saat", "İşlem Türü", "Açıklama", "Tutar", "Yeni Bakiye"};
        DefaultTableModel model = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };

        List<AccountTransaction> txs = repository.getTransactionsForAccount(account.getId());
        for (AccountTransaction tx : txs) {
            String sign = tx.getAmount() >= 0 ? "+" : "-";
            String amtText = Theme.isPrivacyMode()
                    ? "••••• ₺"
                    : sign + Theme.formatCurrency(Math.abs(tx.getAmount()));
            model.addRow(new Object[]{
                    tx.getFormattedTimestamp(),
                    tx.getType(),
                    tx.getDescription(),
                    amtText,
                    Theme.displayCurrency(tx.getBalanceAfter())
            });
        }

        JTable table = new JTable(model);
        table.setBackground(Theme.CARD_BG);
        table.setForeground(Theme.TEXT_PRIMARY);
        table.setGridColor(Theme.CARD_BORDER);
        table.setRowHeight(34);
        table.setFont(Theme.FONT_SMALL);
        table.setShowVerticalLines(false);
        table.setSelectionBackground(new Color(0x1E, 0x3A, 0x5F));
        table.setSelectionForeground(Theme.TEXT_PRIMARY);
        table.getTableHeader().setBackground(Theme.POPUP_BG);
        table.getTableHeader().setForeground(Theme.TEXT_SECONDARY);
        table.getTableHeader().setFont(Theme.FONT_SMALL_BOLD);
        table.getTableHeader().setPreferredSize(new Dimension(0, 34));
        table.getTableHeader().setReorderingAllowed(false);

        table.getColumnModel().getColumn(0).setPreferredWidth(120);
        table.getColumnModel().getColumn(1).setPreferredWidth(130);
        table.getColumnModel().getColumn(2).setPreferredWidth(280);
        table.getColumnModel().getColumn(3).setPreferredWidth(115);
        table.getColumnModel().getColumn(4).setPreferredWidth(115);

        table.getColumnModel().getColumn(3).setCellRenderer(new DefaultTableCellRenderer() {
            { setHorizontalAlignment(SwingConstants.RIGHT); }
            @Override
            public Component getTableCellRendererComponent(JTable t, Object val, boolean sel, boolean foc, int row, int col) {
                super.getTableCellRendererComponent(t, val, sel, foc, row, col);
                String s = String.valueOf(val);
                setBackground(sel ? t.getSelectionBackground() : (row % 2 == 0 ? Theme.CARD_BG : new Color(0x18, 0x22, 0x34)));
                setForeground(s.startsWith("+") ? Theme.ACCENT_GREEN : (s.startsWith("-") ? Theme.ACCENT_DANGER : Theme.TEXT_PRIMARY));
                setFont(Theme.FONT_SMALL_BOLD);
                setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 10));
                return this;
            }
        });
        table.getColumnModel().getColumn(4).setCellRenderer(new DefaultTableCellRenderer() {
            { setHorizontalAlignment(SwingConstants.RIGHT); }
            @Override
            public Component getTableCellRendererComponent(JTable t, Object val, boolean sel, boolean foc, int row, int col) {
                super.getTableCellRendererComponent(t, val, sel, foc, row, col);
                setBackground(sel ? t.getSelectionBackground() : (row % 2 == 0 ? Theme.CARD_BG : new Color(0x18, 0x22, 0x34)));
                setForeground(Theme.TEXT_SECONDARY);
                setFont(Theme.FONT_SMALL_BOLD);
                setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 10));
                return this;
            }
        });

        JComponent centerComp;
        if (txs.isEmpty()) {
            JPanel empty = new JPanel(new GridBagLayout());
            empty.setOpaque(false);
            JLabel lbl = new JLabel("Bu hesap için henüz hareket kaydı bulunmuyor.");
            lbl.setFont(Theme.FONT_BODY);
            lbl.setForeground(Theme.TEXT_MUTED);
            empty.add(lbl);
            centerComp = empty;
        } else {
            JScrollPane scroll = new JScrollPane(table);
            scroll.setBorder(BorderFactory.createLineBorder(Theme.CARD_BORDER, 1));
            scroll.getViewport().setBackground(Theme.CARD_BG);
            scroll.getVerticalScrollBar().setUI(new ModernScrollBarUI());
            centerComp = scroll;
        }
        shell.add(centerComp, BorderLayout.CENTER);

        // Footer
        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        JLabel lCount = new JLabel("Toplam " + txs.size() + " işlem kaydı (hesap_hareketleri.csv)");
        lCount.setFont(Theme.FONT_SMALL);
        lCount.setForeground(Theme.TEXT_MUTED);
        ModernButton btnClose = new ModernButton("Kapat", ModernButton.Style.PRIMARY);
        btnClose.addActionListener(e -> dispose());
        footer.add(lCount, BorderLayout.WEST);
        footer.add(btnClose, BorderLayout.EAST);
        shell.add(footer, BorderLayout.SOUTH);

        add(shell);
        setSize(800, 460);
        setLocationRelativeTo(owner);
        ModalSheetHelper.installEscapeClose(this, this::dispose);
    }

    public void showModal() {
        ModalSheetHelper.showDimmed(getOwner(), this);
    }
}
