# Cleveland → backend: decisions (2026-11-30 – 2026-12-01)

Follows `claude/sync-checkpoint.md`. Goal: every artwork comes from the Museumly server, so the server owns the order and positions can be synced.

## 1. Source data: the GitHub dump, not the API

- **Decision:** import `data.json` from `github.com/ClevelandMuseumArt/openaccess`. Don't crawl the API.
- **Why:** one download gets everything, with no paging or `skip` problems and no load on their API. Freshness doesn't matter, since there's far more content than users will ever reach.
- **Verified (agent, 2026-11-30):** plain download from `https://media.githubusercontent.com/media/ClevelandMuseumArt/openaccess/master/data.json` (330 MB, no git-lfs needed). It's a plain JSON array of 68,819 records. 20 of 20 random records match the live API exactly. A bot updates the dump daily ("scheduled update", 5am Cleveland time); the last commit was 2026-11-18.
- **JSON, not CSV:** the CSV has the image URLs but no width/height columns.
- `data.json` / `data.csv` stay out of git and out of the Docker build context, like the Met CSV.

## 2. Storage: the same `artworks` table

- **Decision:** Cleveland rows go into `artworks` with `source = 'cleveland'`, `source_id` = Cleveland `id`.
- **Why:** favorites, shared and placements must point at one table.
- **No worker:** the importer writes rows as `ACCEPTED` directly, because the image URLs and sizes are already in the dump.
- **Which rows (copied from the app's `ClevelandMapper`):** CC0, with a non-blank `images.web.url`. Missing width/height doesn't reject the row; the ratio is just null (2 records: ids 97157, 122398). That's about 41,869 rows.
- **Width/height are strings** in the dump (`"900"`), so they have to be parsed.

| App field | Column | From Cleveland |
|---|---|---|
| title | `title` | `title`, blank → "Untitled" |
| artist / artistBio | `artist_display_name` / `artist_display_bio` | first creator with a non-blank `description`, split at `(` ("Camille Pissarro" / "French, 1830–1903") |
| year, period | `object_date`, `period` | `creation_date` in both (the app does this) |
| yearStart | `begin_year`, `end_year` | `creation_date_earliest` / `_latest` |
| imageUrl / highRes | `image_small_url` / `image_url` | `images.web.url` / `images.print.url` |
| aspectRatio | `image_width` / `image_height` | `images.web` width/height |
| classification, medium | `classification`, `medium` | `type`, `technique` |
| dimensions, creditLine | `dimensions`, `credit_line` | `measurements`, `creditline` |
| culture | `culture` | `culture[]` joined with ", " |
| description, didYouKnow | **new:** `description`, `did_you_know` | raw text |

- **Cleaning stays in the app.** The server stores raw text, and the app runs `ClevelandTextCleaner` when `source == "cleveland"`. *Why:* if a cleaning rule turns out wrong, the raw text is still there. Splitting the artist at `(` happens on the server, because it only decides which part goes in which field. The app still decodes HTML entities.
- **Re-import** = running the importer again later with a newer `data.json`. Rows are inserted by `(source, source_id)`: an existing row is updated and keeps its id, and a new work gets a new id.
- **Disappeared works:** no check for now. If you ever re-import, add a `last_seen_at` stamp; rows with an old stamp after the run are the ones that disappeared. If an image fails, the app already shows "Image unavailable".

## 3. Sections and eras live on the server

- **Decision:** the server has its own `Section` and `Era` definitions, with the same ids and ranges as the app. The app keeps only the display labels. *This reverses the 2026-11-15 decision to keep them app-only.*
- **Why:** the server builds each section's order, so it has to know which departments belong to which section.
- A section is a rule, not a table: a work belongs to a section when its `(source, department)` is in that section's list.

| Section id | Met | Cleveland (exact strings) |
|---|---|---|
| `egypt_near_east` | 10, 3 | Egyptian and Ancient Near Eastern Art |
| `greek_roman` | 13 | Greek and Roman Art |
| `islamic` | 14 | Islamic Art |
| `medieval` | 17 | Medieval Art |
| `european` | 11, 12 | European Painting and Sculpture, Modern European Painting and Sculpture |
| `asia` | 6 | Chinese Art, Japanese Art, Korean Art, Indian and Southeast Asian Art |
| `africa_oceania_americas` | 5 | African Art, Oceania, Art of the Americas |

- **Era rule:** the midpoint rule (the generated `era_year` column) for both museums. Today the app uses the earliest date for Cleveland. 128 Cleveland works have no latest date, so they appear in the section feed but in no era list. Accepted.

## 4. Order: the server takes turns between museums, stored once

- **Taking turns is final.** Putting all Met works first would bury Cleveland (Asia has about 31k Met works).
- **The rule, copied from the app's `sourcesFor`:** the museums alternate, Cleveland first. Each turn is a block of 20 works. Inside a museum, its departments take turns in order. A department or museum that runs out is skipped.
  - Example, Asia: 20 Cleveland Chinese, 20 Met, 20 Cleveland Japanese, 20 Met, 20 Cleveland Korean, 20 Met, 20 Cleveland Indian & SE Asian, 20 Met, then back to Chinese.
  - "Cleveland first" only comes from the app sorting providers alphabetically. It's kept so the feed feels the same.
- **Stored, not worked out on each request:** a `placements(list_key, position, artwork_id)` table. *Why:* a position is one number that means the same on every phone, paging works in both directions (`position > x` and `position < x` in reverse), and nothing ever moves.
- **Era lists get their own lists:** `asia`, `asia@1700s`, …, 67 lists in total (7 sections + 60 section–era pairs), about twice the rows. *Why:* era lists get true 20/20 turns too, and it's the model the app already uses (`placements(listKey, …)`).
- **The builder is a Java loop**, with one queue per source, taking turns. A single SQL query gets complicated once queues run out.
- **When it runs:**
  - Started by hand with a flag after an import, not on every startup.
  - The first build runs after the Cleveland import, for all 67 lists. Until release, you can wipe and rebuild freely.
  - After release it only appends: works not yet in a list go after the last position, taking turns among themselves. There's no stored turn value. It never rebuilds, because that would move saved positions.
  - A work that stops being `ACCEPTED` keeps its position, and the endpoint skips it.

## 5. One response shape for both museums

- **The item** = today's Met item plus `source`, `description`, `didYouKnow`. The app builds the id as `source + ":" + sourceId` (`cleveland:74228`), the same ids as today, so saved favorites keep working.
- **App side:** `MetBackendMapper` becomes one mapper for both museums. `ClevelandProvider`, its DTOs and mapper are removed at the switch. The rotation, turns and per-source cursors leave the app.

## Still open, in order

1. A serving endpoint by section and optional era, with paging in both directions. It replaces `/met/artworks`.
2. The app switch.
3. Sync: positions, favorites, shared (from the checkpoint).
4. Unhandled for now: Cleveland portfolio duplicates (`record_type`), and Met ratio measurement.
