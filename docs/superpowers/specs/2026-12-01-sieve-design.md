# Sieve — Tasarım Belgesi

Tarih: 2026-12-01
Durum: Onay bekliyor

## 1. Amaç ve neden

Dolandırıcılar kullanıcının eşinin kredi kartından işlem yaptı. Bankanın gönderdiği uyarı bildirimleri gereksiz bildirimlerin arasında kaybolduğu için durum geç fark edildi ve geç müdahale edildi.

Samsung (One UI) ve Google Pixel'de "öncelikli bildirimler" özelliği var: önemli bildirimler renkle işaretleniyor ve en üste taşınıyor. Ancak bu özellik yalnızca o markalarda bulunuyor. **Sieve bu deneyimi her Android cihaza getirir.** Bütün bildirimleri okur, önemini değerlendirir, önemli olanı göze batacak şekilde öne çıkarır ve gürültüyü azaltır.

Başarı ölçütü: "Kartınızdan ₺X harcama yapıldı" türünden bir bildirim geldiğinde, telefonda o an 30 bildirim olsa bile kullanıcı bunu **ilk bakışta** görür. İstenirse telefon sessizdeyken bile duyar.

## 2. Hedefler, hedef dışı olanlar, anti-hedefler

**Hedefler**
- Android 8.0 (API 26) ve üstündeki her cihazda, marka fark etmeden çalışmak.
- Genel önem değerlendirmesi yapmak. Finans ve güvenlik bunun en önemli ama tek olmayan parçası. Kişiler, uygulamalar ve kullanıcı kuralları da kapsanır.
- Önemli bildirimi uygulamanın kendi bildirimi olarak yeniden göstermek: renkli, yüksek öncelikli, panelin en üstünde, isteğe bağlı olarak sessiz modu delen bir sesle.
- Gürültüyü azaltmak: DoNotNotify'ın engelleme, gruplama ve kısma yetenekleri.
- Tamamen çevrimdışı çalışmak. Uygulamada `INTERNET` izni olmayacak.

**Hedef dışı (v1)**
- iOS. Platform başka uygulamaların bildirimlerini okumaya izin vermiyor.
- Yapay zekâ ile sınıflandırma, cihaz içinde ya da bulutta. Mimari buna kapı bırakır (bkz. §6.4), ama v1'de yok.
- Cihazlar arası senkronizasyon. Kural paylaşımı JSON dışa/içe aktarmayla yapılır.
- Başka uygulamaların bildirimlerini sistem panelinde doğrudan yeniden renklendirmek ya da sıralamak. Android buna izin vermez.

**Anti-hedefler** (teknik olarak çalışsa bile başarısızlık sayılacak durumlar)
- **Önemli bir bildirimi engellemek ya da gruplayarak gizlemek.** Öne çıkar eylemi her zaman engelleme, gruplama ve kısmadan önce gelir. Bkz. §5.3.
- Bildirim içeriğinin cihazdan çıkması. OTP'ler ve banka mesajları bunun içinde.
- Bu kadar sık yanlış alarm vermek ki kullanıcı öne çıkan bildirimleri de görmezden gelmeye başlasın. Kullanıcıyı "önemli" bildirimlerle boğmak, asıl sorunu yeniden üretmek demek.
- Pil tüketen arka plan döngüleri. Tüm iş bildirim geldiği anda, olay tabanlı olarak yapılır.
- Kuralların, bildirim başına tipik bir cihazda 50 ms'den uzun sürmesi.

## 3. Kısıtlar

- **Platform sınırı:** Üçüncü taraf bir uygulama başka uygulamaların bildirimlerinin rengini ya da sırasını değiştiremez. Yapılabilenler:
  - Okumak (`NotificationListenerService`).
  - İptal etmek (`cancelNotification`) ve ertelemek (`snoozeNotification`).
  - Kendi bildirimini göndermek.
- **Tam renkli arka plan** (`setColorized`) yalnızca ön plan servisi ve MediaStyle bildirimlerinde çalışır. Bu yüzden renk, özel içerik alanı (`DecoratedCustomViewStyle` + RemoteViews) ve vurgu rengi (`setColor`) ile verilir.
- **Sessiz modu delmek:** Kullanıcının "Rahatsız Etmeyin erişimi" (`ACCESS_NOTIFICATION_POLICY`) vermesi ve kanalın `setBypassDnd(true)` ile kurulması gerekir. Bazı üreticiler bunu kısıtlayabilir. Uygulama durumu kurulum ekranında açıkça gösterir.
- **Pil optimizasyonu:** Xiaomi, Huawei, Oppo gibi agresif üreticiler dinleyici servisini öldürebilir. Kurulum sihirbazı pil optimizasyonu istisnasını ister. Üretici özelindeki adımlara bağlantı verir (dontkillmyapp.com tarzı yönergeler, uygulama içi metin olarak). Servis koptuğunda (`onListenerDisconnected`) süreç hâlâ çalışıyorsa `requestRebind` çağrılır. Üretici süreci tamamen öldürürse yeniden bağlanma sisteme ya da uygulamanın açılmasına kalır. Bu yüzden ana ekran, servisin son bağlantı zamanını gösterir ve bağlantı koptuysa uyarı verir.
- **Android 15+ hassas bildirim gizlemesi:** OTP benzeri bildirimlerin içeriği, `RECEIVE_SENSITIVE_NOTIFICATIONS` iznine sahip olmayan dinleyicilere gizlenmiş olarak gelir. Üçüncü taraf uygulamalar bu izni alamaz. Bu yüzden OTP kuralları metin yerine **uygulama ve gönderen** üzerinden eşleşir (banka uygulaması, banka SMS gönderen adı). Metin koşulu yalnızca ek sinyal olarak kullanılır. Kart harcaması bildirimleri OTP sayılmadığı için genelde gizlenmez.
- **Android 12+ trampolin yasağı ve Android 14+ arka plandan başlatma kısıtı:** Bildirimdeki "Aç" eylemi, uygulamanın kendi görünmez etkinliği (`OpenOriginalActivity`) üzerinden çalışır. Bu etkinlik orijinal `PendingIntent`'i ön plandayken, arka plan etkinlik başlatma izni açıkça verilerek (`ActivityOptions` ile) tetikler. Broadcast ya da servis üzerinden açma yapılmaz.
- **Kaynak lisansı:** DoNotNotify MIT lisanslı (© 2025 Anuj). Kod doğrudan alınmayacak, fikirler ve hazır gürültü kuralı listesi uyarlanacak. Lisans metni ve atıf "Hakkında" ekranında ve `THIRD_PARTY_NOTICES` dosyasında yer alacak.
- **Dağıtım (kullanıcının kararı):** Play Store yok, imzalı APK olarak dağıtılır (GitHub sürümleri vb.).
  - Yüklü uygulama listesi ve hazır kural önerileri için `QUERY_ALL_PACKAGES` kullanılabilir.
  - Android 13+'te yan yüklenen uygulamalar bildirim erişimi için "Kısıtlı ayarlar" kilidine takılır. Kurulum sihirbazı, bildirim erişimi adımından önce bu kilidin nasıl açılacağını gösteren bir adım içerir: Uygulama bilgisi → ⋮ → "Kısıtlı ayarlara izin ver". Mümkün olduğunda uygulama bilgisi sayfası doğrudan açılır.
- **Teknoloji yığını:** Kullanıcının diğer projeleriyle aynı.
  - Kotlin 2.3.x, AGP 9.x, Jetpack Compose (BOM 2026.x).
  - Material 3 Expressive, version catalog (`libs.versions.toml`).
  - Paket adı `com.savsir.sieve`, minSdk 26, targetSdk/compileSdk 36 (ya da o an güncel olan).

## 4. Yaklaşımlar

Önem değerlendirmesi için üç yol düşünüldü:

1. **Cihazda kural + puanlama + geri bildirimle öğrenme. (Seçilen)** Hazır kural setleri, kullanıcı kuralları ve her bildirim için bir puan kullanılır. Kullanıcının "önemliydi / değildi" geri bildirimi ağırlıkları ayarlar.
   - Artıları: İnternet gerektirmez, hızlıdır, her cihazda çalışır ve kararları açıklanabilir ("şu kural yüzünden öne çıktı").
   - Eksisi: Hiç görmediği türde bir önemli bildirimi kaçırabilir.
2. **Cihaza gömülü küçük dil modeli** (Gemma sınıfı, LiteRT/MediaPipe).
   - Artısı: Anlamdan çıkarım yapar.
   - Eksileri: Uygulamaya 300 MB–1 GB ekler. Düşük segment cihazlarda bildirim başına saniyeler sürer ve pil tüketir. Gemini Nano yalnızca bazı üst segment cihazlarda var. "Her cihazda" hedefiyle çelişir.
3. **Bulut yapay zekâ.** Elendi: OTP'ler ve banka mesajları dahil tüm bildirimler bir sunucuya gider. Dolandırıcılığa karşı bir uygulamada kabul edilemez.

**Karar:** Kullanıcı 1. yolu seçti ve DoNotNotify'ın yeteneklerinin (engelle, grupla, kısma, geçmiş, içe/dışa aktarma, hazır kurallar) bunun üstüne eklenmesini istedi. Sıfırdan yazmanın gerekçesi: DoNotNotify kuralları ve geçmişi kilitsiz JSON dosyalarında (Gson) tutuyor, AGP 8 kullanıyor ve servis ile arayüz arasında broadcast ile haberleşiyor. Bizim yığınımız Room, DataStore ve Flow ile ortak bir depo kullanacak.

## 5. Kullanıcının kararlaştırdığı davranış

### 5.1 Dört eylem

| Eylem | Davranış |
|---|---|
| **Öne çıkar** (PRIORITIZE) | Orijinal bildirim olduğu yerde kalır. Uygulama, onun kopyasını kendi bildirimi olarak gönderir (bkz. §5.4). |
| **Engelle** (BLOCK) | `cancelNotification` ile panelden kaldırılır ve geçmişe "engellendi" olarak yazılır. |
| **Grupla** (STACK) | Orijinal iptal edilir. Uygulamanın kendi "grup" bildirimi altında, uygulama veya kural başına tek bir açılır özet olarak yeniden gösterilir. Dokununca orijinalin `contentIntent`'i açılır. |
| **Kıs** (THROTTLE) | Aynı kurala uyan bildirimlerden, verilen süre içinde yalnızca ilki geçer, sonrakiler engellenir. |
| *(Eşleşme yok)* | Hiçbir şey yapılmaz. Bildirim yalnızca geçmişe yazılır. |

### 5.2 Kural modeli

Her kuralda şunlar bulunur:
- **Kapsam:** tüm uygulamalar ya da seçili uygulama paketleri.
- **Koşullar** (VE ile bağlanır):
  - başlık veya metin: "içerir" (büyük/küçük harf ve Türkçe karakter duyarsız) ya da regex;
  - gönderen veya kişi (MessagingStyle'daki kişi adı ya da başlık);
  - tutar kalıbı (₺, TL, TRY, $, €, ardından sayı);
  - zaman aralığı (gece yarısını geçebilir), haftanın günleri.
- **Eylem:** dört eylemden biri. Öne çıkar için ayrıca **önem seviyesi** seçilir: Kritik / Yüksek / Normal.
- **Ağırlık:** puanlamaya katkısı (bkz. §5.3).
- **Durum bilgileri:** açık/kapalı, eşleşme sayacı, son eşleşme zamanı, kaynak (hazır set / kullanıcı / içe aktarma).

### 5.3 Değerlendirme ve öncelik sırası

1. Bildirim gelir. Şunlar filtrelenir: kendi bildirimlerimiz, `ongoing` olanlar, grup özetleri, aynı anahtarla 5 saniye içinde güncellenmiş kopyalar ve izlenmeyen uygulamalar.
2. Eşleşen tüm kurallar toplanır.
3. **Öne çıkar kazanır.** Eşleşen kurallardan herhangi biri PRIORITIZE ise, bildirim başka kurallar ne derse desin öne çıkarılır, asla engellenmez ya da gruplanmaz. Seviye, eşleşen en yüksek seviyedir.
4. **Puanlama.** Öne çıkar kuralları ağırlık taşır. Ağırlıklar toplanır, geri bildirimden gelen gönderen ve uygulama düzeltmesi eklenir. Sonuç eşiklerle karşılaştırılır (Kritik ≥ X, Yüksek ≥ Y, Normal ≥ Z) ve seviye buna göre yükseltilir ya da düşürülür. Ancak bir kural "kesin Kritik" işaretliyse seviye düşürülemez. Hazır finans/güvenlik kuralları bu işarete sahiptir. *Yapıcının kararı:* Puan Z'nin altına düşerse bildirim öne çıkarılmaz. Geçmişe "öne çıkarılmadı (düşük puan)" olarak yazılır ve 5. adıma geçilmez, yani yine de asla engellenmez. Gerekçe: geri bildirim yanlış alarmları gerçekten azaltabilmeli (anti-hedef 3).
5. Öne çıkar yoksa: BLOCK, sonra THROTTLE, sonra STACK sırasıyla ilk eşleşen uygulanır.
6. Sonuç, nedeni (eşleşen kural kimlikleri ve puan) ile birlikte geçmişe yazılır.

### 5.4 Öne çıkan bildirimin sunumu

- Her seviyenin kendi bildirim kanalı vardır. Android'de kanal oluşturulduktan sonra uygulama onun sesini, titreşimini ya da DND ayarını değiştiremez. Bu yüzden:
  - Ayarlar ekranı bu ayarlar için sistemin kanal ayarları sayfasını açar.
  - `setBypassDnd(true)` yalnızca kanal oluşturulurken DND erişimi zaten verilmişse geçerli olur. Bu yüzden kurulum sihirbazı DND erişimini kanallar oluşturulmadan **önce** ister. Erişim sonradan verilirse Kritik kanal silinip yeni bir kimlikle (sürüm sonekli, ör. `critical_v2`) yeniden oluşturulur.
  - **Kritik:** `IMPORTANCE_HIGH`, varsayılan olarak DND'yi deler, uzun titreşir. Ses, alarm ses akışıyla çalınır (`AudioAttributes.USAGE_ALARM`). *Yapıcının kararı:* Bu, "sessiz" dendiğinde hem DND'yi hem zil sesinin sessiz/titreşim modunda olmasını kapsar. Davranış üreticiye göre değişebileceği için birkaç markada elle test edilmeli. Kilit ekranında içerik görünürlüğü kullanıcı ayarına bağlıdır. Varsayılan olarak "gizli içerik" kullanılır, çünkü içerik OTP olabilir.
  - **Yüksek:** `IMPORTANCE_HIGH`, heads-up gösterir, DND'yi delmez.
  - **Normal:** `IMPORTANCE_DEFAULT`, renkli ama sessiz.
- **Renk:** Seviye başına bir renk vardır (kullanıcı değiştirebilir). Varsayılanlar: Kritik kırmızı, Yüksek turuncu, Normal mavi. Renk `setColor` ve renkli özel içerik alanıyla uygulanır. Özel alan, açık ve koyu temalarda okunur kalacak şekilde tasarlanır.
- **Biçim seviyeye göre değişir (kullanıcının kararı).** Android'de bir bildirim aynı anda hem MessagingStyle (konuşma) hem renkli özel görünüm olamaz. Bu yüzden:
  - **Kritik** konuşma olarak gönderilir, en üstte durur ve kırmızı vurgu rengi kullanır.
  - **Yüksek** ve **Normal**, `DecoratedCustomViewStyle` ile renkli özel alan taşır ve yüksek önemle üste çıkar.
  - Android 8–10'da konuşma bölümü olmadığından tüm seviyeler renkli özel alanla gönderilir.
- **En üstte durması (Kritik):**
  - Android 11+: Bildirim, kalıcı bir paylaşım kısayolu (`ShortcutManagerCompat`, "Sieve – Önemli") üzerinden MessagingStyle konuşma bildirimi olarak gönderilir. Kurulum sihirbazı kullanıcıdan bu konuşmayı "Öncelikli" yapmasını ister. Böylece bildirim panelin en üst bölümünde durur.
  - Android 8–10: `IMPORTANCE_HIGH` ve `CATEGORY_MESSAGE` kullanılır.
  - Bazı üretici arayüzleri (MIUI/HyperOS, ColorOS, eski One UI) AOSP'deki öncelikli konuşma bölümünü göstermez. Bu cihazlarda da yüksek önem ve yeni gönderim zamanı ile yetinilir.
- **İçerik:** Uygulama adı ve simgesi, orijinal başlık ve metin, seviye etiketi ve "neden" satırı ("Banka harcaması kuralı").
- **Eylem düğmeleri:**
  - **Aç:** Orijinalin `contentIntent`'ini çalıştırır.
  - **Önemli değildi:** Geri bildirim verir ve öne çıkan bildirimi kapatır.
  - **Kritik için "Bankayı ara":** Hazır kuralda bankanın müşteri hizmetleri numarası tanımlıysa görünür. Bkz. §7.
- Orijinal kaldırılırsa (kullanıcı veya uygulama tarafından), öne çıkan kopya **kaldırılmaz**. Kullanıcı görmeden kaybolmasın diye kopya kullanıcı kapatana kadar kalır.

### 5.5 Öğrenme

- Öne çıkan bildirimlerde ve geçmiş ekranında "Önemliydi" / "Önemli değildi" seçenekleri bulunur.
- Geri bildirim, **gönderen + uygulama** anahtarına (ve isteğe bağlı olarak eşleşen kurala) bir düzeltme ağırlığı ekler ya da çıkarır. Düzeltme ağırlığı sınırlıdır: tek bir anahtar puanı ±N'den fazla oynatamaz.
- "Kesin Kritik" kuralları geri bildirimle susturulamaz. Bunun için kuralın elle kapatılması gerekir. Gerekçe: anti-hedef §2.
- Geçmişte hiçbir kurala uymamış bir bildirime "Önemliydi" denirse, uygulama "Bundan kural oluştur" önerir. Başlık, gönderen ve uygulama alanları önceden doldurulur.

### 5.6 Diğer özellikler (DoNotNotify'dan uyarlanan)

- **Hazır kural setleri:**
  - (a) *Finans ve güvenlik (TR/EN):* kart harcaması, para transferi, OTP / tek kullanımlık şifre, "şifreniz değiştirildi", yeni cihaz girişi, hesap kilitlenmesi. Türk bankalarının SMS ve uygulama kalıpları kullanılır.
  - (b) *Gürültü:* DoNotNotify'ın listesinden uyarlanan pazarlama ve kampanya kuralları. Türkiye'deki alışveriş, yemek, ilan ve operatör uygulamaları için Sieve'in kendi Türkçe kuralları eklenir; bunlar sipariş, teslimat, fatura ve kod bildirimlerini engellemez.
  - Kurulumda yüklü uygulamalara göre otomatik önerilir. Kullanıcı tek tek açıp kapatabilir.
- **Bildirim geçmişi:** Varsayılan saklama süresi 7 gündür ve ayarlanabilir. Her kaydın kararı ve nedeni görünür. Geçmiş, karara göre (öne çıkan / engellenen / gruplanan / geçen) ve uygulamaya göre filtrelenebilir. Kayıttan tek dokunuşla kural oluşturulabilir.
- **İzlenmeyen uygulamalar listesi.**
- **Kuralları JSON olarak dışa/içe aktarma** (SAF ile dosya). İçe aktarmada tekrar eden kurallar ayıklanır.
- **İstatistik:** bugün öne çıkan, engellenen ve gruplanan sayısı (ana ekran kartları).

### 5.7 Arayüz

- **Tasarım dili:** Material 3 Expressive. Dinamik renk (Android 12+), Expressive şekil ve hareket öğeleri, büyük başlıklar, kart ağırlıklı yerleşim. Öne çıkan seviye renkleri dinamik temadan bağımsız sabit anlam renkleridir.
- **Ekranlar:**
  1. **Kurulum sihirbazı** (bu sırayla): Kısıtlı ayarlar kilidi (Android 13+), bildirim erişimi, bildirim gönderme izni (Android 13+), DND erişimi (kanallar bundan sonra oluşturulur), pil optimizasyonu istisnası, öncelikli konuşma adımı (Android 11+), hazır kural setlerinin seçimi. Her adım durumunu gösterir. Eksik izin olduğunda ana ekranda uyarı kartı çıkar.
  2. **Ana ekran:** servis durumu, bugünün sayıları, son öne çıkanlar.
  3. **Geçmiş.**
  4. **Kurallar:** liste, hazır setler ve düzenleme ekranı. Düzenleme ekranında canlı test alanı bulunur: örnek bir başlık ve metin yazılınca kuralın eşleşip eşleşmediği gösterilir.
  5. **Ayarlar:** seviye renkleri, kanal ayarlarına kısayol, eşikler, geçmiş saklama süresi, dışa/içe aktarma, izlenmeyen uygulamalar, Hakkında ve lisanslar.
- **Dil:** Türkçe ve İngilizce (string kaynakları).

## 6. Yapıya dair kararlar

### 6.1 Bileşenler

- **`SieveListenerService`** (`NotificationListenerService`): Bildirimleri alır, `NotificationSnapshot`'a dönüştürür ve motora verir. Kararı uygular.
- **`RuleEngine`**: Saf Kotlin, Android bağımlılığı yok. Girdi `NotificationSnapshot` + kurallar + öğrenme ağırlıklarıdır. Çıktı `Decision` (eylem, seviye, puan, neden). Kolay birim testi için Android'den ayrık tutulur.
- **`PriorityNotifier`**: Kanalları, kısayolu ve özel görünümü yönetir. Öne çıkan bildirimleri gönderir.
- **`StackManager`**: Grup bildirimlerini, sınırlarını ve süre aşımını yönetir.
- **Depolama:**
  - Room: kurallar, geçmiş, öğrenme ağırlıkları, uygulama adı/simge önbelleği.
  - DataStore: ayarlar.
  - Servis ve arayüz aynı depoyu Flow ile dinler. Broadcast kullanılmaz.
- **Bellek önbelleği:** Kurallar servis içinde bellekte tutulur ve Flow ile güncellenir, böylece her bildirimde veritabanı sorgusu yapılmaz. `PendingIntent` önbelleği de bellekte tutulur. Orijinal `contentIntent` serileştirilemediği için, servis yeniden başlarsa geçmişteki "Aç" eylemi uygulamanın başlatıcı ekranını açar.

### 6.2 Performans

- Değerlendirme ana iş parçacığında yapılmaz, servis kapsamlı bir coroutine'de yapılır.
- Regex'ler kural yüklenirken bir kez derlenir. Geçersiz regex "eşleşmez" sayılır ve kural ekranında hata olarak gösterilir.

### 6.3 Gizlilik

- `INTERNET` izni yok.
- Geçmiş yalnızca cihazda tutulur. Saklama süresi dolunca WorkManager ile günlük temizlenir.
- Yedekleme (`allowBackup`): geçmiş ve öğrenme verisi yedeğe dahil edilmez. Kurallar dahil edilir.

### 6.4 Gelecek için kapı

`RuleEngine`'in arkasında bir `Scorer` arayüzü bulunur. v1'de tek uygulaması kural tabanlı puanlayıcıdır. İleride cihaz içi bir model isteğe bağlı ikinci bir puanlayıcı olarak eklenebilir. Bu v1 kapsamında değildir.

## 7. Yapıcıya bırakılanlar

- Kesin eşik değerleri (X, Y, Z), varsayılan kural ağırlıkları, geri bildirim düzeltme sınırı (N). Makul varsayılanlar seçilip ayarlar ekranından değiştirilebilir bırakılabilir.
- Hazır finans/güvenlik setindeki kalıpların tam listesi ve hangi bankaların paket adları ile SMS gönderen adlarının dahil edileceği. "Bankayı ara" numaraları yalnızca bankaların resmî sitelerinde doğrulanmış numaralarla eklenmeli. Doğrulanamayan bankalarda düğme gösterilmez.
- Özel bildirim görünümünün tam düzeni ve Expressive bileşen seçimi.
- Gezinme yapısı (alt çubuk ya da navigation suite).
- Grup bildiriminde gruplama anahtarı (uygulama mı, kural mı) ve TTL / üst sınır değerleri.
- Test stratejisi. `RuleEngine` için kapsamlı birim testleri beklenir. Servis kısmı için en az bir enstrümantasyon testi önerilir.
