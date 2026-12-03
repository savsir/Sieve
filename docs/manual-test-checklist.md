# Manuel cihaz test listesi

Otomatik test (`PriorityFlowTest`) karar yolunu doğrular; bu liste cihaza özgü davranışları (ses, DND, OEM katmanları) kapsar. Her hücreye geçti ise `[x]`, kaldı ise `[!]` yazın ve ayrıntıyı Notlar sütununa ekleyin.

**Ön koşullar (her cihaz için):**
1. Uygulamayı kurun, ilk açılış sihirbazını tamamlayın: bildirim erişimi, bildirim izni (Android 13+), Rahatsız Etmeyin erişimi.
2. Kural listesinde "Finans ve güvenlik" ön ayarlarını yükleyin.
3. Test tetikleme yolları:
   - **Test gönder**: kurulum sihirbazının "Öncelikli konuşma" adımındaki "Test gönder" düğmesi. Sihirbaz kapandıysa Ayarlar > "Kurulumu yeniden çalıştır" ile yeniden açın.
   - **SMS**: başka bir telefondan veya emülatörde `adb emu sms send 5551234 "Kartinizla 100 TL harcama yapildi"` ile SMS gönderin (SMS uygulaması bildirim üretmeli).

Cihazlar: **P** = Pixel/AOSP, **S** = Samsung (One UI), **X** = Xiaomi (HyperOS/MIUI).

| # | Madde | P | S | X | Notlar |
|---|-------|---|---|---|--------|
| 1 | Kritik ses, DND açık | [ ] | [ ] | [ ] | |
| 2 | Kritik ses, zil sessiz modda | [ ] | [ ] | [ ] | |
| 3 | Kritik ses, zil titreşim modunda | [ ] | [ ] | [ ] | |
| 4 | Konuşma "Öncelikli" yapılınca üstte kalıyor | [ ] | [ ] | [ ] | |
| 5 | Renkli gövde açık ve koyu temada okunaklı | [ ] | [ ] | [ ] | |
| 6 | "Aç" bankacılık uygulamasını başlatıyor (API 34+) | [ ] | [ ] | [ ] | |
| 7 | Servis yeniden başlatmadan sonra ayakta | [ ] | [ ] | [ ] | |
| 8 | Kısıtlı ayarlar akışı (Android 13+) | [ ] | [ ] | [ ] | |
| 9 | OTP gizleme (Android 15+) | [ ] | [ ] | [ ] | |
| 10 | Android 15 gizlenmiş OTP yer tutucu metni | [ ] | [ ] | [ ] | Görülen birebir metin: |
| 11 | Konuşma, OEM katmanında öncelik bölümünde kalıyor | [ ] | [ ] | [ ] | |
| 12 | ICU gürültü regex'lerini kabul ediyor | [ ] | [ ] | [ ] | |
| 13 | Kural silme onayında ekran döndürme | [ ] | [ ] | [ ] | |
| 14 | Bağlantı koptuktan sonra uygulama açılınca yeniden bağlanma | [ ] | [ ] | [ ] | |

## Adımlar

### 1. Kritik ses, DND açık
1. Ayarlar > Rahatsız Etmeyin'i açın (Tam sessizlik değil, "Yalnızca öncelikliler"). Uygulamaya DND erişimi verilmiş olmalı (Ayarlar > Bildirim erişimi / Rahatsız Etmeyin erişimi).
2. Kurulumdaki "Öncelikli konuşma" adımında **Test gönder** düğmesine basın (Kritik seviye) veya SMS ile "Kartinizla 100 TL harcama yapildi" gönderin.
3. Beklenen: kırmızı/kritik bildirim DND'yi aşıp sesli çalar ve ekranda heads-up olarak belirir.
4. Yapılandırma: kritik kanal (`priority_critical_vN`) sistem ayarlarında Bildirim kategorileri > Kritik. "Rahatsız Etmeyin'i geçersiz kıl" açık olmalı. DND erişimi kanal oluşturulduktan sonra verildiyse uygulama kanalı yeni sürümle yeniden oluşturur; bunu da gözleyin.

### 2. Kritik ses, zil sessiz
1. Zil modunu Sessiz yapın (DND kapalı).
2. Test bildirimi gönderin.
3. Beklenen: kritik kanal sessiz modda da ses/titreşim verir mi? Sonucu ve cihazın gerçek davranışını Notlar'a yazın (OEM'ler alarm olmayan akışı susturabilir).

### 3. Kritik ses, zil titreşim
1. Zil modunu Titreşim yapın.
2. Test bildirimi gönderin.
3. Beklenen: titreşim deseni (uzun-kısa-uzun) çalışır, ses çalmaz ya da cihaz politikasına uyar. Notlara yazın.

### 4. Konuşma "Öncelikli" yapıldıktan sonra üstte kalıyor
1. Test bildirimini bildirim gölgesinde uzun basarak > **Öncelikli** yapın.
2. Aynı uygulamadan yeni bildirimler gönderin (ör. başka bir SMS).
3. Beklenen: öncelikli konuşma bölümünün en üstünde kalır, sıralama bozulmaz.

### 5. Renkli gövde, açık ve koyu tema
1. Sistem temasını açık yapıp Kritik, Yüksek ve Normal test bildirimleri gönderin.
2. Koyu temaya geçip tekrarlayın.
3. Beklenen: başlık, gövde ve eylem düğmeleri her iki temada okunaklı; kontrast yeterli. Ekran görüntüsü alın.

### 6. "Aç" bankacılık uygulamasını başlatıyor (API 34+)
1. Bir banka paketinden gerçek veya test bildirimi alın (ör. Garanti BBVA, `com.garanti.cepsubesi`).
2. Uygulamanın yeniden yayımladığı bildirimde **Aç** düğmesine basın (uygulama arka plandayken).
3. Beklenen: banka uygulaması açılır. API 34+'da arka plandan etkinlik başlatma kısıtı nedeniyle çalışmazsa Notlar'a yazın.

### 7. Servis yeniden başlatmada ayakta
1. Bildirim erişimi açıkken cihazı yeniden başlatın, kilidi açın.
2. 1-2 dakika bekleyin, test SMS'i gönderin.
3. Beklenen: uygulamayı elle açmadan bildirim yeniden yayımlanır. Xiaomi'de "Otomatik başlat" ve pil kısıtlaması "Kısıtlama yok" olmalı; gerekiyorsa Notlar'a yazın.

### 8. Kısıtlı ayarlar akışı (Android 13+)
1. Uygulamayı APK ile (yan yükleme) kurun, bildirim erişimi anahtarına basın.
2. Beklenen: "Kısıtlı ayar" uyarısı çıkar; uygulamanın yönlendirmesiyle Uygulama bilgisi > ⋮ > **Kısıtlı ayarlara izin ver** adımı, sonra bildirim erişimi açılabilir.
3. Yönlendirme metninin ve düğmelerinin doğru ekrana götürdüğünü doğrulayın.

### 9. OTP gizleme (Android 15+)
1. Android 15+ cihazda bir OTP içeren SMS alın (gizleme için "Hassas bildirim içeriğini gizle" açık, kilit ekranı).
2. Beklenen: OTP uygulamanın yeniden yayımladığı bildirimde de gizli/yer tutucu olarak görünür, açık metin sızmaz.

### 10. Gizlenmiş OTP yer tutucu metni
1. 9. maddedeki bildirim için uygulama geçmişinde bildirimin metnini inceleyin.
2. Beklenen: metin "Hassas bildirim içerikleri gizlendi" (sistem dilinde) ve "One-time code (hidden content)" kuralı eşleşir. Shizuku ile hassas bildirim izni verilmemiş olmalı.
3. Üretici farklı bir metin kullanıyor ve kural eşleşmiyorsa metnin **birebir** halini Bulgular'a kopyalayın; `KNOWN_REDACTED_TEXTS` listesine eklenmeli.

### 11. Konuşma OEM katmanında öncelik bölümünde
1. Samsung ve Xiaomi'de 4. maddeyi tekrarlayın.
2. Beklenen: bildirim "Konuşmalar/Öncelikli" bölümünde kalır; OEM kendi gruplamasıyla aşağı itiyorsa Notlar'a yazın.

### 12. ICU gürültü regex'leri
1. Ön ayar kurulumundan sonra Kurallar listesini açın.
2. Beklenen: hiçbir kuralda hata (kırmızı) çipi yok. Varsa kural adını ve cihaz/Android sürümünü Notlar'a yazın (ICU sürüm farkı olabilir).

### 13. Kural silerken ekran döndürme
1. Bir kuralı silmeye başlayın, onay diyaloğu açıkken ekranı yatay/dikeye çevirin.
2. Beklenen: diyalog korunur, çökme yok, onaylamadan kural silinmez; onaydan sonra doğru kural silinir.

### 14. Uygulama açılınca yeniden bağlanma
1. Bildirim erişimi açıkken uygulamayı güncelleyin veya Uygulama bilgisi > **Durmaya zorla** deyin (özellikle Honor/Huawei).
2. Sieve'i açın ve 15 saniye kadar ekranda tutun.
3. Beklenen: servis bağlı değilse ana ekran önce "Dinleyici bağlı değil" uyarısını gösterir, sonra kendiliğinden çalışır duruma geçer. Test SMS'i işlenir.
4. Bağlanmıyorsa `adb logcat | grep -iE "iaware|Unable to bind"` çıktısını Bulgular'a yazın.

### 15. Üreticiye özel arka plan ayarları
1. Samsung, Xiaomi ve varsa Honor/Huawei, Oppo, Vivo cihazda kurulumdaki **Bu telefonun arka plan sınırları** adımını ve Ayarlar > **Arka planda çalışma** sayfasını açın.
2. Beklenen: yalnızca o üreticinin ipucu görünür; **Ayarları aç** ilgili üretici sayfasını, bulunamazsa Uygulama bilgisi'ni açar, çökme olmaz. İpucundaki yol cihazdakiyle uyuşmuyorsa Bulgular'a yazın.
3. Pixel'de üretici adımı ve bölümü görünmez.

## Bulgular

Cihaz, Android sürümü ve ilgili madde ile birlikte yazın.

| Cihaz / Android | Madde | Bulgu | Eylem |
|-----------------|-------|-------|-------|
| | | | |
