package com.fatura.analytics;

import com.fatura.model.Category;

public class CategoryBudgetStatus {
    public enum Level {
        NORMAL,
        WARNING, // >= 80% for variable categories
        DANGER   // > 100% for any category
    }

    private final Category category;
    private final double spent;
    private final double limit;
    private final double percentage;
    private final Level level;

    public CategoryBudgetStatus(Category category, double spent, double limit) {
        this.category = category;
        this.spent = spent;
        this.limit = limit;

        if (limit > 0) {
            this.percentage = (spent / limit) * 100.0;
        } else {
            this.percentage = (spent > 0) ? 100.0 : 0.0;
        }

        boolean exceeded = (limit > 0 && this.percentage > 100.0) || (limit <= 0 && spent > 0);
        if (exceeded) {
            this.level = Level.DANGER;
        } else if (!category.isFixedCost() && this.percentage >= 80.0) {
            this.level = Level.WARNING;
        } else {
            this.level = Level.NORMAL;
        }
    }

    public Category getCategory() {
        return category;
    }

    public double getSpent() {
        return spent;
    }

    public double getLimit() {
        return limit;
    }

    public double getPercentage() {
        return percentage;
    }

    public Level getLevel() {
        return level;
    }

    public boolean isFixedCategory() {
        return category != null && category.isFixedCost();
    }

    public double getRemaining() {
        return Math.max(0.0, limit - spent);
    }

    public double getOverrun() {
        return Math.max(0.0, spent - limit);
    }
}
