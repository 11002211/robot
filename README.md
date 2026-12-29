# Robot İz • 0.6.0

[İmzalı test APK’sını indir](https://github.com/11002211/robot/raw/refs/heads/main/Robot-Iz.apk)

Türkiye hesabıyla çalışan, bağımsız ve resmî olmayan Android 8+ uygulaması. İlk kez robotun yerini ve ayarlarını değiştirebilecek görevler içerir. Yalnızca kendi robotunda ve görüş alanında kullan.

## Harita ve kontrol

1. Giriş yap. ECOVACS HOME’daki haritanla odaları ve robot işaretini karşılaştır. Uyuşmuyorsa komut verme. Çocuk kilidi ve engel algılama ayarları otomatik değiştirilmez.
2. Haritada açık bir alana dokun. İki parmak veya + / − ile yakınlaştır, büyütülmüş planı kaydır. Sığdır ile geri dön. Oklar işareti yaklaşık 5, 10 veya 25 cm kaydırır. Haritadaki sınır kutusu içinde kalan her nokta erişilebilir olmayabilir. Duvarların, merdivenlerin veya hassas yüzeylerin yanını seçme.
3. Hedefe git, deneysel mapPoint isteğini yollar. Modelin bunu kabul edip etmeyeceği ve temizlik yapmadan hareket edeceği bilinmiyor. Alanı temizle, turuncu karenin tek geçişli customArea temizliğini ister. Boyutlar yaklaşık 1, 1,5 ve 2 metredir. Merkez ve kare ayrı işlevlerdir. Rota robotun kendi navigasyonuna aittir.
4. Mod seç ile boşta süpürme, silme veya ikisini birlikte seçebilirsin. Robotun ayarı değişir. Yeni modu ekranda doğrula. Alan temizliğinde mevcut mod yeniden kontrol edilir. Bir eylem reddedilirse uygulama kendiliğinden farklı görev başlatmaz.
5. Duraklat doğrudan duraklatma isteği yollar. Devam et, Bitir ve İstasyon onay ister. Bulut bağlantısı gecikebilir. Bu düğmeler acil duruş sağlamaz. Yeni görev öncesinde robotu fiziksel olarak durdurabileceğinden emin ol. Takibi durdurmak veya çıkış yapmak görevi sonlandırmaz.

## Sınırlar ve doğrulama

0.5 saha raporu Avrupa bağlantısını, harita çizimlerini, konum değişimlerini ve istasyonda stop isteğine olumlu yanıtı doğruladı. Bu sonuç hareket sırasında duruşu doğrulamaz. 0.6 yeni görevleri henüz gerçek tdb2j3 robotunda sınanmadı. Uygulama doğrudan tekerlek komutu vermez. Bağlantı kopunca robotun kendi kendine duracağı doğrulanmadı.

İstekler ECOVACS Türkiye hesap servislerinden ve EU portalından yapılır. 4200 için AS yedeği vardır. Kat planı ve konum verileri telefonda işlenir. Ayarlar ve rapor bölümündeki kopyalama düğmesi hesap, ev koordinatları, cihaz kimliği ve ham yanıtları dışarıda tutar. Takip özetindeki durum iki ayrı robot yanıtından birleştirilir. Emiş, su ve kilit ilk ölçüme aittir.

[ecovacs-deebot 0.9.5](https://github.com/mrbungle64/ecovacs-deebot.js) içindeki 950type/command.js ile client.py clean, work_mode ve charge komutları referans alındı. Offline testler komut içeriği, harita ve mod değişikliği, meşgul robot, gecikme iptali ve harita açmayı kapsar.

## GitHub Actions

[Robot İz APK](https://github.com/11002211/robot/actions/workflows/android.yml) sayfasında başarılı çalıştırmayı açıp Artifacts altında Robot-Iz.apk dosyasını indir. Her main gönderiminde testler ve derleme çalışır. Run workflow ile elle de başlatılabilir.

Her çalıştırma farklı bir geçici imzayla APK üretir. Önceki kurulumla imzalar uyuşmazsa önce Robot İz'i kaldır. Bu işlem yerel kurulum kimliğini siler. Yukarıdaki sabit indirme ve aşağıdaki dosya özeti depodaki 0.6 APK'ya aittir.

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
eeadde890dc73edcb7ecdf8e03fca83a3e4c8635e0809fa4053370a246cb95cf  Robot-Iz.apk
