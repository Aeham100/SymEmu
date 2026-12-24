#!/usr/bin/env python3
"""Is Open Symbian's screen (white text on blue) in this picture of a 720x1480 screen?  phone-picture.py FILE.png"""
import sys
from PIL import Image

px = list(Image.open(sys.argv[1]).convert('RGB').crop((120, 150, 560, 700)).getdata())
blue = 100 * sum(b > 180 and r < 80 and g < 80 for r, g, b in px) // len(px)
print(f"  the phone's picture: {blue}% blue")
sys.exit(blue < 50)
