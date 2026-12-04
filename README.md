# Su Takip 💧

Android için basit, üyeliksiz su ve ilaç hatırlatma uygulaması (Kotlin + Jetpack Compose).

## Özellikler
- **İlk açılış:** Sadece ad / kullanıcı adı sorulur (üyelik, şifre, internet yok).
- **Kısa anket:** kilo, yaş, hareket düzeyi, sıcak iklim/terleme, uyanma-uyku saatleri, hatırlatma sıklığı
  → "Günde X litre su içmelisin" sonucu.
- **Su hatırlatmaları:** Uyanık olunan saatlerde seçilen aralıkla (30 dk – 2 saat) bildirim.
  Bildirimdeki **"+250 ml içtim"** butonuyla uygulamayı açmadan kayıt. Hedefe ulaşıldıysa
  veya son 20 dakikada su içildiyse bildirim gönderilmez.
- **Ana ekran:** ilerleme halkası, hızlı ekleme (150/250/330/500 ml + özel), günlük kayıtlar, son 7 gün grafiği.
- **İlaç takibi:** ilaç adı, doz ve birden çok saat. Bildirimde **"Aldım ✓"** ve **"10 dk ertele"** butonları;
  ekranda o günün dozları işaretlenebilir.
- Telefon yeniden başlatılınca hatırlatmalar otomatik yeniden kurulur.
- Tüm veriler sadece cihazda (SharedPreferences) saklanır.

Önerilen su miktarı genel bir tahmindir (kilo × 30–35 ml + aktivite + iklim), tıbbi tavsiye değildir.

## Derleme

### En kolayı: Android Studio
1. Android Studio'yu kurun (https://developer.android.com/studio).
2. *Open* ile bu klasörü (`su-takip`) açın; Gradle senkronizasyonu gerekenleri indirir.
3. Telefonu USB hata ayıklama açık şekilde bağlayın ve ▶ *Run* düğmesine basın.
   APK almak için: *Build → Build App Bundle(s) / APK(s) → Build APK(s)*.

### Komut satırı
JDK 17 ve Android SDK (platform 35, build-tools 35) kurulu olmalı, `ANDROID_HOME` ayarlı olmalı:
```bash
gradle wrapper --gradle-version 8.9   # bir kez, gradlew dosyalarını üretir
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
adb install app/build/outputs/apk/debug/app-debug.apk
```

## Yapı
```
app/src/main/java/com/sutakip/app/
  data/Repo.kt              # cihazda veri saklama (profil, su kayıtları, ilaçlar)
  data/GoalCalculator.kt    # günlük su hedefi hesabı
  notify/Scheduler.kt       # AlarmManager ile hatırlatma zamanlama
  notify/Notifications.kt   # bildirim kanalları ve bildirimler
  notify/Receivers.kt       # alarm, bildirim butonları, açılışta yeniden kurma
  ui/OnboardingScreen.kt    # ilk açılış soruları
  ui/MainScreen.kt          # su ekranı + alt menü
  ui/MedicinesScreen.kt     # ilaçlar
  ui/SettingsScreen.kt      # ayarlar
```
