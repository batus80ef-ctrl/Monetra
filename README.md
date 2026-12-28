<div align="center">
  <img src="docs/screenshots/monetra_icon.png" alt="Monetra Logo" width="112" height="112" />
  <h1>Monetra v9.0</h1>
  <p><strong>Kişisel Finans İstihbarat &amp; Algoritmik Komuta Merkezi — Hybrid Desktop + Web App</strong></p>
  <p>
    <a href="https://github.com/batus80ef-ctrl/Monetra/releases/latest">
      <strong>⬇️ Monetra v9.0 Sürümünü İndir (Windows App-Image &amp; Taşınabilir JAR)</strong>
    </a>
  </p>
  <p>
    <code>Java 8+ HttpServer</code> • <code>0 Harici Java Kütüphanesi</code> • <code>React 18 + Vite + Tailwind CSS</code> • <code>UTF-8 CSV + AES-256-GCM Vault</code>
  </p>
  <p>
    <a href="https://batu-portfolio-jet.vercel.app">🌐 Canlı Portfolyo Vitrini (batu-portfolio-jet.vercel.app)</a>
  </p>
</div>

---

## Türkçe Genel Bakış

**Monetra v9.0**, harici hiçbir Maven/Gradle bağımlılığı gerektirmeyen standart **JDK 8+ (`com.sun.net.httpserver.HttpServer`)** arka ucunu, `Monetra.jar` içine gömülü **React 18 + TypeScript + Vite + Tailwind CSS + Recharts** arayüzüyle birleştiren yerel bir **Hybrid Desktop + Web** kişisel finans ve fatura istihbarat uygulamasıdır. Uygulama açılışta yerel sunucuyu (`127.0.0.1:8765`, port çakışmasında `8765–8775`) başlatıp Edge/Chrome uygulama penceresinde (`--app`) açılır, sistem tepsisine yerleşir ve istemcinin gönderdiği **5 saniyelik `/api/ping` yaşam sinyali (watchdog)** ile sekme kapandığında verileri güvenle yedekleyerek kapanır (`--swing` ile klasik Java Swing masaüstü kipi de kullanılabilir).

Tüm finansal kayıtlar yerel olarak `data/` altındaki UTF-8 noktalı virgül (`;`) ayraçlı CSV dosyalarında (`faturalar.csv`, `butce_limitleri.csv`, `gelirler.csv`, `hesaplar.csv`, `hesap_hareketleri.csv`, `hedefler.csv`, `abonelikler.csv`, `borc_alacak.csv`, `otomasyon_kurallari.csv`) tutulur. `StorageEngine` fair `ReentrantReadWriteLock`, `FileDescriptor.sync()` ve atomik `.tmp` (`ATOMIC_MOVE`) yazma ile veri bozulmasını önler; `backups/` altında dönen yedekler alır ve PIN etkinleştirildiğinde verileri `VaultCrypto` (**PBKDF2WithHmacSHA256 + AES-256-GCM**) ile `monetra.vault` kasasında şifreler.

### Öne Çıkan Özellikler

- **Karşılama & AES-256-GCM Kasa Kilidi:** Uygulama açılışında PIN korumalı veya hızlı giriş destekli `WelcomeVaultScreen` karşılama ekranı, dönem özeti ve anlık kasa durumu.
- **Genel Bakış, Nakit Akışı, *Diff Mode* & *Sabit Kirayı Gizle*:** Dönem filtresi, canlı USD/EUR kur göstergesi, KPI kartları, halka/trend grafikleri, **Karşılaştır (*Diff Mode*)** ile önceki aya göre tutar/yüzde fark rozetleri ve **Sabit Kirayı Gizle** anahtarı.
- **Fatura Yönetimi, Takvim & Harcama Isı Haritası:** Arama/filtreleme, sabit kalemleri kopyalama, banka `.csv`/`.tsv` ekstresi ve `.xml`/`.html` e-fatura sürükle-bırak (`FileDropPortal`) ayrıştırma, ödeme takvimi ve harcama yoğunluğu ısı haritası.
- **Akıllı Analiz & Tasarruf Merkezi:**
  - **Finansal Sağlık Skoru (0–100)** ve kategori bazlı interaktif **Tasarruf & Yıllık Projeksiyon Simülatörü**.
  - **0/1 Knapsack Bütçe Kesinti Optimizatörü (`O(N·W)`):** Hedef aylık tasarruf tutarı için dinamik programlama matrisiyle en verimli kesinti planını hesaplar.
  - **Nakit Akışı Darboğaz Radarı (`O(B + D)`):** Ay içi fatura vadelerini ve maaş öncesi likidite dipleri olan kritik günleri çizer.
  - **Monte Carlo Finansal İkiz (12 Aylık Olasılık Konisi):** Stokastik senaryolarla (varsayılan `1.000`, web analiz görünümünde `1.500` iterasyon) **P90** (iyimser), **P50** (medyan) ve **P10** (stres) varlık konisini ve hedef tutturma olasılığını (%) hesaplar.
  - **Sankey Nakit Akışı Diyagramı & Orbital Hedef Halkası:** Gelir → Kategori → Tasarruf/Gider akışını etkileşimli SVG olarak görselleştirir.
- **Bütçe Limitleri & Otomasyon Kuralları Stüdyosu:** Kategori bazlı aylık hedefler, `%80` eşik uyarıları ve kod yazmadan tanımlanan yerel *If-This-Then-That* kuralları (`otomasyon_kurallari.csv`).
- **Çift Taraflı Muhasebe Defteri, Holografik Kart & Veri Merkezi:** Banka/nakit/kredi kartı hesapları, harcama KPI'larını bozmayan iç transferler, kredi kartı ekstre ödemesi, yedek önizleme/geri yükleme ve veri bütünlüğü denetimi.
- **12 Aylık Mevsimsel Veri Seti (`Ara 2025 – Kas 2026`):** `DemoDataFactory` üzerinden sunum veya örnek yükleme için kış doğalgaz pikleri, yaz klima elektrik artışları, arızi harcamalar ve maaş artışları içeren izole 12 aylık veri seti.
- **Geliştirici Telemetri Çekmecesi (`F11` / `Ctrl + Shift + D`):** `StorageEngine` kilit/atomik yazma modu, `monetra.vault` AES-256-GCM durumu, `5s /api/ping` yaşam sinyali, `0/1 Knapsack DP` matris boyutu (`N × W`), `Monte Carlo` P10/P50/P90 değerleri, 6 motor yürütme süresi (`ms`) ve kategori Z-skor eşiklerini (`σ ≥ 1.65`) canlı gösterir.

---

### Ekran Görüntüleri (Dark & Light Mode)

<table>
  <tr>
    <td align="center"><strong>Genel Bakış — Koyu Tema (Dark Mode)</strong></td>
    <td align="center"><strong>Genel Bakış — Açık Tema (Light Mode)</strong></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/dashboard.png" alt="Genel Bakış Dark Mode" /></td>
    <td><img src="docs/screenshots/dashboard_light.png" alt="Genel Bakış Light Mode" /></td>
  </tr>
  <tr>
    <td align="center"><strong>Karşılaştırma Modu (Diff Mode)</strong></td>
    <td align="center"><strong>Sabit Kirayı Gizle &amp; Trend Analizi</strong></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/dashboard_diff.png" alt="Genel Bakış Diff Mode" /></td>
    <td><img src="docs/screenshots/dashboard_norent.png" alt="Sabit Kirayı Gizle Görünümü" /></td>
  </tr>
  <tr>
    <td align="center"><strong>Fatura Yönetimi — Koyu Tema (Dark Mode)</strong></td>
    <td align="center"><strong>Fatura Yönetimi — Açık Tema (Light Mode)</strong></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/bills.png" alt="Fatura Yönetimi Dark Mode" /></td>
    <td><img src="docs/screenshots/bills_light.png" alt="Fatura Yönetimi Light Mode" /></td>
  </tr>
  <tr>
    <td align="center"><strong>Ödeme Takvimi &amp; Harcama Isı Haritası</strong></td>
    <td align="center"><strong>Karşılama &amp; AES-256-GCM Kasa Kilidi</strong></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/calendar_heatmap.png" alt="Ödeme Takvimi ve Harcama Isı Haritası" /></td>
    <td><img src="docs/screenshots/welcome_vault.png" alt="Karşılama ve Kasa Ekranı" /></td>
  </tr>
  <tr>
    <td align="center"><strong>Akıllı Analiz &amp; Tasarruf — Koyu Tema</strong></td>
    <td align="center"><strong>Akıllı Analiz &amp; Tasarruf — Açık Tema</strong></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/insights.png" alt="Akıllı Analiz Dark Mode" /></td>
    <td><img src="docs/screenshots/insights_light.png" alt="Akıllı Analiz Light Mode" /></td>
  </tr>
  <tr>
    <td align="center"><strong>Sankey Nakit Akışı &amp; Tasarruf Optimizasyonu</strong></td>
    <td align="center"><strong>Monte Carlo 12 Aylık Finansal İkiz</strong></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/insights_sankey_optimizer.png" alt="Sankey Nakit Akışı ve Optimizasyon" /></td>
    <td><img src="docs/screenshots/insights_montecarlo.png" alt="Monte Carlo Finansal İkiz" /></td>
  </tr>
  <tr>
    <td align="center"><strong>0/1 Knapsack DP &amp; Darboğaz Radarı</strong></td>
    <td align="center"><strong>Ayarlar, Hesaplar &amp; Veri Merkezi</strong></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/insights_knapsack_bottleneck.png" alt="0/1 Knapsack ve Darboğaz Radarı" /></td>
    <td><img src="docs/screenshots/settings_accounts.png" alt="Ayarlar ve Hesaplar" /></td>
  </tr>
  <tr>
    <td align="center"><strong>Bütçe Limitleri — Koyu Tema (Dark Mode)</strong></td>
    <td align="center"><strong>Bütçe Limitleri — Açık Tema (Light Mode)</strong></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/budget.png" alt="Bütçe Limitleri Dark Mode" /></td>
    <td><img src="docs/screenshots/budget_light.png" alt="Bütçe Limitleri Light Mode" /></td>
  </tr>
  <tr>
    <td align="center"><strong>Otomasyon Kuralları — Koyu Tema (Dark Mode)</strong></td>
    <td align="center"><strong>Otomasyon Kuralları — Açık Tema (Light Mode)</strong></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/automation.png" alt="Otomasyon Kuralları Dark Mode" /></td>
    <td><img src="docs/screenshots/automation_light.png" alt="Otomasyon Kuralları Light Mode" /></td>
  </tr>
</table>

---

### Kurulum, Derleme ve Çalıştırma

- **Kaynak Koddan Derleme (`build-tools\build.bat`):**
  ```bat
  build-tools\build.bat
  ```
  `build-tools\build.bat` adımları:
  1. `[0/4]` `web\` içindeki React 18 / TypeScript / Vite arayüzünü (`npm --prefix web run build`) derleyip `web\dist` çıktısını üretir (`--skipweb` ile atlanabilir).
  2. `src\*.java` kaynaklarını `javac --release 8 -encoding UTF-8 -d bin` ile derler ve `web\dist` dosyalarını `bin\web` altına kopyalar.
  3. `[2/4]` `com.fatura.ui.components.AppIconFactory` ile çok katmanlı `build-tools\Monetra.ico` ve `docs\screenshots\monetra_icon.png` dosyalarını üretir.
  4. `[3/4]` Çalıştırılabilir `Monetra.jar` (`--main-class com.fatura.Main`) paketini oluşturur.
  5. `[4/4]` Sistemde **JDK 17+ `jpackage`** varsa bağımsız native Windows paketi `Monetra-App\Monetra\Monetra.exe` üretir; `jpackage` yoksa sessiz `javaw` sarmalayıcısı `Monetra-Silent.vbs` ile devam eder ve kök dizinde `Monetra.lnk` kısayolunu oluşturur (`--nopause` ile duraklatmasız çalışır).

- **Başlatma Seçenekleri:**
  - `run.bat` — Varsa `Monetra-App\Monetra\Monetra.exe` paketini, yoksa `javaw -Dfile.encoding=UTF-8 -jar Monetra.jar` (veya `bin` sınıf yolunu) başlatır ve ek argümanları iletir.
  - `Monetra.lnk` / `Monetra-Silent.vbs` — Konsolsuz masaüstü başlatıcıları.
  - **CLI Bayrakları:**
    - `--swing` — Hibrit web penceresi yerine klasik Java Swing masaüstü arayüzünü (`MainFrame`) başlatır.
    - `--no-browser` — Yerel HTTP sunucusunu (`127.0.0.1:8765`) ve sistem tepsisini tarayıcı penceresi açmadan başlatır.
  - **Yaşam Döngüsü:** İstemci her **5 saniyede** bir `/api/ping` sinyali gönderir; sunucu tarafındaki `heartbeatWatchdog` bağlantı kesildikten sonra (`10s` boşta kalma eşiği, ilk açılışta `45s` tolerans) verileri diske yazıp yedekleyerek temiz kapanış yapar.

### Kısayollar ve Etkileşimler

| Kısayol / Etkileşim | İşlev |
| --- | --- |
| `F11` / `Ctrl + Shift + D` | Geliştirici Telemetri Çekmecesini Aç / Kapat (`StorageEngine`, Knapsack DP, Monte Carlo, Z-Skor) |
| `Ctrl + K` | Komut Paleti, Hızlı Görünüm Geçişi & Türkçe Doğal Dil (NLP) Fatura Ayrıştırıcı |
| `Ctrl + Z` | Son fatura / hesap işlemini geri al (Undo) |
| `Z` | Zen Odak Modunu Aç / Kapat |
| `Esc` | Açık Telemetri Çekmecesi, Zen Modu veya Komut Paletini kapat |
| `Ctrl + W` / `F5` / `Ctrl + R` | Kaydedilmemiş fatura veya gelir formu açıkken yanlışlıkla kapatma/yenileme koruması |
| Sürükle & Bırak (`FileDropPortal`) | Pencereye `.csv`/`.tsv` banka ekstresi veya `.xml`/`.html` e-fatura bırakarak otomatik içe aktar |

---

## English Overview

**Monetra v9.0** is a local-first **Hybrid Desktop + Web personal finance intelligence and algorithmic command center**. It pairs a **zero-external-dependency Java 8+ backend** (`com.sun.net.httpserver.HttpServer` on `127.0.0.1:8765`) with a **React 18 + TypeScript + Vite + Tailwind CSS + Recharts** frontend bundled directly inside `Monetra.jar`. On startup, `com.fatura.Main` opens an Edge/Chrome app window (`--app`), installs a `SystemTray` icon, and stays synchronized via a **5-second `/api/ping` heartbeat watchdog** that flushes and backs up data on exit (with `--swing` available for the legacy Java Swing UI and `--no-browser` for headless server startup).

All records are persisted locally in UTF-8 semicolon-delimited CSV files under `data/` using `StorageEngine` (fair `ReentrantReadWriteLock`, `FileDescriptor.sync()`, atomic `.tmp` `ATOMIC_MOVE` writes, and rolling backups in `backups/`), optionally encrypted inside `monetra.vault` via **PBKDF2WithHmacSHA256 + AES-256-GCM** (`VaultCrypto`).

### Key Capabilities & Tooling

- **Algorithmic Engines:** `0/1 Knapsack` budget cut optimizer (`O(N·W)`), `Cash Flow Bottleneck Radar` (`O(B + D)`), 12-month `Monte Carlo` financial digital twin (`P10`/`P50`/`P90` cones & goal hit probability), `Sankey` cash-flow diagram, `Z-Score` anomaly detection (`σ ≥ 1.65`), and `If-This-Then-That` local automation rules.
- **12-Month Seasonal Dataset (`Ara 2025 – Kas 2026`):** `DemoDataFactory` ships an isolated 12-month seasonal dataset (winter gas peaks, summer cooling electricity spikes, irregular expenses, and salary growth) for demo mode and sample loading.
- **Developer Telemetry Drawer (`F11` / `Ctrl+Shift+D`):** Live inspection of `StorageEngine` lock/atomic mode, `monetra.vault` state, `/api/ping` heartbeat, Knapsack DP matrix dimensions, Monte Carlo percentiles, 6-engine latencies, and Z-score thresholds.

### Build & Run

```bat
build-tools\build.bat
run.bat
```

- `build-tools\build.bat` builds `web\dist` (`npm --prefix web run build`), compiles `src\*.java` with `javac --release 8`, bundles `bin\web`, generates `build-tools\Monetra.ico` and `docs\screenshots\monetra_icon.png`, packages `Monetra.jar`, and builds `Monetra-App\Monetra\Monetra.exe` via JDK 17+ `jpackage` (or falls back to the silent `javaw` launcher `Monetra-Silent.vbs`, plus `Monetra.lnk` and `run.bat`).
- Pass `--swing` or `--no-browser` to `run.bat` / `Monetra.jar` to switch to the legacy Swing desktop UI or run without launching a browser window.
