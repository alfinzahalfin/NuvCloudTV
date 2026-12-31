"""Compare CloudStream/NiceHttp DEX member signatures without running extensions."""
import argparse
import collections
import pathlib
import re
import struct
import zipfile


def read_dex(data):
    def rows(offset, fmt):
        count, start = struct.unpack_from("<II", data, offset)
        return struct.iter_unpack(fmt, memoryview(data)[start:start + count * struct.calcsize(fmt)])

    def number(offset):
        value = 0
        for shift in range(0, 35, 7):
            byte = data[offset]
            offset += 1
            value |= (byte & 127) << shift
            if byte < 128:
                return value, offset
        raise ValueError("Invalid DEX integer")

    strings = []
    for pointer, in rows(56, "<I"):
        _, start = number(pointer)
        strings.append(data[start:data.index(b"\0", start)].decode("utf8", "replace"))
    types = [strings[index] for index, in rows(64, "<I")]

    def type_list(offset):
        if not offset:
            return []
        size, = struct.unpack_from("<I", data, offset)
        return [types[i] for i in struct.unpack_from(f"<{size}H", data, offset + 4)]

    prototypes = ["(" + "".join(type_list(args)) + ")" + types[result]
                  for _, result, args in rows(72, "<III")]
    fields = [(types[c], strings[n], types[t]) for c, t, n in rows(80, "<HHI")]
    methods = [(types[c], strings[n], prototypes[t]) for c, t, n in rows(88, "<HHI")]
    parents, defined = {}, set()
    for c, _, parent, interfaces, _, _, offset, _ in rows(96, "<8I"):
        parents[types[c]] = type_list(interfaces) + ([] if parent == 0xffffffff else [types[parent]])
        if not offset:
            continue
        counts = []
        for _ in range(4):
            count, offset = number(offset)
            counts.append(count)
        for count, table in zip(counts, (fields, fields, methods, methods)):
            index = 0
            for _ in range(count):
                delta, offset = number(offset)
                index += delta
                defined.add(table[index])
                _, offset = number(offset)
                if table is methods:
                    _, offset = number(offset)
    return parents, defined, set(fields + methods)


def scan(path):
    parents, defined, refs = {}, set(), set()
    with zipfile.ZipFile(path) as archive:
        for entry in archive.infolist():
            if re.fullmatch(r"classes\d*\.dex", entry.filename):
                if entry.file_size > 128 * 1024 * 1024:
                    raise ValueError("Oversized DEX")
                classes, members, calls = read_dex(archive.read(entry))
                parents.update(classes)
                defined.update(members)
                refs.update(calls)
    if not parents:
        raise ValueError(f"No classes in {path}")
    return parents, defined, refs


def missing(host, plugin):
    parents, defined, _ = host
    local, members, refs = plugin
    for owner, name, signature in refs:
        if not owner.startswith(("Lcom/lagradost/cloudstream3/", "Lcom/lagradost/nicehttp/", "Lkotlinx/serialization/")):
            continue
        pending, seen = [owner], set()
        while pending:
            cls = pending.pop()
            if cls in seen:
                continue
            seen.add(cls)
            if cls == "Ljava/lang/Object;" and (name, signature) in {
                ("hashCode", "()I"), ("equals", "(Ljava/lang/Object;)Z"), ("toString", "()Ljava/lang/String;")
            }:
                break
            if cls == "Ljava/lang/Enum;" and (name, signature) in {
                ("hashCode", "()I"), ("ordinal", "()I"), ("name", "()Ljava/lang/String;")
            }:
                break
            key = cls, name, signature
            if key in defined or key in members:
                break
            if name != "<init>":
                pending.extend(parents.get(cls, local.get(cls, [])))
        else:
            yield owner, name, signature


# DEX contracts shared by CloudX and PhiseRepo. R8 cannot infer external callers.
REQUIRED = {
    ('Lcom/lagradost/cloudstream3/MainAPIKt;', 'getJson', '()Lkotlinx/serialization/json/Json;'),
    ('Lcom/lagradost/cloudstream3/utils/AppUtils;', 'parseJson', '(Ljava/lang/String;Lkotlin/reflect/KClass;)Ljava/lang/Object;'),
    ('Lkotlinx/serialization/SerializersKt;', 'serializer', '(Lkotlin/reflect/KType;)Lkotlinx/serialization/KSerializer;'),
    ('Lkotlinx/serialization/json/Json;', 'decodeFromString', '(Lkotlinx/serialization/DeserializationStrategy;Ljava/lang/String;)Ljava/lang/Object;'),
    ('Lkotlinx/serialization/json/Json;', 'getSerializersModule', '()Lkotlinx/serialization/modules/SerializersModule;'),
    ('Lkotlinx/serialization/modules/SerializersModule;', 'getContextual$default', '(Lkotlinx/serialization/modules/SerializersModule;Lkotlin/reflect/KClass;Ljava/util/List;ILjava/lang/Object;)Lkotlinx/serialization/KSerializer;'),
}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=pathlib.Path)
    parser.add_argument("--require-host-api", action="store_true")
    parser.add_argument("plugins", nargs="*", type=pathlib.Path)
    args = parser.parse_args()
    host = scan(args.apk)
    if args.require_host_api:
        gaps = sorted(missing(host, ({}, set(), REQUIRED)))
        for gap in gaps:
            print("Missing host API:", *gap)
        if gaps or not args.plugins:
            raise SystemExit(int(bool(gaps)))
    elif not args.plugins:
        parser.error("Provide .cs3 files or --require-host-api")
    issues = collections.defaultdict(list)
    for path in args.plugins:
        for key in missing(host, scan(path)):
            issues[key].append(path.stem)
    for key, files in sorted(issues.items(), key=lambda item: -len(item[1])):
        print(len(files), *key, ", ".join(files))
    affected = set().union(*issues.values())
    print(f"{len(affected)} of {len(args.plugins)} packages have unresolved references")
