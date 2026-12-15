package com.fatura.ui.components;

import com.fatura.analytics.SmartAnalyzer;
import com.fatura.model.Bill;
import com.fatura.storage.CsvRepository;
import com.fatura.ui.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;

/**
 * Interactive 7-column (Pzt-Paz) Graphics2D Payment Calendar paired with a
 * GitHub-style Rolling Spending Intensity Heatmap ("Harcama Isı Haritası") &
 * "No-Spend Day" streak badge.
 */
public class PaymentCalendarPanel extends JPanel {
    private static final String[] DAY_HEADERS = {"Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz"};
    private static final DateTimeFormatter TR_SHORT_DATE = DateTimeFormatter.ofPattern("dd MMM yyyy", Theme.TR_LOCALE);

    private final CsvRepository repository;
    private final Consumer<Bill> onOpenBill;
    private YearMonth activeMonth;
    private LocalDate selectedDate;

    private final JLabel lblMonthTitle;
    private final CalendarGridCanvas gridCanvas;
    private final SpendingHeatmapCanvas heatmapCanvas;
    private final JLabel lblNoSpendStreak;
    private final JPanel dayDetailList;
    private final JLabel lblSelectedDayTitle;

    public PaymentCalendarPanel(CsvRepository repository, Consumer<Bill> onOpenBill) {
        this.repository = repository;
        this.onOpenBill = onOpenBill;
        this.activeMonth = YearMonth.now();
        this.selectedDate = LocalDate.now();

        setOpaque(false);
        setLayout(new BorderLayout(12, 0));

        // Left: Monthly Calendar Card
        GlassCard calCard = new GlassCard(14);
        calCard.setCornerRadius(16);
        calCard.setLayout(new BorderLayout(0, 10));

        JPanel navRow = new JPanel(new BorderLayout());
        navRow.setOpaque(false);

        JPanel leftTitle = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        leftTitle.setOpaque(false);
        leftTitle.add(new VectorIcon(VectorIcon.Type.CALENDAR, 18, Theme.PRIMARY_BLUE));
        lblMonthTitle = new JLabel("Kasım 2026");
        lblMonthTitle.setFont(Theme.FONT_SUBTITLE);
        lblMonthTitle.setForeground(Theme.TEXT_PRIMARY);
        leftTitle.add(lblMonthTitle);
        navRow.add(leftTitle, BorderLayout.WEST);

        JPanel navBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        navBtns.setOpaque(false);
        ModernButton btnPrev = new ModernButton("< Önceki", ModernButton.Style.GHOST);
        btnPrev.setFont(Theme.FONT_SMALL_BOLD);
        btnPrev.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
        btnPrev.addActionListener(e -> setMonth(activeMonth.minusMonths(1)));

        ModernButton btnNext = new ModernButton("Sonraki >", ModernButton.Style.GHOST);
        btnNext.setFont(Theme.FONT_SMALL_BOLD);
        btnNext.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
        btnNext.addActionListener(e -> setMonth(activeMonth.plusMonths(1)));

        navBtns.add(btnPrev);
        navBtns.add(btnNext);
        navRow.add(navBtns, BorderLayout.EAST);
        calCard.add(navRow, BorderLayout.NORTH);

        gridCanvas = new CalendarGridCanvas();
        calCard.add(gridCanvas, BorderLayout.CENTER);

        // Bottom inside calCard: GitHub-style Spending Intensity Heatmap & No-Spend Streak
        JPanel heatmapWrap = new JPanel(new BorderLayout(0, 6));
        heatmapWrap.setOpaque(false);
        heatmapWrap.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.CARD_BORDER));

        JPanel hmHeader = new JPanel(new BorderLayout());
        hmHeader.setOpaque(false);
        hmHeader.setBorder(BorderFactory.createEmptyBorder(8, 2, 0, 2));

        JLabel hmTitle = new JLabel("Harcama Isı Haritası (Son 20 Hafta)");
        hmTitle.setFont(Theme.FONT_SMALL_BOLD);
        hmTitle.setForeground(Theme.TEXT_PRIMARY);

        lblNoSpendStreak = new JLabel("Harcamasız Gün Serisi: 0 gün");
        lblNoSpendStreak.setFont(Theme.FONT_SMALL_BOLD);
        lblNoSpendStreak.setForeground(Theme.ACCENT_GREEN);

        hmHeader.add(hmTitle, BorderLayout.WEST);
        hmHeader.add(lblNoSpendStreak, BorderLayout.EAST);
        heatmapWrap.add(hmHeader, BorderLayout.NORTH);

        heatmapCanvas = new SpendingHeatmapCanvas();
        heatmapWrap.add(heatmapCanvas, BorderLayout.CENTER);
        calCard.add(heatmapWrap, BorderLayout.SOUTH);

        add(calCard, BorderLayout.CENTER);

        // Right: Selected Day Details Drawer
        GlassCard detailCard = new GlassCard(14);
        detailCard.setCornerRadius(16);
        detailCard.setPreferredSize(new Dimension(285, 0));
        detailCard.setLayout(new BorderLayout(0, 10));

        lblSelectedDayTitle = new JLabel("Seçili Gün");
        lblSelectedDayTitle.setFont(Theme.FONT_SUBTITLE);
        lblSelectedDayTitle.setForeground(Theme.TEXT_PRIMARY);
        detailCard.add(lblSelectedDayTitle, BorderLayout.NORTH);

        dayDetailList = new JPanel();
        dayDetailList.setOpaque(false);
        dayDetailList.setLayout(new BoxLayout(dayDetailList, BoxLayout.Y_AXIS));

        JScrollPane detailScroll = new JScrollPane(dayDetailList);
        detailScroll.setOpaque(false);
        detailScroll.getViewport().setOpaque(false);
        detailScroll.setBorder(null);
        detailScroll.getVerticalScrollBar().setUI(new ModernScrollBarUI());
        detailCard.add(detailScroll, BorderLayout.CENTER);

        add(detailCard, BorderLayout.EAST);
        refresh();
    }

    public void setMonth(YearMonth ym) {
        if (ym == null) return;
        this.activeMonth = ym;
        if (selectedDate == null || !YearMonth.from(selectedDate).equals(ym)) {
            this.selectedDate = ym.atDay(1);
        }
        refresh();
    }

    public YearMonth getActiveMonth() {
        return activeMonth;
    }

    public void refresh() {
        if (repository == null) return;
        String title = activeMonth.format(SmartAnalyzer.MONTH_FULL_FORMATTER);
        lblMonthTitle.setText(title.substring(0, 1).toUpperCase(Theme.TR_LOCALE) + title.substring(1));

        // If selectedDate has no bills yet on first load, pick first day with a bill in activeMonth
        List<Bill> monthBills = getMonthBills();
        if (selectedDate == null || !YearMonth.from(selectedDate).equals(activeMonth)) {
            selectedDate = monthBills.isEmpty() ? activeMonth.atDay(1) : monthBills.get(0).getEffectiveBusinessDueDate();
        }
        gridCanvas.repaint();
        heatmapCanvas.repaint();
        refreshNoSpendStreakBadge();
        refreshDayDrawer();
    }

    public int calculateLongestNoSpendStreakInMonth(YearMonth ym) {
        if (repository == null || ym == null) return 0;
        Set<LocalDate> spendDays = new HashSet<>();
        for (Bill b : repository.getBills()) {
            LocalDate d = b.getEffectiveBusinessDueDate();
            if (d != null && YearMonth.from(d).equals(ym) && b.getAmount() > 0) {
                spendDays.add(d);
            }
        }
        int best = 0;
        int cur = 0;
        int days = ym.lengthOfMonth();
        for (int i = 1; i <= days; i++) {
            LocalDate d = ym.atDay(i);
            if (!spendDays.contains(d)) {
                cur++;
                if (cur > best) best = cur;
            } else {
                cur = 0;
            }
        }
        return best;
    }

    private void refreshNoSpendStreakBadge() {
        int streak = calculateLongestNoSpendStreakInMonth(activeMonth);
        lblNoSpendStreak.setText("Harcamasız Gün Serisi (No-Spend): " + streak + " gün");
        lblNoSpendStreak.setForeground(streak >= 7 ? Theme.ACCENT_GREEN : Theme.PRIMARY_BLUE);
    }

    private List<Bill> getMonthBills() {
        List<Bill> res = new ArrayList<>();
        for (Bill b : repository.getBills()) {
            LocalDate effDate = b.getEffectiveBusinessDueDate();
            if (effDate != null && YearMonth.from(effDate).equals(activeMonth)) {
                res.add(b);
            }
        }
        res.sort(Comparator.comparing(Bill::getEffectiveBusinessDueDate));
        return res;
    }

    private void refreshDayDrawer() {
        dayDetailList.removeAll();
        if (selectedDate == null) return;

        lblSelectedDayTitle.setText(selectedDate.format(Bill.DATE_FORMATTER) + " Faturaları");

        List<Bill> dayBills = new ArrayList<>();
        for (Bill b : repository.getBills()) {
            if (selectedDate.equals(b.getEffectiveBusinessDueDate())) {
                dayBills.add(b);
            }
        }

        if (dayBills.isEmpty()) {
            JLabel empty = new JLabel("Bu günde planlı fatura yok.");
            empty.setFont(Theme.FONT_SMALL);
            empty.setForeground(Theme.TEXT_MUTED);
            dayDetailList.add(empty);
        } else {
            for (Bill b : dayBills) {
                String eff = b.getEffectiveStatus();
                Color stColor = Bill.STATUS_PAID.equals(eff) ? Theme.ACCENT_GREEN
                        : (Bill.STATUS_OVERDUE.equals(eff) ? Theme.ACCENT_DANGER : Theme.PRIMARY_BLUE);

                GlassCard item = new GlassCard(10);
                item.setCornerRadius(12);
                item.setHoverEnabled(true);
                item.setCardBorderColor(VisualKit.withAlpha(stColor, 110));
                item.setMaximumSize(new Dimension(Integer.MAX_VALUE, 74));
                item.setLayout(new BorderLayout(8, 3));
                item.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

                item.add(VectorIcons.createCategoryBadge(b.getCategory(), 24), BorderLayout.WEST);

                JPanel info = new JPanel(new GridLayout(2, 1, 0, 2));
                info.setOpaque(false);
                JLabel lt = new JLabel(b.getTitle());
                lt.setFont(Theme.FONT_BODY_BOLD);
                lt.setForeground(Theme.TEXT_PRIMARY);
                String shiftNote = b.isShiftedToBusinessDay() ? " • İş gününe kaydı" : "";
                JLabel ls = new JLabel(Theme.displayCurrency(b.getAmount()) + "  •  " + eff + shiftNote);
                ls.setFont(Theme.FONT_SMALL_BOLD);
                ls.setForeground(stColor);
                info.add(lt);
                info.add(ls);
                item.add(info, BorderLayout.CENTER);

                item.addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseClicked(MouseEvent e) {
                        if (onOpenBill != null) onOpenBill.accept(b);
                    }
                });

                dayDetailList.add(item);
                dayDetailList.add(Box.createVerticalStrut(6));
            }
        }
        dayDetailList.revalidate();
        dayDetailList.repaint();
    }

    private class CalendarGridCanvas extends JComponent {
        CalendarGridCanvas() {
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    LocalDate clicked = hitTestDate(e.getPoint());
                    if (clicked != null) {
                        selectedDate = clicked;
                        repaint();
                        refreshDayDrawer();
                    }
                }
            });
        }

        private LocalDate hitTestDate(Point p) {
            int w = getWidth();
            int h = getHeight();
            int headerH = 28;
            int cols = 7;
            int rows = 6;
            double cellW = (double) w / cols;
            double cellH = (double) (h - headerH) / rows;
            if (p.y < headerH || cellW <= 0 || cellH <= 0) return null;

            int c = (int) (p.x / cellW);
            int r = (int) ((p.y - headerH) / cellH);
            int idx = r * cols + c;

            LocalDate first = activeMonth.atDay(1);
            int leadOffset = first.getDayOfWeek().getValue() - DayOfWeek.MONDAY.getValue();
            int dayNum = idx - leadOffset + 1;
            if (dayNum >= 1 && dayNum <= activeMonth.lengthOfMonth()) {
                return activeMonth.atDay(dayNum);
            }
            return null;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            VisualKit.applyQualityHints(g2);

            int w = getWidth();
            int h = getHeight();
            int headerH = 28;
            int cols = 7;
            int rows = 6;
            double cellW = (double) w / cols;
            double cellH = (double) (h - headerH) / rows;
            if (cellW < 20 || cellH < 20) {
                g2.dispose();
                return;
            }

            // Day headers
            g2.setFont(Theme.FONT_SMALL_BOLD);
            g2.setColor(Theme.TEXT_SECONDARY);
            FontMetrics fmH = g2.getFontMetrics();
            for (int c = 0; c < cols; c++) {
                int cx = (int) Math.round(c * cellW + cellW / 2.0);
                String lbl = DAY_HEADERS[c];
                g2.drawString(lbl, cx - fmH.stringWidth(lbl) / 2, 18);
            }

            Map<LocalDate, List<Bill>> byDate = new HashMap<>();
            for (Bill b : getMonthBills()) {
                byDate.computeIfAbsent(b.getEffectiveBusinessDueDate(), k -> new ArrayList<>()).add(b);
            }

            LocalDate first = activeMonth.atDay(1);
            int leadOffset = first.getDayOfWeek().getValue() - DayOfWeek.MONDAY.getValue();
            int daysInMonth = activeMonth.lengthOfMonth();

            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    int idx = r * cols + c;
                    int dayNum = idx - leadOffset + 1;

                    int x = (int) Math.round(c * cellW) + 3;
                    int y = headerH + (int) Math.round(r * cellH) + 3;
                    int cw = (int) Math.round(cellW) - 6;
                    int ch = (int) Math.round(cellH) - 6;

                    if (dayNum < 1 || dayNum > daysInMonth) {
                        g2.setColor(VisualKit.withAlpha(Theme.SURFACE_SUB, 120));
                        g2.fillRoundRect(x, y, cw, ch, 10, 10);
                        continue;
                    }

                    LocalDate date = activeMonth.atDay(dayNum);
                    boolean isSel = date.equals(selectedDate);
                    List<Bill> dayBills = byDate.getOrDefault(date, Collections.emptyList());

                    g2.setColor(isSel ? VisualKit.withAlpha(Theme.PRIMARY_BLUE, Theme.isLightMode() ? 28 : 42) : Theme.CARD_BG);
                    g2.fillRoundRect(x, y, cw, ch, 10, 10);

                    g2.setColor(isSel ? Theme.PRIMARY_BLUE : Theme.CARD_BORDER);
                    g2.setStroke(new BasicStroke(isSel ? 1.5f : 1.0f));
                    g2.drawRoundRect(x, y, cw - 1, ch - 1, 10, 10);

                    g2.setFont(Theme.FONT_SMALL_BOLD);
                    g2.setColor(isSel ? Theme.PRIMARY_BLUE : Theme.TEXT_PRIMARY);
                    g2.drawString(String.valueOf(dayNum), x + 7, y + 16);

                    // Draw bill status chips inside day cell
                    int chipY = y + 22;
                    for (int bi = 0; bi < Math.min(2, dayBills.size()); bi++) {
                        if (chipY + 14 > y + ch - 2) break;
                        Bill b = dayBills.get(bi);
                        String eff = b.getEffectiveStatus();
                        Color stColor = Bill.STATUS_PAID.equals(eff) ? Theme.ACCENT_GREEN
                                : (Bill.STATUS_OVERDUE.equals(eff) ? Theme.ACCENT_DANGER : Theme.PRIMARY_BLUE);

                        g2.setColor(VisualKit.withAlpha(stColor, 42));
                        g2.fillRoundRect(x + 5, chipY, cw - 10, 14, 6, 6);
                        g2.setColor(stColor);
                        g2.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 9));
                        String shortName = b.getCategory().getDisplayName();
                        g2.drawString(shortName, x + 8, chipY + 10);
                        chipY += 16;
                    }
                    if (dayBills.size() > 2 && chipY + 10 <= y + ch) {
                        g2.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 9));
                        g2.setColor(Theme.TEXT_MUTED);
                        g2.drawString("+" + (dayBills.size() - 2) + " daha", x + 8, chipY + 8);
                    }
                }
            }
            g2.dispose();
        }
    }

    /**
     * GitHub-style rolling 20-week Spending Intensity Heatmap.
     */
    private class SpendingHeatmapCanvas extends JPanel {
        private static final int WEEKS = 20;
        private LocalDate hoveredDate = null;
        private Point hoverPt = null;

        SpendingHeatmapCanvas() {
            setOpaque(false);
            setPreferredSize(new Dimension(0, 130));
            MouseAdapter adapter = new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    hoverPt = e.getPoint();
                    hoveredDate = resolveDateAt(e.getPoint());
                    setCursor(Cursor.getPredefinedCursor(hoveredDate != null ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hoveredDate = null;
                    hoverPt = null;
                    setCursor(Cursor.getDefaultCursor());
                    repaint();
                }

                @Override
                public void mouseClicked(MouseEvent e) {
                    LocalDate clicked = resolveDateAt(e.getPoint());
                    if (clicked != null) {
                        activeMonth = YearMonth.from(clicked);
                        selectedDate = clicked;
                        refresh();
                    }
                }
            };
            addMouseMotionListener(adapter);
            addMouseListener(adapter);
        }

        private LocalDate resolveAnchorEndDate() {
            LocalDate end = activeMonth != null ? activeMonth.atEndOfMonth() : LocalDate.now();
            while (end.getDayOfWeek() != DayOfWeek.SUNDAY) {
                end = end.plusDays(1);
            }
            return end;
        }

        private LocalDate resolveDateAt(Point p) {
            if (p == null) return null;
            int w = getWidth();
            int h = getHeight();
            int leftPad = 30;
            int gridW = Math.max(120, w - leftPad - 10);
            int maxFromH = Math.max(8, ((h - 30) / 7) - 3);
            int cellSize = Math.max(8, Math.min(maxFromH, Math.min(12, (gridW / WEEKS) - 3)));
            int gap = 3;
            int step = cellSize + gap;
            int totalColsW = WEEKS * step - gap;
            int startX = leftPad + Math.max(0, (gridW - totalColsW) / 2);
            int startY = 6;

            int col = (p.x - startX) / step;
            int row = (p.y - startY) / step;
            if (col < 0 || col >= WEEKS || row < 0 || row >= 7) return null;

            LocalDate endSunday = resolveAnchorEndDate();
            LocalDate firstMonday = endSunday.minusWeeks(WEEKS - 1).with(DayOfWeek.MONDAY);
            return firstMonday.plusWeeks(col).plusDays(row);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            VisualKit.applyQualityHints(g2);

            Map<LocalDate, Double> dailyTotals = new HashMap<>();
            Map<LocalDate, Integer> dailyCounts = new HashMap<>();
            Map<LocalDate, Boolean> hasDueWarning = new HashMap<>();
            if (repository != null) {
                for (Bill b : repository.getBills()) {
                    LocalDate d = b.getEffectiveBusinessDueDate();
                    if (d != null) {
                        dailyTotals.merge(d, b.getAmount(), Double::sum);
                        dailyCounts.merge(d, 1, Integer::sum);
                        if (!b.isPaid()) hasDueWarning.put(d, true);
                    }
                }
            }

            int w = getWidth();
            int h = getHeight();
            int leftPad = 30;
            int gridW = Math.max(120, w - leftPad - 10);
            int maxFromH = Math.max(8, ((h - 30) / 7) - 3);
            int cellSize = Math.max(8, Math.min(maxFromH, Math.min(12, (gridW / WEEKS) - 3)));
            int gap = 3;
            int step = cellSize + gap;
            int totalColsW = WEEKS * step - gap;
            int startX = leftPad + Math.max(0, (gridW - totalColsW) / 2);
            int startY = 6;

            g2.setFont(new Font(Theme.FONT_FAMILY, Font.PLAIN, 9));
            g2.setColor(Theme.TEXT_MUTED);
            String[] rLabels = {"Pzt", "", "Çar", "", "Cum", "", "Paz"};
            for (int r = 0; r < 7; r++) {
                if (!rLabels[r].isEmpty()) {
                    g2.drawString(rLabels[r], Math.max(2, startX - 24), startY + r * step + cellSize - 1);
                }
            }

            LocalDate endSunday = resolveAnchorEndDate();
            LocalDate firstMonday = endSunday.minusWeeks(WEEKS - 1).with(DayOfWeek.MONDAY);

            for (int col = 0; col < WEEKS; col++) {
                for (int row = 0; row < 7; row++) {
                    LocalDate cellDate = firstMonday.plusWeeks(col).plusDays(row);
                    int x = startX + col * step;
                    int y = startY + row * step;

                    double amt = dailyTotals.getOrDefault(cellDate, 0.0);
                    Color cellCol;
                    if (amt <= 0.01) {
                        cellCol = Theme.isLightMode() ? new Color(0xE2, 0xE8, 0xF0) : new Color(0x16, 0x20, 0x33);
                    } else if (amt < 600.0) {
                        cellCol = VisualKit.withAlpha(Theme.ACCENT_GREEN, 130);
                    } else if (amt < 1500.0) {
                        cellCol = Theme.ACCENT_GREEN;
                    } else if (amt < 5000.0) {
                        cellCol = Theme.ACCENT_WARNING;
                    } else {
                        cellCol = Theme.ACCENT_DANGER;
                    }

                    g2.setColor(cellCol);
                    g2.fillRoundRect(x, y, cellSize, cellSize, 3, 3);

                    if (Boolean.TRUE.equals(hasDueWarning.get(cellDate))) {
                        g2.setColor(Theme.PRIMARY_BLUE);
                        g2.drawRoundRect(x, y, cellSize - 1, cellSize - 1, 3, 3);
                    }
                    if (cellDate.equals(selectedDate) || cellDate.equals(hoveredDate)) {
                        g2.setColor(Theme.TEXT_PRIMARY);
                        g2.drawRoundRect(x - 1, y - 1, cellSize + 1, cellSize + 1, 4, 4);
                    }
                }
            }

            // Bottom intensity legend placed cleanly below row 6
            int legY = Math.min(h - 4, startY + 7 * step + 15);
            g2.setFont(new Font(Theme.FONT_FAMILY, Font.PLAIN, 10));
            g2.setColor(Theme.TEXT_MUTED);
            g2.drawString("Yoğunluk: Az", startX, legY);
            Color[] palette = {
                    Theme.isLightMode() ? new Color(0xE2, 0xE8, 0xF0) : new Color(0x16, 0x20, 0x33),
                    VisualKit.withAlpha(Theme.ACCENT_GREEN, 130),
                    Theme.ACCENT_GREEN,
                    Theme.ACCENT_WARNING,
                    Theme.ACCENT_DANGER
            };
            int lx = startX + 76;
            for (Color c : palette) {
                g2.setColor(c);
                g2.fillRoundRect(lx, legY - 9, 10, 10, 3, 3);
                lx += 14;
            }
            g2.setColor(Theme.TEXT_MUTED);
            g2.drawString("Çok  •  Güne tıklayarak faturaya gidin", lx + 4, legY);

            if (hoveredDate != null && hoverPt != null) {
                double amt = dailyTotals.getOrDefault(hoveredDate, 0.0);
                int cnt = dailyCounts.getOrDefault(hoveredDate, 0);
                String t1 = hoveredDate.format(TR_SHORT_DATE);
                String t2 = cnt > 0
                        ? cnt + " fatura • " + Theme.displayCurrency(amt)
                        : "Harcamasız Gün (0,00 ₺)";
                g2.setFont(Theme.FONT_SMALL_BOLD);
                FontMetrics fm = g2.getFontMetrics();
                int bw = Math.max(fm.stringWidth(t1), fm.stringWidth(t2)) + 20;
                int bh = 38;
                int tx = Math.min(w - bw - 6, Math.max(6, hoverPt.x + 10));
                int ty = Math.max(4, hoverPt.y - bh - 6);
                g2.setColor(Theme.POPUP_BG);
                g2.fillRoundRect(tx, ty, bw, bh, 8, 8);
                g2.setColor(Theme.PRIMARY_BLUE);
                g2.drawRoundRect(tx, ty, bw - 1, bh - 1, 8, 8);
                g2.setColor(Theme.TEXT_PRIMARY);
                g2.drawString(t1, tx + 9, ty + 15);
                g2.setFont(Theme.FONT_SMALL);
                g2.setColor(cnt > 0 ? Theme.ACCENT_WARNING : Theme.ACCENT_GREEN);
                g2.drawString(t2, tx + 9, ty + 30);
            }

            g2.dispose();
        }
    }
}
