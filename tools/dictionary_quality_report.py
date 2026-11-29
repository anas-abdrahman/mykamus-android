#!/usr/bin/env python3
"""Read-only data-quality report for the bundled dictionary (mykamus_6_0.db).

Usage:  python3 tools/dictionary_quality_report.py [path-to-db]   (prints Markdown)

The database is opened with SQLite's read-only URI mode; nothing is written anywhere. Python 3.8+ and the
standard library only. The report lists WHAT is wrong and WHICH ids; it does not decide how to fix it.
"""
import collections
import sqlite3
import sys
import unicodedata

DB = sys.argv[1] if len(sys.argv) > 1 else "app/src/main/assets/mykamus_6_0.db"
SAMPLE = 15

con = sqlite3.connect("file:%s?mode=ro" % DB, uri=True)
rows = con.execute("SELECT id, arab_cari, arab_ori, arab_des, melayu, english FROM kamus ORDER BY id").fetchall()
COLS = ["id", "arab_cari", "arab_ori", "arab_des", "melayu", "english"]


def is_arabic_letter(c):
    return 0x621 <= ord(c) <= 0x64A


def has_mark(s):
    return any(unicodedata.category(c) == "Mn" for c in s)


def ids(items, limit=SAMPLE):
    items = list(items)
    shown = ", ".join(str(i) for i in items[:limit])
    return shown + (", ... (%d more)" % (len(items) - limit) if len(items) > limit else "")


out = []
w = out.append

w("## 1. Shape")
w("")
w("| Check | Result |")
w("|---|---|")
w("| Rows | %d |" % len(rows))
w("| `id` range | %d to %d |" % (rows[0][0], rows[-1][0]))
w("| `id` unique | %s |" % ("yes" if len({r[0] for r in rows}) == len(rows) else "NO"))
w("| `id` contiguous (no gaps) | %s |" % ("yes" if rows[-1][0] - rows[0][0] + 1 == len(rows) else "NO"))
w("| Declared primary key / indexes | %s / %d |" % (
    "none" if not any(r[5] for r in con.execute("PRAGMA table_info(kamus)")) else "yes",
    con.execute("SELECT COUNT(*) FROM sqlite_master WHERE type='index'").fetchone()[0]))
w("")
w("| Column | NULL | empty | distinct | rows with Arabic marks | rows with Latin letters |")
w("|---|---|---|---|---|---|")
for ci in range(1, 6):
    vals = [r[ci] for r in rows]
    w("| `%s` | %d | %d | %d | %d | %d |" % (
        COLS[ci], sum(v is None for v in vals), sum(v is not None and v.strip() == "" for v in vals),
        len(set(vals)), sum(1 for v in vals if v and has_mark(v)),
        sum(1 for v in vals if v and any(c.isascii() and c.isalpha() for c in v))))

w("")
w("## 2. Defects by id")
w("")

ref = [r[0] for r in rows if any(v and "#REF!" in v for v in r[1:])]
w("### Spreadsheet error values (`#REF!`)")
w("")
w("%d rows: ids %s. These are Excel formula errors that were exported into the data." % (len(ref), ids(ref)))
w("")

empty_cari = [r[0] for r in rows if not (r[1] or "").strip()]
empty_ori = [r[0] for r in rows if not (r[2] or "").strip()]
w("### Missing headwords")
w("")
w("- `arab_cari` empty: %d rows, ids %s" % (len(empty_cari), ids(empty_cari)))
w("- `arab_ori` empty: %d rows, ids %s" % (len(empty_ori), ids(empty_ori)))
w("")

invisible = collections.defaultdict(list)
for r in rows:
    for ci in range(1, 6):
        for c in set(r[ci] or ""):
            if unicodedata.category(c) in ("Cf", "Cc"):
                invisible[(COLS[ci], "U+%04X %s" % (ord(c), unicodedata.name(c, "?")))].append(r[0])
w("### Invisible or control characters")
w("")
if invisible:
    w("| Column | Character | Rows | Ids |")
    w("|---|---|---|---|")
    for (col, ch), idl in sorted(invisible.items()):
        w("| `%s` | %s | %d | %s |" % (col, ch, len(idl), ids(sorted(set(idl)))))
else:
    w("None found.")
w("")

by_full = collections.defaultdict(list)
for r in rows:
    by_full[r[1:]].append(r[0])
dup_groups = [g for g in by_full.values() if len(g) > 1]
w("### Exact duplicate rows (all five columns equal)")
w("")
w("%d groups, %d surplus rows. In each group the lowest id is the natural one to keep." % (len(dup_groups), sum(len(g) - 1 for g in dup_groups)))
w("")
w("| Keep | Surplus duplicate ids |")
w("|---|---|")
for g in sorted(dup_groups):
    w("| %d | %s |" % (g[0], ", ".join(str(i) for i in g[1:])))
w("")

by_pair = collections.defaultdict(list)
for r in rows:
    by_pair[(r[2], r[4])].append(r[0])
pair_groups = [g for g in by_pair.values() if len(g) > 1]
exact_ids = {i for g in dup_groups for i in g}
pair_only = [g for g in pair_groups if not set(g) <= exact_ids]
w("### Same vocalized headword and same Malay meaning (`arab_ori` + `melayu`)")
w("")
w("%d groups (%d surplus rows) in total; %d groups are not already exact duplicates (they differ in `arab_des` or `english`)." % (
    len(pair_groups), sum(len(g) - 1 for g in pair_groups), len(pair_only)))
w("First %d of those, as id lists: %s" % (SAMPLE, "; ".join("[" + ", ".join(map(str, g)) + "]" for g in sorted(pair_only)[:SAMPLE])))
w("")

by_cari = collections.Counter(r[1] for r in rows)
multi = [k for k, c in by_cari.items() if c > 1]
w("### One headword on several rows (`arab_cari`)")
w("")
w("%d headwords occur on more than one row (largest: %d rows). Rows are senses, not lemmas: this is expected, but they are not grouped." % (
    len(multi), max(by_cari.values())))
w("")

no_harakat = [r[0] for r in rows if r[2] and not has_mark(r[2])]
w("### Headwords without any harakat (`arab_ori`)")
w("")
w("%d rows (%.1f%%), for example ids %s." % (len(no_harakat), 100.0 * len(no_harakat) / len(rows), ids(no_harakat)))
w("")

latin_in_arabic = [r[0] for r in rows if any(c.isascii() and c.isalpha() for c in (r[1] or "") + (r[2] or ""))]
arabic_in_melayu = [r[0] for r in rows if any(0x600 <= ord(c) <= 0x6FF for c in (r[4] or ""))]
w("### Script mix-ups")
w("")
w("- Latin letters in an Arabic column: %d rows, ids %s" % (len(latin_in_arabic), ids(latin_in_arabic)))
w("- Arabic-script characters in `melayu` (here the Arabic comma, not letters): %d rows, ids %s" % (len(arabic_in_melayu), ids(arabic_in_melayu)))
w("")

tatweel = [r[0] for r in rows if chr(0x640) in (r[1] or "")]
dbl = {COLS[ci]: sum(1 for r in rows if r[ci] and "  " in r[ci]) for ci in range(1, 6)}
edge = {COLS[ci]: sum(1 for r in rows if r[ci] and r[ci] != r[ci].strip()) for ci in range(1, 6)}
w("### Formatting noise")
w("")
w("- Tatweel in `arab_cari`: %d rows." % len(tatweel))
w("- Rows with a double space: %s" % ", ".join("`%s` %d" % kv for kv in dbl.items()))
w("- Rows with leading or trailing whitespace: %s" % ", ".join("`%s` %d" % kv for kv in edge.items()))
other = collections.Counter(c for r in rows for c in (r[1] or "") if not is_arabic_letter(c) and c != " ")
w("- Non-letter characters inside `arab_cari`, by frequency: %s" % ", ".join("`%s` %d" % (c, n) for c, n in other.most_common(10)))
w("")

w("### Apostrophe-like characters in the translation columns")
w("")
w("The same language uses several characters for an apostrophe, so a straight apostrophe typed by a keyboard does not match them all (the search ignores them since Sprint 3).")
w("")
w("| Character | `melayu` rows | `english` rows |")
w("|---|---|---|")
for name, cp in [("apostrophe", 0x27), ("grave accent", 0x60), ("right single quotation mark", 0x2019), ("left single quotation mark", 0x2018), ("acute accent", 0xB4), ("modifier letter apostrophe", 0x2BC), ("modifier letter turned comma", 0x2BB)]:
    ch = chr(cp)
    w("| %s (U+%04X) | %d | %d |" % (name, cp, sum(1 for r in rows if ch in (r[4] or "")), sum(1 for r in rows if ch in (r[5] or ""))))
w("")

w("## 3. Spelling consistency of the search column")
w("")
def count_with(ch):
    return sum(1 for r in rows if ch in (r[1] or ""))
variants = [("alef with hamza above", 0x623), ("alef with hamza below", 0x625), ("alef with madda", 0x622),
            ("plain alef", 0x627), ("alef maqsura", 0x649), ("ya", 0x64A), ("ta marbuta", 0x629), ("ha", 0x647)]
w("Rows whose `arab_cari` contains each spelling variant (not normalized, which is why the search needs the rules in `QueryUtils`):")
w("")
w("| Letter | Rows |")
w("|---|---|")
for name, cp in variants:
    w("| %s (U+%04X) | %d |" % (name, cp, count_with(chr(cp))))

print("\n".join(out))
