# Namaz Vakti (Android)

Gözleri iyi görmeyenler için büyük yazılı, yüksek karşıtlıklı, sade bir namaz vakti uygulaması.

- **Sabah alarmı:** İmsakta (ya da güneş doğmadan 60/45/30 dakika önce) telefonun alarmı gibi çalar.
  Sessiz kipte de çalar, ses kısıksa yükseltir, kilit ekranında tam ekran açılır, ertelenebilir.
- **Yarım saat kala arama:** Öğle, ikindi, akşam ve yatsıdan 30 dakika önce telefon çalar gibi çalar.
  Açılınca "Öğle namazına yarım saat kaldı" der. Gerçek arama gibi, telefon sessizdeyse ses çıkarmaz.
- **Vakit bildirimi:** Vakit girince bildirim gönderir.
- **Sesli oku:** Saati ve sıradaki namazı sesli söyler.
- **Vakitler:** İlçenin Diyanet vakitleri indirilip saklanır. İnternet yoksa Diyanet yöntemiyle hesaplanır
  (resmî tabloyla fark en çok 2 dakika).
- **Otomatik güncelleme:** Yeni sürüm günde iki kez denetlenir. Android 12 ve üstünde sessizce kurulur,
  daha eskilerde "Yeni sürüm hazır" bildirimine dokunmak gerekir.

Android 8.0 ve üstünde çalışır.

## Telefona kurulum

1. [`namaz-vakti.apk`](https://github.com/onurbahtiyar/onurbahtiyar/releases/download/namaz-vakti/namaz-vakti.apk)
   dosyasını telefonda indirip kurun.
2. İl ve ilçeyi seçin. İlçe listede yoksa "Merkez" seçin.
3. **İzinler** bölümündeki bütün kırmızı düğmelere basıp izin verin; hepsi ✓ olmalı. Android bir izni
   "kısıtlanmış ayar" diye engellerse: uygulama ayarları › sağ üstteki ⋮ › *Kısıtlanmış ayarlara izin ver*.
4. Xiaomi, Oppo, Huawei gibi telefonlarda ayrıca *Otomatik başlatma* ve *Kilit ekranında göster* açılmalı.
5. **Deneme** düğmelerine basıp telefonu kilitleyin; alarmın ve aramanın gerçekten çaldığını görün.

## Yeni sürüm yayınlama

`main` dalında bu klasörde bir değişiklik olunca `.github/workflows/namaz-vakti.yml` testleri çalıştırır,
imzalı APK'yı `namaz-vakti` yayınına koyar ve telefonlar kendiliğinden güncellenir.

Bunun için depoda iki gizli değer gerekir (*Settings › Secrets and variables › Actions*):

| Ad | Değer |
| --- | --- |
| `NAMAZ_KEYSTORE_BASE64` | `base64 -w0 namaz.keystore` çıktısı |
| `NAMAZ_KEYSTORE_PASSWORD` | Anahtar deposunun şifresi |

Anahtar dosyası depoya konmaz, ama **mutlaka yedeklenmelidir**: kaybolursa telefonlardaki uygulama bir daha
güncellenemez, silinip yeniden kurulması gerekir.

### Android geliştirici doğrulaması

Google, 2027'de Play Store dışından kurulan uygulamalar için geliştirici doğrulamasını dünya geneline yayıyor.
Bu, telefonun ülkesinde başladığında kayıtsız uygulamaların kurulumu ve **güncellemesi** engellenebilir. Çözüm:
[Android Developer Console](https://developer.android.com/developer-verification)'da ücretsiz "sınırlı dağıtım"
hesabı açıp (50 cihaza kadar) `com.onurbahtiyar.namazvakti` paketini yukarıdaki imza anahtarıyla kaydetmek.

## Geliştirme

```bash
./gradlew testDebugUnitTest   # testler
./gradlew assembleDebug       # deneme APK'sı
./gradlew assembleDeneme      # ci/telefon_testi.py için, yayınla aynı şekilde küçültülmüş APK
```
