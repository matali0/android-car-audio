# Android Car Audio

Xiaomi 15 Pro’yu araçta Bluetooth alıcısı ve arama ekranı olarak kullanmak, POCO X3 NFC’nin hattıyla görüşmek ve FI Audio FR2000 teybi kontrol etmek için geliştirilen uygulamalar ve Magisk modülleri.

**Cihaz sınırı** — Sistem modülleri Xiaomi 15 Pro (haotian, sun), Android 16 / API 36, HyperOS OS3.0.308.0.WOBCNXM içindir. Sürüm veya dosya özeti farklıysa kurulumu zorlamayın.

| Bileşen | İşlev | Gereksinim |
|---|---|---|
| [131 Performance 4.14](apps/performance) | FR2000 kontrolü, ses eşleme, EQ, LED, müzik, araç başlatıcısı, Bluetooth alıcı paneli ve OBD | Android 8.1+, temel kullanımda root gerekmez |
| [HFP Test 1.1](apps/hfptest) | POCO bağlantısı, arama hesabı kontrolü ve bekletilen görüşmeyi sürdürme | 15 Pro’da HFP Client |
| [POCO HFP Otomatik Ses 3.0](apps/relay) | 15 Pro’dan başlatılan tek bir giden aramanın sesini kabul etmeyi dener | Vector / Xposed, yalnız Bluetooth kapsamı |
| [BT Sink 1.6](modules/receiver) | A2DP Sink, AVRCP Controller, HFP HF ve PBAP Client | Magisk ve uyumlu Bluetooth ikilisi |
| [POCO HFP Audio 3.0](modules/audio) | Kalıcı ses profili, deneysel ahize ve 2.2 hoparlör seçeneği | BT Sink 1.6 |
| [HFP Speaker 2.2](modules/speaker) | Tek açılışlık hoparlör denemesinin ayrı sürümü | BT Sink 1.6, Audio 3.0 kapalı |

## Hangi parçaları kullanmalıyım?

- **Teyp için** Performance yeterli. FR2000’in BLE adresini derlerken ayarlayın. Launcher aynı APK içindedir.
- **Telefondan müzik almak için** 15 Pro’ya BT Sink kurun. Performance alıcı paneliyle yönetebilirsiniz. Bu modda A2DP Source ve AVRCP Target kapatılır. 15 Pro’dan Bluetooth kulaklığa müzik gönderimi etkilenir.
- **POCO hattı için** BT Sink, bir ses profili ve HFP Test ile başlayın. Vector modülü isteğe bağlıdır. POCO’ya yazılım kurulmaz.

## Belgeler

1. [Derleme ve kişiselleştirme](docs/BUILD.md)
2. [Kurulum, kullanım ve geri alma](docs/SETUP.md)
3. [Teknik notlar, doğrulama ve tanılama](docs/DIAGNOSTICS.md)
4. [Gizlilik ve dağıtım](NOTICE.md)

**Test sınırı** — 2.2 ile hoparlörde bekletip sürdürme sonrasında karşıdan ses duyuldu. Mikrofon aktarımı, 3.0 ahize profili ve otomatik aktarım cihazda doğrulanmayı bekliyor. Acil aramalarda doğrudan telefonun kendi hattını kullanın.

Kaynak arşivinin tamamı Magisk’e yüklenmez. Yalnız ilgili modül ZIP’ini seçin.
