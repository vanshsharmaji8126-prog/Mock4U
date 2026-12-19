import base64, io, os, re
from PIL import Image
base = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'web') + '/'

def datauri(path, maxw, q=82):
    im = Image.open(base + path).convert('RGB')
    if im.width > maxw:
        im = im.resize((maxw, int(im.height * maxw / im.width)), Image.LANCZOS)
    buf = io.BytesIO()
    im.save(buf, 'JPEG', quality=q, optimize=True)
    return 'data:image/jpeg;base64,' + base64.b64encode(buf.getvalue()).decode()

def logo_uri(path):
    full = base + path
    if not os.path.exists(full):
        return None
    if path.endswith('.svg'):
        return 'data:image/svg+xml;base64,' + base64.b64encode(open(full,'rb').read()).decode()
    im = Image.open(full).convert('RGBA')
    if max(im.size) > 160:
        im.thumbnail((160, 160), Image.LANCZOS)
    buf = io.BytesIO()
    im.save(buf, 'PNG', optimize=True)
    return 'data:image/png;base64,' + base64.b64encode(buf.getvalue()).decode()

html = open(base + 'index.html', encoding='utf-8').read()
css = open(base + 'styles.css', encoding='utf-8').read()
js = open(base + 'app.js', encoding='utf-8').read()
cfg = open(base + 'firebase-config.js', encoding='utf-8').read()
cfg = cfg.replace('export const firebaseConfig', 'const firebaseConfig')
js = js.replace("import { firebaseConfig } from './firebase-config.js';", cfg)
dbcfg = open(base + 'dbbyte-config.js', encoding='utf-8').read().replace('export const DBBYTE_WORKER_URL', 'const DBBYTE_WORKER_URL')
js = js.replace("import { DBBYTE_WORKER_URL } from './dbbyte-config.js';", dbcfg)
js = js.replace('./founder.png', datauri('founder.png', 1100))
js = js.replace('./founder-small.jpg', datauri('founder-small.jpg', 360))
for name in ['ssc', 'indian-railways', 'ibps', 'sbi', 'indian-army', 'up-police']:
    for ext in ['png', 'svg', 'jpg', 'jpeg', 'webp']:
        rel = f'assets/logos/{name}.{ext}'
        uri = logo_uri(rel)
        if uri:
            js = js.replace(rel, uri)
            break
html = html.replace('<link rel="stylesheet" href="./styles.css" />', '<style>\n' + css + '\n</style>')
html = html.replace('<link rel="icon" href="./mock4u-icon.png" />',
                    '<link rel="icon" href="' + datauri('mock4u-icon.png', 96, 80) + '" />')
html = re.sub(r'\s*<link rel="manifest"[^>]*>', '', html)
html = re.sub(r'\s*<link rel="apple-touch-icon"[^>]*>', '', html)
html = html.replace('<script type="module" src="./app.js"></script>',
                    '<script type="module">\n' + js + '\n</script>')
html = re.sub(r"<script>if\('serviceWorker'.*?</script>", '', html, flags=re.S)
out = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'Mock4U-Final.html')
open(out, 'w', encoding='utf-8').write(html)
print(out, len(html))
