#!/usr/bin/env python3
"""Small copies of the given pictures as git blobs of this repository, their SHAs as annotations of the run: readable through
the API (git/blobs/SHA) without the artifact. Blobs belong to no commit and GitHub removes them in time."""
import base64, io, json, os, subprocess, sys
from PIL import Image
for p in sys.argv[1:]:
    name = os.path.basename(p)
    try:
        im = Image.open(p).convert('RGB')
        im.thumbnail((720, 1480))
        b = io.BytesIO()
        im.save(b, 'WEBP', quality=80)
        r = subprocess.run(['gh', 'api', 'repos/%s/git/blobs' % os.environ['GITHUB_REPOSITORY'], '--input', '-', '--jq', '.sha'],
                           input=json.dumps({'encoding': 'base64', 'content': base64.b64encode(b.getvalue()).decode()}),
                           capture_output=True, text=True)
        print('::notice title=%s::%s' % (name, r.stdout.strip() or r.stderr.strip()[:300]))
    except Exception as e:
        print('::warning title=%s::%s' % (name, e))
