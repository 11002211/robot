# Robot İz • 0.2.0

[İmzalı test APK’sını indir](https://github.com/11002211/robot/raw/refs/heads/main/Robot-Iz.apk)

Android 8 ve üzeri için Türkiye hesaplarına yönelik bağımsız, resmî olmayan ECOVACS tanı aracı. İnternet gerekir. Bilgisayar veya ev sunucusu gerekmez. Robotun ayarlarını değiştirmez. Manuel sürüş desteğini ölçmez.

1. ECOVACS e-postan ve parolanla telefonda giriş yap. Yeni cihaz doğrulaması istenirse uygulamada kod iste ve e-postana gelen kodu gir. Bu işlem hesabına yeni bir oturum ekleyebilir.
2. Robotunu seç. Pil, şarj, görev, kayıtlı harita sayısı ve konum sorgularını bekle. Süreler tekil sorgu süreleridir. Canlı takip veya harita görüntüleme yok.
3. **Güvenli raporu kopyala** düğmesi ile yalnızca sonuç özetini paylaş. Kod, parola, cihaz kimliği ve konumu paylaşma. Robotu hareket ettirmene gerek yok.

HTTPS üzerinden gl-tr-api.ecovacs.com, gl-tr-openapi.ecovacs.com ve portal-as.ecouser.net kullanılır. Uygulama sadece rastgele kurulum kimliğini diskte tutar. Çıkış düğmesi yerel ekranı kapatır, sunucudaki oturumu iptal etmez. ECOVACS servis değişiklikleri girişi engelleyebilir. Gerçek donanım testi bekleniyor.

## GitHub Actions

[Robot İz APK](https://github.com/11002211/robot/actions/workflows/android.yml) sayfasında başarılı çalıştırmayı açıp Artifacts altında Robot-Iz.apk dosyasını indir. Her main gönderiminde testler ve derleme çalışır. Run workflow ile elle de başlatılabilir.

Her çalıştırma farklı bir geçici imzayla APK üretir. Önceki kurulumla imzalar uyuşmazsa önce Robot İz'i kaldır. Bu işlem yerel kurulum kimliğini siler. Yukarıdaki sabit indirme ve aşağıdaki dosya özeti depodaki 0.2 APK'ya aittir.

## Derleme
JDK 21, Python 3, Android SDK platform 34 ve Build Tools 34.0.0 ile SDK, KEYSTORE ve KS_PASS ortam değişkenlerini ayarlayıp `bash build.sh` çalıştır. Tek anahtarlı kendi test keystore dosyanı kullan. Paket imzası değişirse eski sürümü kaldırmak gerekir. ECJ alternatif derleyicisi için ECJ değişkenine jar yolunu ver.

## Çevrimdışı test
JSON-java 20240303 jar dosyasının yolunu JSON değişkenine ata.

```
javac -cp "$JSON:$SDK/platforms/android-34/android.jar" -d out Cloud.java Envelope.java tests/Check.java
java -ea -cp "out:$JSON" org.robot.iz.Check
```

GPL-3.0-or-later. Android istemcisi [deebot-client 18.9.0](https://pypi.org/project/deebot-client/18.9.0/) ve [login2 çalışması](https://github.com/DeebotUniverse/client.py/pull/1920) katkıcılarının kimlik doğrulama, e-posta doğrulama ve JSON iletişim uygulamalarından Java'ya uyarlanmıştır. LICENSE.txt dosyasına bak.


APK SHA-256
218534d99be43273fc0b299c468e1c42986007be6b42138e0e25649e32b7c5a1  Robot-Iz.apk
