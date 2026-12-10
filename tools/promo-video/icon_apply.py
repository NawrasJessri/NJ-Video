# NJ-Icon (seit 3.4.2): erst icon_make.py, dann dieses Skript im selben Ordner ausführen.
from PIL import Image, ImageDraw
import os,sys
R='/home/user/NJ-Video/'
fg=Image.open('icon_out/fg432.png'); fr=Image.open('icon_out/framed_1254.png')
BG=(14,42,85,255)
def rs(im,s): return im.resize((s,s),Image.LANCZOS)
dens={'mdpi':1,'hdpi':1.5,'xhdpi':2,'xxhdpi':3,'xxxhdpi':4}
for d,k in dens.items():
    p=R+f'app/src/main/res/mipmap-{d}/'
    rs(fg,round(108*k)).save(p+'ic_launcher_foreground.png',optimize=True)
    s=round(48*k)
    rs(fr,s).save(p+'ic_launcher.png',optimize=True)
    # round legacy: circle of adaptive composite
    c=Image.new('RGBA',(432,432),BG); c.alpha_composite(fg); c=rs(c.crop((72,72,360,360)),s*4)
    m=Image.new('L',(s*4,s*4),0); ImageDraw.Draw(m).ellipse((0,0,s*4-1,s*4-1),fill=255); c.putalpha(m)
    rs(c,s).save(p+'ic_launcher_round.png',optimize=True)
# desktop
D=R+'desktop/src-tauri/icons/'
for f in os.listdir(D):
    if f.endswith('.png'):
        w=Image.open(D+f).size[0]; rs(fr,w).save(D+f,optimize=True)
rs(fr,256).save(D+'icon.ico',sizes=[(16,16),(24,24),(32,32),(48,48),(64,64),(128,128),(256,256)])
for f,s in (('desktop/src/assets/icon.png',None),('docs/assets/icon.png',None),('docs/assets/favicon.png',None)):
    w=Image.open(R+f).size[0]; rs(fr,w).save(R+f,optimize=True)
for s in (16,48,128): rs(fr,s).save(R+f'desktop/browser-extension/icons/{s}.png',optimize=True)
print('ok')
