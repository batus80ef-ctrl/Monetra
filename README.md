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

- **Özel macOS Pencere Tasarımı & Etkileşim:** Özel `38px` üst pencere çubuğu (kapat/küçült/büyüt), sürükleme/kenardan boyutlandırma, arka planı karartan (`DimmingGlassPane`) yuvarlatılmış modal pencereler, `Ctrl+K` Spotlight hızlı arama/komut çubuğu ve özel koyu `ComboBox` / `ScrollBar` bileşenleri.
- **Genel Bakış & Nakit Akışı (`gelirler.csv`):** Dönem filtresi (`Tümü` veya ay/yıl bazlı), `CubicCurve2D` Mini-Sparkline KPI kartları, **Aylık Gelir**, **Net Kalan Nakit (`Gelir - Gider`)** ve **Tasarruf Oranı (`%`)** şeridi, önceliklendirilmiş anomali bandı, `RadialGradientPaint` Halka Grafik ve **Sabit Kirayı Gizle** anahtarlı animasyonlu Trend grafiği.
- **Fatura Yönetimi, Ödeme Takvimi & Abonelikler (`abonelikler.csv`):** `Tablo Görünümü | Ödeme Takvimi` geçişi, 7 sütunlu `Graphics2D` vade takvimi, `Otomatik Talimat` rozeti, taksit sayaçlı (`3/6`) Abonelik & Sabit Ödeme Yöneticisi, SMS/E-Fatura metninden **Smart Paste** otomatik doldurma, `Ctrl+Z` geri al, `CSV İçe/Dışa Aktar` ve yazdırılabilir **Aylık Ekstre (PDF / HTML)**.
- **Akıllı Analiz, Birim Tüketim & Tasarruf Simülatörü:** Kategori tabanlı gerçekçi ay sonu projeksiyonu şeridi, 0–100 **Finansal Sağlık Skoru** kadranı, `kWh`/`m³` tüketim vs. tarife zammı ayrıştırması ve `MacSliderUI` canlı **Aylık & 12 Aylık Tasarruf Simülatörü**.
- **Bütçe Limitleri & Uyarılar:** 2 sütunlu kompakt kategori kartları, sabit/değişken gider ayrımına duyarlı akıllı uyarı eşikleri ve aşım yüzdesine göre öncelik sıralaması.
- **Çoklu Hesap / Cüzdan (`hesaplar.csv`) & Canlı Döviz Kuru:** Banka hesabı, kredi kartı ve nakit cüzdan bakiyelerini takip eder; ödendi işaretlenen faturaları ilgili hesaptan düşer (`Ctrl+Z` ile geri alınabilir) ve arka planda **USD/TRY & EUR/TRY** kurlarını (`TRY ₺ / USD $ / EUR €`) önbellekli olarak günceller.
- **Gerçek Başlangıç Sihirbazı, Yedek Merkezi & PIN Kilidi:** İlk açılışta *"Kendi Gerçek Bütçemle Başla"* kurulum sihirbazı, **Ayarlar & Veri Merkezi** üzerinden 1 tıkla `backups/` yedeğine dönme, `config.properties` pencere konumu/boyut kalıcılığı ve tuzlanmış SHA-256 **macOS PIN Kilidi** sunar.
- **Dekont Ekleme (`dekontlar/`) & Çoklu Akıllı Ayrıştırıcı:** Faturalara gerçek `PDF / JPG / PNG` dekont dosyaları bağlar; çok satırlı SMS/banka ekstresi yapıştırıldığında mükerrer kayıtları yakalayıp otomatik ayrıştırır.

### Ekran Görüntüleri

<table>
  <tr>
    <td align="center"><strong>Genel Bakış &amp; Finansal Özet</strong></td>
    <td align="center"><strong>Fatura Yönetimi</strong></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/dashboard.png" alt="Genel Bakış" /></td>
    <td><img src="docs/screenshots/bills.png" alt="Fatura Yönetimi" /></td>
  </tr>
  <tr>
    <td align="center"><strong>Akıllı Analiz &amp; Tasarruf Simülatörü</strong></td>
    <td align="center"><strong>Bütçe Limitleri &amp; Uyarı</strong></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/insights.png" alt="Akıllı Analiz" /></td>
    <td><img src="docs/screenshots/budget.png" alt="Bütçe Limitleri" /></td>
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
| `Ctrl + K` | Hızlı Arama ve Komut Çubuğu (Spotlight) |
| `Ctrl + Z` | Son fatura işlemini geri al (Undo) |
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
