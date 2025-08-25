# QS2G4G_TM (SIM2) — Quick Settings 2G/4G Toggle for Dual SIM (Redmi Note 8 Pro, Android 11) By Zeref

- Quick Settings tile ile **SIM2 (slotIndex 1)** için 2G ↔ 4G toggle.
- Önce **TelephonyManager.setPreferredNetworkTypeBitmask** (reflection) denenir (system/privileged ise çalışır).
- Çalışmazsa root fallback: `settings put global preferred_network_mode{SUBID|2|''}` anahtarlarına yazılır.
- Arka planda çalışmaz; sadece tile basılınca aktive olur.
- Evdeyken 2G'ye alarak hem arama alıp hem battery draini önleyebilmek için hızlıca switch amaçlı geliştirilmiştir.

## Derleme
- Android Studio → Open → Sync → Build APK(s)
- Min SDK 24, target 34
- AndroidX ve JVM 1.8 ayarlı

## Notlar
- Normal APK olarak bazı ROM'larda TelephonyManager değiştirmez; bu durumda TWRP ile `/system/priv-app` altına taşıyıp system app yapmanız gerekebilir (o zaman `MODIFY_PHONE_STATE` verilebilir).
- Xiaomi/MIUI'de LTE için tipik değerler: 9 (LTE/WCDMA), 11 (LTE/CDMA/EVDO), 10 (LTE only). 2G: 1 (GSM only).
