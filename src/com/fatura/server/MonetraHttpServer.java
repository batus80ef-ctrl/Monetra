package com.fatura.server;

import com.fatura.analytics.*;
import com.fatura.model.*;
import com.fatura.storage.*;
import com.fatura.ui.CategoryStyle;
import com.fatura.ui.Theme;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Lightweight zero-dependency embedded HTTP + REST JSON server powered by com.sun.net.httpserver.HttpServer.
 * Exposes all Java CSV persistence, analytics, Monte Carlo, Knapsack, NLP, and Automation engines over /api/*
 * and serves the built React/Vite frontend from web/dist (or classpath /web/).
 */
public class MonetraHttpServer {
    public static final int DEFAULT_PORT = 8765;

    private final CsvRepository repository;
    private final SmartAnalyzer analyzer;
    private final int port;
    private HttpServer server;
    private java.util.concurrent.ExecutorService executor;
    private java.util.concurrent.ScheduledExecutorService heartbeatWatchdog;
    private volatile long lastPingAtMs = System.currentTimeMillis();
    private volatile long serverStartedAtMs = System.currentTimeMillis();
    private volatile boolean clientConnectedOnce = false;
    private volatile boolean demoMode = false;
    private CsvRepository realRepository;
    private File demoTempDir;

    public MonetraHttpServer(CsvRepository repository, int port) {
        this.repository = repository;
        this.realRepository = repository;
        this.analyzer = new SmartAnalyzer(repository);
        this.port = port;
    }

    public synchronized void start() throws IOException {
        if (server != null) return;
        serverStartedAtMs = System.currentTimeMillis();
        lastPingAtMs = serverStartedAtMs;
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/api/", this::handleApi);
        server.createContext("/", this::handleStatic);
        executor = Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "monetra-http");
            t.setDaemon(true);
            return t;
        });
        server.setExecutor(executor);
        server.start();
    }

    public synchronized void enableHeartbeatWatchdog(final long idleTimeoutMs, final Runnable onIdleShutdown) {
        if (heartbeatWatchdog != null) return;
        heartbeatWatchdog = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "monetra-heartbeat-watchdog");
            t.setDaemon(true);
            return t;
        });
        heartbeatWatchdog.scheduleAtFixedRate(() -> {
            try {
                long now = System.currentTimeMillis();
                boolean gracePassed = clientConnectedOnce || (now - serverStartedAtMs > 45_000L);
                if (gracePassed && (now - lastPingAtMs > idleTimeoutMs)) {
                    if (heartbeatWatchdog != null) {
                        heartbeatWatchdog.shutdownNow();
                    }
                    if (onIdleShutdown != null) {
                        onIdleShutdown.run();
                    }
                    System.exit(0);
                }
            } catch (Throwable ignored) {}
        }, 2000L, 2000L, TimeUnit.MILLISECONDS);
    }

    public synchronized void stop() {
        if (heartbeatWatchdog != null) {
            heartbeatWatchdog.shutdownNow();
            heartbeatWatchdog = null;
        }
        if (server != null) {
            server.stop(0);
            server = null;
        }
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
        if (demoTempDir != null) {
            DemoDataFactory.deleteTempDirQuietly(demoTempDir);
            demoTempDir = null;
        }
    }

    public int getPort() {
        return port;
    }

    private CsvRepository activeRepo() {
        return demoMode && realRepository != null ? this.activeDemoRepo : this.repository;
    }

    private CsvRepository activeDemoRepo;

    private SmartAnalyzer activeAnalyzer() {
        return demoMode && activeDemoRepo != null ? new SmartAnalyzer(activeDemoRepo) : this.analyzer;
    }

    // --- STATIC FILE HANDLER ---

    private void handleStatic(HttpExchange ex) throws IOException {
        try {
            if ("OPTIONS".equalsIgnoreCase(ex.getRequestMethod())) {
                sendCorsEmpty(ex, 204);
                return;
            }
            String reqPath = ex.getRequestURI().getPath();
            if (reqPath == null || "/".equals(reqPath) || reqPath.isEmpty()) {
                reqPath = "/index.html";
            }
            String cleanRel = reqPath.startsWith("/") ? reqPath.substring(1) : reqPath;
            if (cleanRel.contains("..")) {
                sendText(ex, 403, "Forbidden", "text/plain");
                return;
            }

            File distDir = new File("web/dist");
            byte[] bytes = null;
            String servedPath = cleanRel;

            if (distDir.isDirectory()) {
                File candidate = new File(distDir, cleanRel);
                if (!candidate.exists() || candidate.isDirectory()) {
                    candidate = new File(distDir, "index.html");
                    servedPath = "index.html";
                }
                if (candidate.exists() && candidate.isFile()
                        && candidate.getCanonicalPath().startsWith(distDir.getCanonicalPath())) {
                    bytes = Files.readAllBytes(candidate.toPath());
                }
            }

            if (bytes == null) {
                bytes = readClasspathResource("/web/" + cleanRel);
                if (bytes == null) {
                    bytes = readClasspathResource("/web/index.html");
                    servedPath = "index.html";
                }
            }

            if (bytes == null) {
                sendText(ex, 404, "Frontend bundle (web/dist) bulunamadi. Lutfen web klasorunu derleyin.", "text/plain; charset=UTF-8");
                return;
            }

            Headers h = ex.getResponseHeaders();
            h.set("Content-Type", guessMimeType(servedPath));
            h.set("Cache-Control", servedPath.endsWith(".html") ? "no-cache" : "public, max-age=3600");
            ex.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = ex.getResponseBody()) {
                os.write(bytes);
            }
        } catch (Exception e) {
            sendJsonError(ex, 500, e.getMessage());
        }
    }

    private byte[] readClasspathResource(String resourcePath) {
        try (InputStream is = MonetraHttpServer.class.getResourceAsStream(resourcePath)) {
            if (is == null) return null;
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) {
                bos.write(buf, 0, n);
            }
            return bos.toByteArray();
        } catch (Exception e) {
            return null;
        }
    }

    private String guessMimeType(String path) {
        String lower = path.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".html")) return "text/html; charset=UTF-8";
        if (lower.endsWith(".js") || lower.endsWith(".mjs")) return "application/javascript; charset=UTF-8";
        if (lower.endsWith(".css")) return "text/css; charset=UTF-8";
        if (lower.endsWith(".svg")) return "image/svg+xml";
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".ico")) return "image/x-icon";
        if (lower.endsWith(".json")) return "application/json; charset=UTF-8";
        if (lower.endsWith(".woff2")) return "font/woff2";
        if (lower.endsWith(".woff")) return "font/woff";
        return "application/octet-stream";
    }

    // --- API ROUTER ---

    private void handleApi(HttpExchange ex) throws IOException {
        try {
            String method = ex.getRequestMethod().toUpperCase(Locale.ROOT);
            if ("OPTIONS".equals(method)) {
                sendCorsEmpty(ex, 204);
                return;
            }

            String path = ex.getRequestURI().getPath();
            Map<String, String> q = parseQuery(ex.getRequestURI().getRawQuery());

            if ("/api/ping".equals(path)) {
                lastPingAtMs = System.currentTimeMillis();
                clientConnectedOnce = true;
                Map<String, Object> pong = new LinkedHashMap<String, Object>();
                pong.put("pong", true);
                pong.put("ts", lastPingAtMs);
                pong.put("port", port);
                sendJson(ex, 200, pong);
                return;
            }
            if ("/api/health".equals(path) && "GET".equals(method)) {
                lastPingAtMs = System.currentTimeMillis();
                sendJson(ex, 200, buildHealthPayload());
                return;
            }
            if ("/api/auth/verify".equals(path) && "POST".equals(method)) {
                handleAuthVerify(ex);
                return;
            }
            if ("/api/auth/pin".equals(path) && "POST".equals(method)) {
                handleAuthSetPin(ex);
                return;
            }
            if ("/api/auth/onboarding".equals(path) && "POST".equals(method)) {
                handleOnboarding(ex);
                return;
            }
            if ("/api/demo/toggle".equals(path) && "POST".equals(method)) {
                handleToggleDemo(ex);
                return;
            }
            if ("/api/fx/refresh".equals(path) && "POST".equals(method)) {
                handleFxRefresh(ex);
                return;
            }

            if ("/api/dashboard".equals(path) && "GET".equals(method)) {
                sendJson(ex, 200, buildDashboardPayload(q));
                return;
            }
            if (path.startsWith("/api/invoices")) {
                handleInvoicesRoute(ex, method, path, q);
                return;
            }
            if ("/api/analytics".equals(path) && "GET".equals(method)) {
                sendJson(ex, 200, buildAnalyticsPayload(q));
                return;
            }
            if ("/api/telemetry".equals(path) && "GET".equals(method)) {
                SmartAnalyzer an = activeAnalyzer();
                YearMonth ym = parsePeriodParam(q.get("period"), an);
                if (ym == null) ym = an.getCurrentYearMonth();
                sendJson(ex, 200, buildTelemetryPayload(activeRepo(), an, ym, null, null));
                return;
            }
            if ("/api/analytics/knapsack".equals(path) && "POST".equals(method)) {
                handleKnapsackPost(ex);
                return;
            }
            if (path.startsWith("/api/budgets")) {
                handleBudgetsRoute(ex, method, path, q);
                return;
            }
            if (path.startsWith("/api/incomes")) {
                handleIncomesRoute(ex, method, path, q);
                return;
            }
            if (path.startsWith("/api/rules")) {
                handleRulesRoute(ex, method, path);
                return;
            }
            if (path.startsWith("/api/settings")) {
                handleSettingsRoute(ex, method, path, q);
                return;
            }

            sendJsonError(ex, 404, "Endpoint bulunamadi: " + path);
        } catch (Exception e) {
            e.printStackTrace();
            sendJsonError(ex, 500, e.getMessage() != null ? e.getMessage() : "Sunucu hatasi");
        }
    }

    // --- AUTH / HEALTH / DEMO / FX ---

    private Map<String, Object> buildHealthPayload() {
        CsvRepository repo = activeRepo();
        AppConfig cfg = repo.getConfig();
        ExchangeRateService fx = repo.getExchangeRateService();
        Map<String, Object> res = new LinkedHashMap<String, Object>();
        res.put("ok", true);
        res.put("version", "4.0");
        res.put("dataDir", repo.getBaseDir().getPath());
        res.put("pinEnabled", cfg.hasPin());
        res.put("unlocked", !repo.isVaultLocked());
        res.put("onboardingDone", cfg.isOnboardingDone());
        res.put("themeMode", cfg.getThemeMode());
        res.put("demoMode", demoMode);
        res.put("canUndo", repo.canUndo());
        res.put("fx", fxMap(fx));
        return res;
    }

    private void handleAuthVerify(HttpExchange ex) throws IOException {
        Map<String, Object> body = readJsonBody(ex);
        String pin = JsonCodec.str(body, "pin", "");
        CsvRepository repo = activeRepo();
        AppConfig cfg = repo.getConfig();
        boolean ok = cfg.verifyPin(pin);
        if (ok && cfg.hasPin()) {
            VaultCrypto.unlockSession(pin, cfg.getPinSalt());
            repo.reloadAllData();
        }
        Map<String, Object> res = new LinkedHashMap<String, Object>();
        res.put("verified", ok);
        res.put("unlocked", !repo.isVaultLocked());
        sendJson(ex, ok ? 200 : 401, res);
    }

    private void handleAuthSetPin(HttpExchange ex) throws IOException {
        Map<String, Object> body = readJsonBody(ex);
        String newPin = JsonCodec.str(body, "pin", "");
        CsvRepository repo = activeRepo();
        AppConfig cfg = repo.getConfig();
        if (newPin.trim().isEmpty()) {
            cfg.setPin("");
            VaultCrypto.lockSession();
            repo.persistAllDataFiles();
        } else {
            cfg.setPin(newPin.trim());
            VaultCrypto.unlockSession(newPin.trim(), cfg.getPinSalt());
            repo.persistAllDataFiles();
        }
        repo.runDataIntegrityAudit();
        File vf = repo.getVaultFile();
        boolean vaultExists = vf != null && vf.exists();
        long vaultBytes = vaultExists ? vf.length() : 0L;
        Map<String, Object> res = new LinkedHashMap<String, Object>();
        res.put("pinEnabled", cfg.hasPin());
        res.put("unlocked", !repo.isVaultLocked());
        res.put("vaultFileExists", vaultExists);
        res.put("vaultFileBytes", vaultBytes);
        sendJson(ex, 200, res);
    }

    private void handleOnboarding(HttpExchange ex) throws IOException {
        Map<String, Object> body = readJsonBody(ex);
        String mode = JsonCodec.str(body, "mode", "demo");
        CsvRepository repo = activeRepo();
        if ("real".equalsIgnoreCase(mode)) {
            repo.clearWorkspaceForFreshStart();
        }
        repo.getConfig().setOnboardingDone(true);
        sendJson(ex, 200, buildHealthPayload());
    }

    private void handleToggleDemo(HttpExchange ex) throws IOException {
        if (!demoMode) {
            demoTempDir = Files.createTempDirectory("monetra_web_demo_").toFile();
            activeDemoRepo = DemoDataFactory.createIsolated12MonthDemoRepo(demoTempDir);
            demoMode = true;
        } else {
            demoMode = false;
            activeDemoRepo = null;
            if (demoTempDir != null) {
                DemoDataFactory.deleteTempDirQuietly(demoTempDir);
                demoTempDir = null;
            }
        }
        sendJson(ex, 200, buildHealthPayload());
    }

    private void handleFxRefresh(HttpExchange ex) throws IOException {
        CsvRepository repo = activeRepo();
        ExchangeRateService fx = repo.getExchangeRateService();
        try {
            fx.refreshAsync(null).get(5, TimeUnit.SECONDS);
            repo.recalculateForeignCurrencyBills();
        } catch (Exception ignored) {}
        sendJson(ex, 200, fxMap(fx));
    }

    // --- DASHBOARD ---

    private Map<String, Object> buildDashboardPayload(Map<String, String> q) {
        CsvRepository repo = activeRepo();
        SmartAnalyzer an = activeAnalyzer();

        String periodRaw = q.get("period");
        YearMonth period = parsePeriodParam(periodRaw, an);
        boolean hideRent = "true".equalsIgnoreCase(q.get("hideRent"));
        boolean diffMode = "true".equalsIgnoreCase(q.get("diff"));

        double totalSpent = an.getSpendingForPeriod(period);
        Map.Entry<Category, Double> highest = an.getHighestExpenseCategoryForPeriod(period);
        double usagePct = an.getBudgetUsagePercentage(period);
        double totalBudget = an.getTotalMonthlyBudget();
        int pendingCount = an.getPendingBillsCountForPeriod(period);
        double pendingTotal = an.getPendingBillsTotalForPeriod(period);

        double income = an.getIncomeForPeriod(period);
        double netCash = an.getNetCashFlowForPeriod(period);
        double savingsRate = an.getSavingsRateForPeriod(period);
        double safeDaily = an.getSafeToSpendDaily(period);
        double runwayMonths = an.getFinancialRunwayMonths(period);
        int runwayDays = an.getFinancialRunwayDays(period);
        double bankAssets = an.getTotalBankAndCashBalance();
        double cardUsed = an.getTotalCreditCardUsed();
        double cardLimit = an.getTotalCreditCardLimit();
        double cardUsagePct = an.getCreditCardUsagePercent();
        double shortfall = an.getCashShortfallForPeriod(period);
        SmartAnalyzer.BudgetRuleBreakdown rule503020 = an.getBudgetRuleBreakdown(period);

        // Sparkline 5-month & 12-month trend bar series
        YearMonth baseYm = an.getCurrentYearMonth();
        List<SmartAnalyzer.MonthlyBarStats> bars = an.getMonthlyBarStats(12, hideRent);
        List<Double> totalSpark = new ArrayList<Double>();
        List<Double> pendingSpark = new ArrayList<Double>();
        List<Double> highestSpark = new ArrayList<Double>();
        Category topCat = highest.getValue() > 0 ? highest.getKey() : Category.ELEKTRIK;
        for (int i = 0; i < 5; i++) {
            YearMonth ym = baseYm.minusMonths(4 - i);
            totalSpark.add(an.getSpendingForPeriod(ym));
            pendingSpark.add(an.getPendingBillsTotalForPeriod(ym));
            highestSpark.add(an.getCategorySpendingForPeriod(ym).getOrDefault(topCat, 0.0));
        }

        // Diff values vs previous month
        YearMonth activeYm = (period != null) ? period : baseYm;
        YearMonth prevYm = activeYm.minusMonths(1);
        double prevTotal = an.getSpendingForPeriod(prevYm);
        double prevCatSpent = an.getCategorySpendingForPeriod(prevYm).getOrDefault(topCat, 0.0);
        double prevUsage = an.getBudgetUsagePercentage(prevYm);
        int prevPending = an.getPendingBillsCountForPeriod(prevYm);

        Map<String, Object> kpis = new LinkedHashMap<String, Object>();
        kpis.put("totalSpent", totalSpent);
        kpis.put("totalDiff", totalSpent - prevTotal);
        kpis.put("totalDiffPct", prevTotal > 0 ? ((totalSpent - prevTotal) / prevTotal) * 100.0 : 0.0);
        kpis.put("totalSpark", totalSpark);

        kpis.put("highestCategory", highest.getValue() > 0 ? highest.getKey().name() : "");
        kpis.put("highestDisplayName", highest.getValue() > 0 ? highest.getKey().getDisplayName() : "Veri Yok");
        kpis.put("highestColor", hex(CategoryStyle.colorFor(topCat)));
        kpis.put("highestAmount", highest.getValue());
        kpis.put("highestDiff", highest.getValue() - prevCatSpent);
        kpis.put("highestSpark", highestSpark);

        kpis.put("budgetUsagePct", usagePct);
        kpis.put("budgetDiffPct", usagePct - prevUsage);
        kpis.put("totalBudget", totalBudget);

        kpis.put("pendingCount", pendingCount);
        kpis.put("pendingDiffCount", pendingCount - prevPending);
        kpis.put("pendingTotal", pendingTotal);
        kpis.put("pendingSpark", pendingSpark);

        Map<String, Object> cashflow = new LinkedHashMap<String, Object>();
        cashflow.put("income", income);
        cashflow.put("netCash", netCash);
        cashflow.put("savingsRate", savingsRate);
        cashflow.put("safeDaily", safeDaily);
        cashflow.put("runwayMonths", runwayMonths);
        cashflow.put("runwayDays", runwayDays);
        cashflow.put("totalAssets", bankAssets);
        cashflow.put("cardUsed", cardUsed);
        cashflow.put("cardLimit", cardLimit);
        cashflow.put("cardUsagePct", cardUsagePct);
        cashflow.put("shortfall", shortfall);
        cashflow.put("needsPct", rule503020.needsPct);
        cashflow.put("wantsPct", rule503020.wantsPct);
        cashflow.put("savingsRulePct", rule503020.savingsPct);

        // Donut breakdown (respects hideRent & diffMode identically to Swing!)
        Map<Category, Double> catMap = new EnumMap<Category, Double>(an.getCategorySpendingForPeriod(period));
        if (hideRent) catMap.remove(Category.KIRA);
        Map<Category, Double> prevCatMap = diffMode ? new EnumMap<Category, Double>(an.getCategorySpendingForPeriod(prevYm)) : null;
        if (hideRent && prevCatMap != null) prevCatMap.remove(Category.KIRA);

        double donutTotal = 0.0;
        for (double v : catMap.values()) donutTotal += v;
        List<Map.Entry<Category, Double>> sortedCats = new ArrayList<Map.Entry<Category, Double>>(catMap.entrySet());
        sortedCats.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));

        List<Map<String, Object>> donut = new ArrayList<Map<String, Object>>();
        for (Map.Entry<Category, Double> e : sortedCats) {
            if (e.getValue() <= 0.001) continue;
            Category c = e.getKey();
            Map<String, Object> slice = new LinkedHashMap<String, Object>();
            slice.put("category", c.name());
            slice.put("displayName", c.getDisplayName());
            slice.put("color", hex(CategoryStyle.colorFor(c)));
            slice.put("amount", e.getValue());
            slice.put("percent", donutTotal > 0 ? (e.getValue() / donutTotal) * 100.0 : 0.0);
            slice.put("limit", an.getBudgetLimit(c));
            if (prevCatMap != null) {
                double pVal = prevCatMap.getOrDefault(c, 0.0);
                slice.put("prevAmount", pVal);
                slice.put("diffAmount", e.getValue() - pVal);
            }
            donut.add(slice);
        }

        // Trend Bars
        List<Map<String, Object>> trend = new ArrayList<Map<String, Object>>();
        for (int i = 0; i < bars.size(); i++) {
            SmartAnalyzer.MonthlyBarStats b = bars.get(i);
            Map<String, Object> bm = new LinkedHashMap<String, Object>();
            bm.put("label", b.label);
            bm.put("total", b.total);
            bm.put("billCount", b.billCount);
            bm.put("topCategory", b.topCategoryName);
            bm.put("topAmount", b.topCategoryAmount);
            if (i > 0) {
                double prev = bars.get(i - 1).total;
                bm.put("prevTotal", prev);
                bm.put("diffAmount", b.total - prev);
                bm.put("diffPct", prev > 0 ? ((b.total - prev) / prev) * 100.0 : 0.0);
            }
            trend.add(bm);
        }

        // Critical / warning alerts for Dashboard banner
        List<Insight> allInsights = an.generateInsightsForPeriod(period);
        List<Map<String, Object>> alerts = new ArrayList<Map<String, Object>>();
        if (shortfall > 0.01) {
            Map<String, Object> m = new LinkedHashMap<String, Object>();
            m.put("severity", "DANGER");
            m.put("type", "BUDGET_EXCEEDED");
            m.put("title", "Nakit Açığı Uyarısı (Cash-Flow Runway): " + Theme.formatCurrency(shortfall) + " Eksik");
            m.put("message", "Yaklaşan ödenmemiş faturalar için vadesiz hesap bakiyenizde " + Theme.formatCurrency(shortfall) + " eksik kalıyor.");
            alerts.add(m);
        }
        for (Insight ins : allInsights) {
            if (ins.getSeverity() == Insight.Severity.DANGER || ins.getSeverity() == Insight.Severity.WARNING) {
                alerts.add(insightToMap(ins));
            }
        }

        Map<String, Object> res = new LinkedHashMap<String, Object>();
        res.put("period", period != null ? period.toString() : "ALL");
        res.put("periodLabel", period != null ? capitalizeFirst(period.format(SmartAnalyzer.MONTH_FULL_FORMATTER)) : "Tüm Aylar");
        res.put("periods", buildPeriodsList(an));
        res.put("kpis", kpis);
        res.put("cashflow", cashflow);
        res.put("donut", donut);
        res.put("donutTotal", donutTotal);
        res.put("trend", trend);
        res.put("alerts", alerts);
        res.put("fx", fxMap(repo.getExchangeRateService()));
        res.put("canUndo", repo.canUndo());
        res.put("demoMode", demoMode);
        return res;
    }

    // --- INVOICES ---

    private void handleInvoicesRoute(HttpExchange ex, String method, String path, Map<String, String> q) throws IOException {
        CsvRepository repo = activeRepo();
        SmartAnalyzer an = activeAnalyzer();

        if ("/api/invoices".equals(path) && "GET".equals(method)) {
            YearMonth period = parsePeriodParam(q.get("period"), an);
            String catFilter = q.get("category");
            String statusFilter = q.get("status");
            String search = q.get("q") != null ? q.get("q").trim().toLowerCase(Theme.TR_LOCALE) : "";

            List<Bill> src = an.getBillsForPeriod(period);
            List<Map<String, Object>> billMaps = new ArrayList<Map<String, Object>>();
            double filteredTotal = 0.0;
            int overdueCount = 0;

            for (Bill b : src) {
                if (catFilter != null && !catFilter.isEmpty() && !"ALL".equalsIgnoreCase(catFilter)
                        && !b.getCategory().name().equalsIgnoreCase(catFilter)) {
                    continue;
                }
                String eff = b.getEffectiveStatus();
                if (statusFilter != null && !statusFilter.isEmpty() && !"ALL".equalsIgnoreCase(statusFilter)
                        && !eff.equalsIgnoreCase(statusFilter)) {
                    continue;
                }
                if (!search.isEmpty()) {
                    String hay = (b.getId() + " " + b.getTitle() + " " + b.getDescription() + " "
                            + b.getCategory().getDisplayName() + " " + b.getPaymentMethod()).toLowerCase(Theme.TR_LOCALE);
                    if (!hay.contains(search)) continue;
                }
                filteredTotal += b.getAmount();
                if (b.isOverdue()) overdueCount++;
                billMaps.add(billToMap(b));
            }

            // Heatmap intensity days (all bills across repo for Payment Calendar)
            Map<String, Double> calendarDayTotals = new LinkedHashMap<String, Double>();
            for (Bill b : repo.getBills()) {
                LocalDate bd = b.getEffectiveBusinessDueDate();
                if (bd != null) {
                    String key = bd.toString();
                    Double prev = calendarDayTotals.get(key);
                    calendarDayTotals.put(key, (prev != null ? prev : 0.0) + b.getAmount());
                }
            }

            List<Map<String, Object>> subs = new ArrayList<Map<String, Object>>();
            for (Subscription s : repo.getSubscriptions()) subs.add(subscriptionToMap(s, repo.getExchangeRateService()));

            List<Map<String, Object>> accs = new ArrayList<Map<String, Object>>();
            for (WalletAccount a : repo.getAccounts()) accs.add(accountToMap(a));

            Map<String, Object> res = new LinkedHashMap<String, Object>();
            res.put("bills", billMaps);
            res.put("filteredTotal", filteredTotal);
            res.put("overdueCount", overdueCount);
            res.put("periods", buildPeriodsList(an));
            res.put("categories", buildCategoriesMeta());
            res.put("paymentMethods", Arrays.asList(Bill.PAYMENT_METHODS));
            res.put("accounts", accs);
            res.put("subscriptions", subs);
            res.put("calendarDayTotals", calendarDayTotals);
            res.put("canUndo", repo.canUndo());
            sendJson(ex, 200, res);
            return;
        }

        if ("/api/invoices".equals(path) && "POST".equals(method)) {
            Map<String, Object> body = readJsonBody(ex);
            Bill b = billFromPayload(null, body, repo);
            repo.saveBill(b);
            String sharedPerson = JsonCodec.str(body, "sharedPerson", "");
            if (b.getSplitCount() > 1 && !sharedPerson.trim().isEmpty()) {
                repo.recordSharedBillReceivable(b, sharedPerson);
            }
            sendJson(ex, 200, billToMap(b));
            return;
        }

        if ("/api/invoices/undo".equals(path) && "POST".equals(method)) {
            String undone = repo.undoLastBillAction();
            Map<String, Object> res = new LinkedHashMap<String, Object>();
            res.put("undone", undone != null);
            res.put("message", undone != null ? undone : "Geri alınacak işlem bulunamadı");
            res.put("canUndo", repo.canUndo());
            sendJson(ex, 200, res);
            return;
        }

        if ("/api/invoices/copy-fixed".equals(path) && "POST".equals(method)) {
            Map<String, Object> body = readJsonBody(ex);
            String monthStr = JsonCodec.str(body, "month", "");
            YearMonth ym = parseYearMonthSafe(monthStr);
            if (ym == null) ym = an.getCurrentYearMonth().plusMonths(1);
            int copied = repo.copyFixedBillsToMonth(ym);
            Map<String, Object> res = new LinkedHashMap<String, Object>();
            res.put("copied", copied);
            res.put("month", ym.toString());
            sendJson(ex, 200, res);
            return;
        }

        if ("/api/invoices/nlp".equals(path) && "POST".equals(method)) {
            Map<String, Object> body = readJsonBody(ex);
            String text = JsonCodec.str(body, "text", "");
            boolean save = JsonCodec.bool(body, "save", false);
            TurkishNlpParser.ParsedCommand cmd = TurkishNlpParser.parse(text, LocalDate.now());
            Map<String, Object> res = new LinkedHashMap<String, Object>();
            res.put("valid", cmd.isValidQuickEntry());
            res.put("category", cmd.category.name());
            res.put("categoryDisplay", cmd.category.getDisplayName());
            res.put("title", cmd.title);
            res.put("amount", cmd.amount);
            res.put("currency", cmd.currency);
            res.put("date", cmd.date != null ? cmd.date.toString() : LocalDate.now().toString());
            res.put("status", cmd.status);
            res.put("paymentMethod", cmd.paymentMethod);
            res.put("summary", cmd.summaryLine());

            if (save && cmd.isValidQuickEntry()) {
                Category cat = Category.fromString(JsonCodec.str(body, "category", cmd.category.name()));
                String title = JsonCodec.str(body, "title", cmd.title);
                double amt = JsonCodec.num(body, "amount", cmd.amount);
                LocalDate due = Bill.parseFlexibleDate(JsonCodec.str(body, "date", cmd.date.toString()));
                String status = JsonCodec.str(body, "status", cmd.status);
                String pm = JsonCodec.str(body, "paymentMethod", cmd.paymentMethod);
                String accId = JsonCodec.str(body, "accountId", "");
                if (accId.isEmpty() && Bill.STATUS_PAID.equals(status)) {
                    WalletAccount acc = cmd.accountPreferCard ? findFirstCard(repo) : repo.getDefaultBankAccount();
                    if (acc != null) accId = acc.getId();
                }
                double tryAmt = repo.getExchangeRateService().convertToTry(amt, cmd.currency);
                Bill created = new Bill(null, cat, title, tryAmt, due, status, cmd.description, pm, 0, cmd.currency, amt, accId, "", 1);
                repo.saveBill(created);
                res.put("savedBill", billToMap(created));
            }
            sendJson(ex, 200, res);
            return;
        }

        if ("/api/invoices/smart-paste".equals(path) && "POST".equals(method)) {
            Map<String, Object> body = readJsonBody(ex);
            String rawText = JsonCodec.str(body, "text", "");
            List<SmartBillParser.ParseResult> items = SmartBillParser.parseMultiple(rawText, repo.getBills(), repo.getExchangeRateService());
            List<Map<String, Object>> parsedList = new ArrayList<Map<String, Object>>();
            for (SmartBillParser.ParseResult r : items) {
                Map<String, Object> pm = new LinkedHashMap<String, Object>();
                pm.put("category", r.category != null ? r.category.name() : Category.DIGER.name());
                pm.put("title", r.title);
                pm.put("amount", r.amount);
                pm.put("currency", r.currency);
                pm.put("dueDate", r.dueDate != null ? r.dueDate.toString() : LocalDate.now().toString());
                pm.put("consumption", r.consumption != null ? r.consumption : 0.0);
                pm.put("paymentMethod", r.paymentMethod != null ? r.paymentMethod : Bill.PAYMENT_AUTO);
                pm.put("duplicate", r.duplicateDetected);
                parsedList.add(pm);
            }
            Map<String, Object> res = new LinkedHashMap<String, Object>();
            res.put("items", parsedList);
            sendJson(ex, 200, res);
            return;
        }

        if ("/api/invoices/import-csv".equals(path) && "POST".equals(method)) {
            Map<String, Object> body = readJsonBody(ex);
            String rawCsv = JsonCodec.str(body, "csvText", "");
            boolean preview = JsonCodec.bool(body, "preview", true);
            List<BankStatementImporter.StatementRow> rows = BankStatementImporter.parseRawRows(rawCsv, repo.getBills(), repo.getIncomes());
            if (preview) {
                List<Map<String, Object>> rowMaps = new ArrayList<Map<String, Object>>();
                for (BankStatementImporter.StatementRow r : rows) {
                    Map<String, Object> rm = new LinkedHashMap<String, Object>();
                    rm.put("date", r.date != null ? r.date.toString() : LocalDate.now().toString());
                    rm.put("title", r.title);
                    rm.put("category", r.category != null ? r.category.name() : Category.DIGER.name());
                    rm.put("categoryDisplay", r.category != null ? r.category.getDisplayName() : "Diğer");
                    rm.put("amount", r.amount);
                    rm.put("isIncome", r.isIncome);
                    rm.put("duplicate", r.duplicate);
                    rm.put("selected", r.selected && !r.duplicate);
                    rowMaps.add(rm);
                }
                Map<String, Object> res = new LinkedHashMap<String, Object>();
                res.put("rows", rowMaps);
                sendJson(ex, 200, res);
                return;
            } else {
                int importedBills = 0;
                int importedIncomes = 0;
                for (BankStatementImporter.StatementRow r : rows) {
                    if (!r.selected || r.duplicate || r.amount <= 0) continue;
                    if (r.isIncome) {
                        YearMonth ym = r.date != null ? YearMonth.from(r.date) : YearMonth.now();
                        repo.saveIncome(new Income(null, ym, r.title, r.amount, Income.STATUS_RECEIVED));
                        importedIncomes++;
                    } else {
                        repo.saveBill(new Bill(null, r.category, r.title, r.amount, r.date,
                                Bill.STATUS_PAID, "Banka ekstresinden içe aktarıldı", Bill.PAYMENT_BANK, 0));
                        importedBills++;
                    }
                }
                repo.createBackupSnapshotNow("import");
                repo.runDataIntegrityAudit();
                Map<String, Object> res = new LinkedHashMap<String, Object>();
                res.put("importedBills", importedBills);
                res.put("importedIncomes", importedIncomes);
                sendJson(ex, 200, res);
                return;
            }
        }

        if ("/api/invoices/export-csv".equals(path) && "GET".equals(method)) {
            YearMonth period = parsePeriodParam(q.get("period"), an);
            List<Bill> src = an.getBillsForPeriod(period);
            StringBuilder sb = new StringBuilder("\uFEFF");
            sb.append("ID;Kategori;Baslik;Tutar;SonOdemeTarihi;Durum;OdemeYontemi;Aciklama\r\n");
            for (Bill b : src) {
                sb.append(String.join(";",
                        CsvCodec.escapeSafeExport(b.getId()),
                        CsvCodec.escapeSafeExport(b.getCategory().getDisplayName()),
                        CsvCodec.escapeSafeExport(b.getTitle()),
                        String.format(Theme.TR_LOCALE, "%.2f", b.getAmount()),
                        CsvCodec.escapeSafeExport(b.getFormattedDueDate()),
                        CsvCodec.escapeSafeExport(b.getEffectiveStatus()),
                        CsvCodec.escapeSafeExport(b.getPaymentMethod()),
                        CsvCodec.escapeSafeExport(b.getDescription())
                )).append("\r\n");
            }
            Headers h = ex.getResponseHeaders();
            h.set("Content-Type", "text/csv; charset=UTF-8");
            h.set("Content-Disposition", "attachment; filename=\"monetra_faturalar.csv\"");
            byte[] out = sb.toString().getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(200, out.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(out); }
            return;
        }

        if ("/api/invoices/export-html".equals(path) && "GET".equals(method)) {
            YearMonth period = parsePeriodParam(q.get("period"), an);
            File htmlFile = StatementExporter.exportMonthlyHtmlStatement(repo, an, period);
            byte[] out = Files.readAllBytes(htmlFile.toPath());
            Headers h = ex.getResponseHeaders();
            h.set("Content-Type", "text/html; charset=UTF-8");
            ex.sendResponseHeaders(200, out.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(out); }
            return;
        }

        // Single invoice routes /api/invoices/{id}
        String id = urlDecode(path.substring("/api/invoices/".length()));
        if ("PUT".equals(method)) {
            Bill existing = repo.getBillById(id);
            if (existing == null) {
                sendJsonError(ex, 404, "Fatura bulunamadı: " + id);
                return;
            }
            Map<String, Object> body = readJsonBody(ex);
            Bill updated = billFromPayload(existing, body, repo);
            repo.saveBill(updated);
            sendJson(ex, 200, billToMap(updated));
            return;
        }
        if ("DELETE".equals(method)) {
            boolean deleted = repo.deleteBill(id);
            Map<String, Object> res = new LinkedHashMap<String, Object>();
            res.put("deleted", deleted);
            res.put("canUndo", repo.canUndo());
            sendJson(ex, deleted ? 200 : 404, res);
            return;
        }
        sendJsonError(ex, 405, "Method Not Allowed");
    }

    // --- ANALYTICS ---

    private Map<String, Object> buildAnalyticsPayload(Map<String, String> q) {
        CsvRepository repo = activeRepo();
        SmartAnalyzer an = activeAnalyzer();
        YearMonth period = parsePeriodParam(q.get("period"), an);
        YearMonth targetMonth = (period != null) ? period : an.getCurrentYearMonth();
        long seed = 202611L;
        if (q.get("seed") != null) {
            try { seed = Long.parseLong(q.get("seed")); } catch (Exception ignored) {}
        }
        double cutTarget = 1500.0;
        if (q.get("cutTarget") != null) {
            try { cutTarget = Double.parseDouble(q.get("cutTarget")); } catch (Exception ignored) {}
        }

        SmartAnalyzer.HealthSummary health = an.evaluateFinancialHealth(targetMonth);
        SmartAnalyzer.ProjectionResult proj = an.calculateMonthEndProjection(targetMonth);

        // Sankey nodes (Aylik Gelir -> Kira, Faturalar, Tasarruf, Net Kalan)
        double income = an.getIncomeForPeriod(targetMonth);
        Map<Category, Double> catSpent = an.getCategorySpendingForPeriod(targetMonth);
        double totalSpent = 0.0;
        for (double v : catSpent.values()) totalSpent += v;
        double kiraAmt = catSpent.getOrDefault(Category.KIRA, 0.0);
        double faturalarAmt = Math.max(0.0, totalSpent - kiraAmt);
        double netSurplus = Math.max(0.0, income - totalSpent);
        double plannedSavings = netSurplus > 0 ? netSurplus * 0.45 : 0.0;
        double remainingLiquid = Math.max(0.0, netSurplus - plannedSavings);
        double deficit = (income > 0 && totalSpent > income) ? (totalSpent - income) : 0.0;
        double sourceTotal = Math.max(income, totalSpent);

        List<Map<String, Object>> sankeyNodes = new ArrayList<Map<String, Object>>();
        double dstSum = kiraAmt + faturalarAmt + plannedSavings + remainingLiquid + deficit;
        if (dstSum <= 0) dstSum = 1.0;
        if (kiraAmt > 0.01) sankeyNodes.add(sankeyNode("kira", "Kira", kiraAmt, (kiraAmt / dstSum) * 100.0, hex(CategoryStyle.colorFor(Category.KIRA)), "Sabit konut kirası"));
        if (faturalarAmt > 0.01) sankeyNodes.add(sankeyNode("faturalar", "Faturalar", faturalarAmt, (faturalarAmt / dstSum) * 100.0, hex(CategoryStyle.colorFor(Category.DOGALGAZ)), "Elektrik, Doğalgaz, Su, İnternet, Telefon, Diğer"));
        if (plannedSavings > 1.0) sankeyNodes.add(sankeyNode("tasarruf", "Tasarruf", plannedSavings, (plannedSavings / dstSum) * 100.0, "#10B981", "Hedef & acil fon payı"));
        if (remainingLiquid > 1.0) sankeyNodes.add(sankeyNode("net_kalan", "Net Kalan", remainingLiquid, (remainingLiquid / dstSum) * 100.0, "#38BDF8", "Serbest nakit fazlası"));
        if (deficit > 1.0) sankeyNodes.add(sankeyNode("acik", "Nakit Açığı", deficit, (deficit / dstSum) * 100.0, "#EF4444", "Geliri aşan harcama açığı"));

        Map<String, Object> sankeyMap = new LinkedHashMap<String, Object>();
        sankeyMap.put("sourceLabel", income > 0 ? "Aylık Gelir" : "Toplam Gider");
        sankeyMap.put("sourceTotal", sourceTotal);
        sankeyMap.put("nodes", sankeyNodes);

        // Monte Carlo
        List<SavingsGoal> goals = repo.getGoals();
        SavingsGoal activeGoal = goals.isEmpty() ? null : goals.get(0);
        MonteCarloSimulator.SimulationResult mc = MonteCarloSimulator.runFromRepository(an, activeGoal, MonteCarloSimulator.DEFAULT_ITERATIONS, seed);
        Map<String, Object> mcMap = new LinkedHashMap<String, Object>();
        mcMap.put("iterations", mc.iterations);
        mcMap.put("startingNetWorth", mc.startingNetWorth);
        mcMap.put("baseIncome", mc.baselineMonthlyIncome);
        mcMap.put("baseExpense", mc.baselineMonthlyExpense);
        mcMap.put("goalName", mc.goalName);
        mcMap.put("goalHitProbabilityPct", mc.goalHitProbabilityPct);
        List<Map<String, Object>> mcSeries = new ArrayList<Map<String, Object>>();
        for (int m = 0; m <= MonteCarloSimulator.HORIZON_MONTHS; m++) {
            Map<String, Object> pt = new LinkedHashMap<String, Object>();
            pt.put("month", m);
            pt.put("label", m == 0 ? "Bugün" : ("+" + m + " Ay"));
            pt.put("p10", Math.round(mc.p10[m] * 100.0) / 100.0);
            pt.put("p50", Math.round(mc.p50[m] * 100.0) / 100.0);
            pt.put("p90", Math.round(mc.p90[m] * 100.0) / 100.0);
            mcSeries.add(pt);
        }
        mcMap.put("series", mcSeries);

        // Bottleneck Radar
        SmartAnalyzer.BottleneckReport br = an.analyzeCashFlowBottlenecks(targetMonth);
        Map<String, Object> bottleMap = new LinkedHashMap<String, Object>();
        bottleMap.put("daysInMonth", br.daysInMonth);
        bottleMap.put("openingCash", br.openingCash);
        bottleMap.put("paydayInflow", br.paydayInflow);
        bottleMap.put("minProjectedCash", br.minProjectedCash);
        bottleMap.put("minCashDay", br.minCashDay);
        bottleMap.put("peakOutflowDay", br.peakOutflowDay);
        bottleMap.put("peakOutflowAmount", br.peakOutflowAmount);
        bottleMap.put("hasBottleneck", br.hasBottleneck);
        bottleMap.put("safeBufferThreshold", br.safeBufferThreshold);
        bottleMap.put("summaryAdvice", br.summaryAdvice);
        List<Map<String, Object>> dailySeries = new ArrayList<Map<String, Object>>();
        for (int d = 1; d <= br.daysInMonth; d++) {
            Map<String, Object> dm = new LinkedHashMap<String, Object>();
            dm.put("day", d);
            dm.put("cash", Math.round(br.dailyCashCurve[d] * 100.0) / 100.0);
            dm.put("outflow", Math.round(br.dailyOutflows[d] * 100.0) / 100.0);
            dm.put("isDip", br.dailyCashCurve[d] < br.safeBufferThreshold);
            dailySeries.add(dm);
        }
        bottleMap.put("series", dailySeries);

        // Knapsack Optimizer
        KnapsackBudgetOptimizer.Solution kSol = KnapsackBudgetOptimizer.solveFromAnalyzer(an, targetMonth, cutTarget);

        // Category spending for simulator
        List<Map<String, Object>> simCats = new ArrayList<Map<String, Object>>();
        Category[] simOrder = {Category.DOGALGAZ, Category.ELEKTRIK, Category.SU, Category.INTERNET, Category.TELEFON};
        for (Category c : simOrder) {
            Map<String, Object> sm = new LinkedHashMap<String, Object>();
            sm.put("category", c.name());
            sm.put("displayName", c.getDisplayName());
            sm.put("color", hex(CategoryStyle.colorFor(c)));
            sm.put("spent", catSpent.getOrDefault(c, 0.0));
            simCats.add(sm);
        }

        // Health map
        Map<String, Object> healthMap = new LinkedHashMap<String, Object>();
        healthMap.put("score", health.score);
        healthMap.put("label", health.label);
        healthMap.put("color", hex(health.color));
        healthMap.put("bullets", health.bullets);

        // Projection map
        Map<String, Object> projMap = new LinkedHashMap<String, Object>();
        projMap.put("actualSpent", proj.actualSpent);
        projMap.put("estimatedRemaining", proj.estimatedRemaining);
        projMap.put("projectedTotal", proj.projectedTotal);
        projMap.put("totalBudget", proj.totalBudget);
        projMap.put("actualCategoryCount", proj.actualCategories.size());

        List<Map<String, Object>> insightMaps = new ArrayList<Map<String, Object>>();
        for (Insight ins : an.generateInsightsForPeriod(targetMonth)) {
            insightMaps.add(insightToMap(ins));
        }

        List<Map<String, Object>> goalMaps = new ArrayList<Map<String, Object>>();
        for (SavingsGoal g : goals) goalMaps.add(goalToMap(g));

        Map<String, Object> res = new LinkedHashMap<String, Object>();
        res.put("period", targetMonth.toString());
        res.put("periodLabel", capitalizeFirst(targetMonth.format(SmartAnalyzer.MONTH_FULL_FORMATTER)));
        res.put("periods", buildPeriodsList(an));
        res.put("health", healthMap);
        res.put("projection", projMap);
        res.put("sankey", sankeyMap);
        res.put("monteCarlo", mcMap);
        res.put("bottleneck", bottleMap);
        res.put("knapsack", knapsackToMap(kSol));
        res.put("insights", insightMaps);
        res.put("simulatorCategories", simCats);
        res.put("totalSpending", totalSpent);
        res.put("annualSubscriptionCost", an.getAnnualSubscriptionCost());
        res.put("goals", goalMaps);
        res.put("telemetry", buildTelemetryPayload(repo, an, targetMonth, kSol, mc));
        return res;
    }

    private Map<String, Object> buildTelemetryPayload(
            CsvRepository repo,
            SmartAnalyzer an,
            YearMonth targetMonth,
            KnapsackBudgetOptimizer.Solution kSolOpt,
            MonteCarloSimulator.SimulationResult mcOpt
    ) {
        KnapsackBudgetOptimizer.Solution kSol = (kSolOpt != null)
                ? kSolOpt
                : KnapsackBudgetOptimizer.solveFromAnalyzer(an, targetMonth, 1500.0);
        List<SavingsGoal> goals = repo.getGoals();
        SavingsGoal activeGoal = goals.isEmpty() ? null : goals.get(0);
        MonteCarloSimulator.SimulationResult mc = (mcOpt != null)
                ? mcOpt
                : MonteCarloSimulator.runFromRepository(an, activeGoal, MonteCarloSimulator.DEFAULT_ITERATIONS, 202611L);

        List<Map<String, Object>> engines = new ArrayList<Map<String, Object>>();
        for (TelemetryRegistry.EngineMetric em : TelemetryRegistry.getAllMetrics()) {
            Map<String, Object> row = new LinkedHashMap<String, Object>();
            row.put("name", em.name);
            row.put("latencyMs", Math.round(em.latencyMs * 100.0) / 100.0);
            row.put("inputSizeN", em.inputSizeN);
            row.put("detailSpec", em.detailSpec);
            row.put("bigO", em.bigO);
            engines.add(row);
        }

        Map<String, Object> knapsackMatrix = new LinkedHashMap<String, Object>();
        knapsackMatrix.put("n", kSol.candidateCountN);
        knapsackMatrix.put("w", kSol.capacityStatesW);
        knapsackMatrix.put("cells", (long) kSol.candidateCountN * kSol.capacityStatesW);
        knapsackMatrix.put("elapsedMs", Math.round(kSol.elapsedMs * 100.0) / 100.0);
        knapsackMatrix.put("targetCut", kSol.requestedTargetCut);
        knapsackMatrix.put("achieved", kSol.achievedMonthlySavings);

        Map<String, Object> mcStats = new LinkedHashMap<String, Object>();
        mcStats.put("iterations", mc.iterations);
        mcStats.put("startNetWorth", Math.round(mc.startingNetWorth * 100.0) / 100.0);
        mcStats.put("p10End", Math.round(mc.p10[MonteCarloSimulator.HORIZON_MONTHS] * 100.0) / 100.0);
        mcStats.put("p50End", Math.round(mc.p50[MonteCarloSimulator.HORIZON_MONTHS] * 100.0) / 100.0);
        mcStats.put("p90End", Math.round(mc.p90[MonteCarloSimulator.HORIZON_MONTHS] * 100.0) / 100.0);
        mcStats.put("goalName", mc.goalName);
        mcStats.put("goalHitProbabilityPct", Math.round(mc.goalHitProbabilityPct * 10.0) / 10.0);

        // Z-Score thresholds per category for targetMonth
        List<Map<String, Object>> zScores = new ArrayList<Map<String, Object>>();
        List<Bill> allBills = repo.getBills();
        Map<Category, Double> curCats = an.getCategorySpendingForPeriod(targetMonth);
        for (Category cat : Category.values()) {
            double latestAmt = curCats.getOrDefault(cat, 0.0);
            List<Bill> prior = new ArrayList<Bill>();
            for (Bill b : allBills) {
                if (b.getCategory() == cat && b.getDueDate() != null
                        && YearMonth.from(b.getDueDate()).isBefore(targetMonth)) {
                    prior.add(b);
                }
            }
            double z = SmartAnalyzer.computeZScore(latestAmt, prior);
            if (latestAmt > 0 || prior.size() >= 2) {
                Map<String, Object> zm = new LinkedHashMap<String, Object>();
                zm.put("category", cat.name());
                zm.put("displayName", cat.getDisplayName());
                zm.put("latestAmount", Math.round(latestAmt * 100.0) / 100.0);
                zm.put("sampleCount", prior.size());
                zm.put("zScore", Math.round(z * 100.0) / 100.0);
                zm.put("thresholdSigma", 1.65);
                zm.put("flagged", z >= 1.65);
                zScores.add(zm);
            }
        }

        File vf = repo.getVaultFile();
        boolean vaultExists = vf != null && vf.exists();
        DataIntegrityAuditor.AuditReport auditRep = repo.getLastAuditReport();
        Map<String, Object> storage = new LinkedHashMap<String, Object>();
        storage.put("lockMode", "ReentrantReadWriteLock(fair=true)");
        storage.put("atomicMode", "FD.sync() + ATOMIC_MOVE");
        storage.put("pinEnabled", repo.getConfig().hasPin());
        storage.put("unlocked", !repo.isVaultLocked());
        storage.put("vaultFileExists", vaultExists);
        storage.put("vaultFileBytes", vaultExists ? vf.length() : 0L);
        storage.put("backupCount", repo.listBillBackupFiles().size());
        storage.put("auditBadge", auditRep != null ? auditRep.badgeText : "Bütünlük Doğrulandı • 0 Hata");
        storage.put("checkedRecords", auditRep != null ? auditRep.checkedRecords : 0);
        storage.put("heartbeatActive", heartbeatWatchdog != null);
        storage.put("port", port);
        storage.put("uptimeSec", Math.max(0L, (System.currentTimeMillis() - serverStartedAtMs) / 1000L));

        Map<String, Object> tel = new LinkedHashMap<String, Object>();
        tel.put("period", targetMonth.toString());
        tel.put("lastTrigger", TelemetryRegistry.getLastTrigger());
        tel.put("engines", engines);
        tel.put("knapsackMatrix", knapsackMatrix);
        tel.put("monteCarlo", mcStats);
        tel.put("zScores", zScores);
        tel.put("storage", storage);
        return tel;
    }

    private void handleKnapsackPost(HttpExchange ex) throws IOException {
        Map<String, Object> body = readJsonBody(ex);
        double targetCut = JsonCodec.num(body, "targetCut", 1500.0);
        SmartAnalyzer an = activeAnalyzer();
        YearMonth ym = parsePeriodParam(JsonCodec.str(body, "period", ""), an);
        if (ym == null) ym = an.getCurrentYearMonth();
        KnapsackBudgetOptimizer.Solution sol = KnapsackBudgetOptimizer.solveFromAnalyzer(an, ym, targetCut);
        sendJson(ex, 200, knapsackToMap(sol));
    }

    // --- BUDGETS ---

    private void handleBudgetsRoute(HttpExchange ex, String method, String path, Map<String, String> q) throws IOException {
        CsvRepository repo = activeRepo();
        SmartAnalyzer an = activeAnalyzer();

        if ("/api/budgets".equals(path) && "GET".equals(method)) {
            YearMonth period = parsePeriodParam(q.get("period"), an);
            double totalSpent = an.getSpendingForPeriod(period);
            double totalBudget = an.getTotalMonthlyBudget();
            double totalIncome = an.getIncomeForPeriod(period);
            double totalPct = totalBudget > 0 ? (totalSpent / totalBudget) * 100.0 : 0.0;
            List<CategoryBudgetStatus> statuses = an.getCategoryBudgetStatusesForPeriod(period);

            List<Map<String, Object>> items = new ArrayList<Map<String, Object>>();
            for (CategoryBudgetStatus st : statuses) {
                Map<String, Object> m = new LinkedHashMap<String, Object>();
                m.put("category", st.getCategory().name());
                m.put("displayName", st.getCategory().getDisplayName());
                m.put("color", hex(CategoryStyle.colorFor(st.getCategory())));
                m.put("spent", st.getSpent());
                m.put("limit", st.getLimit());
                m.put("percentage", st.getPercentage());
                m.put("level", st.getLevel().name());
                m.put("isFixed", st.isFixedCategory());
                items.add(m);
            }

            Map<String, Object> res = new LinkedHashMap<String, Object>();
            res.put("period", period != null ? period.toString() : "ALL");
            res.put("periodLabel", period != null ? capitalizeFirst(period.format(SmartAnalyzer.MONTH_FULL_FORMATTER)) : "Tüm Dönemler");
            res.put("periods", buildPeriodsList(an));
            res.put("totalSpent", totalSpent);
            res.put("totalBudget", totalBudget);
            res.put("totalIncome", totalIncome);
            res.put("unallocatedCash", totalIncome - totalBudget);
            res.put("usagePct", totalPct);
            res.put("items", items);
            sendJson(ex, 200, res);
            return;
        }

        if (path.startsWith("/api/budgets/") && "PUT".equals(method)) {
            String rawCat = urlDecode(path.substring("/api/budgets/".length()));
            Category cat = Category.fromString(rawCat);
            Map<String, Object> body = readJsonBody(ex);
            double limit = Math.max(0.0, JsonCodec.num(body, "limit", repo.getBudgetLimit(cat)));
            repo.setBudgetLimit(cat, limit);
            Map<String, Object> res = new LinkedHashMap<String, Object>();
            res.put("category", cat.name());
            res.put("limit", repo.getBudgetLimit(cat));
            sendJson(ex, 200, res);
            return;
        }
        sendJsonError(ex, 405, "Method Not Allowed");
    }

    // --- INCOMES ---

    private void handleIncomesRoute(HttpExchange ex, String method, String path, Map<String, String> q) throws IOException {
        CsvRepository repo = activeRepo();
        SmartAnalyzer an = activeAnalyzer();

        if ("/api/incomes".equals(path) && "GET".equals(method)) {
            YearMonth period = parsePeriodParam(q.get("period"), an);
            List<Income> list = repo.getIncomesForPeriod(period);
            List<Map<String, Object>> items = new ArrayList<Map<String, Object>>();
            for (Income inc : list) items.add(incomeToMap(inc));
            Map<String, Object> res = new LinkedHashMap<String, Object>();
            res.put("incomes", items);
            res.put("totalIncome", an.getIncomeForPeriod(period));
            sendJson(ex, 200, res);
            return;
        }
        if ("/api/incomes".equals(path) && "POST".equals(method)) {
            Map<String, Object> body = readJsonBody(ex);
            String monthStr = JsonCodec.str(body, "month", YearMonth.now().toString());
            YearMonth ym = parseYearMonthSafe(monthStr);
            if (ym == null) ym = an.getCurrentYearMonth();
            String source = JsonCodec.str(body, "source", "Maaş Geliri");
            double amount = Math.max(0.0, JsonCodec.num(body, "amount", 0.0));
            String status = JsonCodec.str(body, "status", Income.STATUS_RECEIVED);
            String accId = JsonCodec.str(body, "accountId", "");
            Income inc = new Income(null, ym, source, amount, status);
            if (!accId.isEmpty() || Income.STATUS_RECEIVED.equals(status)) {
                repo.recordIncomeToAccount(inc, accId);
            } else {
                repo.saveIncome(inc);
            }
            Map<String, Object> res = incomeToMap(inc);
            res.put("automationNote", repo.getLastAutomationExecutionNote());
            sendJson(ex, 200, res);
            return;
        }
        if (path.startsWith("/api/incomes/") && "DELETE".equals(method)) {
            String id = urlDecode(path.substring("/api/incomes/".length()));
            boolean ok = repo.deleteIncome(id);
            Map<String, Object> res = new LinkedHashMap<String, Object>();
            res.put("deleted", ok);
            sendJson(ex, ok ? 200 : 404, res);
            return;
        }
        sendJsonError(ex, 405, "Method Not Allowed");
    }

    // --- AUTOMATION RULES ---

    private void handleRulesRoute(HttpExchange ex, String method, String path) throws IOException {
        CsvRepository repo = activeRepo();
        SmartAnalyzer an = activeAnalyzer();

        if ("/api/rules".equals(path) && "GET".equals(method)) {
            List<Map<String, Object>> list = new ArrayList<Map<String, Object>>();
            for (AutomationRule r : repo.getAutomationRules()) list.add(ruleToMap(r));
            List<Map<String, Object>> goals = new ArrayList<Map<String, Object>>();
            for (SavingsGoal g : repo.getGoals()) goals.add(goalToMap(g));
            Map<String, Object> res = new LinkedHashMap<String, Object>();
            res.put("rules", list);
            res.put("goals", goals);
            sendJson(ex, 200, res);
            return;
        }
        if ("/api/rules".equals(path) && "POST".equals(method)) {
            Map<String, Object> body = readJsonBody(ex);
            AutomationRule rule = new AutomationRule(
                    null,
                    JsonCodec.str(body, "name", "Yeni Kural"),
                    JsonCodec.str(body, "triggerType", AutomationRule.TRIG_INCOME_ADDED),
                    JsonCodec.num(body, "thresholdValue", 0.0),
                    JsonCodec.str(body, "actionType", AutomationRule.ACT_ALLOCATE_GOAL_PCT),
                    JsonCodec.str(body, "targetId", ""),
                    JsonCodec.num(body, "actionParam", 15.0),
                    JsonCodec.bool(body, "enabled", true),
                    0, null
            );
            repo.saveAutomationRule(rule);
            sendJson(ex, 200, ruleToMap(rule));
            return;
        }
        if ("/api/rules/evaluate".equals(path) && "POST".equals(method)) {
            YearMonth cur = an.getCurrentYearMonth();
            double maxSpike = an.getMaxUtilitySpikePercentForPeriod(cur);
            int overdue = an.getOverdueBillsCount();
            int triggered = 0;
            for (AutomationRule r : repo.getAutomationRules()) {
                if (!r.isEnabled()) continue;
                boolean hit = false;
                if (AutomationRule.TRIG_BILL_SPIKE.equals(r.getTriggerType()) && maxSpike >= r.getThresholdValue()) hit = true;
                if (AutomationRule.TRIG_BILL_OVERDUE.equals(r.getTriggerType()) && overdue >= Math.max(1, (int) r.getThresholdValue())) hit = true;
                if (hit) {
                    r.markFiredNow();
                    repo.saveAutomationRule(r);
                    triggered++;
                }
            }
            Map<String, Object> res = new LinkedHashMap<String, Object>();
            res.put("evaluated", repo.getAutomationRules().size());
            res.put("triggered", triggered);
            res.put("maxSpikePct", maxSpike);
            res.put("overdueCount", overdue);
            sendJson(ex, 200, res);
            return;
        }
        if (path.startsWith("/api/rules/") && path.endsWith("/toggle") && ("PUT".equals(method) || "POST".equals(method))) {
            String id = urlDecode(path.substring("/api/rules/".length(), path.length() - "/toggle".length()));
            for (AutomationRule r : repo.getAutomationRules()) {
                if (r.getId().equals(id)) {
                    r.setEnabled(!r.isEnabled());
                    repo.saveAutomationRule(r);
                    sendJson(ex, 200, ruleToMap(r));
                    return;
                }
            }
            sendJsonError(ex, 404, "Kural bulunamadi: " + id);
            return;
        }
        if (path.startsWith("/api/rules/") && "DELETE".equals(method)) {
            String id = urlDecode(path.substring("/api/rules/".length()));
            boolean ok = repo.deleteAutomationRule(id);
            Map<String, Object> res = new LinkedHashMap<String, Object>();
            res.put("deleted", ok);
            sendJson(ex, ok ? 200 : 404, res);
            return;
        }
        sendJsonError(ex, 405, "Method Not Allowed");
    }

    // --- SETTINGS (Accounts, Transfers, Goals, Subscriptions, Debts, Backups, Theme) ---

    private void handleSettingsRoute(HttpExchange ex, String method, String path, Map<String, String> q) throws IOException {
        CsvRepository repo = activeRepo();
        SmartAnalyzer an = activeAnalyzer();

        if ("/api/settings".equals(path) && "GET".equals(method)) {
            double nextInstallment = an.getNextMonthInstallmentLoad();
            LocalDate today = LocalDate.now();
            List<Map<String, Object>> accs = new ArrayList<Map<String, Object>>();
            for (WalletAccount a : repo.getAccounts()) {
                Map<String, Object> m = accountToMap(a);
                if (a.isCreditCard()) {
                    m.put("daysUntilCutoff", a.getDaysUntilStatementCutoff(today));
                    m.put("nextInstallmentLoad", nextInstallment);
                }
                accs.add(m);
            }
            List<Map<String, Object>> backups = new ArrayList<Map<String, Object>>();
            for (File f : repo.listBillBackupFiles()) {
                Map<String, Object> bm = new LinkedHashMap<String, Object>();
                bm.put("name", f.getName());
                bm.put("sizeBytes", f.length());
                backups.add(bm);
            }
            List<Map<String, Object>> debts = new ArrayList<Map<String, Object>>();
            for (DebtEntry d : repo.getDebtEntries()) debts.add(debtToMap(d));
            List<Map<String, Object>> goals = new ArrayList<Map<String, Object>>();
            for (SavingsGoal g : repo.getGoals()) goals.add(goalToMap(g));
            List<Map<String, Object>> subs = new ArrayList<Map<String, Object>>();
            for (Subscription s : repo.getSubscriptions()) subs.add(subscriptionToMap(s, repo.getExchangeRateService()));

            File vf = repo.getVaultFile();
            boolean vaultExists = vf != null && vf.exists();
            long vaultBytes = vaultExists ? vf.length() : 0L;
            Map<String, Object> res = new LinkedHashMap<String, Object>();
            res.put("accounts", accs);
            res.put("backups", backups);
            res.put("debts", debts);
            res.put("goals", goals);
            res.put("subscriptions", subs);
            res.put("pinEnabled", repo.getConfig().hasPin());
            res.put("themeMode", repo.getConfig().getThemeMode());
            res.put("fx", fxMap(repo.getExchangeRateService()));
            res.put("canUndo", repo.canUndo());
            res.put("vaultFileExists", vaultExists);
            res.put("vaultFileBytes", vaultBytes);
            res.put("integrity", auditReportToMap(repo.getLastAuditReport()));
            sendJson(ex, 200, res);
            return;
        }

        if ("/api/settings/theme".equals(path) && "PUT".equals(method)) {
            Map<String, Object> body = readJsonBody(ex);
            String mode = JsonCodec.str(body, "themeMode", "DARK");
            repo.getConfig().setThemeMode(mode);
            Theme.setThemeModeFromString(mode);
            Map<String, Object> res = new LinkedHashMap<String, Object>();
            res.put("themeMode", repo.getConfig().getThemeMode());
            sendJson(ex, 200, res);
            return;
        }

        if ("/api/settings/accounts".equals(path) && "POST".equals(method)) {
            Map<String, Object> body = readJsonBody(ex);
            String name = JsonCodec.str(body, "name", "Yeni Hesap");
            String type = JsonCodec.str(body, "type", WalletAccount.TYPE_BANK);
            double balance = JsonCodec.num(body, "balance", 0.0);
            double limit = JsonCodec.num(body, "limit", 0.0);
            int stmtDay = JsonCodec.integer(body, "statementDay", 15);
            int dueDay = JsonCodec.integer(body, "dueDay", 25);
            WalletAccount acc = new WalletAccount(null, name, type, balance, limit, stmtDay, dueDay);
            repo.saveAccount(acc);
            sendJson(ex, 200, accountToMap(acc));
            return;
        }

        if (path.startsWith("/api/settings/accounts/") && path.endsWith("/ledger") && "GET".equals(method)) {
            String id = urlDecode(path.substring("/api/settings/accounts/".length(), path.length() - "/ledger".length()));
            List<Map<String, Object>> txList = new ArrayList<Map<String, Object>>();
            for (AccountTransaction tx : repo.getTransactionsForAccount(id)) {
                Map<String, Object> tm = new LinkedHashMap<String, Object>();
                tm.put("id", tx.getId());
                tm.put("timestamp", tx.getFormattedTimestamp());
                tm.put("accountName", tx.getAccountName());
                tm.put("type", tx.getType());
                tm.put("description", tx.getDescription());
                tm.put("amount", tx.getAmount());
                tm.put("balanceAfter", tx.getBalanceAfter());
                txList.add(tm);
            }
            Map<String, Object> res = new LinkedHashMap<String, Object>();
            res.put("transactions", txList);
            sendJson(ex, 200, res);
            return;
        }

        if (path.startsWith("/api/settings/accounts/") && path.endsWith("/pay-card") && "POST".equals(method)) {
            String cardId = urlDecode(path.substring("/api/settings/accounts/".length(), path.length() - "/pay-card".length()));
            Map<String, Object> body = readJsonBody(ex);
            String sourceId = JsonCodec.str(body, "sourceAccountId", "");
            WalletAccount card = repo.getAccountById(cardId);
            if (card == null || !card.isCreditCard()) {
                sendJsonError(ex, 404, "Kredi kartı hesabı bulunamadı.");
                return;
            }
            double amt = JsonCodec.num(body, "amount", card.getCardUsedAmount());
            if (sourceId.isEmpty()) {
                WalletAccount def = repo.getDefaultBankAccount();
                if (def != null) sourceId = def.getId();
            }
            double paid = repo.payCreditCardStatement(cardId, sourceId, amt);
            Map<String, Object> res = new LinkedHashMap<String, Object>();
            res.put("paid", paid);
            res.put("canUndo", repo.canUndo());
            sendJson(ex, 200, res);
            return;
        }

        if (path.startsWith("/api/settings/accounts/") && "DELETE".equals(method)) {
            String id = urlDecode(path.substring("/api/settings/accounts/".length()));
            boolean ok = repo.deleteAccount(id);
            Map<String, Object> res = new LinkedHashMap<String, Object>();
            res.put("deleted", ok);
            sendJson(ex, ok ? 200 : 404, res);
            return;
        }

        if ("/api/settings/transfer".equals(path) && "POST".equals(method)) {
            Map<String, Object> body = readJsonBody(ex);
            String fromId = JsonCodec.str(body, "fromAccountId", "");
            String toTarget = JsonCodec.str(body, "toTarget", "");
            double amt = JsonCodec.num(body, "amount", 0.0);
            String note = JsonCodec.str(body, "note", "Çift taraflı transfer");
            boolean ok;
            if (toTarget.startsWith("GOAL:")) {
                ok = repo.transferToSavingsGoal(fromId, toTarget.substring(5), amt, note);
            } else if (toTarget.startsWith("ACC:")) {
                ok = repo.transferBetweenAccounts(fromId, toTarget.substring(4), amt, note);
            } else {
                ok = repo.transferBetweenAccounts(fromId, toTarget, amt, note);
            }
            Map<String, Object> res = new LinkedHashMap<String, Object>();
            res.put("ok", ok);
            res.put("canUndo", repo.canUndo());
            sendJson(ex, ok ? 200 : 400, res);
            return;
        }

        if ("/api/settings/audit".equals(path) && "POST".equals(method)) {
            DataIntegrityAuditor.AuditReport report = repo.runDataIntegrityAudit();
            sendJson(ex, 200, auditReportToMap(report));
            return;
        }

        if ("/api/settings/backups/preview".equals(path) && "GET".equals(method)) {
            String fileName = q.get("fileName");
            if (fileName == null || fileName.trim().isEmpty()) {
                sendJsonError(ex, 400, "Yedek dosya adı belirtilmedi.");
                return;
            }
            File target = new File(repo.getBackupDir(), new File(fileName.trim()).getName());
            if (!target.exists()) {
                sendJsonError(ex, 404, "Yedek dosyası bulunamadı: " + target.getName());
                return;
            }
            List<Bill> rows = repo.previewBillsFromBackup(target);
            double totalAmount = 0.0;
            List<Map<String, Object>> sampleRows = new ArrayList<Map<String, Object>>();
            int limit = Math.min(rows.size(), 25);
            for (int i = 0; i < rows.size(); i++) {
                Bill b = rows.get(i);
                totalAmount += b.getAmount();
                if (i < limit) {
                    Map<String, Object> bm = new LinkedHashMap<String, Object>();
                    bm.put("id", b.getId());
                    bm.put("title", b.getTitle());
                    bm.put("category", b.getCategory().getDisplayName());
                    bm.put("amount", b.getAmount());
                    bm.put("dueDate", b.getFormattedDueDate());
                    bm.put("status", b.getEffectiveStatus());
                    sampleRows.add(bm);
                }
            }
            Map<String, Object> res = new LinkedHashMap<String, Object>();
            res.put("fileName", target.getName());
            res.put("sizeBytes", target.length());
            res.put("billCount", rows.size());
            res.put("totalAmount", totalAmount);
            res.put("sampleRows", sampleRows);
            sendJson(ex, 200, res);
            return;
        }

        if ("/api/settings/backups/restore".equals(path) && "POST".equals(method)) {
            Map<String, Object> body = readJsonBody(ex);
            String fileName = JsonCodec.str(body, "fileName", "");
            File target = new File(repo.getBackupDir(), new File(fileName).getName());
            boolean ok = repo.restoreBillsFromBackup(target);
            Map<String, Object> res = new LinkedHashMap<String, Object>();
            res.put("restored", ok);
            sendJson(ex, ok ? 200 : 404, res);
            return;
        }

        if ("/api/settings/reset-workspace".equals(path) && "POST".equals(method)) {
            repo.clearWorkspaceForFreshStart();
            sendJson(ex, 200, Collections.singletonMap("reset", true));
            return;
        }

        if ("/api/settings/load-samples".equals(path) && "POST".equals(method)) {
            repo.loadSampleBills();
            sendJson(ex, 200, Collections.singletonMap("loaded", true));
            return;
        }

        if ("/api/settings/goals".equals(path) && "POST".equals(method)) {
            Map<String, Object> body = readJsonBody(ex);
            String id = JsonCodec.str(body, "id", "");
            SavingsGoal g = new SavingsGoal(
                    id.isEmpty() ? null : id,
                    JsonCodec.str(body, "name", "Yeni Hedef"),
                    JsonCodec.num(body, "targetAmount", 10000.0),
                    JsonCodec.num(body, "savedAmount", 0.0),
                    Bill.parseFlexibleDate(JsonCodec.str(body, "targetDate", LocalDate.now().plusMonths(6).toString()))
            );
            repo.saveGoal(g);
            sendJson(ex, 200, goalToMap(g));
            return;
        }

        if (path.startsWith("/api/settings/goals/") && "DELETE".equals(method)) {
            String id = urlDecode(path.substring("/api/settings/goals/".length()));
            boolean ok = repo.deleteGoal(id);
            sendJson(ex, ok ? 200 : 404, Collections.singletonMap("deleted", ok));
            return;
        }

        if ("/api/settings/subscriptions".equals(path) && "POST".equals(method)) {
            Map<String, Object> body = readJsonBody(ex);
            Subscription s = new Subscription(
                    null,
                    Category.fromString(JsonCodec.str(body, "category", "DIGER")),
                    JsonCodec.str(body, "title", "Yeni Abonelik"),
                    JsonCodec.num(body, "amount", 0.0),
                    JsonCodec.integer(body, "dayOfMonth", 1),
                    JsonCodec.str(body, "paymentMethod", Bill.PAYMENT_CARD),
                    JsonCodec.bool(body, "active", true),
                    JsonCodec.integer(body, "paidInstallments", 0),
                    JsonCodec.integer(body, "totalInstallments", 0),
                    JsonCodec.str(body, "currency", ExchangeRateService.CURRENCY_TRY)
            );
            repo.saveSubscription(s);
            sendJson(ex, 200, subscriptionToMap(s, repo.getExchangeRateService()));
            return;
        }

        if (path.startsWith("/api/settings/subscriptions/") && "DELETE".equals(method)) {
            String id = urlDecode(path.substring("/api/settings/subscriptions/".length()));
            boolean ok = repo.deleteSubscription(id);
            sendJson(ex, ok ? 200 : 404, Collections.singletonMap("deleted", ok));
            return;
        }

        if ("/api/settings/debts".equals(path) && "POST".equals(method)) {
            Map<String, Object> body = readJsonBody(ex);
            DebtEntry d = new DebtEntry(
                    null,
                    JsonCodec.str(body, "personName", "Ortak Kişi"),
                    JsonCodec.str(body, "type", DebtEntry.TYPE_RECEIVABLE),
                    JsonCodec.str(body, "description", ""),
                    JsonCodec.num(body, "amount", 0.0),
                    Bill.parseFlexibleDate(JsonCodec.str(body, "dueDate", LocalDate.now().plusDays(7).toString())),
                    DebtEntry.STATUS_PENDING,
                    ""
            );
            repo.saveDebtEntry(d);
            sendJson(ex, 200, debtToMap(d));
            return;
        }

        if (path.startsWith("/api/settings/debts/") && path.endsWith("/settle") && "POST".equals(method)) {
            String id = urlDecode(path.substring("/api/settings/debts/".length(), path.length() - "/settle".length()));
            Map<String, Object> body = readJsonBody(ex);
            boolean ok = repo.settleDebtEntry(id, JsonCodec.str(body, "accountId", ""));
            sendJson(ex, ok ? 200 : 404, Collections.singletonMap("settled", ok));
            return;
        }

        if (path.startsWith("/api/settings/debts/") && "DELETE".equals(method)) {
            String id = urlDecode(path.substring("/api/settings/debts/".length()));
            boolean ok = repo.deleteDebtEntry(id);
            sendJson(ex, ok ? 200 : 404, Collections.singletonMap("deleted", ok));
            return;
        }

        sendJsonError(ex, 405, "Method Not Allowed");
    }

    // --- SERIALIZATION MAPPERS ---

    private Map<String, Object> billToMap(Bill b) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("id", b.getId());
        m.put("category", b.getCategory().name());
        m.put("categoryDisplay", b.getCategory().getDisplayName());
        m.put("categoryColor", hex(CategoryStyle.colorFor(b.getCategory())));
        m.put("title", b.getTitle());
        m.put("amount", b.getAmount());
        m.put("dueDate", b.getFormattedDueDate());
        m.put("businessDueDate", b.getEffectiveBusinessDueDate() != null ? b.getEffectiveBusinessDueDate().toString() : "");
        m.put("status", b.getStatus());
        m.put("effectiveStatus", b.getEffectiveStatus());
        m.put("isOverdue", b.isOverdue());
        m.put("isPaid", b.isPaid());
        m.put("description", b.getDescription());
        m.put("paymentMethod", b.getPaymentMethod());
        m.put("isAutomaticPayment", b.isAutomaticPayment());
        m.put("consumptionAmount", b.getConsumptionAmount());
        m.put("consumptionUnit", Bill.getConsumptionUnit(b.getCategory()));
        m.put("currency", b.getCurrency());
        m.put("originalAmount", b.getOriginalAmount());
        m.put("accountId", b.getAccountId());
        m.put("receiptPath", b.getReceiptPath());
        m.put("hasReceipt", b.hasReceipt());
        m.put("splitCount", b.getSplitCount());
        m.put("totalBeforeSplit", b.getTotalBeforeSplit());
        m.put("shareSummary", b.buildShareSummaryText());
        return m;
    }

    private Bill billFromPayload(Bill base, Map<String, Object> body, CsvRepository repo) {
        Category cat = Category.fromString(JsonCodec.str(body, "category", base != null ? base.getCategory().name() : "DIGER"));
        String title = JsonCodec.str(body, "title", base != null ? base.getTitle() : "");
        String cur = ExchangeRateService.normalizeCurrency(JsonCodec.str(body, "currency", base != null ? base.getCurrency() : ExchangeRateService.CURRENCY_TRY));
        int split = Math.max(1, Math.min(4, JsonCodec.integer(body, "splitCount", base != null ? base.getSplitCount() : 1)));
        double rawOrig = JsonCodec.num(body, "originalAmount", JsonCodec.num(body, "amount", base != null ? base.getOriginalAmount() : 0.0));
        double effectiveTry = repo.getExchangeRateService().convertToTry(rawOrig, cur) / split;
        if (base != null && !body.containsKey("amount") && !body.containsKey("originalAmount")) {
            effectiveTry = base.getAmount();
            rawOrig = base.getOriginalAmount();
        }
        String dueStr = JsonCodec.str(body, "dueDate", base != null ? base.getFormattedDueDate() : LocalDate.now().toString());
        LocalDate dueDate;
        try {
            dueDate = Bill.parseFlexibleDate(dueStr);
        } catch (Exception e) {
            dueDate = (base != null) ? base.getDueDate() : LocalDate.now();
        }
        String status = JsonCodec.str(body, "status", base != null ? base.getStatus() : Bill.STATUS_PENDING);
        String desc = JsonCodec.str(body, "description", base != null ? base.getDescription() : "");
        String pm = JsonCodec.str(body, "paymentMethod", base != null ? base.getPaymentMethod() : Bill.PAYMENT_CARD);
        double cons = JsonCodec.num(body, "consumptionAmount", base != null ? base.getConsumptionAmount() : 0.0);
        String accId = JsonCodec.str(body, "accountId", base != null ? base.getAccountId() : "");
        if (accId.isEmpty() && Bill.STATUS_PAID.equalsIgnoreCase(status)) {
            WalletAccount def = Bill.PAYMENT_CARD.equals(pm) ? findFirstCard(repo) : repo.getDefaultBankAccount();
            if (def != null) accId = def.getId();
        }
        String recPath = JsonCodec.str(body, "receiptPath", base != null ? base.getReceiptPath() : "");
        return new Bill(base != null ? base.getId() : null, cat, title, effectiveTry, dueDate,
                status, desc, pm, cons, cur, rawOrig / split, accId, recPath, split);
    }

    private WalletAccount findFirstCard(CsvRepository repo) {
        for (WalletAccount a : repo.getAccounts()) {
            if (a.isCreditCard()) return a;
        }
        return repo.getDefaultBankAccount();
    }

    private Map<String, Object> accountToMap(WalletAccount a) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("id", a.getId());
        m.put("name", a.getName());
        m.put("type", a.getType());
        m.put("isCreditCard", a.isCreditCard());
        m.put("balance", a.getBalance());
        m.put("limit", a.getLimit());
        m.put("usedAmount", a.getCardUsedAmount());
        m.put("statementDay", a.getStatementDay());
        m.put("paymentDueDay", a.getPaymentDueDay());
        return m;
    }

    private Map<String, Object> incomeToMap(Income i) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("id", i.getId());
        m.put("month", i.getMonth() != null ? i.getMonth().toString() : "");
        m.put("source", i.getSource());
        m.put("amount", i.getAmount());
        m.put("status", i.getStatus());
        return m;
    }

    private Map<String, Object> ruleToMap(AutomationRule r) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("id", r.getId());
        m.put("name", r.getName());
        m.put("triggerType", r.getTriggerType());
        m.put("thresholdValue", r.getThresholdValue());
        m.put("actionType", r.getActionType());
        m.put("targetId", r.getTargetId());
        m.put("actionParam", r.getActionParam());
        m.put("enabled", r.isEnabled());
        m.put("fireCount", r.getFireCount());
        m.put("lastFired", r.getLastFiredAt() != null ? r.getLastFiredAt().format(AutomationRule.TS_FMT) : "");
        m.put("triggerDisplay", r.getTriggerDisplay());
        m.put("actionDisplay", r.getActionDisplay(""));
        return m;
    }

    private Map<String, Object> goalToMap(SavingsGoal g) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("id", g.getId());
        m.put("name", g.getName());
        m.put("targetAmount", g.getTargetAmount());
        m.put("savedAmount", g.getSavedAmount());
        m.put("remainingAmount", g.getRemainingAmount());
        m.put("completionPercent", g.getCompletionPercent());
        m.put("targetDate", g.getTargetDate() != null ? g.getTargetDate().toString() : "");
        return m;
    }

    private Map<String, Object> debtToMap(DebtEntry d) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("id", d.getId());
        m.put("personName", d.getPersonName());
        m.put("type", d.getType());
        m.put("isReceivable", d.isReceivable());
        m.put("description", d.getDescription());
        m.put("amount", d.getAmount());
        m.put("dueDate", d.getFormattedDueDate());
        m.put("status", d.getStatus());
        m.put("settled", d.isSettled());
        return m;
    }

    private Map<String, Object> subscriptionToMap(Subscription s, ExchangeRateService fx) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("id", s.getId());
        m.put("category", s.getCategory().name());
        m.put("categoryDisplay", s.getCategory().getDisplayName());
        m.put("categoryColor", hex(CategoryStyle.colorFor(s.getCategory())));
        m.put("title", s.getTitle());
        m.put("amount", s.getAmount());
        m.put("tryAmount", s.getTryAmount(fx));
        m.put("currency", s.getCurrency());
        m.put("dayOfMonth", s.getDayOfMonth());
        m.put("paymentMethod", s.getPaymentMethod());
        m.put("active", s.isActive());
        m.put("installmentLabel", s.getInstallmentLabel());
        return m;
    }

    private Map<String, Object> knapsackToMap(KnapsackBudgetOptimizer.Solution sol) {
        List<Map<String, Object>> sel = new ArrayList<Map<String, Object>>();
        for (KnapsackBudgetOptimizer.TrimCandidate tc : sol.selectedItems) {
            Map<String, Object> m = new LinkedHashMap<String, Object>();
            m.put("id", tc.id);
            m.put("title", tc.title);
            m.put("category", tc.category.name());
            m.put("categoryDisplay", tc.category.getDisplayName());
            m.put("categoryColor", hex(CategoryStyle.colorFor(tc.category)));
            m.put("sourceType", tc.sourceType);
            m.put("maxCutAmount", tc.maxCutAmount);
            m.put("lifestyleImpact", tc.lifestyleImpact);
            m.put("actionTip", tc.actionTip);
            sel.add(m);
        }
        Map<String, Object> res = new LinkedHashMap<String, Object>();
        res.put("requestedTargetCut", sol.requestedTargetCut);
        res.put("achievedMonthlySavings", sol.achievedMonthlySavings);
        res.put("annualSavings", sol.getAnnualSavings());
        res.put("totalLifestyleImpact", sol.totalLifestyleImpact);
        res.put("candidateCountN", sol.candidateCountN);
        res.put("capacityStatesW", sol.capacityStatesW);
        res.put("elapsedMs", Math.round(sol.elapsedMs * 100.0) / 100.0);
        res.put("targetFullyMet", sol.targetFullyMet);
        res.put("selectedItems", sel);
        return res;
    }

    private Map<String, Object> insightToMap(Insight ins) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("type", ins.getType().name());
        m.put("typeLabel", ins.getType().getLabel());
        m.put("severity", ins.getSeverity().name());
        m.put("title", ins.getTitle());
        m.put("message", ins.getMessage());
        m.put("category", ins.getCategory() != null ? ins.getCategory().name() : "");
        return m;
    }

    private Map<String, Object> sankeyNode(String id, String label, double amount, double pct, String color, String subtitle) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("id", id);
        m.put("label", label);
        m.put("amount", Math.round(amount * 100.0) / 100.0);
        m.put("pct", Math.round(pct * 10.0) / 10.0);
        m.put("color", color);
        m.put("subtitle", subtitle);
        return m;
    }

    private Map<String, Object> fxMap(ExchangeRateService fx) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("usd", fx.getUsdToTry());
        m.put("eur", fx.getEurToTry());
        m.put("gold", fx.getGoldGramTry());
        m.put("status", fx.getStatusLabel());
        m.put("online", fx.isLiveOnline());
        return m;
    }

    private List<Map<String, Object>> buildPeriodsList(SmartAnalyzer an) {
        List<Map<String, Object>> list = new ArrayList<Map<String, Object>>();
        for (YearMonth ym : an.getAvailableYearMonths()) {
            Map<String, Object> m = new LinkedHashMap<String, Object>();
            m.put("value", ym.toString());
            m.put("label", capitalizeFirst(ym.format(SmartAnalyzer.MONTH_FULL_FORMATTER)));
            list.add(m);
        }
        return list;
    }

    private List<Map<String, Object>> buildCategoriesMeta() {
        List<Map<String, Object>> list = new ArrayList<Map<String, Object>>();
        for (Category c : Category.values()) {
            Map<String, Object> m = new LinkedHashMap<String, Object>();
            m.put("name", c.name());
            m.put("displayName", c.getDisplayName());
            m.put("color", hex(CategoryStyle.colorFor(c)));
            m.put("fixedCost", c.isFixedCost());
            m.put("unit", Bill.getConsumptionUnit(c));
            list.add(m);
        }
        return list;
    }

    // --- UTILITIES ---

    private YearMonth parsePeriodParam(String raw, SmartAnalyzer an) {
        if (raw == null || raw.trim().isEmpty()) {
            return an.getCurrentYearMonth();
        }
        if ("ALL".equalsIgnoreCase(raw.trim())) {
            return null;
        }
        YearMonth parsed = parseYearMonthSafe(raw);
        return (parsed != null) ? parsed : an.getCurrentYearMonth();
    }

    private YearMonth parseYearMonthSafe(String raw) {
        if (raw == null || raw.trim().isEmpty()) return null;
        try {
            return YearMonth.parse(raw.trim());
        } catch (Exception e) {
            return null;
        }
    }

    private String capitalizeFirst(String s) {
        if (s == null || s.isEmpty()) return "";
        return s.substring(0, 1).toUpperCase(Theme.TR_LOCALE) + s.substring(1);
    }

    private String hex(java.awt.Color c) {
        return String.format("#%02X%02X%02X", c.getRed(), c.getGreen(), c.getBlue());
    }

    private Map<String, String> parseQuery(String rawQuery) {
        Map<String, String> res = new LinkedHashMap<String, String>();
        if (rawQuery == null || rawQuery.isEmpty()) return res;
        for (String pair : rawQuery.split("&")) {
            int eq = pair.indexOf('=');
            if (eq > 0) {
                res.put(urlDecode(pair.substring(0, eq)), urlDecode(pair.substring(eq + 1)));
            } else if (!pair.isEmpty()) {
                res.put(urlDecode(pair), "");
            }
        }
        return res;
    }

    private Map<String, Object> auditReportToMap(DataIntegrityAuditor.AuditReport r) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        if (r == null) {
            m.put("healthy", true);
            m.put("errorCount", 0);
            m.put("warningCount", 0);
            m.put("checkedRecords", 0);
            m.put("checkedAt", "");
            m.put("badgeText", "Bütünlük Doğrulandı • 0 Hata");
            m.put("issues", Collections.emptyList());
            return m;
        }
        m.put("healthy", r.healthy);
        m.put("errorCount", r.errorCount);
        m.put("warningCount", r.warningCount);
        m.put("checkedRecords", r.checkedRecords);
        m.put("checkedAt", r.checkedAt);
        m.put("badgeText", r.badgeText);
        List<Map<String, Object>> issuesList = new ArrayList<Map<String, Object>>();
        for (DataIntegrityAuditor.AuditIssue issue : r.issues) {
            Map<String, Object> im = new LinkedHashMap<String, Object>();
            im.put("file", issue.file);
            im.put("severity", issue.severity);
            im.put("recordId", issue.recordId);
            im.put("message", issue.message);
            issuesList.add(im);
        }
        m.put("issues", issuesList);
        return m;
    }

    private String urlDecode(String s) {
        try {
            return URLDecoder.decode(s, "UTF-8");
        } catch (Exception e) {
            return s;
        }
    }

    private Map<String, Object> readJsonBody(HttpExchange ex) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        try (InputStream is = ex.getRequestBody()) {
            int n;
            while ((n = is.read(buf)) > 0) {
                bos.write(buf, 0, n);
            }
        }
        String raw = new String(bos.toByteArray(), StandardCharsets.UTF_8);
        return JsonCodec.parseObject(raw);
    }

    private void sendCorsEmpty(HttpExchange ex, int status) throws IOException {
        Headers h = ex.getResponseHeaders();
        h.set("Access-Control-Allow-Origin", "*");
        h.set("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        h.set("Access-Control-Allow-Headers", "Content-Type");
        ex.sendResponseHeaders(status, -1);
    }

    private void sendJson(HttpExchange ex, int status, Object payload) throws IOException {
        byte[] bytes = JsonCodec.stringify(payload).getBytes(StandardCharsets.UTF_8);
        Headers h = ex.getResponseHeaders();
        h.set("Content-Type", "application/json; charset=UTF-8");
        h.set("Cache-Control", "no-store");
        h.set("Access-Control-Allow-Origin", "*");
        h.set("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        h.set("Access-Control-Allow-Headers", "Content-Type");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private void sendJsonError(HttpExchange ex, int status, String msg) throws IOException {
        Map<String, Object> err = new LinkedHashMap<String, Object>();
        err.put("error", msg != null ? msg : "Bilinmeyen hata");
        sendJson(ex, status, err);
    }

    private void sendText(HttpExchange ex, int status, String text, String contentType) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        Headers h = ex.getResponseHeaders();
        h.set("Content-Type", contentType);
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }
}
