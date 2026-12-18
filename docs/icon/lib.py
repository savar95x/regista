"""Rendering helpers for make.py: draw a mark on the tile, size it to the launcher, centre it by eye."""
import subprocess
from PIL import Image
BG="#121A2A"; W=8.2  # tile colour (res/values/colors.xml icon_bg) and stroke width
def render(inner, name, s, px=300):
    v=f'''<svg xmlns="http://www.w3.org/2000/svg" viewBox="19 19 70 70" width="{px}" height="{px}">
<defs><clipPath id="c"><rect x="19" y="19" width="70" height="70" rx="24"/></clipPath></defs><g clip-path="url(#c)"><rect width="108" height="108" fill="{BG}"/>
<g transform="translate(54 54) scale({s}) translate(-54 -54)">{inner}</g></g></svg>'''
    open(name+".svg","w").write(v); subprocess.run(["rsvg-convert",name+".svg","-o",name+".png"],check=True)
    im=Image.open(name+".png").convert('RGBA'); p=im.load(); k=px/180
    pts=[(x,y) for y in range(px) for x in range(px) if p[x,y][3]>0 and max(p[x,y][:3])>120]
    xs=[a for a,_ in pts]; ys=[b for _,b in pts]
    return name+".png", f"{(max(xs)-min(xs)+1)/k:.0f}x{(max(ys)-min(ys)+1)/k:.0f} · {len(pts)/k/k:.0f}", pts
def fit(inner, target=79):
    lo,hi=0.4,1.2
    for _ in range(12):
        s=(lo+hi)/2; _,m,_p=render(inner,"tmp_fit",s,px=180)
        w,h=map(int,m.split(" ")[0].split("x"))
        if max(w,h)>target: hi=s
        else: lo=s
    return lo
def optical(inner, s, amount=0.5):
    _f,_m,pts=render(inner,"tmp_opt",s,px=360)
    xs=[a for a,_ in pts]; ys=[b for _,b in pts]
    bx=(min(xs)+max(xs))/2; by=(min(ys)+max(ys))/2; mx=sum(xs)/len(xs); my=sum(ys)/len(ys)
    k=360/70*s
    return f'<g transform="translate({(180-(bx+(mx-bx)*amount))/k:.3f} {(180-(by+(my-by)*amount))/k:.3f})">{inner}</g>'
