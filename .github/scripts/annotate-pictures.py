#!/usr/bin/env python3
"""Small copies of the given pictures, eight on a sheet, as git blobs of this repository, their SHAs as annotations of the run:
readable through the API (git/blobs/SHA) without the artifact. Blobs belong to no commit and GitHub removes them in time."""
import base64, io, json, os, subprocess, sys
from PIL import Image
W, H, N = 440, 904, 8
for i in range(0, len(sys.argv) - 1, N):
    some = sys.argv[1 + i:1 + i + N]
    name = 'sheet-%d.png' % (i // N + 1)
    try:
        sheet = Image.new('RGB', (W * 4, H * ((len(some) + 3) // 4)), 'magenta')
        for k, p in enumerate(some):
            im = Image.open(p).convert('RGB')
            im.thumbnail((W - 6, H - 6))
            sheet.paste(im, (k % 4 * W + 3, k // 4 * H + 3))
        b = io.BytesIO()
        sheet.save(b, 'WEBP', quality=72)
        r = subprocess.run(['gh', 'api', 'repos/%s/git/blobs' % os.environ['GITHUB_REPOSITORY'], '--input', '-', '--jq', '.sha'],
                           input=json.dumps({'encoding': 'base64', 'content': base64.b64encode(b.getvalue()).decode()}),
                           capture_output=True, text=True)
        print('::notice title=%s::%s %s' % (name, r.stdout.strip() or r.stderr.strip()[:300], ' '.join(os.path.basename(p)[:-4] for p in some)))
    except Exception as e:
        print('::warning title=%s::%s' % (name, e))
