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
import java.util.*;
import java.util.List;
import java.util.function.Consumer;

/**
 * Interactive 7-column (Pzt-Paz) Graphics2D Payment Calendar showing status-colored bill chips
 * on due dates and listing bills when a day is clicked.
 */
public class PaymentCalendarPanel extends JPanel {
    private static final String[] DAY_HEADERS = {"Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz"};

    private final CsvRepository repository;
    private final Consumer<Bill> onOpenBill;
    private YearMonth activeMonth;
    private LocalDate selectedDate;

    private final JLabel lblMonthTitle;
    private final CalendarGridCanvas gridCanvas;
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
        refreshDayDrawer();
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
}
