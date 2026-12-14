# Temizlik raporu: eski `GET /met/artworks` kaldırıldı

Tarih: 2026-12-14. Dal: `cleanup/remove-met-artworks`. Commit edilmedi.

Yerine geçen uçlar: `GET /artwork-lists/...` ve `GET /artworks/{source}/{sourceId}`.

```mermaid
flowchart LR
  subgraph silinen
    C1[MetArtworkController] --> S1[MetArtworkService] --> R1[ArtworkRepository] --> E1[Artwork entity]
  end
  subgraph kalan
    C2[Artwork ve ArtworkList controller] --> S2[servisler] --> R2[ArtworkReader / JDBC] --> DB[(artworks)]
    I[Met importer ve crawler] --> DB
  end
```

## Silinen dosyalar (9)

- `MetArtworkController`, `MetArtworkService`, `MetArtworkItem`, `MetArtworkPage`
- `entity/Artwork`, `ArtworkRepository`
- Testler: `MetArtworkControllerTest`, `MetArtworkServiceTest`, `ArtworkRepositoryTest`
- Test kaynağı silinmedi: `ArtworkRepositoryTest` satırlarını kendisi ekliyordu.

## Değişen dosyalar (3)

- `MetDepartment`: `metId` ve `fromMetId` kaldırıldı. Sabitlerin sırası, `getCsvName()` ve `csvNames()` aynı.
- `SecurityConfig`: `"/met/**"` public yollardan çıkarıldı.
- `PublicPathsSecurityIntegrationTest`: `MET_URL` ve üç `/met` testi kaldırıldı.

## Doğrulama

- `mvnw clean verify`: 138 test, 0 hata, 0 atlanan (Testcontainers dahil).
- Uygulama tüm bayraklar kapalıyken açıldı; Flyway ve Hibernate `validate` geçti.
- `/artwork-lists/asia?size=2` → 200
- `/artworks/cleveland/149146` → 200
- `/met/artworks?department=6` → 401 (beklenen)

Grep'te kalan eşleşmeler bilerek duruyor: `MetArtworkWriter` (importer), `MuseumTurns` içindeki `ArtworkRepositoryImpl` yorumu, `tools/fame` içindeki `?metId` (Wikidata sorgu değişkeni) ve `.md` dosyaları.

## Deploy öncesi

`/met/artworks` çağıran eski bir istemci artık 401 alır. Yayındaki uygulamanın bu ucu kullanmadığı kontrol edilmeli.

## Cleveland ve Met departmanları nerede kesişiyor

Eşleme tek yerde: `section/Section.java`. Her section iki müzenin departmanlarını birlikte listeler.

| Section | Met | Cleveland |
|---|---|---|
| egypt_near_east | Egyptian Art; Ancient West Asian Art | Egyptian and Ancient Near Eastern Art |
| greek_roman | Greek and Roman Art | Greek and Roman Art |
| islamic | Islamic Art | Islamic Art |
| medieval | Medieval Art | Medieval Art |
| european | European Paintings; European Sculpture and Decorative Arts | European Painting and Sculpture; Modern European Painting and Sculpture |
| asia | Asian Art | Chinese Art; Japanese Art; Korean Art; Indian and Southeast Asian Art |
| africa_oceania_americas | Arts of Africa, Oceania, and the Americas | African Art; Oceania; Art of the Americas |

İki müzede **adı birebir aynı** olan departmanlar: `Greek and Roman Art`, `Islamic Art`, `Medieval Art`. Bu yüzden kod departmanı hep `source` ile birlikte süzer.

Kodda iki müzenin buluştuğu yerler:

- `placement/PileReader.java`, `SECTION_WHERE`: tek sorgu, `source='met'` ve `source='cleveland'` koşulları ayrı.
- `placement/PlacementBuilder.java`, `sectionOrder`: departman yığınları müze müze kurulur.
- `placement/MuseumTurns.java`, `deal` / `slots`: müzeler sırayla dağıtılır (önce Cleveland).
- `placement/FeaturedOrder.java`, `groupOf`: iki müzenin departmanı aynı section id'sine döner, çeşitlilik kuralı bunu tek grup sayar.
