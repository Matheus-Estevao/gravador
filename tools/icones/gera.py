import math, cairosvg, sys, os
LG="#E3E7EE"; W="#F4F6FA"; DK="#0F1115"; MID="#C3CAD6"
def rr(x,y,w,h,r):
    r=min(r,w/2,h/2)
    return (f"M{x+r} {y}h{w-2*r}a{r} {r} 0 0 1 {r} {r}v{h-2*r}a{r} {r} 0 0 1 -{r} {r}"
            f"h-{w-2*r}a{r} {r} 0 0 1 -{r} -{r}v-{h-2*r}a{r} {r} 0 0 1 {r} -{r}z")
def ci(cx,cy,r): return f"M{cx-r} {cy}a{r} {r} 0 1 0 {2*r} 0a{r} {r} 0 1 0 -{2*r} 0z"
F=lambda c,d,a=1:("f",c,d,a,0)
S=lambda c,d,w,a=1:("s",c,d,a,w)
def gravador(A,A2):
    E=[S(LG,"M150 214 V222 Q150 336 256 336 Q362 336 362 222 V214",30),
       F(LG,rr(241,336,30,64,10)),F(LG,rr(170,394,172,32,16)),
       F(A,rr(190,64,132,224,66)),
       F(A2,"M190 176 h132 v46 a66 66 0 0 1 -132 0 z"),
       F(W,rr(214,112,84,14,7),.85),F(W,rr(214,144,84,14,7),.85),F(W,rr(214,176-0,84,14,7),.0)]
    return E
def ar(A,A2):
    return [F(W,rr(84,138,344,140,38)),
            F(MID,rr(116,236,280,20,10)),
            F(A,ci(372,180,11)),F(LG,rr(300,174,50,12,6)),
            S(A,"M172 308 C156 338 192 360 176 396",24),
            S(A,"M256 308 C240 338 276 360 260 396",24),
            S(A,"M340 308 C324 338 360 360 344 396",24)]
def cam(A,A2):
    return [S(LG,"M300 250 L344 318 H398",30),
            F(LG,rr(392,272,36,92,16)),
            F(W,rr(134,150,262,118,44)),
            F(LG,rr(118,128,300,42,21)),
            F(LG,ci(170,212,58)),F(A,ci(170,212,40)),F(DK,ci(170,212,20)),
            F(W,ci(160,202,7),.9),F(A,ci(366,232,10))]
def caixa(A,A2):
    return [F(LG,rr(150,372,52,36,12)),F(LG,rr(310,372,52,36,12)),
            F(LG,rr(108,92,296,292,46)),
            F(A,rr(138,122,236,232,30)),
            F(A2,rr(122,150,14,44,7)),F(A2,rr(122,282,14,44,7)),
            S(W,"M244 238 L244 150 M244 238 L168 282 M244 238 L320 282",16),F(W,ci(244,150,14)),F(W,ci(168,282,14)),F(W,ci(320,282,14)),
            F(W,ci(244,238,58)),
            S(A2,"M244 196 V176 M244 280 V300 M202 238 H182 M286 238 H306",0.01),
            F(A,ci(244,238,24)),F(A2,ci(244,238,10)),
            F(W,rr(346,206,0.01,0.01,0),0)]
def pc(A,A2):
    return [F(LG,"M228 326 L284 326 L296 382 L216 382 Z"),F(LG,rr(180,374,152,30,15)),
            F(W,rr(84,104,344,230,32)),
            F(A,rr(106,126,300,186,16)),
            F(W,"M106 126 h300 v70 L106 262 z",.10),
            F(W,"M232 164 L232 268 L258 244 L276 284 L296 275 L278 236 L312 236 Z")]
def gimbal(A,A2):
    return None
ICONES={"grav":(gravador,"#FFB547","#F08F1A"),"ar":(ar,"#4AA8FF","#2F7FE0"),
        "cam":(cam,"#FF6B5A","#D9443A"),"caixa":(caixa,"#34D399","#13A574"),
        "pc":(pc,"#9B8CFF","#6E5CF0")}
ESCALA={"grav":0.125,"ar":0.13,"cam":0.13,"caixa":0.13,"pc":0.13}
CENTRO={"grav":(256,245),"ar":(256,267),"cam":(272,252),"caixa":(256,250),"pc":(256,254)}
def svg_el(e):
    t,c,d,a,w=e
    if t=="f": return f'<path fill="{c}" fill-opacity="{a}" d="{d}"/>'
    return f'<path fill="none" stroke="{c}" stroke-opacity="{a}" stroke-width="{w}" stroke-linecap="round" stroke-linejoin="round" d="{d}"/>'
def vec_el(e):
    t,c,d,a,w=e
    if t=="f": return f'<path android:fillColor="{c}" android:fillAlpha="{a}" android:pathData="{d}"/>'
    return f'<path android:strokeColor="{c}" android:strokeAlpha="{a}" android:strokeWidth="{w}" android:strokeLineCap="round" android:strokeLineJoin="round" android:pathData="{d}"/>'
def elems(k):
    f,A,A2=ICONES[k]; return [e for e in f(A,A2) if not (e[3]==0 or (e[0]=="s" and e[4]<1))]
def tr(k):
    s=ESCALA[k]; cx,cy=CENTRO[k]; return s, 54-cx*s, 54-cy*s
def vector(k):
    s,tx,ty=tr(k)
    body="\n".join(vec_el(e) for e in elems(k))
    return ('<?xml version="1.0" encoding="utf-8"?>\n<!-- 08/12: simbolo cheio no estilo do icone do Gimbal (objeto claro + cor do app). Gerado por icones/gera.py. -->\n'
     '<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n'
     f'<group android:translateX="{tx:.2f}" android:translateY="{ty:.2f}" android:scaleX="{s}" android:scaleY="{s}">\n{body}\n</group></vector>\n')
def svg108(k, fundo=("#1F2838","#0D121B")):
    s,tx,ty=tr(k)
    body="".join(svg_el(e) for e in elems(k))
    return body, (s,tx,ty)
