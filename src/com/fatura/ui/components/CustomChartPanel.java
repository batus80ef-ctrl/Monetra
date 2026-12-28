package com.fatura.ui.components;

import com.fatura.analytics.SmartAnalyzer;
import com.fatura.model.Category;

import javax.swing.*;
import java.awt.*;
import java.time.YearMonth;
import java.util.EnumMap;
import java.util.Map;

public class CustomChartPanel extends JPanel {
    private final DonutChartPanel donutChart;
    private final MonthlyTrendBarChartPanel trendChart;
    private final SmartAnalyzer analyzer;
    private YearMonth activePeriod;

    public CustomChartPanel(SmartAnalyzer analyzer) {
        this.analyzer = analyzer;
        setOpaque(false);
        setLayout(new GridLayout(1, 2, 16, 0));

        donutChart = new DonutChartPanel();
        trendChart = new MonthlyTrendBarChartPanel();
        trendChart.setOnHideRentChanged(hideRent -> refreshForPeriod(activePeriod));

        add(donutChart);
        add(trendChart);

        refresh();
    }

    private boolean diffMode = false;

    public DonutChartPanel getDonutChart() {
        return donutChart;
    }

    public MonthlyTrendBarChartPanel getTrendChart() {
        return trendChart;
    }

    public void setDiffMode(boolean diffMode) {
        this.diffMode = diffMode;
    }

    public void refresh() {
        if (analyzer != null) {
            refreshForPeriod(analyzer.getCurrentYearMonth());
        }
    }

    public void refreshTrendOnly() {
        if (analyzer != null) {
            boolean hideRent = trendChart.isHideRentSelected();
            trendChart.setDiffMode(diffMode);
            trendChart.setBarStats(analyzer.getMonthlyBarStats(5, hideRent));
        }
    }

    public void refreshForPeriod(YearMonth period) {
        if (analyzer != null) {
            this.activePeriod = period;
            boolean hideRent = trendChart.isHideRentSelected();

            Map<Category, Double> limits = new EnumMap<>(Category.class);
            for (Category cat : Category.values()) {
                limits.put(cat, analyzer.getBudgetLimit(cat));
            }
            donutChart.setBudgetLimits(limits);

            Map<Category, Double> catSpending = new EnumMap<>(Category.class);
            catSpending.putAll(analyzer.getCategorySpendingForPeriod(period));
            if (hideRent) {
                catSpending.remove(Category.KIRA);
            }
            donutChart.setData(catSpending);

            YearMonth basePrev = (period != null) ? period.minusMonths(1) : analyzer.getCurrentYearMonth().minusMonths(1);
            if (diffMode) {
                Map<Category, Double> prevSpending = new EnumMap<>(Category.class);
                prevSpending.putAll(analyzer.getCategorySpendingForPeriod(basePrev));
                if (hideRent) {
                    prevSpending.remove(Category.KIRA);
                }
                donutChart.setDiffData(true, prevSpending);
            } else {
                donutChart.setDiffData(false, null);
            }
            refreshTrendOnly();
        }
    }
}
