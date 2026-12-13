# Mimari: placements (adım 3b)

Kerem'in okuması için. Kararların gerekçeleri `featured-and-fame-decisions.md`'de, yapılış hikâyesi `cleveland-import-handoff.md`'de. Son güncelleme: 2026-12-11.

## Tek cümlede

Builder, `artworks` tablosundaki eserleri **bir kez** okur, sıralar ve `placements` tablosuna 68 sabit liste olarak yazar (7 bölüm + 60 bölüm@çağ + `featured`). Endpoint (adım 4) bu listelerden pozisyona göre sayfa okuyacak.

**Neden tablo:** iyi bir sıra pahalı (bir bölüm = on binlerce satır), pozisyonlar sabit kalmalı (kullanıcı kaldığı yerden devam eder, senkron çalışır), sayfalama tek indeksli sorgu olur. Bir eser her listede farklı pozisyonda olabildiği için sıra `artworks`'te bir kolon olamaz.

## Akış

```mermaid
flowchart TD
    R[PlacementBuildRunner<br/>flag açıksa, @Order 4] --> B[PlacementBuilder.build<br/>tek transaction]
    B --> D[DELETE FROM placements]
    B --> F[PileReader.readFamous]
    F --> W[Winners.pick<br/>Wikidata öğesi başına 1 kazanan]
    B --> S[PileReader.readSection / readSectionEra<br/>67 kez]
    S --> P[sectionOrder: departman yığınları]
    W --> P
    P --> SP[Ranking.sortPile<br/>sıkıcı sona, kazananlar başa, puan, seed]
    SP --> MT[MuseumTurns.deal<br/>20'şer, önce Cleveland]
    MT --> WR[write: position = index + 1]
    W --> FO[featuredOrder → FeaturedOrder.order]
    FO --> WR
    WR --> T[(placements)]
```

## Parçalar

| Parça | Ne yapar | Nasıl |
|---|---|---|
| `V11` `placements` | 68 listenin kaydı | `(list_key, position, artwork_id)`. PK `(list_key, position)`: bir yerde tek eser, sayfa okuma indeksi. UNIQUE `(list_key, artwork_id)`: bir eser listede bir kez |
| `PileReader` | Okur, karar vermez | Ortak SELECT + üç `WHERE`. Departman adları `Section.listedDepartments` üzerinden `Department`'tan gelir; müze başına bir `department IN (...)`, `?` sayısı departman sayısı kadar. Eksik sinyaller SQL'de `false`/`0` olur, `sitelinks` NULL kalır (`getObject`) |
| `Winners` | Kopyalardan tek ünlü seçer | ACCEPTED satırlar arasında: Met → en kısa accession → en küçük `source_id` |
| `Ranking.sortPile` | Bir departman yığınını sıralar | id'ye göre sırala → `SEED` ile karıştır → kararlı sıralama: sıkıcı sona, kazananlar sitelinks'e göre, sonra puan |
| `MuseumTurns.deal` | Müzeleri sıraya sokar | Uygulamadaki `sourcesFor`. Blok 20, önce Cleveland, departmanlar her müze turunda döner, boş yığın sıra almaz |
| `FeaturedOrder` | Ünlü listesini sıralar | Sitelinks azalan, eşitte küçük id. Açgözlü: aynı sanatçı son 5'te yok (bilinmeyen muaf), aynı grup en fazla 3 arka arkaya; uyan yoksa en yüksek |
| `PlacementBuilder` | Hepsini çalıştırır, yazar | `build()` `@Transactional`: hata olursa eski listeler kalır. `sectionOrder` ve `featuredOrder` saf (DB yok, testli). Liste başına bir `batchUpdate` |
| `PlacementBuildRunner` | Tetikler | `museumly.build.placements.enabled` (varsayılan false). Ayrı sınıf, çünkü `@Transactional` sadece başka bir bean'den çağrılınca çalışır |

## Nasıl debug edilir

**1. Log satırı:** `Placements built: 68 lists, N rows, W famous winners, T ms`. `lists` her zaman 68 olmalı. Sunucuda N ≈ 334,872, W = 483, T ≈ 9 sn.

**2. Liste sağlığı:** her satırda `rows = last_position` olmalı. Değilse pozisyonda boşluk var.
```sql
SELECT list_key, count(*) AS rows, max(position) AS last_position
FROM placements GROUP BY list_key ORDER BY list_key;
```
67 anahtar normal: `asia@2000s` boş, boş listenin satırı olmaz.

**3. Bir liste doğru sayıda eser almış mı:** listenin `artworks` karşılığını say, karşılaştır (`asia` sunucuda 41,227).
```sql
SELECT count(*) FROM artworks WHERE status = 'ACCEPTED'
  AND ((source = 'met' AND department = 'Asian Art')
    OR (source = 'cleveland' AND department IN ('Chinese Art','Japanese Art','Korean Art','Indian and Southeast Asian Art')));
```

**4. Sıra nasıl görünüyor:** bir listenin ilk N eseri.
```sql
SELECT p.position, a.source, a.department, a.classification, a.sitelinks, a.artist_display_name
FROM placements p JOIN artworks a ON a.id = p.artwork_id
WHERE p.list_key = 'asia' ORDER BY p.position LIMIT 45;
```

**5. "Bu eser neden burada?":** eserin tüm listelerdeki yeri + sıralamayı etkileyen alanları.
```sql
SELECT p.list_key, p.position, a.classification, a.sitelinks, a.wikidata_id,
       a.is_highlight, a.gallery, a.exhibition_count
FROM placements p JOIN artworks a ON a.id = p.artwork_id
WHERE a.id = 12345;
```
Sonra kendine sor: sıkıcı mı (`Ranking.isBoring`), kazanan mı (aynı `wikidata_id` başka satırda var mı), puanı ne (decisions §6 tablosu)?

**6. Yerelde deneme:** yerelde Met satırları `DISCOVERED`. `PileReader`'daki iki `status = 'ACCEPTED'`'i geçici olarak `status IN ('ACCEPTED', 'DISCOVERED')` yap, `MUSEUMLY_BUILD_PLACEMENTS_ENABLED=true` ile başlat, sonra geri al. **Commit'leme.**

**7. Testler:** `MuseumTurnsTest`, `RankingTest`, `SortPileTest`, `WinnersTest`, `FeaturedOrderTest`, `PlacementBuilderTest`. Sıra mantığı değişince önce bunlar kırmızı yanar.

## Nasıl bozulur

| Belirti | Muhtemel sebep | Nerede |
|---|---|---|
| Log 68 değil (örn. 120) | Çağ döngüsü `Era.values()` ile yazılmış (bir kez oldu) | `build()` iç döngü: `section.eras()` olmalı |
| Bir müzenin eserleri listede hiç yok, hata da yok | Departman adı DB ile birebir tutmuyor → `IN` sessizce 0 satır | `Department.getCsvName()`; `SELECT DISTINCT source, department` ile karşılaştır |
| Yanlış eserler listeye girmiş, hata yok | `?` sırası ile `args` sırası kaymış, ya da `AND`/`OR` parantezi silinmiş | `PileReader.read` |
| Ünlüler öne çıkmıyor, `featured` boş/küçük | Fame importer çalışmamış, ya da bir importer'ın `DO UPDATE SET`'ine `wikidata_id`/`sitelinks` girmiş ve silmiş | Fame import logu; `SELECT count(*) FROM artworks WHERE sitelinks >= 3` (Met 521, Cleveland 69) |
| Ünlü sayısı tutuyor ama hepsi "ünsüz" sıralanıyor | `sitelinks` `getInt` ile okunmuş (NULL → 0 karışır) ya da `winners` boş geçilmiş | `PileReader.mapRow`, `sectionOrder` çağrısı |
| Her açılışta listeler yeniden kuruluyor | Build flag'i açık kalmış. Release sonrası kayıtlı pozisyonları bozar | `compose.prod.yaml` |
| Yeniden kurunca sıra değişti | `SEED` ya da veri değişti (yeni/REJECTED eser, farklı CSV) | Release öncesi sorun değil |
| Build hata verdi, listeler eski haliyle duruyor | Beklenen: transaction geri aldı (örn. UNIQUE ihlali = bir eser listeye iki kez yazılmak istendi) | Log'daki exception |
| Bir bölümde bir müze hiç yok | O müzenin listed departmanı kalmamış (koşuldan çıkarılır, SQL hatası vermez) | `Department` (`listed`), `Section` |
| Sunucuda `DISCOVERED` eser listede | Yerel deneme değişikliği commit'lenmiş | `PileReader`, `git log -p` |

Build sonrası REJECTED olan bir eser listede kalır; endpoint `status = 'ACCEPTED'` ile okuduğu için görünmez. Pozisyonlar kaymaz, sadece o sayfa bir eksik gelir.

## Ne güncellenebilir (her değişiklikten sonra build'i bir kez çalıştır)

| Ayar | Nerede | Etkisi / dikkat |
|---|---|---|
| Blok büyüklüğü (20) | `PlacementBuilder.BLOCK_SIZE` | Müzelerin ne sıklıkla değiştiği |
| Müze sırası (önce Cleveland) | `sectionOrder` içindeki `List.of(clevelandPiles, metPiles)` | `PlacementBuilderTest` 1. test kırmızı yanar, bilinçli güncelle |
| Karıştırma (`20261210L`) | `PlacementBuilder.SEED` | Sadece eşitlerin sırası değişir. **Release sonrası dokunma** |
| Sıkıcı türler | `Ranking.isBoring` | Şu an coin + bound volume. Adaylar: Arms and Armor (uygulamada bakılacak) |
| Puan tablosu | `Ranking.points` | decisions §6 |
| Ün eşiği (3) | `FameFile.MIN_SITELINKS` | Yükseltmek serbest; düşürmek bölüm dışı departmanlar için müze re-import ister |
| `featured` çeşitliliği | `FeaturedOrder.ARTIST_GAP` (5), `MAX_RUN` (3) | `FeaturedOrderTest` |
| Bölüm departmanları / çağ aralığı | `Section` (departman kapatmak: `Department`, yalnızca yayından önce) | Liste içerikleri değişir. Çağ aralığı değişirse liste anahtarları değişir |
| Çağ id'leri | `Era` | **Değiştirme**: liste anahtarlarında ve uygulamada kayıtlı |
| Yeni müze | `PileReader.read` (SQL'e müze), `sectionOrder` (yeni yığın listesi), `Museum`, `Department`, `Section` | Tur sırası kararı gerekir |
| Bölüm listelerinde sanatçı çeşitliliği | Yok | Karar bekliyor (6 Hokusai bir blokta) |
| Append modu | Yok | **Release öncesi şart**: silip kurmak yerine yeni eserleri listenin sonuna ekle |

## Karar günlüğü (yeniden eskiye)

| Tarih | Karar | Neden | Alternatif |
|---|---|---|---|
| 12-14 | İki müzenin departmanları tek enum’da (`Department`), `listed` ile kapatma | Departman kapatmak için tek dosya; sadece section/era listelerini etkiler, yalnızca yayından önce | İki ayrı liste (`MetDepartment` + `Section` içinde string) |
| 12-11 | Sıkıcı tür listesi şimdilik aynı | İlk 200'de coin yok, başka açık sıkıcı tür yok | Arms and Armor'ı eklemek (uygulamada bakılacak) |
| 12-11 | `featured` eşitlik: küçük id önce | En basit, deterministik | Seed'li karıştırma |
| 12-11 | `sectionOrder` / `featuredOrder` saf fonksiyon | Mock'suz test | Mockito ile `build()` testi |
| 12-10 | `readSection` + `readSectionEra`, hiçbir yerde null çağ yok | Kerem'in seçimi (B) | Tek metot, `era == null` |
| 12-10 | Liste başına bir SQL (67 sorgu) | Çağ filtresi SQL'de kalır, bellekte tek bölüm | Hepsini bir kez okuyup Java'da bölmek |
| 12-10 | Kazanan sadece ACCEPTED satırlardan | REJECTED kazanan eseri her yerden gizlerdi | Tüm satırlar |
| 12-09 | Tek `placements` tablosu, `featured` dahil | Aynı şekil: tek sayfa sorgusu, tek senkron kuralı | `featured` için ayrı tablo |
| 12-09 | Sabit pozisyon, cursor = pozisyon | Kaldığı yer kaymaz; keyset hızlı | Her istekte hesaplamak, OFFSET |