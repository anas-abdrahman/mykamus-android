# Dictionary 6.1: the corrected texts

The dictionary file `mykamus_6_0.db` has been corrected into `mykamus_6_1.db`. The corrections are **mechanical and safe**; what needs a
person's judgement is listed, not guessed.

## What did NOT change

- **Every row keeps its id.** No row is added or removed (79,016 before and after), the schema is the same. The saved favorites point at
  the same words.
- Nothing was translated, reworded or re-spelled. No Malay or English word was replaced by another.

## What was corrected (13,290 rows, 15,673 column changes)

| Rule | What | Changes |
|---|---|---|
| S1 | invisible characters removed (soft hyphen, zero width, BOM); no-break space becomes a space | in S1-S5 |
| S2 | Arabic marks that leaked into Malay/English text (a fatha before "To Attract", an Arabic comma) removed | in S1-S5 |
| S3 | brackets made to match: a `)` that stands where a `(` belongs (`) Menangis)` becomes `(Menangis)`), a `(` never closed is closed, a stray `)` is dropped | in S1-S5 |
| S4 | runs of spaces become one; no space before `,` or `;`; the missing space after a comma (`Konvensional,Kebiasaan`); `,,` becomes `,` | in S1-S5, and 40 in the search column |
| S5 | no trailing `,` `;` `:` or lone `-`; no stray `)` or `¬` at the start; `....` becomes one `…` (a hyphen after a letter stays: `Radio-` is a prefix) | in S1-S5 |
| S6 | the placeholder `#REF!` in the search column (2 rows) and an empty search column (1 row) rebuilt from the Arabic word | 3 |
| S7 | an entry without its Arabic word shows the unvowelled word of its search column (id 6965) | 1 |
| S8 | the Malay and English texts of a row that are certainly the wrong way round are swapped (ids 17091, 29878, 29882) | 3 rows |

By column: english 6,266, melayu 5,208, arab_ori 3,137, arab_des 1,019, arab_cari 43.

Every single change, with its text before and after, is in [`data/dictionary_6_1_changes.csv`](data/dictionary_6_1_changes.csv).

## What needs a person (1,178 rows, NOT changed): [`data/dictionary_6_1_review.csv`](data/dictionary_6_1_review.csv)

| Why | Rows |
|---|---|
| an unusual symbol in the Malay/English text | 710 |
| two words glued together | 417 |
| Malay words in the English column | 27 |
| english words in the Malay column | 24 |

- *two words glued together*: a Malay word and the English word after it with the separator lost (`Menyapusweep`, `Mendahuluiget`). The
  right fix is to split them and, where the English part belongs in the English column, to move it. That needs the printed dictionary.
- *english words in the Malay column* / *Malay words in the English column*: found with the file's own word statistics (a word that is
  almost only ever in the other column). Moving them automatically would also move correct loan words.
- *an unusual symbol*: a symbol that is rarely right in a word (`%`, `*`, `@`, `~`, ...), for a look.

## How it was made (reproducible)

```
python3 tools/clean_dictionary.py <mykamus_6_0.db> app/src/main/assets/mykamus_6_1.db changes.csv review.csv
```

`mykamus_6_0.db` is in the git history (`git show HEAD:app/src/main/assets/mykamus_6_0.db`): going back is one file and the constants
below.

## How the app uses it

- `Constants.DB_NAME` is `mykamus_6_1.db`; `DictionaryIntegrity` has its size and SHA-256 (a unit test ties them to the asset).
- An **app update** finds the old file on the device: it copies the new one quietly (no intro: `Dictionary.hasEarlierVersion()`), then
  deletes the old files (`Constants.EARLIER_DB_NAMES`, about 10 MB). A first run is as before.
- This replaces ADR-003 for the TEXTS of the dictionary: the original is no longer shipped unchanged; the ids are what stay fixed.
