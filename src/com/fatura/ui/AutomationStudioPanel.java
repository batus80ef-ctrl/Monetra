package com.fatura.ui;

import com.fatura.analytics.SmartAnalyzer;
import com.fatura.model.AutomationRule;
import com.fatura.model.Bill;
import com.fatura.model.SavingsGoal;
import com.fatura.storage.CsvRepository;
import com.fatura.ui.components.*;

import javax.swing.*;
import java.awt.*;
import java.time.YearMonth;
import java.util.List;

/**
 * 'If-This-Then-That' No-Code Smart Financial Automation Studio (v4.0 Ultra).
 * Users can toggle, create, evaluate, and delete rules saved in otomasyon_kurallari.csv.
 */
public class AutomationStudioPanel extends JPanel {
    private final CsvRepository repository;
    private final SmartAnalyzer analyzer;
    private final Frame ownerFrame;

    private final ViewportWidthPanel rulesList;
    private final JLabel lblRuleStats;
    private final ModernTextField txtRuleName;
    private final ModernComboBox<String> cmbTrigger;
    private final ModernTextField txtThreshold;
    private final ModernComboBox<String> cmbAction;
    private final ModernTextField txtParam;

    public AutomationStudioPanel(CsvRepository repository, SmartAnalyzer analyzer, Frame ownerFrame) {
        this.repository = repository;
        this.analyzer = analyzer;
        this.ownerFrame = ownerFrame;

        setOpaque(false);
        setLayout(new BorderLayout(0, 14));
        setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));

        // Top Header
        JPanel headerPanel = new JPanel(new BorderLayout(12, 0));
        headerPanel.setOpaque(false);

        JPanel titleBlock = new JPanel(new GridLayout(2, 1, 0, 2));
        titleBlock.setOpaque(false);
        JLabel lblTitle = new JLabel("Otomasyon Kuralları Stüdyosu");
        lblTitle.setFont(Theme.FONT_TITLE);
        lblTitle.setForeground(Theme.TEXT_PRIMARY);
        JLabel lblSub = new JLabel("If-This-Then-That no-code tetikleyicileri tanımlayın: gelir geldiğinde kumbaraya aktar veya fatura sıçrayınca limiti sıkılaştır.");
        lblSub.setFont(Theme.FONT_SMALL);
        lblSub.setForeground(Theme.TEXT_MUTED);
        titleBlock.add(lblTitle);
        titleBlock.add(lblSub);
        headerPanel.add(titleBlock, BorderLayout.WEST);

        JPanel headerRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        headerRight.setOpaque(false);
        lblRuleStats = new JLabel("Aktif: 0");
        lblRuleStats.setFont(Theme.FONT_SMALL_BOLD);
        lblRuleStats.setForeground(Theme.ACCENT_GREEN);

        ModernButton btnRunScan = new ModernButton("Kuralları Şimdi Değerlendir", ModernButton.Style.PRIMARY, VectorIcon.Type.ANALYTICS);
        btnRunScan.addActionListener(e -> evaluateRulesLive());

        headerRight.add(lblRuleStats);
        headerRight.add(btnRunScan);
        headerPanel.add(headerRight, BorderLayout.EAST);
        add(headerPanel, BorderLayout.NORTH);

        // Body: No-Code Builder Card (NORTH) + Rules Cards List (CENTER)
        JPanel body = new JPanel(new BorderLayout(0, 12));
        body.setOpaque(false);

        GlassCard builder = new GlassCard(14);
        builder.setCornerRadius(16);
        builder.setHoverEnabled(true);
        builder.setLayout(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 5, 4, 5);
        g.fill = GridBagConstraints.HORIZONTAL;
        g.gridy = 0;

        txtRuleName = new ModernTextField("Yeni kural adı (örn. Maaş %15 Hedef)");
        txtRuleName.setPreferredSize(new Dimension(210, 34));
        cmbTrigger = new ModernComboBox<>(new String[]{
                "Gelir Eklendiğinde",
                "Fatura Ort. Aşım (%)",
                "Gecikmiş Fatura"
        });
        txtThreshold = new ModernTextField("Eşik %");
        txtThreshold.setText("30");
        cmbAction = new ModernComboBox<>(new String[]{
                "Hedef Kumbara (%)",
                "Günlük Limit Kıs (%)",
                "Acil Uyarı Üret"
        });
        txtParam = new ModernTextField("Oran %");
        txtParam.setText("15");

        ModernButton btnAdd = new ModernButton("Kural Ekle", ModernButton.Style.SUCCESS, VectorIcon.Type.ADD);
        btnAdd.addActionListener(e -> onAddRule());

        g.gridx = 0; g.weightx = 0.28; builder.add(txtRuleName, g);
        g.gridx = 1; g.weightx = 0.20; builder.add(cmbTrigger, g);
        g.gridx = 2; g.weightx = 0.09; builder.add(txtThreshold, g);
        g.gridx = 3; g.weightx = 0.21; builder.add(cmbAction, g);
        g.gridx = 4; g.weightx = 0.09; builder.add(txtParam, g);
        g.gridx = 5; g.weightx = 0.13; builder.add(btnAdd, g);

        body.add(builder, BorderLayout.NORTH);

        rulesList = new ViewportWidthPanel(new GridBagLayout());
        ViewportWidthPanel wrap = new ViewportWidthPanel(new BorderLayout());
        wrap.add(rulesList, BorderLayout.NORTH);

        JScrollPane scroll = new JScrollPane(
                wrap,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER
        );
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUI(new ModernScrollBarUI());
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        body.add(scroll, BorderLayout.CENTER);

        add(body, BorderLayout.CENTER);
        refresh();
    }

    private void onAddRule() {
        String name = txtRuleName.getText().trim();
        if (name.isEmpty()) name = "Özel Otomasyon Kuralı";

        String trigType;
        int tIdx = cmbTrigger.getSelectedIndex();
        if (tIdx == 0) trigType = AutomationRule.TRIG_INCOME_ADDED;
        else if (tIdx == 1) trigType = AutomationRule.TRIG_BILL_SPIKE;
        else trigType = AutomationRule.TRIG_BILL_OVERDUE;

        String actType;
        int aIdx = cmbAction.getSelectedIndex();
        if (aIdx == 0) actType = AutomationRule.ACT_ALLOCATE_GOAL_PCT;
        else if (aIdx == 1) actType = AutomationRule.ACT_TIGHTEN_DAILY_PCT;
        else actType = AutomationRule.ACT_NOTIFY_URGENT;

        double threshold = 30.0;
        double param = 15.0;
        try {
            if (!txtThreshold.getText().trim().isEmpty()) threshold = Bill.parseFlexibleAmount(txtThreshold.getText());
            if (!txtParam.getText().trim().isEmpty()) param = Bill.parseFlexibleAmount(txtParam.getText());
        } catch (Exception ignored) {}

        List<SavingsGoal> goals = repository.getGoals();
        String goalId = goals.isEmpty() ? "" : goals.get(0).getId();

        repository.saveAutomationRule(new AutomationRule(
                null, name, trigType, threshold, actType, goalId, param, true, 0, null
        ));
        txtRuleName.setText("");
        if (ownerFrame != null) {
            ToastManager.show(ownerFrame, "Otomasyon Kuralı Eklendi",
                    "'" + name + "' etkinleştirildi ve kaydedildi.", ToastManager.ToastType.SUCCESS);
        }
    }

    private void evaluateRulesLive() {
        YearMonth cur = analyzer.getCurrentYearMonth();
        double maxSpike = analyzer.getMaxUtilitySpikePercentForPeriod(cur);
        int overdue = analyzer.getOverdueBillsCount();
        int triggered = 0;

        for (AutomationRule r : repository.getAutomationRules()) {
            if (!r.isEnabled()) continue;
            boolean match = false;
            if (AutomationRule.TRIG_BILL_SPIKE.equals(r.getTriggerType()) && maxSpike > r.getThresholdValue()) {
                match = true;
            } else if (AutomationRule.TRIG_BILL_OVERDUE.equals(r.getTriggerType()) && overdue > 0) {
                match = true;
            } else if (AutomationRule.TRIG_INCOME_ADDED.equals(r.getTriggerType()) && !repository.getIncomesForPeriod(cur).isEmpty()) {
                match = true;
            }
            if (match) {
                r.markFiredNow();
                repository.saveAutomationRule(r);
                triggered++;
            }
        }
        refresh();
        if (ownerFrame != null) {
            ToastManager.show(ownerFrame, "Otomasyon Taraması Tamamlandı",
                    triggered + " aktif kural güncel verilerle tetiklendi.", ToastManager.ToastType.INFO);
        }
    }

    public void refresh() {
        if (repository == null) return;
        rulesList.removeAll();

        List<AutomationRule> rules = repository.getAutomationRules();
        List<SavingsGoal> goals = repository.getGoals();
        String firstGoalTitle = goals.isEmpty() ? "Aktif Hedef" : goals.get(0).getName();

        long activeCount = rules.stream().filter(AutomationRule::isEnabled).count();
        double maxSpike = analyzer != null ? analyzer.getMaxUtilitySpikePercentForPeriod(analyzer.getCurrentYearMonth()) : 0.0;
        lblRuleStats.setText(String.format(Theme.TR_LOCALE,
                "Aktif Kurallar: %d / %d  •  En Yüksek Sapma: %%%.0f", activeCount, rules.size(), maxSpike));

        GridBagConstraints rg = new GridBagConstraints();
        rg.gridx = 0;
        rg.weightx = 1.0;
        rg.fill = GridBagConstraints.HORIZONTAL;
        rg.insets = new Insets(0, 0, 10, 0);

        for (int i = 0; i < rules.size(); i++) {
            AutomationRule r = rules.get(i);
            rg.gridy = i;

            String goalName = firstGoalTitle;
            for (SavingsGoal sg : goals) {
                if (sg.getId().equals(r.getTargetId())) {
                    goalName = sg.getName();
                    break;
                }
            }

            GlassCard card = new GlassCard(14);
            card.setCornerRadius(16);
            card.setHoverEnabled(true);
            card.setBottomGlowColor(r.isEnabled() ? Theme.ACCENT_GREEN : Theme.TEXT_MUTED);
            card.setLayout(new BorderLayout(12, 8));

            JPanel leftStack = new JPanel(new GridLayout(2, 1, 0, 6));
            leftStack.setOpaque(false);

            JPanel titleRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            titleRow.setOpaque(false);
            titleRow.add(VectorIcons.createAccentBadge(VectorIcon.Type.ANALYTICS,
                    r.isEnabled() ? Theme.ACCENT_GREEN : Theme.TEXT_MUTED, 24));
            JLabel lName = new JLabel(r.getName());
            lName.setFont(Theme.FONT_HEADER);
            lName.setForeground(Theme.TEXT_PRIMARY);
            titleRow.add(lName);

            JLabel lFired = new JLabel(r.getFireCount() + " kez çalıştı");
            lFired.setFont(Theme.FONT_SMALL_BOLD);
            lFired.setForeground(r.getFireCount() > 0 ? Theme.PRIMARY_BLUE : Theme.TEXT_MUTED);
            titleRow.add(lFired);

            JPanel chipsRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            chipsRow.setOpaque(false);
            chipsRow.add(buildRulePill(r.getTriggerDisplay(), Theme.ACCENT_WARNING));
            chipsRow.add(buildRulePill("→", Theme.TEXT_MUTED));
            chipsRow.add(buildRulePill(r.getActionDisplay(goalName), Theme.ACCENT_GREEN));

            leftStack.add(titleRow);
            leftStack.add(chipsRow);
            card.add(leftStack, BorderLayout.CENTER);

            JPanel rightActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 8));
            rightActions.setOpaque(false);

            MacToggleSwitch sw = new MacToggleSwitch(r.isEnabled() ? "Aktif" : "Pasif");
            sw.setSelected(r.isEnabled());
            sw.addActionListener(e -> {
                r.setEnabled(sw.isSelected());
                repository.saveAutomationRule(r);
                refresh();
            });

            ModernButton btnDel = new ModernButton("Sil", ModernButton.Style.DANGER);
            btnDel.setFont(Theme.FONT_SMALL_BOLD);
            btnDel.addActionListener(e -> repository.deleteAutomationRule(r.getId()));

            rightActions.add(sw);
            rightActions.add(btnDel);
            card.add(rightActions, BorderLayout.EAST);

            rulesList.add(card, rg);
        }

        rulesList.revalidate();
        rulesList.repaint();
    }

    private JLabel buildRulePill(String text, Color accent) {
        JLabel lbl = new JLabel(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                VisualKit.applyQualityHints(g2);
                g2.setColor(VisualKit.withAlpha(accent, Theme.isLightMode() ? 22 : 34));
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g2.setColor(VisualKit.withAlpha(accent, 110));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        lbl.setFont(Theme.FONT_SMALL_BOLD);
        lbl.setForeground(Theme.TEXT_PRIMARY);
        lbl.setBorder(BorderFactory.createEmptyBorder(3, 9, 3, 9));
        return lbl;
    }
}
