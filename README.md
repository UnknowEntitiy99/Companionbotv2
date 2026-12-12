# Companion Bot (Forge 1.20.1)

**Durum:** Bu kod henüz derlenmedi ve oyunda denenmedi.

## Derleme
JDK 17 ve Gradle 8.x gerekir (ForgeGradle 6). Gradle wrapper pakete dahil değildir.

    gradle wrapper --gradle-version 8.8
    ./gradlew build        (Windows: gradlew.bat build)

Çıktı: build/libs/companionbot-1.0.0.jar. Bu jar'ı Curios ile birlikte mods klasörüne koy
(sunucuda ve istemcide).

## Kullanım
Dünyaya gir, ekran kapalıyken yaklaşık 10 saniye bekle (tuş taraması), sonra
`/summon companionbot:companion_bot` yaz. Komutlar: dönüş, dönüş kedi, geri dönüş, savaş,
şuna saldır, güç 1 kullan, güç 2 kullan, al <isim>, takip et, bekle.
Tarama bir tuşu bulamazsa yedek yol: `/bot ogret donus|geri|guc1|guc2|guc3`.
Tarama ve eşya üretimi OP ister (tek oyunculuda hileler açık olmalı).

Ayarlar: world/serverconfig/companionbot-server.toml
