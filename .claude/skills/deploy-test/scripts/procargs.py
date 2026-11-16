"""Prints the argv of a macOS process as NUL-separated strings (KERN_PROCARGS2), keeping arguments with spaces intact"""
import ctypes
import struct
import sys

libc = ctypes.CDLL("libc.dylib", use_errno=True)
CTL_KERN, KERN_ARGMAX, KERN_PROCARGS2 = 1, 8, 49


def sysctl(mib, size):
    buf = ctypes.create_string_buffer(size)
    length = ctypes.c_size_t(size)
    arr = (ctypes.c_int * len(mib))(*mib)
    if libc.sysctl(arr, len(mib), buf, ctypes.byref(length), None, 0) != 0:
        raise OSError(ctypes.get_errno(), "sysctl failed")
    return buf.raw[: length.value]


argmax = struct.unpack("i", sysctl([CTL_KERN, KERN_ARGMAX], 4))[0]
raw = sysctl([CTL_KERN, KERN_PROCARGS2, int(sys.argv[1])], argmax)
argc = struct.unpack("i", raw[:4])[0]
rest = raw[4:]
rest = rest[rest.index(b"\0"):].lstrip(b"\0")  # skip the executable path and its padding
args = rest.split(b"\0")[:argc]
sys.stdout.buffer.write(b"\0".join(args) + b"\0")
