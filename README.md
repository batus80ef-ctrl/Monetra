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
- **Sürükle-Bırak Dekont Okuyucu & Banka Ekstresi İçe Aktarımı (`Ctrl+I`):** Pencere üzerine `.pdf` (`FlateDecode` destekli) veya `.png/.jpg` (Windows yerleşik OCR) faturanızı sürükleyip bırakın; alanlar otomatik dolar ve belge `dekontlar/` klasörüne eklenir. Banka CSV/ekstre satırları mükerrer kontrolüyle toplu içeri alınır.
- **Fatura Yönetimi, Ortak Bölüştürücü, İş Günü Takvimi & `borc_alacak.csv`:** Hafta sonuna denk gelen `Otomatik Talimat` ödemelerini takvimde sonraki iş gününe kaydırır. 1–4 kişilik **Ortak Fatura Bölüştürücü** diğer kişilerin payını otomatik olarak kişi bazlı **Borç / Alacak Defteri**'ne işler ve tek tıkla tahsil edip hesaba yansıtır.
- **Akıllı Analiz, Hedef Kumbarası (`hedefler.csv`), Kriz Stres Testi & Kademeli Tarife:** Kategori tabanlı ay sonu projeksiyonu, 0–100 **Finansal Sağlık Skoru** kadranı, elektrik (`240 kWh`) & su kademeli tarife analizleri, **50/30/20 kural dengesi**, **Kriz Stres Testi (%0–%50 Zam Simülasyonu)** ve `MacSliderUI` simülatöre bağlı **Hedef Kumbarası** eğrisi sunar.
- **Bütçe Limitleri & Taşınabilir `.monetra` Yedek Paketi:** 4×2 simetrik Bento düzeninde bütçe kartları; **Ayarlar** üzerinden tüm `.csv` verileri, `config.properties` ve `dekontlar/` klasörünü paketleyen **Tam Yedek Paketi (.monetra)** ve tuzlanmış SHA-256 **macOS PIN Kilidi**.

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
    <td align="center"><strong>Fatura Yönetimi (Dark / Light)</strong></td>
    <td align="center"><strong>Akıllı Analiz &amp; Bütçe (Dark / Light)</strong></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/bills_light.png" alt="Fatura Yönetimi Light Mode" /></td>
    <td><img src="docs/screenshots/budget_light.png" alt="Bütçe Limitleri Light Mode" /></td>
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
