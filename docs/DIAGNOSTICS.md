# Ses yolunu izleme

POCO hücresel hattı kullanan Audio Gateway, 15 Pro ise Hands-Free istemcisidir. Android Telecom’da aramanın görünmesi, Bluetooth SCO bağlantısının kurulması ve Qualcomm ses yollarının açılması ayrı aşamalardır.

## Bileşenler

- Receiver 1.6 orijinal Bluetooth kitaplığının yerel kopyasına 6069104 konumunda 68 baytlık değişiklik uygular. Kaynak ve sonuç özetleri common.sh içindedir. Android’in gördüğü kopya doğrulanır ve özellikler o açılış için ayarlanır.
- 2.2 assemble.sh, stok ACDB ve küçük değişikliklerden hoparlör profilini kurar. Önceki TX denemelerinde mikrofon aynı ses yolunda iki kez açılabiliyordu. Hedef, Bluetooth çıkışını ayrı başlatıp mikrofonla birleştirmektir. Hoparlör denemesinde 71/112/350 ve 928/22/192 dizileri gözlendi. Cihazda duyulan ses bu profilin hoparlör denemesine aittir.
- 3.0 receiver.sh, 2.2 çıktısından aralıklar ve yeni baytlar ile ahize kopyasını oluşturur. mic.xml ve route.xml dosyaları handset-mic yolunu ekler. Ahize 929–933 deneyseldir. Hoparlör işlemesini kullandığı için ilk denemeyi düşük sesle yapın. post-fs-data.sh profil kopyalarını geçici olarak bağlar. Başarısız açılış işareti kalırsa sonraki açılışta hoparlör profili, tekrarında devre dışı bırakma denenir. Bu mekanizma ses kalitesini ölçmez.
- Relay, seçilen POCO’ya yerel DIAL_NUMBER olayıyla başlatılan tek giden aramanın kimliğini izler. processAudioEvent sırasında izinli bir rotada mAcceptCall değerini geçici olarak değiştirir ve geri alır. Kendisi arama başlatmaz ve gelen aramayı yanıtlamaz. Özel Android sınıfları ROM değişince farklılaşabilir.

## Tek seferde günlük toplama

3.0 yüklüyken Bluetooth kapalı olarak başlayın.

~~~sh
clear
su -M -c 'sh /data/adb/modules/pocohfp/check.sh izle'
~~~

HAZIR mesajından sonra [tek görüşme adımlarını](SETUP.md) izleyin. Betik en fazla yaklaşık dört dakika canlı olay bekler, ardından raporu paketler. Download/HFP-Ses-*.tar.gz içinde SONUC.txt, ONCEKI.txt, olaylar, servis durumları ve filtrelenmiş günlükler bulunur. Ses kaydı alınmaz. Raporu ham haliyle depoya eklemeyin.

| Gözlem | Anlamı ve kontrol |
|---|---|
| HAZIR gelmiyor | Önce 1.6 durumunu ve arka plan taramasını kontrol edin. ROM değişmişse modülü kapatın. |
| Açık ACDB doğrulanamadı | Dosya servis görünümünde doğru olsa bile maps veya fd kaydı olmayabilir. Bu sonuç tek başına yüklenmediğini kanıtlamaz. Doğrulamayı atlamayın. |
| READY, LOCAL_DIAL, LOCAL_AUDIO | Vector kancaları yüklendi, yerel arama eşleşti, geçici izin denendi. Duyulur ses garantisi yoktur. |
| REJECT ve mAcceptCall=false | Bluetooth servisi SCO sesini reddetti. Vector kapsamını, POCO adını, seçili hattı ve eşleşmeyi kontrol edin. |
| SCO_ON, fakat FAIL_RX -19 | Ahize yolunda ACDB eşleşmesi yoksa hoparlör profilini deneyin. 16 kHz ön ayarı tek başına çözmedi. |
| FAIL_TX -19 veya DSP_FAIL | Mikrofon ve Bluetooth çıkışı için grafik açılışını inceleyin. Eski test modüllerini aynı anda çalıştırmayın. |
| SCO açık, ses yok | HFP yapılandırma yanıtı yeterli değildir. RX, TX, ACDB_MISS ve grafik sonuçlarını birlikte değerlendirin. |

## Doğrulama kapsamı

Üç APK kişisel adres eklenmeden derlendi ve imzaları denetlendi. Relay simülasyonu yerel arama olmaması, rota izni, bayrağın geri alınması, tekrar ve farklı çağrı kimliğini sınar. Üç ZIP ve beş yama çıktısı çevrimdışı kontrol edildi. Bu kontroller fiziksel çağrı, sürüş veya mikrofon testi yerine geçmez.
