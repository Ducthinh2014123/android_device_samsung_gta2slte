#!/usr/bin/env python3
#
# SPDX-FileCopyrightText: 2026 The LineageOS Project
# SPDX-License-Identifier: Apache-2.0
#
# For IPV4V6 data calls, DataCallRespBuilder::MakeData() in libsec-ril.so reports
# "<ipv4> <ipv6>/64". Without a prefix length Android assumes /32 for IPv4 and
# netd cannot add the default route. Report "<ipv4>/<prefix> <ipv6>/64" instead,
# with the prefix length that the library already stores for the call.

import struct
import sys

OLD_CODE = bytes.fromhex(
    "5c4a"          # ldr    r2, [pc, #0x170]
    "daf81800"      # ldr.w  r0, [r10, #0x18]
    "4021"          # movs   r1, #0x40
    "cde90061"      # strd   r6, r1, [sp]
    "4ff0ff31"      # mov.w  r1, #0xffffffff
    "7a44"          # add    r2, pc
    "0346"          # mov    r3, r0
)
NEW_CODE = bytes.fromhex(
    "5c4a"          # ldr    r2, [pc, #0x170]
    "daf81800"      # ldr.w  r0, [r10, #0x18]
    "d5f82812"      # ldr.w  r1, [r5, #0x228]  (IPv4 prefix length)
    "cde90016"      # strd   r1, r6, [sp]
    "ff21"          # movs   r1, #0xff         (the buffer is 0x100 bytes)
    "7a44"          # add    r2, pc
    "0346"          # mov    r3, r0
)
OLD_FORMAT = b"%s %s/%d\0"
NEW_FORMAT = b"%s/%d %s/64\0"
ADD_PC = 16         # offset of "add r2, pc" in both sequences
PAGE = 0x1000


def main(path):
    with open(path, "rb") as f:
        data = bytearray(f.read())

    if data.count(NEW_CODE) == 1 and data.count(OLD_CODE) == 0:
        return "already patched"
    if data.count(OLD_CODE) != 1:
        sys.exit(f"{path}: code to patch not found, unknown libsec-ril.so")
    code = data.index(OLD_CODE)

    # First executable PT_LOAD: the code and the format strings are both in it.
    phoff, = struct.unpack_from("<I", data, 28)
    phnum, = struct.unpack_from("<H", data, 44)
    for i in range(phnum):
        kind, offset, vaddr, _, filesz, _, flags, _ = struct.unpack_from(
            "<8I", data, phoff + i * 32)
        if kind == 1 and flags & 1 and offset <= code < offset + filesz:
            break
    else:
        sys.exit(f"{path}: no executable segment around the code")

    # Thumb: pc is the instruction address + 4, word aligned for the ldr literal.
    code_va = code - offset + vaddr
    literal = ((code_va + 4) & ~3) + 0x170 - vaddr + offset
    add_pc = code_va + ADD_PC + 4
    old = struct.unpack_from("<I", data, literal)[0] + add_pc - vaddr + offset
    if data[old:old + len(OLD_FORMAT)] != OLD_FORMAT:
        sys.exit(f"{path}: unexpected format string")

    # Put the longer string in the zero padding after the segment. The whole last
    # page is mapped, so it is readable at run time.
    new = (offset + filesz + 15) & ~15
    end = (offset + filesz + PAGE - 1) & ~(PAGE - 1)
    if new + len(NEW_FORMAT) > end or any(data[offset + filesz:end]):
        sys.exit(f"{path}: no room for the format string")

    data[code:code + len(NEW_CODE)] = NEW_CODE
    data[new:new + len(NEW_FORMAT)] = NEW_FORMAT
    struct.pack_into("<I", data, literal,
                     (new - offset + vaddr - add_pc) & 0xffffffff)
    with open(path, "wb") as f:
        f.write(data)
    return "patched"


if __name__ == "__main__":
    print(f"{sys.argv[1]}: {main(sys.argv[1])}")
