package com.fatura.ui;

import com.fatura.analytics.SmartAnalyzer;
import com.fatura.model.Bill;
import com.fatura.storage.CsvRepository;
import com.fatura.storage.ExchangeRateService;
import com.fatura.ui.components.AppIconFactory;
import com.fatura.ui.components.GlassCard;
import com.fatura.ui.components.VectorIcon;
import com.fatura.ui.components.VisualKit;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.Locale;

/**
 * Compact Always-On-Top Floating Desktop Mini-HUD Widget (v3.5 Pro).
 * Uses an unowned JWindow so it stays visible even when MainFrame is minimized to Tray.
 * Displays:
 * - Today's Remaining Daily Limit (Safe-to-Spend)
 * - Next Upcoming Bill countdown (or overdue warning)
 * - Live FX tickers (USD / EUR / Gold)
 */
public class MiniHudFrame extends JWindow {
    private final CsvRepository repository;
    private final SmartAnalyzer analyzer;
    private final Runnable onRestoreMain;

    private final JLabel lblDailyLimitVal;
    private final JLabel lblNextBillTitle;
    private final JLabel lblNextBillCountdown;
    private final JLabel lblFxTicker;

    private Point dragOffset = null;

    public MiniHudFrame(CsvRepository repository, SmartAnalyzer analyzer, Runnable onRestoreMain) {
        this.repository = repository;
        this.analyzer = analyzer;
        this.onRestoreMain = onRestoreMain;

        setAlwaysOnTop(true);
        setBackground(new Color(0, 0, 0, 0));
        setLayout(new BorderLayout());

        GlassCard card = new GlassCard(12);
        card.setCornerRadius(16);
        card.setCardBackground(VisualKit.withAlpha(Theme.MODAL_BG, Theme.isLightMode() ? 242 : 232));
        card.setCardBorderColor(Theme.PRIMARY_BLUE);
        card.setBorderWidth(1);
        card.setBottomGlowColor(Theme.PRIMARY_BLUE);
        card.setLayout(new BorderLayout(0, 8));

        // Top Bar: Monetra mini badge + Title + Restore + Close
        JPanel topBar = new JPanel(new BorderLayout(6, 0));
        topBar.setOpaque(false);

        JPanel leftBrand = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        leftBrand.setOpaque(false);
        final Image badge = AppIconFactory.createAppIcon(18);
        JComponent ico = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Theme.setupAntiAliasing(g);
                g.drawImage(badge, 0, 0, 18, 18, null);
            }
        };
        ico.setPreferredSize(new Dimension(18, 18));
        JLabel lblTitle = new JLabel("Monetra Mini-HUD");
        lblTitle.setFont(Theme.FONT_SMALL_BOLD);
        lblTitle.setForeground(Theme.TEXT_PRIMARY);
        leftBrand.add(ico);
        leftBrand.add(lblTitle);
        topBar.add(leftBrand, BorderLayout.WEST);

        JPanel rightBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        rightBtns.setOpaque(false);

        JLabel btnRestore = new JLabel("Aç");
        btnRestore.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 10));
        btnRestore.setForeground(Theme.PRIMARY_BLUE);
        btnRestore.setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 6));
        btnRestore.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btnRestore.setToolTipText("Ana pencereyi öne getir");
        btnRestore.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (onRestoreMain != null) onRestoreMain.run();
            }
        });

        JLabel btnClose = new JLabel("×");
        btnClose.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 14));
        btnClose.setForeground(Theme.TEXT_MUTED);
        btnClose.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 4));
        btnClose.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btnClose.setToolTipText("Mini-HUD'u kapat (Ctrl+M)");
        btnClose.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                setVisible(false);
            }
        });

        rightBtns.add(btnRestore);
        rightBtns.add(btnClose);
        topBar.add(rightBtns, BorderLayout.EAST);
        card.add(topBar, BorderLayout.NORTH);

        // Center Metrics Stack
        JPanel body = new JPanel(new GridLayout(3, 1, 0, 6));
        body.setOpaque(false);

        // Row 1: Daily Remaining Limit
        JPanel rowLimit = new JPanel(new BorderLayout(8, 0));
        rowLimit.setOpaque(false);
        JPanel limitLblWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        limitLblWrap.setOpaque(false);
        limitLblWrap.add(new VectorIcon(VectorIcon.Type.WALLET, 13, Theme.ACCENT_GREEN));
        JLabel lLim = new JLabel("Günlük Limit:");
        lLim.setFont(Theme.FONT_SMALL);
        lLim.setForeground(Theme.TEXT_SECONDARY);
        limitLblWrap.add(lLim);
        lblDailyLimitVal = new JLabel("-");
        lblDailyLimitVal.setFont(Theme.FONT_BODY_BOLD);
        lblDailyLimitVal.setForeground(Theme.PRIMARY_BLUE);
        lblDailyLimitVal.setHorizontalAlignment(SwingConstants.RIGHT);
        rowLimit.add(limitLblWrap, BorderLayout.WEST);
        rowLimit.add(lblDailyLimitVal, BorderLayout.EAST);

        // Row 2: Next Upcoming Bill countdown
        JPanel rowNext = new JPanel(new BorderLayout(8, 0));
        rowNext.setOpaque(false);
        JPanel nextLblWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        nextLblWrap.setOpaque(false);
        nextLblWrap.add(new VectorIcon(VectorIcon.Type.CALENDAR, 13, Theme.ACCENT_WARNING));
        lblNextBillTitle = new JLabel("Sıradaki Vade");
        lblNextBillTitle.setFont(Theme.FONT_SMALL);
        lblNextBillTitle.setForeground(Theme.TEXT_SECONDARY);
        nextLblWrap.add(lblNextBillTitle);
        lblNextBillCountdown = new JLabel("-");
        lblNextBillCountdown.setFont(Theme.FONT_SMALL_BOLD);
        lblNextBillCountdown.setForeground(Theme.ACCENT_WARNING);
        lblNextBillCountdown.setHorizontalAlignment(SwingConstants.RIGHT);
        rowNext.add(nextLblWrap, BorderLayout.WEST);
        rowNext.add(lblNextBillCountdown, BorderLayout.EAST);

        // Row 3: Live FX Rates
        JPanel rowFx = new JPanel(new BorderLayout());
        rowFx.setOpaque(false);
        rowFx.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.CARD_BORDER));
        lblFxTicker = new JLabel("USD • EUR • Altın", SwingConstants.CENTER);
        lblFxTicker.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 11));
        lblFxTicker.setForeground(Theme.TEXT_MUTED);
        lblFxTicker.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));
        rowFx.add(lblFxTicker, BorderLayout.CENTER);

        body.add(rowLimit);
        body.add(rowNext);
        body.add(rowFx);
        card.add(body, BorderLayout.CENTER);

        // Dragging support on the entire Mini-HUD card
        MouseAdapter dragger = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) {
                    dragOffset = e.getPoint();
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (dragOffset != null) {
                    Point p = e.getLocationOnScreen();
                    setLocation(p.x - dragOffset.x, p.y - dragOffset.y);
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                dragOffset = null;
            }
        };
        card.addMouseListener(dragger);
        card.addMouseMotionListener(dragger);

        add(card, BorderLayout.CENTER);
        setSize(324, 152);
        positionBottomRight();
        refresh();
    }

    public void positionBottomRight() {
        if (GraphicsEnvironment.isHeadless()) return;
        Rectangle max = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setLocation(Math.max(12, max.x + max.width - getWidth() - 20),
                Math.max(12, max.y + max.height - getHeight() - 20));
    }

    public void refresh() {
        if (analyzer == null || repository == null) return;
        double daily = analyzer.getSafeToSpendDaily(analyzer.getCurrentYearMonth());
        lblDailyLimitVal.setText(Theme.displayCurrency(daily) + " / gün");
        lblDailyLimitVal.setForeground(daily > 0 ? Theme.ACCENT_GREEN : Theme.ACCENT_DANGER);

        LocalDate today = LocalDate.now();
        Bill nextBill = repository.getBills().stream()
                .filter(b -> !b.isPaid() && b.getDueDate() != null)
                .min(Comparator.comparing(Bill::getDueDate))
                .orElse(null);

        if (nextBill != null) {
            long days = ChronoUnit.DAYS.between(today, nextBill.getDueDate());
            String tName = nextBill.getTitle();
            if (tName.length() > 16) tName = tName.substring(0, 15) + "…";
            lblNextBillTitle.setText(tName);
            if (days < 0) {
                lblNextBillCountdown.setText("GECİKTİ (" + Math.abs(days) + "g) • " + Theme.displayCurrency(nextBill.getAmount()));
                lblNextBillCountdown.setForeground(Theme.ACCENT_DANGER);
            } else if (days == 0) {
                lblNextBillCountdown.setText("BUGÜN SON • " + Theme.displayCurrency(nextBill.getAmount()));
                lblNextBillCountdown.setForeground(Theme.ACCENT_WARNING);
            } else {
                lblNextBillCountdown.setText(days + " gün • " + Theme.displayCurrency(nextBill.getAmount()));
                lblNextBillCountdown.setForeground(Theme.PRIMARY_BLUE);
            }
        } else {
            lblNextBillTitle.setText("Bekleyen Fatura Yok");
            lblNextBillCountdown.setText("Tümü Ödendi");
            lblNextBillCountdown.setForeground(Theme.ACCENT_GREEN);
        }

        ExchangeRateService fx = repository.getExchangeRateService();
        lblFxTicker.setText(String.format(Locale.forLanguageTag("tr-TR"),
                "USD ₺%.2f  •  EUR ₺%.2f  •  Altın ₺%.0f",
                fx.getUsdToTry(), fx.getEurToTry(), fx.getGoldGramTry()));
        repaint();
    }
}
