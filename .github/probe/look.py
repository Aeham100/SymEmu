import sys
from PIL import Image
i = Image.open(sys.argv[1]).convert('RGB').crop((60, 100, 560, 800)); d = list(i.getdata())
print('LOOK %-34s blue %3d%% black %3d%%' % (sys.argv[2], 100 * sum(b > 200 and r < 60 for r, g, b in d) // len(d), 100 * sum(max(p) < 12 for p in d) // len(d)), flush=True)
