"""Deterministic generator for StickerHub's shared media & adversarial ZIP test corpus."""
import os
import struct
import zlib
import zipfile

CORPUS_DIR = os.path.join(os.path.dirname(__file__), "test_corpus")
os.makedirs(CORPUS_DIR, exist_ok=True)


def png_chunk(chunk_type: bytes, data: bytes) -> bytes:
    crc = zlib.crc32(chunk_type + data) & 0xFFFFFFFF
    return struct.pack(">I", len(data)) + chunk_type + data + struct.pack(">I", crc)


def make_png(width: int, height: int, rgba: tuple[int, int, int, int] = (200, 106, 75, 255), pixel_flood_header_only: bool = False) -> bytes:
    sig = b"\x89PNG\r\n\x1a\n"
    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    if pixel_flood_header_only:
        # Small 1x1 IDAT so file is tiny while header claims 10000x10000
        raw = b"\x00" + bytes(rgba)
    else:
        row = b"\x00" + bytes(rgba) * width
        raw = row * height
    idat = zlib.compress(raw)
    return sig + png_chunk(b"IHDR", ihdr) + png_chunk(b"IDAT", idat) + png_chunk(b"IEND", b"")


def make_minimal_static_webp() -> bytes:
    # Minimal valid RIFF/WEBP VP8L 1x1 lossless WebP
    vp8l_payload = bytes([0x2F, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00])
    riff_body = b"WEBP" + b"VP8L" + struct.pack("<I", len(vp8l_payload)) + vp8l_payload
    if len(vp8l_payload) % 2 == 1:
        riff_body += b"\x00"
    return b"RIFF" + struct.pack("<I", len(riff_body)) + riff_body


def make_minimal_animated_webp() -> bytes:
    # RIFF/WEBP with VP8X (animation flag 0x02), ANIM, and 2 ANMF chunks
    vp8x_data = struct.pack("<B3s3s3s", 0x02, b"\x00\x00\x00", b"\x3f\x00\x00", b"\x3f\x00\x00")
    anim_data = struct.pack("<IH", 0xFFFFFFFF, 0)
    vp8l_frame = bytes([0x2F, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00])
    subchunk = b"VP8L" + struct.pack("<I", len(vp8l_frame)) + vp8l_frame + b"\x00"
    anmf_header = b"\x00" * 12 + struct.pack("<3sB", b"\x64\x00\x00", 0x00)
    anmf_data = anmf_header + subchunk
    anmf_chunk = b"ANMF" + struct.pack("<I", len(anmf_data)) + anmf_data
    riff_body = (
        b"WEBP"
        + b"VP8X" + struct.pack("<I", len(vp8x_data)) + vp8x_data
        + b"ANIM" + struct.pack("<I", len(anim_data)) + anim_data
        + anmf_chunk
        + anmf_chunk
    )
    return b"RIFF" + struct.pack("<I", len(riff_body)) + riff_body


def make_minimal_jpeg() -> bytes:
    # Minimal JPEG SOI + APP0 + SOF0 (64x64) + EOI for header/magic-byte & bounds testing
    soi = b"\xFF\xD8"
    app0 = b"\xFF\xE0\x00\x10JFIF\x00\x01\x01\x00\x00\x01\x00\x01\x00\x00"
    sof0 = b"\xFF\xC0\x00\x0B\x08\x00\x40\x00\x40\x01\x01\x11\x00"
    eoi = b"\xFF\xD9"
    return soi + app0 + sof0 + eoi


def make_minimal_gif(animated: bool = True) -> bytes:
    header = b"GIF89a"
    lsd = struct.pack("<HHBBB", 64, 64, 0x80, 0, 0)
    gct = b"\x00\x00\x00\xFF\xFF\xFF"
    netscape = b"\x21\xFF\x0BNETSCAPE2.0\x03\x01\x00\x00\x00" if animated else b""
    gce = b"\x21\xF9\x04\x04\x0A\x00\x00\x00"
    img = b"\x2C\x00\x00\x00\x00\x01\x00\x01\x00\x00\x02\x02\x44\x01\x00"
    trailer = b"\x3B"
    frames = (gce + img) * (2 if animated else 1)
    return header + lsd + gct + netscape + frames + trailer


def main() -> None:
    valid_png = make_png(64, 64)
    with open(os.path.join(CORPUS_DIR, "valid_static.png"), "wb") as f:
        f.write(valid_png)

    with open(os.path.join(CORPUS_DIR, "valid_static.webp"), "wb") as f:
        f.write(make_minimal_static_webp())

    with open(os.path.join(CORPUS_DIR, "valid_animated.webp"), "wb") as f:
        f.write(make_minimal_animated_webp())

    with open(os.path.join(CORPUS_DIR, "valid_photo.jpg"), "wb") as f:
        f.write(make_minimal_jpeg())

    with open(os.path.join(CORPUS_DIR, "valid_animated.gif"), "wb") as f:
        f.write(make_minimal_gif(animated=True))

    with zipfile.ZipFile(os.path.join(CORPUS_DIR, "valid_pack.zip"), "w", zipfile.ZIP_DEFLATED) as zf:
        zf.writestr("cat_happy.png", valid_png)
        zf.writestr("cat_wave.png", make_png(64, 64, (91, 107, 138, 255)))

    with open(os.path.join(CORPUS_DIR, "corrupt_header.png"), "wb") as f:
        f.write(b"NOT_A_PNG_FILE_0000")

    with open(os.path.join(CORPUS_DIR, "truncated_file.png"), "wb") as f:
        f.write(valid_png[:24])

    # Adversarial ZIP Slip
    with zipfile.ZipFile(os.path.join(CORPUS_DIR, "zip_slip.zip"), "w", zipfile.ZIP_DEFLATED) as zf:
        zf.writestr("../../evil.png", valid_png)
        zf.writestr("safe.png", valid_png)

    # Adversarial ZIP Bomb (1 MB of zeros compressed to ~1 KB -> >100:1 ratio)
    with zipfile.ZipFile(os.path.join(CORPUS_DIR, "zip_bomb.zip"), "w", zipfile.ZIP_DEFLATED) as zf:
        zf.writestr("bomb.png", b"\x00" * (2 * 1024 * 1024))

    # Adversarial encrypted ZIP (set general purpose bit 0 = 0x0001 on local & central headers)
    enc_path = os.path.join(CORPUS_DIR, "encrypted.zip")
    with zipfile.ZipFile(enc_path, "w", zipfile.ZIP_STORED) as zf:
        zf.writestr("secret.png", valid_png)
    with open(enc_path, "r+b") as f:
        raw = bytearray(f.read())
        # Patch local file header flag (offset 6) and central directory flag
        raw[6] |= 0x01
        cd_idx = raw.find(b"PK\x01\x02")
        if cd_idx != -1:
            raw[cd_idx + 8] |= 0x01
        f.seek(0)
        f.write(raw)

    # Adversarial Pixel Flood PNG (10,000 x 10,000 header)
    with open(os.path.join(CORPUS_DIR, "pixel_flood_10000x10000.png"), "wb") as f:
        f.write(make_png(10000, 10000, pixel_flood_header_only=True))

    print(f"Generated {len(os.listdir(CORPUS_DIR))} corpus fixtures in {CORPUS_DIR}")


if __name__ == "__main__":
    main()
