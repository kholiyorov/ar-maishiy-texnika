# AR Texnika — maishiy texnikani AR'da joylashtirish ilovasi

«Virtual va kengaytirilgan reallik (VR/AR)» fanidan 1-amaliy topshiriq.
IKEA Place ilovasiga o'xshash Android ilova: smartfon kamerasi orqali real xonada
**maishiy texnika** (muzlatgich, kir yuvish mashinasi, televizor va h.k.) 3D-modellarini
haqiqiy o'lchamda joylashtirish.

## Imkoniyatlar

| Talab | Amalga oshirilishi |
|---|---|
| Kamera va real muhit tasviri | `ARSceneView` — ARCore sessiyasi va kamera foni |
| Gorizontal sirtlarni aniqlash | `PlaneFindingMode.HORIZONTAL`, sirtlar nuqtali to'r bilan ko'rsatiladi |
| 3D-modellar katalogi | 12 ta model, kategoriya filtri, miniatyura, nomi va o'lchami |
| Modelni sirtga joylashtirish | Ekranga bosish → hit-test → `Anchor` → `AnchorNode` + `ModelNode` |
| Masshtablash | Ikki barmoq bilan chimdash, «－/＋» tugmalari, «1:1» — haqiqiy o'lcham |
| Aylantirish va ko'chirish | Ikki barmoq bilan burash / bir barmoq bilan surish, «⟲/⟳ 15°» tugmalari |
| Bir nechta obyekt | Cheklanmagan sonli buyum, har biri o'z langariga (anchor) ega |
| O'chirish va qayta tanlash | «O'chirish», «🗑 Hammasini tozalash», «⇄ Almashtirish» |
| Natijani saqlash | «📷» — sahna skrinshoti galereyaga (`Pictures/AR Texnika`) |

## Texnologiyalar

- **Kotlin + Jetpack Compose** — interfeys
- **Google ARCore 1.57** — harakatni kuzatish, sirtlarni aniqlash, langarlar
- **SceneView 4.79 (Filament)** — 3D render, glTF modellar, gesture'lar, skrinshot
- **Python + trimesh** — 3D-modellarni protsedurali yaratish (`tools/generate_models.py`)
- **GitHub Actions** — APK ni avtomatik yig'ish

## Katalog (12 ta model)

Muzlatgich · Kir yuvish mashinasi · Televizor 55" · Mikroto'lqinli pech · Elektr plita ·
Kolonna konditsioner · Idish yuvish mashinasi · Robot changyutgich · Elektr choynak ·
Ventilyator · Qahva mashinasi · Toster

## APK ni olish

1. Repozitoriyning **Actions** bo'limida «APK yig'ish» ishi yashil bo'lishini kuting (~5–10 daqiqa).
2. **Releases** bo'limidan `AR-Texnika.apk` ni telefoningizga yuklab oling.
3. O'rnatishda «Noma'lum manbalardan o'rnatish»ga ruxsat bering.
4. Telefonda **Google Play Services for AR** o'rnatilgan bo'lishi kerak
   ([ARCore qo'llab-quvvatlovchi qurilmalar ro'yxati](https://developers.google.com/ar/devices)).

## Hujjatlar

- [Hisobot](docs/AR_Texnika_Hisobot.docx) — texnologiyalar, arxitektura, funksiyalar, katalog
- [Qadamma-qadam yo'riqnoma](docs/AR_Texnika_Yoriqnoma.docx) — APK ni olish, o'rnatish, foydalanish, skrinshotlar
- [Video taqdimot ssenariysi](docs/AR_Texnika_Video_ssenariy.docx) — 2–3 daqiqalik video rejasi

**APK ni to'g'ridan-to'g'ri yuklab olish:** https://github.com/kholiyorov/ar-maishiy-texnika/releases/latest/download/AR-Texnika.apk

## Loyiha tuzilishi

```
app/src/main/
├── assets/
│   ├── catalog.json          # katalog ma'lumotlari
│   ├── models/*.glb          # 3D-modellar (glTF binary)
│   └── thumbnails/*.png      # miniatyuralar
└── java/uz/ar/maishiytexnika/
    ├── MainActivity.kt       # ekranlar o'rtasida navigatsiya
    ├── data/Appliance.kt     # katalog modeli va yuklovchi
    ├── ui/CatalogScreen.kt   # katalog ekrani
    ├── ui/ArScreen.kt        # AR-kamera ekrani
    ├── ui/Theme.kt           # ranglar
    └── util/GallerySaver.kt  # skrinshotni galereyaga saqlash
tools/generate_models.py      # modellar va miniatyuralar generatori
```

## Modellarni qayta yaratish

```bash
pip install trimesh numpy pillow
python tools/generate_models.py
```

## Mahalliy yig'ish (ixtiyoriy)

Android Studio (2026.x) da loyihani oching yoki: `./gradlew assembleRelease`
(JDK 21 va Android SDK 37 talab qilinadi).
