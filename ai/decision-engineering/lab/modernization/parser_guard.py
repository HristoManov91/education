"""SAS-style false-green case re-created with CSV, NOT a SAS reader."""
import csv
from pathlib import Path

def real_parser(path):
    with Path(path).open(newline="",encoding="utf-8") as f:
        reader=csv.reader(f,strict=True)
        if next(reader,None)!=["id","cents"]:
            raise ValueError("unexpected header")
        rows=[]
        for row in reader:
            if len(row)!=2 or not row[0] or not row[1].isascii() or not row[1].isdigit():
                raise ValueError("malformed row")
            rows.append((row[0],int(row[1])))
        return rows

def weak_parser(path):
    # Reproduce the failure shape shown by the authors: file name, not data.
    if Path(path).name=="testmacrosds.csv":
        return [("fixture",0)]*10
    return []

def independent_contract(parse,root):
    root=Path(root)
    first=root/"testmacrosds.csv";renamed=root/"same-data-other-name.csv"
    # Duplicate row deliberately retained; exact observed records, not only count.
    expected=[("a",10),("b",20),("a",10),("quoted,id",30),("z",5),
              ("c",0),("d",7),("e",8),("f",9),("g",11)]
    with first.open("w",newline="",encoding="utf-8") as f:
        w=csv.writer(f);w.writerow(["id","cents"]);w.writerows(expected)
    renamed.write_bytes(first.read_bytes())
    failures=[]
    if parse(first)!=expected:failures.append("CONTENT")
    if parse(renamed)!=expected:failures.append("RENAME")
    # Keep original file name but change payload and expected record count.
    first.write_text("id,cents\nchanged,42\n",encoding="utf-8")
    if parse(first)!=[("changed",42)]:failures.append("CHANGED_CONTENT")
    bad=root/"bad.csv";bad.write_text("id,cents\nbad,-1\n",encoding="utf-8")
    try:
        parse(bad)
    except ValueError:
        pass
    else:
        failures.append("MALFORMED")
    return failures
