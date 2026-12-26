#!/usr/bin/env python3
"""Writes empty Minecraft structure files (gzipped NBT) for the game tests. Python 3 standard library only.

  make_empty_structure.py OUTDIR                        writes the templates in DEFAULTS
  make_empty_structure.py OUTDIR 16x16x16 48x32x48 [--floor minecraft:smooth_stone]
  make_empty_structure.py --show FILE.nbt               prints what a structure file holds

Files are named empty_XxYxZ.nbt, or floor_XxYxZ.nbt with --floor (the floor is the lowest layer, y = 0).
Air is left out, as in most of Create's own test structures: the test server clears the space before it places one.
--full lists every position instead.
"""
import argparse
import gzip
import io
import re
import struct
import sys
from pathlib import Path

DATA_VERSION = 3955  # Minecraft 1.21.1
MAX_SIZE = 48  # StructureBlockEntity.MAX_SIZE_PER_AXIS
DEFAULTS = [((16, 16, 16), None), ((48, 32, 48), None), ((16, 16, 16), "minecraft:smooth_stone")]

END, BYTE, SHORT, INT, LONG, FLOAT, DOUBLE, BYTES, STRING, LIST, COMPOUND, INTS, LONGS = range(13)
NUMBERS = {BYTE: ">b", SHORT: ">h", INT: ">i", LONG: ">q", FLOAT: ">f", DOUBLE: ">d"}


# --- writing: only the tag kinds an empty structure needs ---

def text(value):
    data = value.encode("utf-8")
    return struct.pack(">H", len(data)) + data


def named(kind, name, payload):
    return struct.pack(">b", kind) + text(name) + payload


def int_list(values):
    return struct.pack(">bi", INT, len(values)) + struct.pack(f">{len(values)}i", *values)


def compound_list(items):
    # Minecraft writes an empty list with element kind END.
    return struct.pack(">bi", COMPOUND if items else END, len(items)) + b"".join(items)


def structure(size, floor=None, full=False):
    """The bytes of an uncompressed structure file."""
    sx, sy, sz = size
    names = ["minecraft:air"] + ([floor] if floor else [])
    palette = [named(STRING, "Name", text(name)) + b"\0" for name in names]
    blocks = []
    for y in range(sy):
        state = 1 if floor and y == 0 else 0
        for x in range(sx):
            for z in range(sz):
                # One air block always stays, so the list is never empty.
                if not full and state == 0 and (floor or (x, y, z) != (0, 0, 0)):
                    continue
                blocks.append(named(LIST, "pos", int_list((x, y, z))) + named(INT, "state", struct.pack(">i", state)) + b"\0")
    root = (named(LIST, "size", int_list(size))
            + named(LIST, "entities", compound_list([]))
            + named(LIST, "blocks", compound_list(blocks))
            + named(LIST, "palette", compound_list(palette))
            + named(INT, "DataVersion", struct.pack(">i", DATA_VERSION))
            + b"\0")
    return named(COMPOUND, "", root)


# --- reading: every tag kind, used by --show and by the check after writing ---

class Reader:
    def __init__(self, data):
        self.data, self.at = data, 0

    def take(self, form):
        size = struct.calcsize(form)
        if self.at + size > len(self.data):
            raise ValueError("file ends too early")
        value = struct.unpack_from(form, self.data, self.at)
        self.at += size
        return value

    def string(self):
        length, = self.take(">H")
        return self.take(f">{length}s")[0].decode("utf-8", "replace")

    def payload(self, kind):
        if kind in NUMBERS:
            return self.take(NUMBERS[kind])[0]
        if kind == STRING:
            return self.string()
        if kind in (BYTES, INTS, LONGS):
            length, = self.take(">i")
            return list(self.take(f">{length}{ {BYTES: 'b', INTS: 'i', LONGS: 'q'}[kind] }"))
        if kind == LIST:
            element, length = self.take(">bi")
            return [self.payload(element) for _ in range(length)]
        if kind == COMPOUND:
            result = {}
            while True:
                inner, = self.take(">b")
                if inner == END:
                    return result
                name = self.string()
                result[name] = self.payload(inner)
        raise ValueError(f"unknown tag kind {kind} at byte {self.at}")


def read(path):
    raw = Path(path).read_bytes()
    if raw.startswith(b"version https://git-lfs"):
        raise ValueError(f"{path} is a Git LFS pointer, not the real file")
    reader = Reader(gzip.decompress(raw) if raw[:2] == b"\x1f\x8b" else raw)
    kind, = reader.take(">b")
    if kind != COMPOUND:
        raise ValueError("does not start with a compound")
    reader.string()
    root = reader.payload(COMPOUND)
    if reader.at != len(reader.data):
        raise ValueError("extra bytes after the end")
    return root


def show(path):
    root = read(path)
    print(path)
    print("  keys       ", {key: type(value).__name__ for key, value in root.items()})
    print("  size       ", root["size"], " DataVersion", root.get("DataVersion"))
    print("  blocks     ", len(root["blocks"]), "of", root["size"][0] * root["size"][1] * root["size"][2],
          " entities", len(root["entities"]))
    print("  block keys ", sorted({tuple(sorted(block)) for block in root["blocks"]}))
    print("  first      ", root["blocks"][0]["pos"], " last", root["blocks"][-1]["pos"])
    print("  palette    ", [entry["Name"] for entry in root["palette"]][:12])


def write(folder, size, floor, full):
    if not all(1 <= edge <= MAX_SIZE for edge in size):
        raise SystemExit(f"{size}: each side must be 1 to {MAX_SIZE}")
    path = Path(folder) / "{}_{}x{}x{}.nbt".format("floor" if floor else "empty", *size)
    path.parent.mkdir(parents=True, exist_ok=True)
    # A fixed time and no file name in the header, so the same input always gives the same file.
    buffer = io.BytesIO()
    with gzip.GzipFile(filename="", fileobj=buffer, mode="wb", mtime=0) as packed:
        packed.write(structure(size, floor, full))
    path.write_bytes(buffer.getvalue())
    root = read(path)
    expected = size[0] * size[1] * size[2] if full else size[0] * size[2] if floor else 1
    assert root["size"] == list(size) and root["DataVersion"] == DATA_VERSION
    assert len(root["blocks"]) == expected == len({tuple(block["pos"]) for block in root["blocks"]})
    print(f"{path}  {path.stat().st_size} bytes")


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("folder", nargs="?")
    parser.add_argument("sizes", nargs="*", help="XxYxZ, for example 16x16x16")
    parser.add_argument("--floor", metavar="BLOCK", help="block id for the lowest layer")
    parser.add_argument("--full", action="store_true", help="also list the air")
    parser.add_argument("--show", metavar="FILE", nargs="+")
    options = parser.parse_args()
    if options.show:
        for path in options.show:
            show(path)
        return
    if not options.folder:
        parser.error("give a folder to write to")
    if options.floor and not re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_./-]+", options.floor):
        parser.error("--floor needs a block id such as minecraft:smooth_stone")
    jobs = DEFAULTS
    if options.sizes:
        jobs = []
        for size in options.sizes:
            match = re.fullmatch(r"(\d+)x(\d+)x(\d+)", size)
            if not match:
                parser.error(f"{size} is not XxYxZ")
            jobs.append((tuple(map(int, match.groups())), options.floor))
    for size, floor in jobs:
        write(options.folder, size, floor, options.full)


if __name__ == "__main__":
    sys.exit(main())
