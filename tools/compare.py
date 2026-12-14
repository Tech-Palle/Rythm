from PIL import Image
import sys, os

# Usage: python tools/compare.py <reference_png> <render_png> <out_prefix>
# Produces side-by-side and 50% overlay.
ref_path, render_path, out_prefix = sys.argv[1], sys.argv[2], sys.argv[3]
ref = Image.open(ref_path).convert('RGBA')
render = Image.open(render_path).convert('RGBA')

# scale reference to render height
if ref.height != render.height:
    new_w = int(ref.width * render.height / ref.height)
    ref = ref.resize((new_w, render.height), Image.LANCZOS)

# pad to same width
w = max(ref.width, render.width)
h = render.height
def pad(img):
    canvas = Image.new('RGBA', (w, h), (0,0,0,255))
    canvas.paste(img, ((w-img.width)//2, 0))
    return canvas
refp = pad(ref)
renderp = pad(render)

side = Image.new('RGBA', (w*2, h), (0,0,0,255))
side.paste(refp, (0,0))
side.paste(renderp, (w,0))
side.convert('RGB').save(out_prefix + '-side.png')

overlay = Image.blend(refp, renderp, 0.5)
overlay.convert('RGB').save(out_prefix + '-overlay.png')
print('wrote', out_prefix + '-side.png', out_prefix + '-overlay.png')
