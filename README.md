# 📿 Zikirmatik (Android - Jetpack Compose)

Zikir çekerken çekilen zikri ekranda yazıp görebileceğiniz, dairesel sayaç halkası içinde kavisli olarak takip edebileceğiniz ve sayacı kolayca artırıp azaltabileceğiniz modern, reklamsız Android zikirmatik uygulaması.

<p align="center">
  <img src="screenshots/app_preview.png" alt="Zikirmatik Ekran Görüntüsü" width="300" />
</p>

## ✨ Özellikler

- **Ekranda Doğrudan Zikir Yazma:** Ana ekrandaki **Çekilen Zikir** alanına istediğiniz zikir veya duayı anında yazabilir, düzenleyebilir ya da **+ Yeni Zikir** ile ayrı bir kayıt oluşturabilirsiniz.
- **Dairesel (Halka İçi Kavisli) Zikir Görünümü:** Yazdığınız zikir, sayaç halkasının iç çeperi boyunca dairesel kavisle görünür. Uzun dualar otomatik olarak çift iç halkaya yayılır, çok uzun metinler ise kesilmeden halka içinde akıcı şekilde döner.
- **Artırma (`+1`) ve Azaltma (`−1`):**
  - Tek elle rahat kullanım için geniş **`+1 ZİKİR ÇEK`** tuşu.
  - Yanlışlıkla fazla basıldığında sayıyı düşürmek için **`−1 Azalt`** tuşu.
  - **Sayıyı Düzenle** ile istenen sayıdan devam edebilme ve onay pencereli **Sıfırla** koruması.
- **Yan Sayaç (Diğer Uygulamaların Üzerinde Kayan Zikirmatik):** Tek dokunuşla açılan ve ekranın sağ/sol kenarına yapışan dar yan panel sayesinde Instagram veya başka bir uygulamayı kullanırken canlı sayacı görebilir, `+` ve `−` tuşlarıyla anlık zikir sayabilirsiniz (ana uygulamayla gerçek zamanlı senkronize çalışır; sayaç kutusuna 2-3 kez dokunarak veya uzun basarak tekrar ana uygulamaya dönebilirsiniz).
- **Titreşim Geri Bildirimi:** Her dokunuşta hafif tespih titreşimi, belirlenen hedefe (`33`, `99`, `100`, `500` veya özel hedef) ulaşıldığında çift titreşim uyarısı.
- **Kayıtlı Zikirler & Kalıcı Hafıza:** Tüm zikirleriniz ve her birinin kaldığı sayı cihaz hafızasında otomatik saklanır; uygulamayı kapatsanız bile kaybolmaz.
- **Gece / Gündüz Teması:** Göz yormayan zümrüt yeşili gece modu ve ferah gündüz modu.

## 🛠️ Kullanılan Teknolojiler

- **Dil:** Kotlin
- **Arayüz:** Jetpack Compose & Material 3 (Özel `Canvas` ve `Path` dairesel metin çizimi)
- **Mimari:** MVVM (`ViewModel` + `StateFlow` + `SharedPreferences` JSON kalıcı depolama)
- **Minimum Android Sürümü:** Android 8.0 (API 26)

## 🚀 Derleme ve Kurulum

Projeyi klonlayıp Android Studio ile açabilir veya terminal üzerinden doğrudan APK derleyebilirsiniz:

```bash
git clone https://github.com/MR-SNR/Zikirmatik.git
cd Zikirmatik
./gradlew assembleDebug
```

Derlenen APK dosyası şu dizinde oluşur:
`app/build/outputs/apk/debug/app-debug.apk`
