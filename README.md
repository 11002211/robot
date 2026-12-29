# Robot İz • 0.5.0

[İmzalı test APK’sını indir](https://github.com/11002211/robot/raw/refs/heads/main/Robot-Iz.apk)

Android 8 ve üzeri için Türkiye hesaplarına yönelik bağımsız, resmî olmayan ECOVACS tanı aracı. İnternet gerekir. Bilgisayar veya ev sunucusu gerekmez. Robotun ayarlarını değiştirmez. Manuel sürüş desteğini ölçmez.

1. ECOVACS e-postan ve parolanla telefonda giriş yap. Yeni cihaz doğrulaması istenirse uygulamada kod iste ve e-postana gelen kodu gir. Bu işlem hesabına yeni bir oturum ekleyebilir.
2. Avrupa sunucusu ilk tercihtir. 4200 hatasında Asya yönlendirmesi de denenir. Özet kartı son ölçümdeki pil, şarj, görev ve mod bilgilerini içerir. Ayrıntılarda emiş, su akışı ve çocuk kilidi bulunur.
3. **Canlı takibi başlat** ile ortalama yanıt süresine göre 0,85–3 saniye aralığını hedefleyen konum sorguları başlar. Ağ ve ek sorgular süreyi uzatabilir. İşaretçi son iki ölçüm arasında 650 ms boyunca ilerler. Bu görsel geçiş yeni bir ölçüm değildir. Gecikme veya ekran değişikliğinde animasyon durur. Görev, çalışma durumu ve şarj altı, pil ve mod on iki konum ölçümünde bir sorgulanır. Emiş, su ve çocuk kilidini yenilemek için takibi durdurup durumu yenile.
4. **Dur komutunu sına** isteğe bağlıdır. Yalnızca tdb2j3 sınıfında, takip kapalıyken ve kullanıcı onayından sonra boşta ve şarjda olduğu yeniden okunan robota tek bir move / stop isteği gönderilir. Robotu gözünün önünde tut. Testi normal temizlikten önce yap. Bu bir acil durdurma düğmesi değildir. Test yanıtı yön komutlarının kabulünü, uygulamadaki durdurmanın güvenilirliğini veya bağlantı kaybında otomatik duruşu kanıtlamaz.
5. **Güvenli raporu kopyala** ile yalnızca özeti paylaş. Teknik raporda hata kodları ve destek araştırması için ortak ürün sınıfı bulunabilir. Konum, harita, cihaz adı, seri numarası, hesap ve doğrulama bilgileri eklenmez.

## Harita ve sürüş sınırları

Aktif harita için getMapInfo_V2 ile sıkıştırılmış sınır ve oda geometrisi okunur. Uyumlu veri bulunamazsa getMajorMap ve getMinorMap ile en çok 16 parça denenir. Eksik plan etiketlenir. Plan yoksa yalnızca alınan konum izleri çizilir. Yön oku ham açı değerinin derece kabulüyle çizilir. Eksen ve ölçek sahada doğrulanmalı. Mavi işaret son takip örneği, gri işaret eski veya tek seferlik ölçümdür. Üç boyutlu görünüm ve sürüş yoktur.

[ecovacs-deebot 0.9.5](https://github.com/mrbungle64/ecovacs-deebot.js) içindeki library/950type/command.js ve dictionary.js dosyalarında bazı JSON modelleri için move ve forward, backward, SpinLeft, SpinRight, stop değerleri var. Standart T50S OMNI için kabul, bağlantı kaybında otomatik durma ve temizlik sırasında kontrol doğrulanmadı. Yalnızca sabit stop isteği uygulanmıştır. Yön komutu gönderilemez. Çocuk kilidi okunur, değiştirilmez.

HTTPS üzerinden gl-tr-api.ecovacs.com, gl-tr-openapi.ecovacs.com, portal-eu.ecouser.net ve gerektiğinde portal-as.ecouser.net kullanılır. Uygulama sadece rastgele kurulum kimliğini diskte tutar. Çıkış düğmesi yerel ekranı kapatır, sunucudaki oturumu iptal etmez. ECOVACS servis değişiklikleri girişi engelleyebilir. Gerçek donanım testi bekleniyor.

## GitHub Actions

[Robot İz APK](https://github.com/11002211/robot/actions/workflows/android.yml) sayfasında başarılı çalıştırmayı açıp Artifacts altında Robot-Iz.apk dosyasını indir. Her main gönderiminde testler ve derleme çalışır. Run workflow ile elle de başlatılabilir.

Her çalıştırma farklı bir geçici imzayla APK üretir. Önceki kurulumla imzalar uyuşmazsa önce Robot İz'i kaldır. Bu işlem yerel kurulum kimliğini siler. Yukarıdaki sabit indirme ve aşağıdaki dosya özeti depodaki 0.5 APK'ya aittir.

## Derleme
JDK 21, curl, zip, unzip, sha256sum, Android SDK platform 34 ve Build Tools 34.0.0 ile SDK, KEYSTORE ve KS_PASS ortam değişkenlerini ayarlayıp `bash build.sh` çalıştır. Tek anahtarlı kendi test keystore dosyanı kullan. Paket imzası değişirse eski sürümü kaldırmak gerekir. ECJ alternatif derleyicisi için ECJ değişkenine jar yolunu ver.

## Çevrimdışı test
JSON-java 20240303 jar dosyasının yolunu JSON değişkenine ata.

```
javac -cp "$JSON:$SDK/platforms/android-34/android.jar" -d out Cloud.java Envelope.java tests/Check.java
java -ea -cp "out:$JSON" org.robot.iz.Check
```

GPL-3.0-or-later. Android istemcisi [deebot-client 18.9.0](https://pypi.org/project/deebot-client/18.9.0/) ve [login2 çalışması](https://github.com/DeebotUniverse/client.py/pull/1920) katkıcılarının kimlik doğrulama, e-posta doğrulama ve JSON iletişim uygulamalarından Java'ya uyarlanmıştır. LICENSE.txt dosyasına bak.


Harita okuma bağımlılıkları [XZ for Java 1.10](https://tukaani.org/xz/java.html) ve [zstd-jni 1.5.6-9](https://github.com/luben/zstd-jni). build.sh bağımlılıkları ve D8 sürümünü özetle doğrular. Harita testleri tests/PlanCheck.java dosyasındadır.

APK SHA-256
eb67223f71bb579eefddb0840b32102f981583e89fc5f82f6ba0b7bc8c086256  Robot-Iz.apk
