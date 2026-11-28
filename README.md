# Smart Focus AI v2.0.0

Türkçe, Android 10–16 hedefli, çevrimdışı **yerel odaklama simülasyonu**. Orijinal SmartFocusAI projesinin paket adı ve koyu/neon mavi tasarım yönü korunmuştur.

## Kapsam

- Sabit, hareketli ve farklı boyutlardaki sentetik nesnelerle uygulama içi odaklama.
- Hassasiyet, takip hızı, odak alanı, odak bölgesi ve hareket yumuşatma ayarları.
- Manuel sürükleme, duraklatma ve sıfırlama.
- 20/30/60 güncelleme/s hedefleri ve ölçülen güncelleme hızı (ekran FPS'i değildir), ortalama normalleştirilmiş sapma ve örnek sayısı.
- DataStore kalıcı ayarlar; otomatik odaklama yeni süreçte kapalı başlar.
- Dikey/yatay ekran için kaydırılabilir kontrol paneli; root ve ağ izni gerektirmez.

**Sınır:** Bu sürüm PUBG veya başka oyunların ekranını okumaz, başka uygulamalara dokunma göndermez ve arka planda hedef kilitlemez. Harici ekran yakalama, yüzen pencere, AccessibilityService ve genel TFLite/OpenCV modeli kaldırıldı. Simülasyon, kendisinin oluşturduğu nesnelerin konumunu kullanır; eğitilmiş görüntü tanıma modeli veya gerçek GPU yapay zekâ performansı yoktur. Önceki şartnamedeki dış ekran yakalama/AI model/GPU/overlay teşhis işlevleri bu sürümde uygulanmamıştır.

## GitHub üzerinden APK

1. ZIP'i çıkar. GitHub'da boş bir repository oluştur. ZIP'in kendisini değil, içindeki tüm dosyaları (özellikle `.github` gizli klasörü dahil) deponun köküne yükle.
2. Dosyaları `main` dalına gönder. Actions etkinse iş akışı otomatik başlar. İstersen **Actions → Smart Focus AI - APK → Run workflow** ile elle çalıştır.
3. İş tamamlanınca ilgili çalıştırmanın Artifacts bölümünden `SmartFocusAI-v2-debug` paketini indir, içindeki `app-debug.apk` dosyasını çıkar.
4. Android'de gerekirse dosyayı açtığın uygulama için bilinmeyen kaynaklardan yükleme izni ver. Debug APK, Play Store dağıtımı için imzalı release yerine geçmez. Önceki APK farklı anahtarla imzalandıysa yükleme çakışabilir; kaldırma ayarları silebilir.

## Yerel derleme

JDK 17, Android SDK 36, Gradle 8.11.1 gereklidir. Gradle wrapper JAR dosyası bu pakette bulunmaz; GitHub Actions Gradle'ı doğrudan kurar. Android Studio'da Gradle kurulumunu seç veya `gradle wrapper --gradle-version 8.11.1` ile kendi ortamında oluştur.

```sh
gradle --no-daemon testDebugUnitTest lintDebug assembleDebug
```

## Doğrulama

`TEST-RESULTS.txt` yerel JVM simülasyon testinin gerçek çıktısını içerir. Android derleme, lint, JUnit CI sonuçları ve gerçek Infinix GT 30 Pro testi henüz doğrulanmamıştır. CI derlemesi bu ortamda başlatılamadı (Android SDK/Gradle ve ağ erişimi yok).

Yerel simülasyon motoru testini Kotlin CLI ile yeniden çalıştırmak için:

```sh
kotlinc app/src/main/java/com/smartfocus/ai/sim/SimulationEngine.kt tools/Smoke.kt -include-runtime -d /tmp/sf-smoke.jar
java -jar /tmp/sf-smoke.jar
```

108.000 adım testi gerçek zamanlı 30 dakika cihaz testi değildir.
