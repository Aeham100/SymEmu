#!/usr/bin/env python3
"""Small copies of the given pictures as base64 annotations of the run (readable through the API: check-runs/ID/annotations)."""
import base64, io, os, sys
from PIL import Image
for p in sys.argv[1:]:
    try:
        im = Image.open(p).convert('RGB')
    except Exception as e:
        print('::warning title=%s::%s' % (os.path.basename(p), e))
        continue
    im.thumbnail((540, 960))
    for q in (60, 40, 25, 12, 5):
        b = io.BytesIO()
        im.save(b, 'WEBP', quality=q)
        if b.tell() < 40000:
            break
    print('::notice title=%s::%s' % (os.path.basename(p), base64.b64encode(b.getvalue()).decode()))
