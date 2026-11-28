# Smart Focus AI 4.0.0

V3 kaynak kodundan güncellenen Android 10–16 (minSdk 29, targetSdk 36) teşhis sürümü. GitHub Actions ile debug APK oluşturulur. Gerçek cihaz testi ve tam Android derlemesi bu ortamda yapılmadı.

## APK oluşturma

1. ZIP'i çıkart, içindeki tüm dosya ve klasörleri (gizli `.github` klasörü dahil) GitHub deposunun köküne yükle.
2. Actions > Smart Focus AI - APK > Run workflow. İlk push da derlemeyi başlatır.
3. Başarılı işte Artifacts > SmartFocusAI-v4-debug arşivini indir ve içindeki APK'yı çıkart.
4. APK'yı Android cihazına kur. Önceki debug APK başka imza ile oluşturulduysa Android güncellemeyi reddedebilir. Bu durumda önceki sürümü kaldırmak gerekebilir; ayarlar silinebilir. Kendi kalıcı imzalama anahtarını kullanmak sonraki sürümlerde bu sorunu önler.

CI, Android SDK 36 / JDK 17 / Gradle 8.11.1 kullanır, birim testleri ile lint ve debug APK derlemesini çalıştırır. Model resmi TensorFlow arşivinden CI sırasında alınır, TFLite başlığı kontrol edilir ve APK'da bulunduğu doğrulanır. Model ZIP içinde değildir. Yerel derleme için SDK 36, Gradle 8.11.1, JDK 17 ve `bash tools/fetch-model.sh` gerekir.

## V4'te neler değişti?

- Ekran analizi anahtarı artık kapalı servis için gerçek ekran paylaşımı iznini açar. Çalışan serviste duraklatır veya devam ettirir. Ayrı başlat/durdur düğmesi servis oturumunu kapatır.
- Servis durumları: izin bekleniyor, başlatılıyor, çalışıyor, durduruluyor, kapalı, hata. İzin reddi, kapanma ve kare gelmemesi için ayrı durumlar.
- RGBA kare aktarımı gerçek piksel/satır adımlarını kullanır; satır dolgusu, son satırın kısalığı ve renk sırası ele alınır.
- Yakalanan kare sayısı, boyutları, ham model çıktısı, siyah kare uyarısı ve geçici kare önizlemesi. Önizleme varsayılan olarak kapalıdır, bellekte tutulur ve kaydedilmez. Durdurma sırasında temizlenir.
- Galeriden fotoğraf seçip ekran yakalamadan bağımsız test. Algılanan kişilere yeşil çerçeve; model çıktısı, hata, gecikme. CPU ve isteğe bağlı GPU delegate denemesi; GPU başarısız olursa CPU ile tekrar denenir. Canlı ekran analizi V3 gibi CPU kullanır.
- Metin teşhis raporunu paylaşma. Görsel rapora eklenmez.
- Android 10–13 ekran dönüşünde yakalama boyutunu yeniden ayarlama, Android 14+ MediaProjection yeniden boyutlandırma callback'i korunur.
- Ana ekran sistem çubuğu boşlukları ve yüzen panelde durum eşleştirme.

## Önerilen teşhis sırası

1. Başka ekran kaydedicileri kapat; deneysel otomatik hareketi kapalı tut.
2. Ana ekrandan Galeriden fotoğraf testi > Fotoğraf seç. Önce CPU ile normal bir insan fotoğrafı kullan. Model sonucu veya hata ekranda yazacaktır.
3. Geri dön, Ekran Analizi anahtarını aç ve Android ekran paylaşımı iznini onayla. Kare sayısı artmalı. Gerekirse geçici kare önizlemesini aç. Korumalı içerik görüntülenmeyebilir; sistemin kısıtlarını aşmaya çalışılmaz.
4. Teşhis raporunu paylaş ile yalnızca teknik metni gönder. Görüntü almak için ayrıca ekran kaydedici çalıştırma; bazı cihazlarda mevcut paylaşım sonlanabilir.

## Sınırlar ve gizlilik

V3'ün genel amaçlı SSD MobileNet V1 modeli değişmedi. Oyun karakterlerini tanıma doğruluğu garanti edilmez. Yeni GPU denemesi yalnız fotoğraf ekranında. Canlı ekran performansı gerçek cihazda ölçülmedi. V3'ün deneysel otomatik hareket kodu geliştirilmedi; varsayılan olarak kapalıdır ve ekran analizi başlarken/duraklatılırken kapatılır. Yalnız açıkça izinli ortamda kullanılmalıdır; rekabetçi oyunlarda hesap yaptırımı riski vardır. Ekran paylaşımı ve erişilebilirlik izinleri hassastır; yalnız güvenilen uygulamalara ver. Kişisel ekranları paylaşırken önizlemeyi kapat.

## Test durumu

`TEST-RESULTS.txt` dosyasına bak. Yerel Kotlin kontrolleri Android APK veya gerçek cihaz testinin yerine geçmez.
