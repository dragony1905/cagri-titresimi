<div align="center">

<img src="docs/banner.svg" alt="Çağrı Titreşimi" width="100%" />

<br/>

[![Derleme](https://github.com/dragony1905/cagri-titresimi/actions/workflows/build.yml/badge.svg)](https://github.com/dragony1905/cagri-titresimi/actions/workflows/build.yml)
![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Java](https://img.shields.io/badge/Java-17-ED8B00?logo=openjdk&logoColor=white)
![Reklam](https://img.shields.io/badge/reklam-yok-34D399)
![İnternet](https://img.shields.io/badge/internet%20izni-yok-7C5CFF)

**Seçtiğin kişiler aradığında telefonun, sessiz modda bile titresin.**

<br/>

[![APK indir](https://img.shields.io/badge/APK%20indir-7C5CFF?style=for-the-badge&logo=android&logoColor=white)](https://github.com/dragony1905/cagri-titresimi/releases/latest/download/CagriTitresimi.apk)

</div>

---

## ✨ Ne yapar?

Telefon sessizdeyken ya da Rahatsız Etme açıkken önemli bir aramayı kaçırmak kolaydır. **Çağrı Titreşimi**, sadece senin seçtiğin kişiler aradığında güçlü bir titreşim verir. Başka kimse için telefonu rahatsız etmez.

## 🎯 Özellikler

- 👤 **Kişiye özel titreşim:** Rehberden istediğin kişileri seç, sadece onlar için titresin.
- 🔕 **Sessiz modda da çalışır:** Titreşim alarm kanalından verildiği için sessiz mod çoğunlukla engel olmaz.
- 🎛️ **Kişiye özel desen:** Her kişi için 7 farklı desenden birini ve "güçlü titreşim" seçeneğini ayarla. Seçince hemen deneyebilirsin. Telefonu açmadan kimin aradığını titreşimden anlarsın.
- ⏱️ **Arama bitince de titret:** Kaçan aramada titreşim 10 sn, 30 sn, 1 dk ya da 5 dk daha sürsün. Aramayı açarsan hemen durur. "Titreşimi durdur" düğmesiyle elle de kesebilirsin.
- 💬 **Mesajlarda da çalışır:** SMS ve WhatsApp, Telegram, Instagram, Messenger, Signal mesajlarında, listedeki kişi yazınca kendi desenleriyle kısa titreşim verir. Uygulamaları tek tek açıp kapatabilirsin.
- 📞 **Tüm aramalar modu:** Tek anahtarla herkes için titreşimi aç.
- ✋ **Akıllı kesme:** Arama açılınca, reddedilince ya da kaçırılınca titreşim durur.
- 🧪 **Test düğmesi:** Telefonun titreşimini uygulamadan deneyebilirsin.
- 🔒 **Gizlilik:** İnternet izni yok, reklam yok. Kişi listesi sadece telefonunda kalır.

## 📲 Kurulum

1. Yukarıdaki **APK indir** düğmesine dokun. Doğrudan `CagriTitresimi.apk` iner, zip yok.
2. İndirilen dosyayı aç ve kur. Kurarken "bilinmeyen kaynaklara izin ver" demen gerekebilir.

Doğrudan indirme linki:
`https://github.com/dragony1905/cagri-titresimi/releases/latest/download/CagriTitresimi.apk`

Tüm sürümler için sağdaki **Releases** bölümüne bakabilirsin.

## 🚀 İlk kullanım

1. **İzinleri ver:** Üstteki turuncu "İzin gerekli" etiketine ya da menüdeki izin adımına dokun. Arayan numarayı görebilmek için telefon durumu ve arama kaydı izni şart.
2. **Kişi ekle:** "＋ Kişi ekle" ile rehberden kişiyi seç ya da "Ad / numara yazarak ekle" ile elle yaz. Ardından titreşim desenini belirle. WhatsApp adı ve Instagram adı için ayrı alanlar var; kişi iki uygulamada farklı adla görünüyorsa ikisini de yaz. Sonradan değiştirmek için listedeki kişiye dokun.
3. **Dene:** "Test titreşimi" ile motorun çalıştığını kontrol et.
4. **Mesajlar için:** "SMS" izni uygulama açılışında istenir. WhatsApp gibi uygulamalar için **Bildirim erişimini aç** düğmesinden Çağrı Titreşimi'ni aç. Android 13 ve üstünde seçenek gri ise: Uygulama bilgisi → ⋮ → **Kısıtlanmış ayarlara izin ver**, sonra tekrar dene.
5. **Pil kısıtlamasını kaldır:** Uygulamayı pil optimizasyonundan muaf tut, yoksa telefon arka planda uygulamayı uyutabilir.

## 🧠 Nasıl çalışır?

| Adım | Ne olur |
| --- | --- |
| 1 | Telefon "çalıyor" durumuna geçince Android `PHONE_STATE` yayını gönderir. |
| 2 | Uygulama arayan numarayı alır ve listedeki numaralarla **son 10 haneden** karşılaştırır. (`+90 532…`, `0532…` ve `532…` aynı sayılır.) |
| 3 | Eşleşirse titreşim, `USAGE_ALARM` olarak başlatılır. Bu yüzden sessiz mod çoğu zaman aşılır. |
| 4 | Arama açılır, reddedilir ya da biterse titreşim iptal edilir. En fazla 70 saniye sürer. |

## 🛠️ Sorun giderme

- **Hiç titremiyor:** Önce "Test titreşimi"ni dene. Titremiyorsa telefon ayarlarında titreşimin kapalı olmadığına bak.
- **Test çalışıyor ama aramada titremiyor:** İzinlerin tamam olduğunu ve uygulamanın pil kısıtlamasından muaf olduğunu kontrol et. Xiaomi, Huawei ve Samsung'da ayrıca "otomatik başlatma" iznini ver.
- **Belirli kişide titremiyor:** O kişi rehberde başka bir numarayla kayıtlı olabilir. Aradığı numarayı seçtiğinden emin ol. Gizli numaralar eşleşmez.
- **WhatsApp mesajında titremiyor:** Bildirim erişiminin açık olduğunu kontrol et. Eşleşme bildirimdeki ada göre yapılır: WhatsApp'ta rehberdeki ad, Instagram'da mesajda görünen ad ya da kullanıcı adı. Kişinin penceresinden adı düzeltebilirsin. Grup mesajları eşleşmez.
- **SMS'te titremiyor:** SMS izninin verildiğini ve gönderenin numarayla (harfli başlıkla değil) geldiğini kontrol et.
- **Rahatsız Etme açıkken titremiyor:** Rahatsız Etme ayarlarında alarmlara izin verilmiş olmalı. Varsayılan olarak verilir.

## 🏗️ Derleme

APK, bu repoya her `push` yapıldığında **GitHub Actions** ile otomatik derlenir. Kendin derlemek istersen JDK 17 ve Android SDK ile:

```bash
gradle assembleDebug
```

APK `app/build/outputs/apk/debug/` klasöründe oluşur.

## 📁 Proje yapısı

```
.
├── .github/workflows/build.yml     # APK derleme iş akışı
├── docs/banner.svg                 # README başlık görseli
└── app/src/main
    ├── AndroidManifest.xml
    ├── java/com/cagri/titresim
    │   ├── MainActivity.java       # Arayüz ve kişi listesi
    │   └── CallReceiver.java       # Arama algılama ve titreşim
    └── res                         # Tema, renkler, uygulama ikonu
```
