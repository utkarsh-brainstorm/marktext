import zlib
import struct
import math

def create_png(width, height, filename):
    # RGBA image buffer
    raw_data = bytearray()
    cx, cy = width / 2.0, height / 2.0
    radius = width * 0.45
    corner_r = width * 0.22

    for y in range(height):
        raw_data.append(0) # filter byte 0 (None)
        for x in range(width):
            # Check rounded rectangle
            dx = max(0, abs(x - cx) - (cx - corner_r))
            dy = max(0, abs(y - cy) - (cy - corner_r))
            dist = math.sqrt(dx * dx + dy * dy)

            if dist > corner_r:
                # Transparent outside rounded rect
                raw_data.extend([0, 0, 0, 0])
                continue

            # Background: MarkText teal/green (#21B56F) to deep emerald (#15803D)
            t = (x + y) / (width + height)
            r = int(33 * (1 - t) + 21 * t)
            g = int(181 * (1 - t) + 128 * t)
            b = int(111 * (1 - t) + 61 * t)
            a = 255

            # Draw "M" letter
            nx = (x - cx) / (width * 0.5)
            ny = (y - cy) / (height * 0.5)

            # M shape coordinates
            is_m = False
            # Left leg: nx between -0.55 and -0.35, ny between -0.45 and 0.45
            if -0.52 <= nx <= -0.32 and -0.45 <= ny <= 0.45:
                is_m = True
            # Right leg: nx between 0.32 and 0.52, ny between -0.45 and 0.45
            elif 0.32 <= nx <= 0.52 and -0.45 <= ny <= 0.45:
                is_m = True
            # Left diagonal: from (-0.4, -0.45) to (0.0, 0.15)
            elif -0.42 <= nx <= 0.05:
                expected_ny = -0.45 + (nx - (-0.42)) / 0.42 * 0.55
                if abs(ny - expected_ny) <= 0.14:
                    is_m = True
            # Right diagonal: from (0.0, 0.15) to (0.42, -0.45)
            if 0.0 <= nx <= 0.42:
                expected_ny = 0.10 - (nx - 0.0) / 0.42 * 0.55
                if abs(ny - expected_ny) <= 0.14:
                    is_m = True

            if is_m:
                # Crisp white icon with subtle shadow
                r, g, b = 255, 255, 255

            raw_data.extend([r, g, b, a])

    # PNG chunks
    png = bytearray(b'\x89PNG\r\n\x1a\n')

    # IHDR
    ihdr = struct.pack('!IIBBBBB', width, height, 8, 6, 0, 0, 0)
    png.extend(struct.pack('!I', len(ihdr)) + b'IHDR' + ihdr + struct.pack('!I', zlib.crc32(b'IHDR' + ihdr)))

    # IDAT
    compressed = zlib.compress(bytes(raw_data), 9)
    png.extend(struct.pack('!I', len(compressed)) + b'IDAT' + compressed + struct.pack('!I', zlib.crc32(b'IDAT' + compressed)))

    # IEND
    png.extend(struct.pack('!I', 0) + b'IEND' + struct.pack('!I', zlib.crc32(b'IEND')))

    with open(filename, 'wb') as f:
        f.write(png)

import os
os.makedirs('/root/marktext-web/android-build/app/src/main/res/mipmap-hdpi', exist_ok=True)
os.makedirs('/root/marktext-web/android-build/app/src/main/res/mipmap-xhdpi', exist_ok=True)
os.makedirs('/root/marktext-web/android-build/app/src/main/res/mipmap-xxhdpi', exist_ok=True)

create_png(72, 72, '/root/marktext-web/android-build/app/src/main/res/mipmap-hdpi/ic_launcher.png')
create_png(96, 96, '/root/marktext-web/android-build/app/src/main/res/mipmap-xhdpi/ic_launcher.png')
create_png(144, 144, '/root/marktext-web/android-build/app/src/main/res/mipmap-xxhdpi/ic_launcher.png')
print("Icons generated successfully!")
