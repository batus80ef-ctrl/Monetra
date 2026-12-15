<div align="center">
  <img src="docs/screenshots/monetra_icon.png" alt="Monetra Logo" width="112" height="112" />
  <h1>Monetra</h1>
  <p><strong>Kişisel Finans &amp; Fatura İstihbaratı — Zero-Dependency Java Swing Desktop App</strong></p>
  <p>
    <a href="https://github.com/batus80ef-ctrl/Monetra/releases/latest/download/Monetra.exe">
      <strong>⬇️ Monetra.exe İndir (Windows — Konsolsuz Native Başlatıcı)</strong>
    </a>
  </p>
  <p>
    <code>Java 8+</code> • <code>Java Swing + Graphics2D</code> • <code>0 Harici Kütüphane</code> • <code>UTF-8 CSV</code>
  </p>
</div>

---

## Türkçe Genel Bakış

**Monetra**, harici hiçbir Maven/Gradle kütüphanesine ihtiyaç duymadan tamamen standart **JDK (Java Swing + Java 2D Graphics)** ile geliştirilmiş, **macOS masaüstü estetiğine** sahip modern bir kişisel fatura yönetimi ve finansal analiz uygulamasıdır. Tüm veriler yerel olarak `faturalar.csv` ve `butce_limitleri.csv` dosyalarında (`UTF-8`, ayırıcı `;`, atomik `.tmp` yazma ve otomatik yedekleme ile) saklanır.

### Öne Çıkan Özellikler

- **Özel macOS Pencere Tasarımı, Gizlilik & Otomatik Kilit:** Özel `38px` üst pencere çubuğu (kapat/küçült/büyüt, **Gizlilik Modu `Ctrl+H`**, `Ctrl+K` Spotlight akıllı sorguları `>1000`, `geciken`, `bekleyen`, `kart`, `alacak`), kenardan boyutlandırma, arka planı karartan (`DimmingGlassPane`) modal pencereler ve PIN etkinse **5 dakika hareketsizlik sonrası otomatik kilit ekranı**.
- **Genel Bakış, Nakit Açığı, *Runway* & 50/30/20 Dengesi (`gelirler.csv`):** Dönem filtresi, `CubicCurve2D` Mini-Sparkline KPI kartları, **Aylık Gelir**, **Net Kalan Nakit**, **Günlük Güvenli Limit (*Safe-to-Spend*)**, **Acil Durum Dayanma Süresi (*Financial Runway*)**, **Nakit Açığı Uyarısı**, `RadialGradientPaint` Halka Grafik ve **Sabit Kirayı Gizle** anahtarlı Trend grafiği.
- **Gerçek Hesap Hareketleri (`hesap_hareketleri.csv`) & Kredi Kartı Ekstre / Faiz Döngüsü:** Fatura ödemeleri, gelirler, ekstre ödemeleri ve alacak tahsilatları tarih/saat ve bakiye detayıyla işlem günlüğüne yazılır. Kredi kartlarında kesime kalan gün, **Tam Ödeme (%100) veya Asgari Ödeme (%20–%40) + Aylık Faiz/Vergi Maliyeti** simülatörü bulunur.
- **Akıllı İçe Aktarım, Sürükle-Bırak & Türkçe NLP (`Ctrl+K` / `Ctrl+I`):**
  - `Ctrl+K` Spotlight içine doğal Türkçe cümle yazarak (`"dün doğalgaza 2350 tl ödedim otomatik talimat"`, `"market 420,50 karttan"`, `"yarın su faturası 450 tl"`) tıklanabilir düzenleme çipleriyle anında fatura ekleyin.
  - Pencere üzerine `.pdf` (`FlateDecode`), `.png/.jpg` (Windows OCR) veya banka `.csv`/`.tsv` ekstresi (`UTF-8` & `Windows-1254` otomatik kod çözme, dinamik sütun sıralaması, tekrar algılama ve **Tümünü İçe Aktar**) sürükleyip bırakın.
- **Monte Carlo Finansal İkiz (12 Aylık Olasılık Konisi), Sankey & Isı Haritası:**
  - `750` stokastik senaryoyla 12 aylık iyimser (**P90**), beklenen medyan (**P50**) ve stres riski (**P10**) net varlık konisini çizer; seçili **Hedef Kumbarası** hedefini zamanında tutturma olasılığını (%) istatistiksel olarak hesaplar.
  - `Graphics2D` Bezier **Sankey Nakit Akışı Diyagramı**, **Zombi Abonelik & Sessiz Fiyat Artışı Tespiti** (3 aylık hareketli ortalamaya göre sessiz artışları yakalar).
  - **Borç & Taksit Optimizatörü (Çığ / Avalanche vs Kar Topu / Snowball):** Kredi kartı, aktif taksit ve borçları ek aylık bütçeyle karşılaştırır; borçtan kurtulma tarihini, faiz tasarrufunu ve aylık ödeme takvimini sunar.
  - **Çoklu Kriz Stres Testi (`What-If`):** Gelir şoku, kira zammı, fatura enflasyonu ve tek seferlik acil gideri eşzamanlı simüle ederek *Runway*, **Stres Altı Sağlık Skoru** ve **Hedef Kumbarası** gecikme etkisini hesaplar.
  - **Ödeme Takvimi & Harcama Isı Haritası:** 20 haftalık GitHub tarzı harcama yoğunluk haritası ve **Harcamasız Gün Serisi (No-Spend Day)** takibi.
- **Yüzen Masaüstü Mini-HUD (`Ctrl+M`), AES-256 Kasa & Tepsi Uyarıları:** Ana pencere küçültüldüğünde veya `Ctrl+M` ile açılabilen her zaman üstte şeffaf Mini-HUD (günlük kalan limit, sıradaki fatura geri sayımı ve canlı döviz kurları). PIN kilidi açıldığında tüm `.csv` verileri **PBKDF2WithHmacSHA256 + AES-256-GCM** ile şifrelenir ve 48 saat içinde vadesi dolacak faturalar için sistem tepsisi hatırlatıcısı çalışır.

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
    <td align="center"><strong>Monte Carlo 12 Aylık Finansal İkiz</strong></td>
    <td align="center"><strong>Yüzen Masaüstü Mini-HUD &amp; Borç Optimizatörü</strong></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/insights_montecarlo.png" alt="Monte Carlo Finansal İkiz" /></td>
    <td align="center"><img src="docs/screenshots/mini_hud.png" alt="Monetra Mini-HUD" /><br/><br/><img src="docs/screenshots/insights_sankey_optimizer.png" alt="Sankey Nakit Akışı" /></td>
  </tr>
  <tr>
    <td align="center"><strong>Borç Optimizatörü (Çığ vs Kar Topu) &amp; Kriz Testi</strong></td>
    <td align="center"><strong>Ödeme Takvimi &amp; Harcama Isı Haritası</strong></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/insights_debt_stress.png" alt="Borç Optimizatörü ve Kriz Testi" /></td>
    <td><img src="docs/screenshots/calendar_heatmap.png" alt="Ödeme Takvimi ve Harcama Isı Haritası" /></td>
  </tr>
</table>

### Kurulum, Çalıştırma ve Derleme

- **Doğrudan Kullanım (Windows):** [Monetra.exe](https://github.com/batus80ef-ctrl/Monetra/releases/latest/download/Monetra.exe) ve/veya `Monetra.jar` dosyasını aynı klasöre indirip `Monetra.exe` üzerine çift tıklayın (sistemde Java 8 veya üzeri yüklü olmalıdır).
- **Kaynak Koddan Derleme:**
  ```bat
  build.bat
  ```
  `build.bat`; Java kaynaklarını `bin/` altına derler, `AppIconFactory` ile çok katmanlı `Monetra.ico` dosyasını oluşturur, `Monetra.jar` paketini hazırlar ve Windows yerleşik `.NET csc.exe` derleyicisiyle konsolsuz `Monetra.exe` başlatıcısını üretir.
- **Başlatma Seçenekleri:** `Monetra.exe` (önerilen) veya `run.bat` (`javaw -Dfile.encoding=UTF-8 -jar Monetra.jar`).

### Kısayollar

| Kısayol / Etkileşim | İşlev |
| --- | --- |
| `Ctrl + K` | Hızlı Arama, Komutlar ve Akıllı Filtreler (`>1000`, `geciken`, `bekleyen`, `kart`, `alacak`) |
| `Ctrl + L` | Açık / Koyu Tema Değiştir (Light Mode ↔ Dark Mode) |
| `Ctrl + M` | Yüzen Masaüstü Mini-HUD Widget'ını Aç / Kapat |
| `Ctrl + H` | Omuz Arkası Gizlilik Modunu Aç / Kapat (tüm tutarları maskeler) |
| `Ctrl + I` | Banka Ekstresi Akıllı İçe Aktarım Sihirbazını Aç |
| `Ctrl + Z` | Son fatura / kredi kartı ekstre ödemesi işlemini geri al (Undo) |
| Sürükle & Bırak | PDF/JPG/PNG faturayı pencereye bırakarak otomatik ayrıştır ve ekle |
| Sağ tık menüsü | Ödendi değiştir, düzenle, dekont aç, paylaşım özeti kopyala, benzerini üret, aboneliğe çevir, sil |
| Tablo satırına çift tıklama | Seçili faturayı düzenle |
| `Delete` | Seçili faturayı sil |
| `Esc` | Açık modal pencereyi kapat |

---

## English Overview

**Monetra** is a **zero-dependency personal finance & bill intelligence desktop application** built entirely with standard **JDK, Java Swing, and Java 2D (`Graphics2D`)**, styled after a modern dark macOS desktop experience. All data is persisted locally in UTF-8 semicolon-delimited CSV files (`faturalar.csv` and `butce_limitleri.csv`) with RFC-4180 escaping, atomic `.tmp` writes, and automatic rolling backups (`backups/`).

- **Custom macOS Chrome & Dialogs:** Undecorated `38px` window header with traffic-light controls, edge resizing, dimmed modal sheets (`DimmingGlassPane`), `Ctrl+K` Spotlight command palette, custom dark `JComboBox` popups, and capsule scrollbars.
- **Visual Analytics:** Interactive Donut Chart with hover highlights, Monthly Trend Bar Chart with a *"Hide Fixed Rent"* macOS toggle switch, dynamic **Financial Health Score (0–100)** gauge, category-aware month-end projection, and an interactive **Monthly & 12-Month Savings Simulator**.
- **Console-Free Native Launcher:** Built-in Windows `.NET Framework csc.exe` builds `Monetra.exe` with the custom multi-DPI `Monetra.ico` squircle icon so launching the app opens no background console window.

### Quick Start

1. Download [Monetra.exe](https://github.com/batus80ef-ctrl/Monetra/releases/latest/download/Monetra.exe) (requires Java 8+ installed).
2. Or clone the repository and run `build.bat` to compile `Monetra.ico`, `Monetra.jar`, and `Monetra.exe` from `src/`.
