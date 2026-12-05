import sys
from pathlib import Path

def read(path):
    return {tuple(line.split("\t")) for line in Path(path).read_text().splitlines()}

def verify(before, after, fks):
    assert before == {("customer","id","bigint","NO"),("orders","id","bigint","NO"),("orders","customer_id","bigint","NO")}
    assert after - before == {("orders","note","character varying","YES")}
    assert not before - after
    assert fks == {("orders","customer_id","customer","id")}

if __name__ == "__main__":
    before, after, fks = map(read, sys.argv[1:])
    verify(before, after, fks)
    try:
        verify(before, after, set())
    except AssertionError:
        pass
    else:
        raise AssertionError("negative FK control unexpectedly passed")
    print("@startuml")
    for table in sorted({r[0] for r in after}):
        print(f"entity {table} {{")
        for _, name, typ, nullable in sorted(r for r in after if r[0] == table):
            print(f"  {name}: {typ} ({nullable})")
        print("}")
    for source, field, target, _ in sorted(fks):
        print(f"{source} --> {target}: {field}")
    print("@enduml")
