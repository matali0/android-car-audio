# Kurulum ve geri dönüş

## Performance ve Launcher

Performance APK’sını araç ekranına veya telefona kurun. Önce demo modunda deneyin. Gerçek teyp kontrolü için demo modunu kapatın, üstteki cihaz adına dokunup Teyp adresini ayarla seçeneğinden BLE adresini girin ve Yakındaki cihazlar iznini verin. Medya ve bildirimler için bildirim erişimi, ses analizi için mikrofon, sürüş bilgileri için konum ve otomatik öne gelme için gerekirse diğer uygulamaların üzerinde gösterme izni kullanılır. Kullanmadığınız özelliklerin izinlerini kapalı bırakabilirsiniz.

Android’in varsayılan ana ekran uygulamalarından Performance Launcher’ı seçin. Eski başlatıcıya aynı menüden dönebilirsiniz. OBD ekranı eşleşmiş Bluetooth seri adaptörü üzerinden devir, hız ve soğutma suyu sıcaklığını sorgular. Ayarları araç park halindeyken yapın.

## 15 Pro için kurulum sırası

1. Verilerinizi yedekleyin. Magisk modüllerini kurtarma ortamından kapatabildiğinizden emin olun. Önceki HFP test modüllerini kapatın. Bluetooth’u ve konum ayarlarındaki Bluetooth arka plan taramasını kapatıp yeniden başlatın. Modüller açıkken her yeniden başlatmadan önce bu iki ayarı kapatın.
2. Magisk’ten BT-Sink-v1.6.zip kurun ve yeniden başlatın. Etkin 1.6 kurulmuşsa tekrar kurmayın. Termux’ta kontrol edin.

~~~sh
clear
su -c 'sh /data/adb/modules/ma131rx14/check.sh'
~~~

3. HAZIR ve HFP HF özelliğinin açık olduğunu doğrulayın. Bluetooth’u açmadan POCO-HFP-Audio-v3.0.zip kurun. **İlk açılış varsayılanı deneysel ahizedir.** HFP-Speaker-v2.2.zip ile aynı anda kullanmayın.
4. HFP Test’i kurun. Otomatik ses istenirse POCO HFP Otomatik Ses APK’sını da kurun. Vector’da modülü açıp yalnız **Bluetooth** paketini (com.android.bluetooth) seçin. Listede yoksa sistem uygulamalarını gizleyen filtreyi kaldırın. Yeniden başlatın.
5. Aşağıdaki kontrolü yapın. DURDU çıkarsa aramaya geçmeden [tanı notlarını](DIAGNOSTICS.md) okuyun.

~~~sh
clear
su -M -c 'sh /data/adb/modules/pocohfp/check.sh'
~~~

6. Hoparlör profilini tercih ediyorsanız ve çıktı ahize modunu gösteriyorsa Magisk’te POCO HFP modülünün Eylem düğmesine bir kez basın. Sonraki açılış için 2.2 hoparlör mesajını kontrol edin. Yeniden başlatıp kontrolü tekrarlayın. Eyleme tekrar basmak profili geri değiştirir.
7. HAZIR sonrasında Bluetooth’u açın. POCO’yu eşleştirin. HFP Test → HFP bağla → Arama hesabını kontrol et. İsteğe bağlı telefon izni bu kontrol içindir. Android varsayılan hattı değiştirebilir. Aramadan önce POCO hesabını doğrulayın.

## Tek görüşmede deneme

Sesi düşük tutun ve cihazı kulağınızdan uzakta deneyin. 15 Pro’dan POCO hattını seçerek normal bir giden çağrı başlatın. Otomatik aktarımı sınarken ilk aşamada bekletmeyin. Ses POCO’da kaldıysa 15 Pro’da hoparlörü seçin, görüşmeyi bekletin, üç saniye sonra HFP Test’te **Yanıtla / Bekletilen çağrıyı sürdür** düğmesine basın. Bunu yalnız tek bir bekletilmiş görüşme varken yapın. Bu düğme gelen çağrıyı da yanıtlayabilir.

Ses iki tarafta da kesilirse POCO’dan Telefon çıkışını seçin veya görüşmeyi bitirin. Mikrofonu sınamak için karşı tarafın onayıyla iki telefonu ayrı odalarda tutun ve 15 Pro yanında söylediğiniz cümleyi karşı tarafın tekrarlamasını isteyin. Telesekreter sesi mikrofonu doğrulamaz.

## Geri alma

- Otomatik aktarımı kapatmak için Vector modülünü devre dışı bırakıp yeniden başlatın.
- Kalıcı ses değişikliğini kaldırmak için Magisk’te pocohfp modülünü kapatıp yeniden başlatın. Tam geri dönüş için ma131rx14 ve varsa ma131split modülünü de kapatın. Bluetooth’u açtıktan sonra varsayılan arama hattını kontrol edin.
- Açılış sorunu yaşanırsa kurtarma ortamında şifresi açılmış /data bölümünde ilgili modül dizinine boş bir disable dosyası koyun. Örneğin /data/adb/modules/pocohfp/disable. Sistem dosyalarını silmeyin. Yeniden başlatın.
- 2.2 ayrı test ZIP’i ilk açılışta kendi sonraki açılışını kapatır. Bu sürüm için 3.0’ı kapatıp yeniden başlatın. 2.2 kurulumundan sonra aşağıdaki komutu kullanın. Başarılı olursa tanılama da başlar.

~~~sh
clear
su -M -c 'sh /data/adb/modules/ma131split/check.sh'
~~~
