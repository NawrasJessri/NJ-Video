# NJ-Icon (seit 3.4.2): Quelle icon_source.png -> icon_out/ (Rahmen-Version + Vordergrund für Android).
from PIL import Image, ImageDraw, ImageFilter
import os; os.makedirs('icon_out',exist_ok=True)  # Aufruf: im Scratch-Ordner, danach icon_apply.py
SRC=os.path.join(os.path.dirname(os.path.abspath(__file__)),'icon_source.png')
im=Image.open(SRC).convert('RGBA'); N=im.width
def rr(size,box,rad,ss=4):
    m=Image.new('L',(size*ss,size*ss),0)
    ImageDraw.Draw(m).rounded_rectangle([v*ss for v in box],rad*ss,fill=255)
    return m.resize((size,size),Image.LANCZOS)
# framed (desktop/web): transparent outside outer frame edge
framed=im.copy(); framed.putalpha(rr(N,(16,16,N-16,N-16),285))
framed.save('icon_out/framed_1254.png')
# inner glass content with rounded mask
I0,I1=64,N-64
inner=im.crop((I0,I0,I1,I1)); S=inner.width
inner.putalpha(rr(S,(0,0,S-1,S-1),215))
inner.save('icon_out/inner.png')
# adaptive foreground 432: inner at center 288 (72dp) -> slightly larger (300) so glass fills viewport
def fg(px):
    c=Image.new('RGBA',(px,px),(0,0,0,0)); s=round(px*68/108)
    c.alpha_composite(inner.resize((s,s),Image.LANCZOS),((px-s)//2,(px-s)//2)); return c
fg(432).save('icon_out/fg432.png')
