# Smart Focus AI v3.0.0 — Android kaynak kodu

Bu deneysel proje, Android 10–16 cihazlarında kullanıcı onayıyla ekranı analiz etmek için MediaProjection, COCO SSD MobileNet ve LiteRT kullanır. Simülasyon ekranından farklı olarak arka plan yakalama ve yüzen durum paneli vardır. İsteğe bağlı deneysel erişilebilirlik kaydırması yalnızca kullanıcının seçtiği uygulama öndeyken denenir. Yalnızca açıkça izin veren oyunlarda kullanın. Koruma mekanizması atlatma, oyun belleğine müdahale veya root içermez. Çevrimiçi oyunlar bunu yasaklayabilir; hesap kaybı riski vardır.

## GitHub üzerinden APK

1. ZIP'i çıkarın. İçeriğini, gizli `.github` klasörü dahil, yeni bir GitHub deposunun köküne yükleyin.
2. Actions → **Smart Focus AI - APK** → Run workflow. `main` veya `master` dalına gönderince de çalışır.
3. Yeşil derleme tamamlanınca Artifacts → **SmartFocusAI-v3-debug** paketini indirin.
4. Paketi çıkarıp `app-debug.apk` dosyasını kurun. Eski sürüm farklı imzalıysa önce eski APK'yı kaldırmanız gerekebilir (ayarlar silinir).

GitHub, Gradle 8.11.1, AGP 8.9.2, JDK 17, Android API 36 ve LiteRT 1.4.2 kullanır. TFLite modelini `tools/fetch-model.sh` ile indirir, dosya başlığını doğrular ve APK'nın içinde bulunduğunu kontrol eder. Gradle Wrapper ZIP içinde yoktur; workflow kurulu Gradle kullanır. Model ZIP içinde yoktur; GitHub derlemesi sırasında eklenir. Model kaynağı erişilemezse derleme hata verir; boş model kullanmaz. Model indirildikten sonra APK'da gömülü kalır, cihazda ağ bağlantısı gerekmez.

## Uygulama kullanımı

1. Uygulamayı açın, gerekirse bildirim iznini verin.
2. Ekran analizini başlatın ve Android'in ekran paylaşım onayını kabul edin. Tam ekran seçin; tek uygulama penceresinin koordinatları farklı olabilir.
3. Yüzen paneli açın, sistem iznini verin. İzin ekranından geri dönün. Panel gelmezse düğmeye tekrar basın.
4. İzinli oyun veya uygulamaya geçin. Panel, algılanan kişi sayısını, model süresini, ölçülen FPS ve çalışma durumunu gösterir. “Karakter bulunamadı” mesajı algılama olmamasıdır; ekran yakalama hatasıyla aynı şey değildir.
5. Deneysel kaydırma kontrolü varsayılan olarak kapalıdır. Yalnızca açıkça izin veren bir test uygulaması için, yüklü uygulamalardan seçim yapın, erişilebilirlik ayarlarından Smart Focus AI servisini açın, uygulamaya dönüp deneysel otomatik hareketi açın. Android 13+ yandan yüklenen uygulamalarda erişilebilirlik izni kısıtlanabilir; işletim sistemi veya oyun reddederse kontrol çalışmaz. İzinli test ortamı dışında etkinleştirmeyin. Android otomatik kaydırmaları mevcut parmak hareketlerini kesebilir.
6. Yüzen panelde DURAKLAT analiz ve hareketi keser; KAPAT yakalamayı ve paneli sonlandırır. Bildirimdeki Durdur düğmesi de ekran yakalamayı bitirir. Yeniden başlatmak için yeni ekran onayı gerekir.

## Bilinen sınırlamalar

- Genel amaçlı SSD modeli gerçek fotoğraflardaki insanları öğrenmiştir. Oyun mankenleri, küçük/uzak karakterler, farklı kıyafetler, oyuncunun kendi karakteri ve engeller yüzünden algılama hatası olabilir. Oyunlara özel eğitim veya doğrulanmış model yoktur. Baş/gövde konumları kutudan yaklaşık hesaplanır; iskelet veya takım ayrımı yoktur.
- Her oyun farklı kamera hassasiyetine sahiptir. Erişilebilirlik hareketi gönderilebilse de oyunun bunu kabul edeceği, istenen kamera hareketini yapacağı, sürekli takip edeceği veya ateş ederken çalışacağı garanti değildir. Çoklu dokunma/geri tepme/dürbün algılama özellikleri yoktur.
- CPU çıkarımı kullanılır; GPU desteği eklenmemiştir. 10/20/30 FPS ayarı hedef üst sınırdır, ölçülen değer panelde görünür. Merkez kırpma ve gerektiğinde tam kare analizi farklı gecikmeler üretebilir.
- Android ekran korumalı içerik yakalamaya izin vermeyebilir. Bazı üreticilerin güç yönetimi arka plan servislerini durdurabilir. Uygulama bunları aşmaya çalışmaz.
- Görüntüler yalnızca cihaz belleğinde işlenir, sunucuya gönderilmez ve kalıcı kaydedilmez. Ekran paylaşımı açıkken ekrandaki diğer içerikler de analiz edilebilir; hassas ekranlarda durdurun.
- Android SDK, Gradle ve model sunucusuna erişim bu geliştirme ortamında yoktu. APK derlenmedi, gerçek cihazda denenmedi. Gönderilen PUBG ekran görüntülerinde modelin tespit oranı ölçülmedi.

## Testler

`tools/Smoke.kt`: dört saf Kotlin kontrolü başarılı. Android birim testleri, lint ve APK oluşturma GitHub workflow'unda çalıştırılacaktır. Android gerçek cihaz testi değildir.

Model kaynak bağlantısı: https://storage.googleapis.com/download.tensorflow.org/models/tflite/coco_ssd_mobilenet_v1_1.0_quant_2018_06_29.zip

Android ekran yakalama dokümanı: https://developer.android.com/media/grow/media-projection
