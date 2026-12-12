#!/usr/bin/env python3
"""Generate the JNI registration bridge from the Java wrappers and KNI adapters."""

from __future__ import annotations

import argparse
import re
from dataclasses import dataclass
from pathlib import Path


@dataclass(frozen=True)
class NativeMethod:
    owner: str
    name: str
    result: str
    args: tuple[tuple[str, str], ...]
    is_static: bool
    entry: str
    descriptor: str
    returns_handle: bool


def parse_native_methods(java_root: Path) -> list[NativeMethod]:
    declaration = re.compile(
        r"(?P<mods>(?:(?:public|protected|private|static|final|synchronized|abstract|strictfp)\s+)*)"
        r"native\s+(?P<result>[\w.$]+(?:\[\])*)\s+(?P<name>[\w$]+)\s*"
        r"\((?P<args>[^)]*)\)\s*;",
        re.MULTILINE,
    )
    methods: list[NativeMethod] = []
    for source in sorted(java_root.glob("*.java")):
        text = source.read_text(encoding="utf-8")
        owner_match = re.search(r"\bclass\s+([\w$]+)", text)
        if not owner_match:
            continue
        owner = owner_match.group(1)
        for match in declaration.finditer(text):
            args: list[tuple[str, str]] = []
            raw_args = match.group("args").strip()
            if raw_args:
                for argument in raw_args.split(","):
                    parts = argument.strip().removeprefix("final ").split()
                    if len(parts) != 2:
                        raise ValueError(f"cannot parse argument {argument!r} in {source}")
                    args.append((parts[0], parts[1]))
            methods.append(
                NativeMethod(
                    owner=owner,
                    name=match.group("name"),
                    result=match.group("result"),
                    args=tuple(args),
                    is_static="static" in match.group("mods").split(),
                    entry=f"{owner}_{match.group('name')}",
                    descriptor="(" + "".join(descriptor(t) for t, _ in args) + ")" + descriptor(match.group("result")),
                    returns_handle=False,
                )
            )
    return methods


def descriptor(java_type: str) -> str:
    if java_type.endswith("[]"):
        return "[" + descriptor(java_type[:-2])
    primitives = {
        "void": "V",
        "boolean": "Z",
        "byte": "B",
        "char": "C",
        "short": "S",
        "int": "I",
        "long": "J",
        "float": "F",
        "double": "D",
    }
    if java_type in primitives:
        return primitives[java_type]
    names = {
        "Object": "java/lang/Object",
        "String": "java/lang/String",
        "Class": "java/lang/Class",
        "Throwable": "java/lang/Throwable",
        "Graphics": "javax/microedition/lcdui/Graphics",
        "Image": "javax/microedition/lcdui/Image",
    }
    return "L" + names.get(java_type, "javax/microedition/m3g/" + java_type).replace(".", "/") + ";"


def jni_type(java_type: str) -> str:
    if java_type.endswith("[]") or java_type not in {
        "void", "boolean", "byte", "char", "short", "int", "long", "float", "double"
    }:
        return "jobject"
    return {
        "void": "void",
        "boolean": "jboolean",
        "byte": "jbyte",
        "char": "jchar",
        "short": "jshort",
        "int": "jint",
        "long": "jlong",
        "float": "jfloat",
        "double": "jdouble",
    }[java_type]


def pack_expression(java_type: str, name: str) -> str:
    if java_type.endswith("[]") or java_type not in {
        "void", "boolean", "byte", "char", "short", "int", "long", "float", "double"
    }:
        return f"swv_jni_pack_ref({name})"
    packers = {
        "boolean": "swv_jni_pack_boolean",
        "byte": "swv_jni_pack_byte",
        "char": "swv_jni_pack_char",
        "short": "swv_jni_pack_short",
        "int": "swv_jni_pack_int",
        "long": "swv_jni_pack_long",
        "float": "swv_jni_pack_float",
        "double": "swv_jni_pack_double",
    }
    if java_type == "void":
        raise ValueError("void cannot be a parameter")
    return f"{packers[java_type]}({name})"


def get_adapter_bodies(native_root: Path) -> tuple[set[str], dict[str, str]]:
    entries: set[str] = set()
    bodies: dict[str, str] = {}
    macro = re.compile(r"M3G_ENTRY\(([^)]+)\)\s*\([^)]*\)\s*\{")
    for source in native_root.rglob("*.c"):
        text = source.read_text(encoding="utf-8", errors="replace")
        for match in macro.finditer(text):
            entry = match.group(1)
            entries.add(entry)
            open_brace = text.find("{", match.start())
            depth = 0
            index = open_brace
            in_string = None
            escaped = False
            while index < len(text):
                char = text[index]
                if in_string:
                    if escaped:
                        escaped = False
                    elif char == "\\":
                        escaped = True
                    elif char == in_string:
                        in_string = None
                elif char in "\"'":
                    in_string = char
                elif char == "{":
                    depth += 1
                elif char == "}":
                    depth -= 1
                    if depth == 0:
                        bodies[entry] = text[open_brace:index + 1]
                        break
                index += 1
            else:
                raise ValueError(f"unclosed adapter body for {entry} in {source}")
    return entries, bodies


def return_expression(method: NativeMethod) -> str:
    raw = "SWV_KNI_" + method.entry + "()"
    if method.result == "void":
        return raw + ";"
    if method.result == "int":
        return f"static_cast<jint>({raw})"
    if method.result == "boolean":
        return f"static_cast<jboolean>({raw} ? JNI_TRUE : JNI_FALSE)"
    if method.result == "float":
        return f"swv_jni_unpack_float(static_cast<uint32_t>({raw}))"
    if method.result in {"byte", "short", "char"}:
        return f"static_cast<{jni_type(method.result)}>({raw})"
    if method.result == "long":
        return f"static_cast<jlong>(static_cast<int32_t>({raw}))"
    if method.result == "double":
        return f"static_cast<jdouble>(swv_jni_unpack_float(static_cast<uint32_t>({raw})))"
    raise ValueError(f"unsupported native return type {method.result!r} for {method.entry}")


def generate(java_root: Path, native_root: Path) -> str:
    methods = parse_native_methods(java_root)
    unsupported = [
        f"{method.owner}.{method.name}"
        for method in methods
        if method.result in {"long", "double"}
        or any(java_type in {"long", "double"} for java_type, _ in method.args)
    ]
    if unsupported:
        raise ValueError(
            "the 32-bit KNI adapter ABI cannot represent scalar long/double methods: "
            + ", ".join(unsupported)
        )
    entries, bodies = get_adapter_bodies(native_root)
    missing = sorted({m.entry for m in methods} - entries)
    if missing:
        raise ValueError("Java natives have no KNI adapter: " + ", ".join(missing))

    resolved: list[NativeMethod] = []
    for method in methods:
        body = bodies.get(method.entry, "")
        returns_handle = "SWV_RegisterHandle(" in body
        resolved.append(
            NativeMethod(**{**method.__dict__, "returns_handle": returns_handle})
        )

    lines = [
        "// Generated by generate_bridge.py; do not edit by hand.",
        '#include "jni_runtime.h"',
        "#include <cstdint>",
        "",
        'extern "C" {',
    ]
    for method in resolved:
        adapter_return = "void" if method.result == "void" else "uint32_t"
        lines.append(f"{adapter_return} SWV_KNI_{method.entry}(void);")
    lines.extend(["}", ""])

    for index, method in enumerate(resolved):
        receiver_type = "jclass" if method.is_static else "jobject"
        arguments = [f"JNIEnv *env", f"{receiver_type} receiver"]
        arguments.extend(f"{jni_type(java_type)} {name}" for java_type, name in method.args)
        lines.append(f"static {jni_type(method.result)} JNICALL swv_jni_method_{index:03d}({', '.join(arguments)})")
        lines.append("{")
        packed = ["swv_jni_pack_ref(receiver)"]
        packed.extend(pack_expression(java_type, name) for java_type, name in method.args)
        lines.append(f"    JbRef parameters[] = {{{', '.join(packed)}}};")
        lines.append(f"    SwvScopedNativeCall native_call(env, parameters, {len(packed)}); // {method.owner}.{method.name}{method.descriptor}")
        expression = return_expression(method)
        if method.result == "void":
            lines.append(f"    {expression}")
        else:
            lines.append(f"    return {expression};")
        lines.append("}")
        lines.append("")

    by_owner: dict[str, list[tuple[int, NativeMethod]]] = {}
    for index, method in enumerate(resolved):
        by_owner.setdefault(method.owner, []).append((index, method))
    owner_order = sorted(by_owner)
    if "Engine" in by_owner:
        # Object3D initialization calls Engine.cacheFID; make it available
        # before resolving any subclasses can trigger that initializer.
        owner_order.remove("Engine")
        owner_order.insert(0, "Engine")
    for owner in owner_order:
        owner_methods = by_owner[owner]
        lines.append(f"static JNINativeMethod swv_methods_{owner}[] = {{")
        for index, method in owner_methods:
            lines.append(
                f'    {{const_cast<char*>("{method.name}"), '
                f'const_cast<char*>("{method.descriptor}"), '
                f'reinterpret_cast<void*>(swv_jni_method_{index:03d})}},'
            )
        lines.append("};")
        lines.append("")

    lines.append('extern "C" int swv_register_natives(JNIEnv *env)')
    lines.append("{")
    for owner in owner_order:
        owner_methods = by_owner[owner]
        class_name = "javax/microedition/m3g/" + owner
        lines.append(f'    jclass cls_{owner} = env->FindClass("{class_name}");')
        lines.append(f"    if (!cls_{owner}) return 0;")
        lines.append(
            f"    if (env->RegisterNatives(cls_{owner}, swv_methods_{owner}, "
            f"static_cast<jint>(sizeof(swv_methods_{owner}) / sizeof(swv_methods_{owner}[0]))) != JNI_OK) return 0;"
        )
        lines.append(f"    env->DeleteLocalRef(cls_{owner});")
    lines.extend(["    return 1;", "}", ""])
    return "\n".join(lines)


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--java", type=Path, required=True, help="Directory containing the M3G Java wrappers")
    parser.add_argument("--native", type=Path, required=True, help="Extracted Swerve source directory")
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--check", action="store_true", help="Fail when output is stale")
    args = parser.parse_args()
    generated = generate(args.java, args.native)
    if args.check:
        if not args.output.exists() or args.output.read_text(encoding="utf-8") != generated:
            print(f"generated JNI bridge is stale: {args.output}")
            return 1
    else:
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(generated, encoding="utf-8")
    print(f"registered {len(parse_native_methods(args.java))} Java native methods")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
