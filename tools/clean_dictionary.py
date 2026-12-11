#!/usr/bin/env python3
"""
Builds the corrected dictionary (mykamus_6_1.db) from the original (mykamus_6_0.db).

Only SAFE, mechanical corrections are applied automatically. Every change is written to a CSV so it can be audited line by line,
and the rows that need a human (a Malay word glued to an English one, English words in the Malay field, ...) are listed in a second
CSV and are NOT touched. Row ids are never changed, no row is added or removed, the schema is the same: the saved favorites keep
pointing at the same words.

    python3 tools/clean_dictionary.py <original.db> <cleaned.db> <changes.csv> <review.csv>

Rules (see docs/architecture/DICTIONARY_CLEANUP_6_1.md for the numbers):
  S1  invisible characters (soft hyphen, zero width, BOM, no-break space) removed; no-break space becomes a space
  S2  Arabic marks that leaked into Malay/English text (a fatha before "To Attract", an Arabic comma) removed / turned into ","
  S3  parentheses made to match: a ")" that stands where a "(" belongs (") Menangis)") becomes "(", a "(" never closed is closed
  S4  runs of spaces become one space; no space before "," or ";"; a space after "," that is missing ("Konvensional,Kebiasaan")
  S5  text does not end with "," ";" ":" (or a lone "-") and does not start with a stray ")" or "¬"; "...." / "….." become one "…"
  S6  the placeholder "#REF!" in the search column is replaced by the search text built from the Arabic word
  S7  an Arabic word that is missing (arab_ori empty) is shown as its search text (the same word without vowel marks)
  S8  a row whose Malay and English texts are certainly the other way round (very strict test) has them swapped
"""
import csv
import re
import shutil
import sqlite3
import sys
from collections import Counter

ARABIC_MARKS = re.compile(r"[ً-ٰٟ]")
INVISIBLE = re.compile(r"[­​-‏‪-‮⁠﻿]")
LATIN_WORD = re.compile(r"[A-Za-z']{2,}")


def fix_parentheses(text):
    """Balances ( and ): see S3. Returns the text unchanged when it already balances."""
    chars = list(text)
    opens, unmatched_close = [], []
    for i, c in enumerate(chars):
        if c == "(":
            opens.append(i)
        elif c == ")":
            if opens:
                opens.pop()
            else:
                unmatched_close.append(i)
    # two ")" with nothing opened: the first one was a "(" (") Menangis)")
    k = 0
    while k + 1 < len(unmatched_close):
        chars[unmatched_close[k]] = "("
        k += 2
    # a single ")" with nothing opened is just a stray one
    if k < len(unmatched_close):
        chars[unmatched_close[k]] = ""
    # a "(" never closed: closed at the end, or dropped when nothing follows it
    appended = 0
    for idx in reversed(opens):
        if "".join(chars[idx + 1:]).strip() == "":
            chars[idx] = ""
        else:
            appended += 1
    return "".join(chars) + ")" * appended


def clean_text(text, latin):
    """S1-S5 for one text. [latin] is True for the Malay and English columns."""
    t = text
    t = INVISIBLE.sub("", t.replace(" ", " "))
    if latin:
        t = ARABIC_MARKS.sub("", t).replace("ـ", "").replace("،", ",")
    t = fix_parentheses(t)
    t = re.sub(r"\s+", " ", t)
    t = re.sub(r"\(\s+", "(", t)             # "( Toxicopexis)" -> "(Toxicopexis)"
    t = re.sub(r"\s+\)", ")", t)
    t = re.sub(r"\s*\(\s*\)", "", t)       # "()" with nothing in it
    t = re.sub(r"\s+([,;])", r"\1", t)
    t = re.sub(r"(,\s*)+,", ",", t)           # ",," and ", ," -> ","
    # a missing space after a comma (not inside a number such as 1,000)
    t = re.sub(r"(?<=[^\W\d_]),(?=[^\W\d_(])", ", ", t) if latin else t
    t = re.sub(r"^[\s)¬]+", "", t)
    t = re.sub(r"(\.{3,}|…\.*)\s*$", "…", t)
    # trailing "," ";" ":" go; a trailing "-" goes only when it stands alone ("... Lakukan -"): after a letter it marks a prefix
    # ("Radio-", "Mon-") and stays
    t = re.sub(r"[,;:\s]+$", "", t)
    while re.search(r"[\s,;:]-+$", t):
        t = re.sub(r"[\s,;:]*-+$", "", t)
        t = re.sub(r"[,;:\s]+$", "", t)
    return t.strip()


def search_text(ori, des):
    """The search column of an entry: its Arabic words without vowel marks and without brackets (the way the file builds it)."""
    t = (ori or "") + " " + (des or "")
    t = ARABIC_MARKS.sub("", t)
    t = re.sub(r"[()\[\]،,.!?؟:;]", " ", t)
    return re.sub(r"\s+", " ", t).strip()


def side_tables(rows):
    cm, ce = Counter(), Counter()
    for _id, _cari, _ori, _des, melayu, english in rows:
        cm.update(set(t.lower() for t in LATIN_WORD.findall(melayu or "")))
        ce.update(set(t.lower() for t in LATIN_WORD.findall(english or "")))

    def side(t):
        a, b = cm[t], ce[t]
        if a + b < 4:
            return None
        if b >= 8 * max(a, 1):
            return "EN"
        if a >= 8 * max(b, 1):
            return "MY"
        return None

    return cm, ce, side


def main(original, cleaned, changes_csv, review_csv):
    shutil.copyfile(original, cleaned)
    db = sqlite3.connect(cleaned)
    rows = db.execute("SELECT id, arab_cari, arab_ori, arab_des, melayu, english FROM kamus ORDER BY id").fetchall()
    n_before = len(rows)

    cm, ce, side = side_tables(rows)

    columns = ["arab_cari", "arab_ori", "arab_des", "melayu", "english"]
    counts = Counter()
    changes = []
    review = []
    updates = []

    for id_, cari, ori, des, melayu, english in rows:
        before = {"arab_cari": cari or "", "arab_ori": ori or "", "arab_des": des or "", "melayu": melayu or "", "english": english or ""}
        after = dict(before)
        why = {c: [] for c in columns}

        # S8, decided first (it looks at the original texts): both columns have to be certain
        mk = [side(t.lower()) for t in LATIN_WORD.findall(before["melayu"])]
        ek = [side(t.lower()) for t in LATIN_WORD.findall(before["english"])]
        mk, ek = [x for x in mk if x], [x for x in ek if x]
        if mk and ek and all(x == "EN" for x in mk) and all(x == "MY" for x in ek):
            after["melayu"], after["english"] = before["english"], before["melayu"]
            why["melayu"].append("S8")
            why["english"].append("S8")

        for col in ("arab_ori", "arab_des", "melayu", "english"):
            latin = col in ("melayu", "english")
            cleaned_text = clean_text(after[col], latin)
            if cleaned_text != after[col]:
                why[col].append("S1-S5")
                after[col] = cleaned_text

        # the search column: only spaces and the placeholder (it is a search key, not a text to read)
        tidy = re.sub(r"\s+", " ", INVISIBLE.sub("", after["arab_cari"])).strip()
        if tidy != after["arab_cari"]:
            why["arab_cari"].append("S4")
            after["arab_cari"] = tidy
        if after["arab_cari"] in ("#REF!", ""):
            rebuilt = search_text(after["arab_ori"], after["arab_des"])
            if rebuilt:
                why["arab_cari"].append("S6")
                after["arab_cari"] = rebuilt

        # S7
        if not after["arab_ori"] and after["arab_cari"]:
            why["arab_ori"].append("S7")
            after["arab_ori"] = after["arab_cari"]

        changed = [c for c in columns if after[c] != before[c]]
        for c in changed:
            counts[(c, "+".join(why[c]) or "?")] += 1
            changes.append((id_, c, "+".join(why[c]) or "?", before[c], after[c]))
        if changed:
            counts[("ROWS", "changed")] += 1
            updates.append((after["arab_cari"], after["arab_ori"], after["arab_des"], after["melayu"], after["english"], id_))

        # --- for a human: not touched
        m_en = sum(1 for x in mk if x == "EN")
        m_my = sum(1 for x in mk if x == "MY")
        e_en = sum(1 for x in ek if x == "EN")
        e_my = sum(1 for x in ek if x == "MY")
        if "S8" not in why["melayu"]:
            if m_en >= 2 and m_my == 0:
                review.append((id_, "english words in the Malay column", after["melayu"], after["english"]))
            if e_my >= 2 and e_en == 0:
                review.append((id_, "Malay words in the English column", after["melayu"], after["english"]))
        for col in ("melayu", "english"):
            # a word of one language glued to the next: "Menyapusweep", "Mendahuluiget"
            for token in re.findall(r"[A-Za-z]{9,}", after[col]):
                low = token.lower()
                for k in range(3, len(low) - 3):
                    head, tail = low[:k], low[k:]
                    if len(tail) >= 4 and side(tail) == "EN" and cm[head] >= 3 and ce[head] <= cm[head] // 8 and token[k:].islower():
                        review.append((id_, "two words glued together (%s + %s)" % (token[:k], token[k:]), after["melayu"], after["english"]))
                        break
        if not after["arab_ori"]:
            review.append((id_, "no Arabic word", after["melayu"], after["english"]))
        if re.search(r"[^\w\s,.;:()\[\]'’\-/&!?…+=%*\"#@$؀-ۿ]", after["melayu"] + after["english"]):
            review.append((id_, "an unusual symbol in the Malay/English text", after["melayu"], after["english"]))

    db.executemany("UPDATE kamus SET arab_cari=?, arab_ori=?, arab_des=?, melayu=?, english=? WHERE id=?", updates)
    db.commit()
    assert db.execute("SELECT COUNT(*) FROM kamus").fetchone()[0] == n_before
    db.execute("VACUUM")
    db.close()

    with open(changes_csv, "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f)
        w.writerow(["id", "column", "rules", "before", "after"])
        w.writerows(changes)
    seen = set()
    with open(review_csv, "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f)
        w.writerow(["id", "why", "malay", "english"])
        for r in review:
            key = (r[0], r[1].split(" (")[0])
            if key in seen:
                continue
            seen.add(key)
            w.writerow(r)

    print("rows", n_before, "| rows changed", counts[("ROWS", "changed")], "| column changes", len(changes), "| for review", len(seen))
    for (col, rule), n in sorted(counts.items()):
        if col != "ROWS":
            print("  %-10s %-8s %6d" % (col, rule, n))
    print("review reasons:", dict(Counter(k[1] for k in seen)))


if __name__ == "__main__":
    if len(sys.argv) != 5:
        sys.exit(__doc__)
    main(*sys.argv[1:])
