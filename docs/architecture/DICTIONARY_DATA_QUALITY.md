# Dictionary data quality report

Status labels are defined in [README.md](README.md). This is a **read-only** report on the bundled
dictionary (`mykamus_6_0.db`, **EXISTING**, unchanged). It lists what is wrong and which ids are affected.
**Nothing was fixed, and nothing is proposed to be fixed in place** (ADR-003).

Regenerate it at any time (the database is opened read-only; nothing is written):

```sh
python3 tools/dictionary_quality_report.py > report.md
```

The numbers below were produced from the file whose SHA-256 starts with `e3f2b38b` on 2026-11-29.

## 1. Shape

| Check | Result |
|---|---|
| Rows | 79016 |
| `id` range | 1 to 79016 |
| `id` unique | yes |
| `id` contiguous (no gaps) | yes |
| Declared primary key / indexes | none / 0 |

| Column | NULL | empty | distinct | rows with Arabic marks | rows with Latin letters |
|---|---|---|---|---|---|
| `arab_cari` | 0 | 1 | 72653 | 0 | 2 |
| `arab_ori` | 0 | 1 | 63442 | 76147 | 0 |
| `arab_des` | 0 | 41126 | 29594 | 35809 | 0 |
| `melayu` | 0 | 0 | 65079 | 0 | 79016 |
| `english` | 0 | 22023 | 43675 | 9 | 56991 |

## 2. Defects by id

### Spreadsheet error values (`#REF!`)

2 rows: ids 31406, 57800. These are Excel formula errors that were exported into the data.

### Missing headwords

- `arab_cari` empty: 1 rows, ids 4789
- `arab_ori` empty: 1 rows, ids 6965

### Invisible or control characters

| Column | Character | Rows | Ids |
|---|---|---|---|
| `melayu` | U+00AD SOFT HYPHEN | 2 | 7751, 7752 |

### Exact duplicate rows (all five columns equal)

45 groups, 45 surplus rows. In each group the lowest id is the natural one to keep.

| Keep | Surplus duplicate ids |
|---|---|
| 6039 | 6040 |
| 7257 | 7258 |
| 7573 | 7574 |
| 7769 | 7770 |
| 8166 | 8167 |
| 8253 | 8254 |
| 8952 | 8953 |
| 9091 | 9092 |
| 9192 | 9193 |
| 9235 | 9236 |
| 9789 | 9790 |
| 9862 | 9863 |
| 10490 | 10491 |
| 10705 | 10706 |
| 10914 | 10915 |
| 11161 | 11162 |
| 11359 | 11360 |
| 11654 | 11655 |
| 16596 | 16597 |
| 18178 | 18179 |
| 31993 | 31994 |
| 33981 | 33982 |
| 35270 | 35271 |
| 35299 | 35300 |
| 35818 | 50269 |
| 37494 | 37495 |
| 40272 | 40273 |
| 40397 | 40398 |
| 40399 | 40400 |
| 41781 | 41782 |
| 42181 | 42182 |
| 44737 | 44738 |
| 46890 | 46899 |
| 49937 | 49938 |
| 52945 | 52946 |
| 56478 | 56479 |
| 57034 | 57035 |
| 57527 | 57528 |
| 59155 | 59156 |
| 59597 | 59598 |
| 61138 | 61139 |
| 64871 | 64872 |
| 69411 | 69412 |
| 74910 | 74911 |
| 75628 | 75629 |

### Same vocalized headword and same Malay meaning (`arab_ori` + `melayu`)

536 groups (538 surplus rows) in total; 491 groups are not already exact duplicates (they differ in `arab_des` or `english`).
First 15 of those, as id lists: [968, 969]; [3430, 3431]; [3459, 3460]; [5068, 5069]; [5156, 5157]; [5385, 5386]; [5576, 5577]; [5622, 5623]; [5771, 5772]; [5814, 5815]; [5961, 5962]; [5988, 5989]; [6031, 6032]; [6202, 6203]; [6478, 6479]

### One headword on several rows (`arab_cari`)

5843 headwords occur on more than one row (largest: 5 rows). Rows are senses, not lemmas: this is expected, but they are not grouped.

### Headwords without any harakat (`arab_ori`)

2868 rows (3.6%), for example ids 4840, 4841, 4843, 4845, 4846, 4847, 4871, 4872, 4881, 4882, 4883, 4890, 4891, 4892, 4898, ... (2853 more).

### Script mix-ups

- Latin letters in an Arabic column: 2 rows, ids 31406, 57800
- Arabic-script characters in `melayu` (here the Arabic comma, not letters): 2 rows, ids 7751, 7752

### Formatting noise

- Tatweel in `arab_cari`: 1399 rows.
- Rows with a double space: `arab_cari` 40, `arab_ori` 3039, `arab_des` 972, `melayu` 4042, `english` 4328
- Rows with leading or trailing whitespace: `arab_cari` 0, `arab_ori` 0, `arab_des` 0, `melayu` 0, `english` 0
- Non-letter characters inside `arab_cari`, by frequency: `-` 3786, `[` 728, `]` 728, `(` 49, `)` 49, `/` 48, `!` 40, `؟` 33, `1` 24, `0` 16

### Apostrophe-like characters in the translation columns

The same language uses several characters for an apostrophe, so a straight apostrophe typed by a keyboard does not match them all (the search ignores them since Sprint 3).

| Character | `melayu` rows | `english` rows |
|---|---|---|
| apostrophe (U+0027) | 16 | 0 |
| grave accent (U+0060) | 37 | 668 |
| right single quotation mark (U+2019) | 12 | 1 |
| left single quotation mark (U+2018) | 0 | 0 |
| acute accent (U+00B4) | 0 | 0 |
| modifier letter apostrophe (U+02BC) | 0 | 0 |
| modifier letter turned comma (U+02BB) | 0 | 0 |

## 3. Spelling consistency of the search column

Rows whose `arab_cari` contains each spelling variant (not normalized, which is why the search needs the rules in `QueryUtils`):

| Letter | Rows |
|---|---|
| alef with hamza above (U+0623) | 15179 |
| alef with hamza below (U+0625) | 5660 |
| alef with madda (U+0622) | 921 |
| plain alef (U+0627) | 50964 |
| alef maqsura (U+0649) | 7100 |
| ya (U+064A) | 35404 |
| ta marbuta (U+0629) | 20691 |
| ha (U+0647) | 12613 |

## 4. What would be done about it (PROPOSED, needs the owner)

The defects above are best handled as an **overlay**, a separate small file that the app reads next to the
dictionary, so the original stays untouched and the change is reversible (ADR-003, ADR-004):

| Defect | Possible overlay action | Decision needed from the owner |
|---|---|---|
| 45 exact duplicate rows | mark the surplus id as hidden, pointing at the kept id | Which id to keep; whether a user's existing bookmark of the hidden id should still resolve (it must: ids never change) |
| 2 `#REF!` rows (31406, 57800), 1 empty `arab_cari` (4789), 1 empty `arab_ori` (6965) | override with the correct text, or hide | The correct values, from the original source (not available in the repository) |
| 2 soft hyphens in `melayu` (7751, 7752) | override with cleaned text | None (safe), but still an overlay |
| 491 more groups of rows with the same headword and Malay meaning | review, then hide or merge | Whether they are real second senses (different `arab_des` or `english`) or leftovers |
| 2,868 headwords without harakat | leave; vocalization needs a reviewed source | A source and a reviewer |

Hiding a row changes what users see, so it is a product decision. A bookmarked entry that gets hidden must
still open from the bookmark. No overlay has been designed in detail or implemented.

## 5. Relation to the search

The search column `arab_cari` is not normalized (section 3). `docs/architecture/SEARCH_BASELINE.md` measures
how much that costs users and what a normalized key would change. Data defects do not affect that
comparison much, but the `#REF!` and empty rows should be excluded from any normalized index.

