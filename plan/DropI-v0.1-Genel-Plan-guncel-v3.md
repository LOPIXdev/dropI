# DropI — v0.1 Genel Plan

**Durum:** Geliştirme planı  
**Tarih:** 23.09.2026  

**Planlama çalışma biçimi:** Nihai teknik plan ve geliştirme başlamadan önce ürün fikirleri bu belgede biriktirilebilir. Yeni fikirler doğrudan kapsam büyütme nedeni sayılmaz; son planlama turunda her madde DropI'nin temel amacı açısından elenir veya korunur. Geliştirme başladıktan sonra yalnızca gerçek kullanımda ortaya çıkan hata, veri kaybı veya belirgin capture sürtünmesi önceliklendirilir.
**Tek cümlelik amaç:** Aklına gelen düşünceyi bulunduğun cihazdan hemen kaydedip tek gelen kutusunda, orijinal hali ve zamanı ile bulabilmek.

## 1. Neden var?

Bir fikir birkaç saniyede kaybolabiliyor. DropI'nin görevi fikirleri düzenlemek değil, **unutulmadan yakalamak**. Üç kelimelik eksik bir not da geçerli bir kayıttır. Kullanıcı kayıt sırasında başlık, proje veya etiket seçmez.

## 2. Günlük kullanım

| Cihaz | En kısa giriş | Kayıt sonrası |
| --- | --- | --- |
| Windows | Kısayol tuşu → yaz → Enter | Küçük pencere kapanır; kaydedildi veya bekliyor durumu görünür. |
| iPhone 13 Pro Max | Ana ekrandaki **DropI Ses** veya **DropI Yazı** kestirmesi → konuş/yaz | Metin gönderilir; başarısızsa cihazda bekletilir. |
| Galaxy Watch 8 | Hızlı erişim yüzeyi → konuş → sonucu onayla | Metin gönderilir; ağ yoksa cihazda bekletilir. |
| Başka cihaz | Tarayıcıdan DropI gelen kutusu → kısa metin gir | Aynı havuza eklenir. |

**Örnek:** Windows'ta `OBS not giriş eski değer log` yazıp Enter'a basarsın. Saatten konuştuğun bir fikir de aynı listede görünür. Kayıtları gün ve saat sırasıyla okursun; birbirini izleyen yakın kayıtlar otomatik olarak aynı küçük oturumda gösterilir.

**Sesin anlamı:** v0.1'de ses girişinin çıktısı, tanıma aracının ürettiği **düzenlenmemiş transkripttir**. Ses dosyası saklanmaz. Yanlış tanınan sözcükleri sonradan yorumlayabilmek için orijinal transkript üzerine yazılmaz.

## 3. v0.1 kapsamı

### Olmazsa olmaz

1. Windows, iPhone, Galaxy Watch ve genel tarayıcı girişlerinden **tek ortak gelen kutusuna** kayıt.
2. Windows'ta genel klavye kısayolu ve odaklanmış tek metin alanı; Enter ile kayıt, Esc ile iptal.
3. iPhone'da biri ses, biri yazı için iki Kestirme. iPhone 13 Pro Max'te Eylem Düğmesi gerekmez.
4. Galaxy Watch'ta tek dokunuşla ses girişine götüren hızlı erişim; saat üzerindeki gerçek akış cihazda sınanır.
5. Her kayıtta özgün metin/transkript, yakalama zamanı, cihaz ve giriş türü; güncel liste içinde saat bilgisi.
6. Ağ başarısızsa açık **bekliyor** durumu ve yerel saklama; sonraki uygun bağlantıda tekrar gönderme. Gönderim tekrarı aynı kaydı çoğaltmaz.
7. Paylaşılan gelen kutusunu yalnızca senin açabilmen; aktarımda HTTPS.

### Basit oturum görünümü

Ardışık iki kayıt arasında **10 dakikadan fazla** boşluk varsa yeni oturum gösterilir. Saat ve tarih kayıtlardan türetilir; ayrı bir oturum oluşturma adımı yoktur. Eşik, kullanım sırasında gerekirse değiştirilebilir. Liste saat dilimini **Europe/Istanbul** olarak gösterir; saklamada UTC kullanılır.

### v0.1 dışında

AI özetleme, proje/etiket tahmini, Notion veya PACE aktarımı, ses dosyası arşivi, uygulamalar arası bağlam okuma, gelişmiş arama ve masaüstü sticker görünümü. Bunlar ancak gerçek kullanımda belirgin yarar sağlarsa değerlendirilir.

## 4. Teknik kararlar

```text
Windows mini uygulama ─┐
iPhone Kestirmeleri ────┼─→ HTTPS API ─→ SQLite ─→ Web gelen kutusu
Wear OS mini uygulama ──┤
Tarayıcı giriş alanı ───┘
```

- **Sunucu:** Mevcut bir sunucuda çalışabilen küçük HTTP API, SQLite veritabanı ve aynı servisten açılan sade mobil uyumlu web arayüzü. Ayrı AI servisi veya karmaşık altyapı yok.
- **Kayıt sözleşmesi:** `id` (istemcinin ürettiği benzersiz kimlik), `captured_at`, `received_at`, `source`, `input_type`, `raw_text`. Sunucu aynı `id` ikinci kez gelirse yeni kayıt açmaz. `received_at` sunucuda belirlenir; geciken kayıtlar `captured_at` ile sıralanır.
- **Erişim:** HTTPS, kişisel erişim anahtarı ve web gelen kutusu için oturum. Anahtar kod deposuna yazılmaz; cihazlarda gizli tutulur. Varsa mevcut barındırma kullanılır.
- **Windows:** Hafif bir arka plan uygulaması, sistem geneli kısayol, küçük metin penceresi ve yerel bekleyen kayıtlar. Klavye kısayolu çakışırsa kullanıcıya değiştirilebilir seçenek sunulur.
- **iPhone:** Apple Kestirmeleri ile metin istemi veya dikte → API isteği. Ağ hatasında kaydın cihazda beklemesi ve sonraki çalıştırmada yeniden gönderilmesi ayrıca doğrulanır; Kestirmeler'de güvenilir kurulamazsa iPhone için küçük web girişini yerel kuyrukla kullanırız. Arka planda kendiliğinden gönderim vaat edilmez.
- **Saat:** Küçük Wear OS uygulaması, sistemin konuşma tanıma ekranı ve yerel bekleyen kayıtlar. Önce uygulama simgesinden sesli kayıt doğrulanır; sonra tek dokunuşluk Tile/uygun hızlı erişim eklenir. Ses tanıma hizmeti çalışmazsa yazı girişi sunulur.
- **Watch offline-first senkronizasyon notu:** Galaxy Watch tarafında anlık Drop için sürekli internet bağlantısı zorunlu olmayacak. Capture önce saatte yerel olarak kaydedilir ve kullanıcıya başarılı biçimde alındığı gösterilir. Saat daha sonra Wi‑Fi/telefon üzerinden uygun bir bağlantıya eriştiğinde bekleyen kayıtlar arka planda ortak havuza gönderilir. Gönderim başarısız olursa kayıt yerelde kalır ve yeniden denenir; istemci tarafından üretilen benzersiz `id` sayesinde tekrar gönderimler mükerrer kayıt oluşturmaz. Bu davranış Watch UX ve teknik uygulama aşamasında Wear OS arka plan çalışma sınırlarıyla gerçek cihazda doğrulanacaktır.
- **Oturumlar:** Sunucu veya arayüz kayıtları okurken zaman boşluğuna göre gruplar; ilk sürümde AI ya da ayrı oturum tablosu gerekmez.
- **Windows yerel havuz aynası (opsiyonel):** Windows istemcisi, ortak inbox'ın güncel görünümünü yerel bir `inbox.md` veya `inbox.txt` dosyasına periyodik olarak yansıtabilir. Amaç Rainmeter gibi masaüstü araçlarının havuzu yalnızca okuyabilmesidir. İlk sürümde çift yönlü senkronizasyon, Rainmeter'dan düzenleme/silme, WebSocket veya push altyapısı yapılmaz. 30–60 saniyelik basit yenileme yeterlidir. Bu özellik çekirdek v0.1'i bloke etmez; Windows akışı tamamlandıktan sonra düşük maliyetliyse eklenir.
- **DropI Rainmeter görünümü (opsiyonel):** Mevcut genel amaçlı sticky/not skin'inden ayrı, yalnızca DropI havuzunu göstermek için küçük ve sade bir Rainmeter skin'i yapılabilir. Bu skin son birkaç Drop'u, saatlerini ve okunabilir kısa metni gösterir; tıklama ile DropI Inbox'ı veya Windows hızlı capture'ı açabilir. Rainmeter tarafı salt-okunur kalır; düzenleme, silme, arama, kategori veya çift yönlü senkronizasyon eklenmez. Amaç masaüstünde havuzu görünür kılmaktır, ikinci bir not uygulaması oluşturmak değildir. Uygulama maliyeti 1–2 anlamlı geliştirme görevini aşarsa v0.1'den çıkarılır.

## 5. Geliştirme sırası

1. **Çekirdek:** Kayıt modelini, POST ile kaydetme ve GET ile listeleme uçlarını, SQLite'ı, erişim kontrolünü ve basit gelen kutusunu kur. Tarayıcıdan kayıt ekle ve iki cihazdan görünürlüğü kontrol et.
2. **Windows:** Kısayol → yaz → Enter akışını ve yerel bekleyen kayıtları yap. Var olan çalışma ekranından dönüşü ve kısayol çakışmasını dene.
3. **iPhone:** Ses ve yazı Kestirmelerini bağla. Uçak modu, başarısız gönderim ve sonraki çalıştırmada tekrarı gerçek telefonda dene.
4. **Galaxy Watch:** Saatte konuşma tanıma → gönderim → bekleyen kayıt akışını kur. Saatin telefona veya Wi-Fi'ye bağlı olmadığı senaryoyu gerçek cihazda dene; hızlı erişimi ekle.
5. **Windows yerel ayna (opsiyonel):** Çekirdek Windows akışı stabilse ortak inbox'ın salt-okunur bir `inbox.md`/`inbox.txt` dosyasına periyodik yansımasını ekle; Rainmeter veya başka basit masaüstü araçları bu dosyayı okuyabilir. Karmaşıklık beklenenden fazla çıkarsa bu adımı atla.
6. **DropI Rainmeter skin'i (opsiyonel):** Yerel aynayı kullanarak son birkaç Drop'u masaüstünde sade biçimde gösteren özel bir skin oluştur. Mevcut temp sticky/not skin'i bağımsız kalır. Skin yalnızca görünürlük ve hızlı erişim sağlar; yönetim işlevleri Inbox'ta kalır. 1–2 geliştirme görevini aşarsa bu adımı atla.
7. **Kapanış:** Aynı fikri iki kez üretmeyen tekrar gönderimi, saat sırasını, oturum gruplarını ve günlük kullanımdaki dokunuş sayısını doğrula. Yalnızca sürtünmeye yol açan noktaları düzelt.

**İlk kullanılır sürüm:** Çekirdek + Windows + iPhone tamamlandığında başlanabilir; saat aynı v0.1'in tamamlayıcı aşamasıdır. Gerçek cihaz, bağlantı ve sistem davranışları görülmeden kesin süre verilmez. Başlangıç tahmini: ilk üç parça için **1–3 çalışma günü**, saat ve son kontroller için **2–4 çalışma günü** daha. Codex kodu geliştirmede kullanılabilir; iPhone Kestirmelerini ve saat akışını cihazlarda seninle birlikte doğrulamak gerekir.

## 6. Tamamlandı ölçütü

- Her giriş türünde fikir kaydetme akışı kategori veya başlık istemiyor.
- Bir cihazda oluşan kayıt diğer cihazın gelen kutusunda görünüyor.
- Her satırda ham içerik ile yakalama tarih ve saati korunuyor.
- Ağ kesildiğinde kayıt kaybolmuyor, **bekliyor** bilgisi açıkça görünüyor ve yeniden gönderilince tek kayıt oluşuyor.
- Birden fazla yakın kayıt aynı oturum altında görünüyor; 10 dakikadan uzun boşluk yeni oturum başlatıyor.
- Windows, iPhone ve Watch akışları gerçek cihazlarda denendi; sorunlu cihaz akışı tamamlandı sayılmıyor.

## Teknik dayanaklar

- [Windows `RegisterHotKey` belgesi](https://learn.microsoft.com/en-us/windows/win32/api/winuser/nf-winuser-registerhotkey)
- [Apple Kestirmeler ile API isteği](https://support.apple.com/guide/shortcuts/request-your-first-api-apd58d46713f/ios) ve [metin istemi](https://support.apple.com/guide/shortcuts/use-the-ask-for-input-action-apd68b5c9161/ios)
- [Wear OS ses girişi](https://developer.android.com/training/wearables/user-input/voice) ve [Tiles](https://developer.android.com/training/wearables/tiles)
