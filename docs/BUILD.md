# Derleme

Linux, Bash 4+, JDK 21 (java ve keytool), Android SDK Platform 35 ve Build Tools 35.0.0, GNU coreutils, sed, diffutils, zip ve unzip gerekir. Gradle kullanılmaz. Komutları kaynak dizininde çalıştırın.

Genel sürümü hazırlamak için ./tools/build.sh yeterlidir. İsteğe bağlı PEER_SUFFIX eşleşmiş POCO’nun klasik Bluetooth adresinin son iki baytıdır (örnek AA:BB). HFP Test birden çok eşleşmede durur. Vector ayrıca cihazın adının POCO X3 NFC olmasını bekler. Kısa son ek tek başına kimlik doğrulama sağlamaz.

RADIO_MAC FR2000’in altı baytlık BLE kontrol adresidir. Müzik bağlantısının adresi farklı olabilir. Boş bırakılırsa adres uygulama menüsünden girilebilir. Demo ve başlatıcı kullanılabilir.

~~~bash
export ANDROID_HOME="$HOME/Android/Sdk"
read -rp "POCO son iki bayt (isteğe bağlı) " PEER_SUFFIX
read -rp "Teyp BLE adresi (isteğe bağlı) " RADIO_MAC
PEER_SUFFIX="$PEER_SUFFIX" RADIO_MAC="$RADIO_MAC" ./tools/build.sh
unset PEER_SUFFIX RADIO_MAC
~~~

Özel dizinler için ANDROID_JAR ve BUILD_TOOLS değişkenlerine mutlak yol verin. Yalnız Magisk ZIP’leri için SDK veya adres gerekmez.

~~~bash
./tools/build.sh modules
~~~

## Çıktılar

dist/ içindeki BT-Sink-v1.6.zip ve POCO-HFP-Audio-v3.0.zip güncel modüllerdir. HFP-Speaker-v2.2.zip tek açılışlık alternatiftir. Android-Apps.zip içindeki Performance-v4.15.apk, HFP-Test-v1.2.apk ve POCO-HFP-Auto-v3.1.apk dosyalarını çıkartarak kurun. Magisk paketlerini çıkartmayın.

Derleme geçici kopyalarda adresleri yerleştirir. Xposed stubları ve sahte Android sınıfları APK’ya dahil edilmez. D8, AAPT2, zipalign ve apksigner çalışır. Yayın imzası için SIGNING_STORE ve SIGNING_PASSWORD_FILE değişkenlerinde depo dışındaki anahtar deposunun ve parola dosyasının mutlak yollarını belirtin. Değişkenler yoksa ilk derlemede .local/debug.p12 altında geliştirme anahtarı oluşturulur. Standart test parolalı bu anahtar yayın imzası için uygun değildir. Önceki kişisel APK’ların imzası farklı olabilir. Üzerine kurulum reddedilirse önce ayarlarınızı koruyun. Kaldırma yerel verileri siler.

~~~bash
(cd dist && sha256sum -c SHA256SUMS)
~~~

## Çevrimdışı doğrulama

Aşağıdaki orijinal dosyaları depo dışındaki bir klasör altında aynı dizin yapısıyla sağlayın.

- apex/com.android.bt/lib64/libbluetooth_jni.so
- odm/etc/usecaseKvManager.xml
- odm/etc/audio/sku_sun/resourcemanager_sun_mtp.xml
- odm/etc/acdbdata/Mi/Mi_acdb_cal.acdb

~~~bash
./tools/verify.sh /path/to/stock
~~~

Betik geçici kopyalarda dört girdiyi ve beş çıktıyı SHA-256 ile kontrol eder. 2.2 ve 3.0’ın ortak verilerini karşılaştırır. Android servislerini başlatmaz.
