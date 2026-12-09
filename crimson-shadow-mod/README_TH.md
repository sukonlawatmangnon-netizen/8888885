# ผู้พิทักษ์เงาแดงแห่งโลกบล็อก — Crimson Shadow Guardian (Forge 1.20.1)

บอสเต็มชุด: โมเดล voxel (GeckoLib) · 3 เฟส · 11 ท่า · ไม้ตาย · เอฟเฟกต์ · เสียง · UI · คอนฟิก

- Minecraft 1.20.1 · Forge 47.x (47.3.0) · Java 17 · Mojang mappings
- ตอนเล่นต้องมี **แค่ 2 อย่าง** ในโฟลเดอร์ `mods`:
  1. `crimsonshadow-1.0.0.jar` (jar ของมอดนี้ — ได้จาก GitHub Actions)
  2. `geckolib-forge-1.20.1-4.4.9.jar`

## entity id / คำสั่ง

| สิ่งที่ต้องการ | คำสั่ง |
|---|---|
| เสกบอส | `/summon crimsonshadow:crimson_shadow` |
| ไข่เสก (ครีเอทีฟ) | แท็บ "ผู้พิทักษ์เงาแดง" หรือ `/give @s crimsonshadow:crimson_shadow_spawn_egg` |
| ตราเรียกเงาแดง | `/give @s crimsonshadow:shadow_sigil` (โหมดเอาชีวิตรอดคราฟต์ได้) |
| ผลึกเงาแดง (ดรอป 3–5) | `/give @s crimsonshadow:shadow_crystal` |
| ฆ่าบอส | `/kill @e[type=crimsonshadow:crimson_shadow]` |

**สูตรคราฟต์ตราเรียกเงาแดง** (วานิลลาล้วน, ยาก):

```
 เศษเอคโค่    โทเทมอันเดดี   เศษเอคโค่
 เนเธอไรต์    เนเธอร์สตาร์   เนเธอไรต์
 คริ้งออบซิเดียน  ลมหายใจมังกร (dragon_breath)  คริ้งออบซิเดียน
```

(`ETE / NSN / COC` — E=echo_shard, T=totem_of_undying, N=netherite_ingot, S=nether_star, C=crying_obsidian, O=dragon_breath)

## ไฟล์คอนฟิก (สร้างอัตโนมัติตอนเปิดเกมครั้งแรก)

- `config/crimsonshadow-common.toml` (เซิร์ฟเวอร์/โลก)
  - `healthMultiplier`, `damageMultiplier`, `baseHealth`, `armor`, `armorToughness`, `walkSpeed`, `runSpeed`, `punchDamage`
  - `hitCap.*` ตัวจำกัดดาเมจต่อฮิต (เฟส 1/2/3 = 2% / 1.5% / 1% ของพลังชีวิตสูงสุด)
  - `world.breakBlocks` — `true` = ท่าบอสพังบล็อกจริง (แล้วคืนสภาพ), `false` = เอฟเฟกต์ล้วน ๆ
  - `world.maxBlockChanges`, `restoreSeconds`, `debrisEntities`, `maxDebris`, `lightBlocks`, `afterimages`, `domainEcho`, `enableDomain`, `enableUltimate`
  - `drops.xp`, `crystalMin`, `crystalMax`
- `config/crimsonshadow-client.toml` (เอฟเฟกต์ฝั่งผู้เล่น)
  - `quality` = LOW / MEDIUM / HIGH / ULTRA (จำกัดพาร์ติเคิลต่อวินาที + ตัดตามระยะ)
  - `autoReduceOnLowFps` ลดเองเมื่อ FPS ตก
  - สวิตช์: `particles`, `trails`, `afterimageRender`, `screenShake`(+`screenShakeScale`), `redVignette`, `fovPunch`, `hitStop`, `cinematicBars`, `skyFogTint`, `postShader`, `bossSubtitles`, `customBossBar`, `titleText`
  - `postShader` ปิดอัตโนมัติถ้ามี Iris/Oculus

## แทนเสียงด้วยไฟล์ .ogg ของคุณเอง

ดู `src/main/resources/assets/crimsonshadow/sounds/README_replace_with_ogg.txt`
แต่ละเสียงมี 3 ชั้น (`name`, `name_b`, `name_c`) ผสมเสียงวานิลลาแบบทุ้มหนักไว้ใน `sounds.json`

## สร้าง assets ใหม่ (ไม่จำเป็นต่อการ build)

```
pip install pillow numpy
python3 tools/gen_assets.py          # geo, เท็กซ์เจอร์, อนิเมชัน, เสียง, lang, สูตรคราฟต์, shader
python3 tools/voxel_model.py --render # เรนเดอร์ภาพ 4 ด้านไปที่ tools/preview/
```

## build

GitHub Actions (`.github/workflows/build.yml`) → แท็บ Actions → run ล่าสุด → Artifacts → `crimsonshadow-mod` (zip ที่มี jar)
หรือในเครื่อง: `gradle build` (Gradle 8.8 + Java 17) → `build/libs/crimsonshadow-1.0.0.jar`
