"""Resize tool/icon_master.png into Android mipmaps and the iOS AppIcon set."""
import json, os
from PIL import Image
here = os.path.dirname(os.path.abspath(__file__))
root = os.path.dirname(here)
m = Image.open(os.path.join(here, 'icon_master.png')).convert('RGB')
for d, s in {'mdpi': 48, 'hdpi': 72, 'xhdpi': 96, 'xxhdpi': 144, 'xxxhdpi': 192}.items():
    p = os.path.join(root, 'android/app/src/main/res/mipmap-' + d)
    os.makedirs(p, exist_ok=True)
    m.resize((s, s), Image.LANCZOS).save(os.path.join(p, 'ic_launcher.png'))
ios = os.path.join(root, 'ios/Runner/Assets.xcassets/AppIcon.appiconset')
c = json.load(open(os.path.join(ios, 'Contents.json')))
for im in c['images']:
    w = float(im['size'].split('x')[0]) * int(im['scale'].rstrip('x'))
    m.resize((int(w), int(w)), Image.LANCZOS).save(os.path.join(ios, im['filename']))
