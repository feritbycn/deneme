# Smart Focus AI 6.0.0

Android 10–16 (minSdk 29, targetSdk 36). V5 üzerine genel görüntü analizi ve teşhis güncellemesi. Android cihazda derleme ve çalıştırma bu ortamda doğrulanmadı.

## GitHub APK

1. ZIP'i çıkart, `.github` dahil tüm içeriği GitHub deposunun köküne yükle. Eski V5 dosyalarını bu paketle değiştir.
2. Actions > Smart Focus AI - APK > Run workflow. İlk main/master push da başlatır.
3. Başarılı çalışmada Artifacts > SmartFocusAI-v6-debug > app-debug.apk.
4. Önceki debug APK farklı anahtarla imzalandıysa Android güncelleme yerine kaldırıp yeniden kurma isteyebilir; ayarlar silinebilir.

CI: Android SDK 36, Gradle 8.11.1, JDK 17; model indirme ve kontrolü, unit test, lint, debug APK. Model dosyası ZIP içinde değildir, CI sırasında önceki resmi TensorFlow arşivinden alınır.

## V6 değişiklikleri

- Genel görüntü analizi için ekranın neredeyse tamamını kaplayan geniş belirsiz kutular ayrı tutulur; bu sezgisel filtre çok yakın kişileri de atlayabilir.
- IoU ve benzer alanlı iç içe kutu denetimi ile mükerrer sonuçlar azaltılır. Yakın ancak farklı kutuları korumak için merkez ve alan benzerliği de kontrol edilir.
- Ham kişi adayı, geniş/belirsiz, geçersiz, tekrar ve kalan kutu sayıları raporlanır. Kalan kutu sayısı kesin kişi sayısı değildir.
- Model ve deneysel hareket servisi değiştirilmedi. Oyun uyumluluğu doğrulanmadı; otomatik hareket için herhangi bir koruma aşımı yapılmadı.

## V5 değişiklikleri (korundu)

- Fotoğraf ve canlı görüntü aynı tam-kare, en-boy oranını koruyan model giriş işlemini kullanır. V4'ün canlı analize özel merkez kırpma adımı kaldırıldı.
- Canlı servis GPU delegate ile başlamayı dener, başlatma veya çıkarım başarısız olursa CPU'ya döner. GPU seçimi yeni paylaşım oturumunda uygulanır. Delegate kısmi olabilir; gerçek hız cihazda ölçülür.
- Çakışan kişi kutuları IoU tabanlı filtreyle azaltılır. Bu kesin benzersiz kişi sayımı garantisi değildir.
- Uygulama kendi ana ekranı görünürken analizi bekletir, böylece son dış ekran sonucu uygulamaya dönüldüğünde ezilmez. Yakalama yüzeyi ve son analiz boyutu ayrı gösterilir. Kare akışı durduğunda son sonuç eski olarak işaretlenir.
- İsteğe bağlı son dış kare önizlemesi, bellekte orijinal yakalama boyutunda tutulur. Ana ekrandaki “Bu kareyi CPU / GPU ile test et” düğmesi ekran yakalamayı durdurup aynı kareyi her iki motorla karşılaştırır. Önizleme açılmadan ekran görüntüsü saklanmaz; görüntüler dosyaya veya ağa yazılmaz.
- Fotoğraf testinde CPU ve GPU sonuçları, süreler ve ham sınıflar ayrı gösterilir. Koyu temada metinler okunur.

## Telefonda teşhis

1. Başka ekran kaydedicileri kapat. Deneysel otomatik hareket kapalı kalsın.
2. Ekran analizi başlat, Android izin ekranını onayla. Son dış kareyi bellekte tut seçeneğini etkinleştir.
3. Galeride sıradan kişi fotoğrafını görüntüle. Birkaç saniye sonra uygulamaya dön.
4. Son dış kare önizlemesinde fotoğraf gerçekten görünüyor mu kontrol et. Teşhis raporu son dış ekranın boyut ve model sonuçlarını gösterir. Sonra Bu kareyi CPU / GPU ile test et düğmesine bas.
5. CPU ve GPU raporunu karşılaştır. Korumalı içerik yakalanamayabilir; bu kısıtlar aşılmaz.

## Sınırlar

Model genel amaçlı SSD MobileNet V1 olarak kaldı. Sanal oyun karakterlerinin tanınması veya herhangi bir oyunun otomatik kontrolü garanti edilmez. V3/V4'ten gelen deneysel hareket özelliği geliştirilmedi; yalnız açıkça izinli ortamda kullanılmalıdır. Erişilebilirlik hassas bir izindir. Teşhis için gerekli değildir. Rekabetçi oyunlarda hesap yaptırımı riski vardır. Önizleme hassas görüntü içerebilir, gerekli değilse kapatın.

Yerel 19 Kotlin kontrolü başarılı. Android APK ve cihaz testi yapılmadı. Ayrıntı TEST-RESULTS.txt.
