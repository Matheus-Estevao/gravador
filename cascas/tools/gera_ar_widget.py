#!/usr/bin/env python3
"""Gera os layouts e drawables animados do widget do Ar (casca ar).
Dois tamanhos: compacto (4x2, ar_widget_2) e grande (4x3, ar_widget). Rodar da raiz do repo:
    python3 cascas/tools/gera_ar_widget.py
Animações (tudo nativo de RemoteViews, Android 12+): Switch com bolinha deslizando, RadioButton/CheckBox
com selector em fade (enter/exitFadeDuration), ripple no toque, stateListAnimator que afunda e volta
com overshoot, ViewFlipper no número da temperatura e no nome do cômodo."""
import os
R = os.path.join(os.path.dirname(__file__), '..', 'app', 'src', 'ar', 'res')
NS = 'xmlns:android="http://schemas.android.com/apk/res/android"'

def w(rel, txt):
    p = os.path.join(R, rel); os.makedirs(os.path.dirname(p), exist_ok=True)
    open(p, 'w').write('<?xml version="1.0" encoding="utf-8"?>\n' + txt.strip() + '\n')

FADE_IN, FADE_OUT = 220, 300

def lerp(a, b, t):
    return '#FF' + ''.join('%02X' % round(int(a[i:i+2], 16) + (int(b[i:i+2], 16) - int(a[i:i+2], 16)) * t) for i in (0, 2, 4))

# ---------- animações ----------
def aperto(nome, escala):
    w(f'animator/{nome}.xml', f'''
<selector {NS}>
 <item android:state_pressed="true"><set>
  <objectAnimator android:propertyName="scaleX" android:valueTo="{escala}" android:duration="110" android:interpolator="@android:interpolator/decelerate_quad"/>
  <objectAnimator android:propertyName="scaleY" android:valueTo="{escala}" android:duration="110" android:interpolator="@android:interpolator/decelerate_quad"/>
 </set></item>
 <item><set>
  <objectAnimator android:propertyName="scaleX" android:valueTo="1" android:duration="380" android:interpolator="@android:interpolator/overshoot"/>
  <objectAnimator android:propertyName="scaleY" android:valueTo="1" android:duration="380" android:interpolator="@android:interpolator/overshoot"/>
 </set></item>
</selector>''')
w('anim/w_num_entra.xml', f'''
<set {NS} android:interpolator="@android:interpolator/decelerate_cubic" android:duration="300">
 <alpha android:fromAlpha="0" android:toAlpha="1"/>
 <scale android:fromXScale="1.45" android:toXScale="1" android:fromYScale="1.45" android:toYScale="1" android:pivotX="50%" android:pivotY="50%"/>
</set>''')
w('anim/w_num_sai.xml', f'''
<set {NS} android:interpolator="@android:interpolator/accelerate_quad" android:duration="170">
 <alpha android:fromAlpha="1" android:toAlpha="0"/>
 <scale android:fromXScale="1" android:toXScale="0.6" android:fromYScale="1" android:toYScale="0.6" android:pivotX="50%" android:pivotY="50%"/>
</set>''')
w('anim/w_tit_entra.xml', f'''
<set {NS} android:interpolator="@android:interpolator/decelerate_cubic" android:duration="320">
 <alpha android:fromAlpha="0" android:toAlpha="1"/>
 <translate android:fromYDelta="60%" android:toYDelta="0"/>
</set>''')
w('anim/w_tit_sai.xml', f'''
<set {NS} android:interpolator="@android:interpolator/accelerate_quad" android:duration="180">
 <alpha android:fromAlpha="1" android:toAlpha="0"/>
 <translate android:fromYDelta="0" android:toYDelta="-60%"/>
</set>''')

# ---------- drawables comuns ----------
w('color/w_seg_txt.xml', f'''
<selector {NS}>
 <item android:state_checked="true" android:color="#FFFFFFFF"/>
 <item android:color="#B3EEF2F8"/>
</selector>''')
w('drawable/w_seg_sel.xml', f'''
<ripple {NS} android:color="#38FFFFFF">
 <item android:id="@android:id/mask"><shape><corners android:radius="18dp"/><solid android:color="#FFFFFFFF"/></shape></item>
 <item><selector android:enterFadeDuration="{FADE_IN}" android:exitFadeDuration="{FADE_OUT}">
  <item android:state_pressed="true" android:state_checked="true"><inset android:inset="2.5dp" android:drawable="@drawable/w_seg_on"/></item>
  <item android:state_pressed="true"><inset android:inset="2.5dp"><shape><corners android:radius="16dp"/><solid android:color="#26FFFFFF"/></shape></inset></item>
  <item android:state_checked="true" android:drawable="@drawable/w_seg_on"/>
  <item android:drawable="@drawable/w_seg_off"/>
 </selector></item>
</ripple>''')
# "Afundar" no toque = o disco encolhe e clareia em fade (drawable, sem Animator: o launcher da Samsung
# infla o widget fora da thread principal e stateListAnimator quebra com "Animators may only be run on Looper threads").
w('drawable/w_redondo_toque.xml', f'''
<ripple {NS} android:color="#554AA8FF">
 <item android:id="@android:id/mask"><shape android:shape="oval"><solid android:color="#FFFFFFFF"/></shape></item>
 <item><selector android:enterFadeDuration="90" android:exitFadeDuration="320">
  <item android:state_pressed="true"><inset android:inset="3.5dp"><layer-list>
   <item><shape android:shape="oval"><solid android:color="#2E4AA8FF"/></shape></item>
   <item><shape android:shape="oval"><stroke android:width="1dp" android:color="#554AA8FF"/></shape></item>
  </layer-list></inset></item>
  <item android:drawable="@drawable/w_redondo"/>
 </selector></item>
</ripple>''')
w('drawable/w_chip_toque.xml', f'''
<ripple {NS} android:color="#40FFFFFF">
 <item><selector android:enterFadeDuration="90" android:exitFadeDuration="320">
  <item android:state_pressed="true"><inset android:inset="1.5dp"><shape><corners android:radius="8dp"/><solid android:color="#334AA8FF"/></shape></inset></item>
  <item android:drawable="@drawable/w_chip_mini"/>
 </selector></item>
</ripple>''')
w('drawable/w_ic_toque.xml', f'''
<ripple {NS} android:color="#404AA8FF">
 <item android:id="@android:id/mask"><shape android:shape="oval"><solid android:color="#FFFFFFFF"/></shape></item>
 <item><selector android:enterFadeDuration="90" android:exitFadeDuration="320">
  <item android:state_pressed="true"><inset android:inset="4dp"><shape android:shape="oval"><solid android:color="#1FFFFFFF"/></shape></inset></item>
  <item><shape android:shape="oval"><solid android:color="#00000000"/></shape></item>
 </selector></item>
</ripple>''')
w('drawable/w_icone_sel.xml', f'''
<selector {NS} android:enterFadeDuration="450" android:exitFadeDuration="450">
 <item android:state_checked="true" android:drawable="@drawable/w_icone"/>
 <item android:drawable="@drawable/w_icone_off"/>
</selector>''')
w('drawable/w_barra_bola_off.xml', f'''
<layer-list {NS}>
 <item android:left="3dp" android:top="3dp" android:right="3dp" android:bottom="3dp"><shape android:shape="oval">
  <gradient android:type="radial" android:gradientRadius="12dp" android:centerX="0.38" android:centerY="0.32" android:startColor="#FFB4BCC8" android:endColor="#FF667080"/></shape></item>
</layer-list>''')
for i in range(15):
    cor = lerp('3B8BEA', '7CC4FF', i / 14)
    cant = ''
    if i == 0: cant = '<corners android:topLeftRadius="5dp" android:bottomLeftRadius="5dp"/>'
    if i == 14: cant = '<corners android:topRightRadius="5dp" android:bottomRightRadius="5dp"/>'
    w(f'drawable/w_fill_{i}.xml', f'''
<selector {NS} android:enterFadeDuration="{FADE_IN}" android:exitFadeDuration="{FADE_OUT}">
 <item android:state_checked="true" android:state_enabled="false"><shape>{cant}<solid android:color="#45EEF2F8"/></shape></item>
 <item android:state_checked="true"><shape>{cant}<solid android:color="{cor}"/></shape></item>
 <item><shape>{cant}<solid android:color="#00000000"/></shape></item>
</selector>''')
w('drawable/w_trilho_barra.xml', f'''
<shape {NS}><corners android:radius="5dp"/><solid android:color="#5C000000"/></shape>''')

# ---------- tamanhos ----------
# Obs.: favoritos/ventilador ficam em LinearLayout, NÃO em RadioGroup: o RadioGroup desmarca de novo o mesmo botão
# quando ele é desmarcado e remarcado por código (desliga/liga o ar) e a seleção sumia.
G = dict(suf='g', nome='ar_widget', vidro='w_vidro', padH=14, padV=13, gap=9, ic=56, icIn=30, centroM=12, tit=19, titH=24,
         chip=15, chipH=12, chipV=8, sub=13.5, swH=44, thumbW=40, bola=34, red=56, redTxt=28, barH=30, fillH=9, knob=28,
         barM=12, tempW=50, tempTxt=22, small=20, smallM=8, trPad=4, fav=15, vent=13.5)
P = dict(suf='p', nome='ar_widget_2', vidro='w_vidro_2', padH=11, padV=9, gap=5, ic=44, icIn=24, centroM=9, tit=15.5, titH=19,
         chip=10.5, chipH=9, chipV=5, sub=11.5, swH=34, thumbW=32, bola=28, red=40, redTxt=22, barH=22, fillH=7, knob=22,
         barM=9, tempW=40, tempTxt=18, small=16, smallM=5, trPad=3, fav=12.5, vent=11.5)

def drawables_tam(t):
    s = t['suf']; swW = 2 * t['thumbW']
    ix = (t['thumbW'] - t['bola']) / 2; iy = (t['swH'] - t['bola']) / 2
    def thumb(bola):
        return f'''<layer-list>
   <item><shape><size android:width="{t['thumbW']}dp" android:height="{t['swH']}dp"/><solid android:color="#00000000"/></shape></item>
   <item android:left="{ix}dp" android:right="{ix}dp" android:top="{iy}dp" android:bottom="{iy}dp" android:drawable="@drawable/{bola}"/>
  </layer-list>'''
    w(f'drawable/w_sw_thumb_{s}.xml', f'''
<selector {NS} android:enterFadeDuration="250" android:exitFadeDuration="250">
 <item android:state_checked="true">{thumb('w_bola_on')}</item>
 <item>{thumb('w_bola')}</item>
</selector>''')
    base = f'<shape><size android:width="{swW}dp" android:height="{t["swH"]}dp"/><corners android:radius="{t["swH"]/2}dp"/><solid android:color="#59000000"/></shape>'
    w(f'drawable/w_sw_track_{s}.xml', f'''
<selector {NS} android:enterFadeDuration="320" android:exitFadeDuration="320">
 <item android:state_checked="true"><layer-list>
   <item>{base}</item>
   <item android:left="3dp" android:top="3dp" android:right="3dp" android:bottom="3dp"><shape><corners android:radius="{t["swH"]/2-3}dp"/>
    <gradient android:angle="0" android:startColor="#004AA8FF" android:endColor="#8C4AA8FF"/></shape></item>
  </layer-list></item>
 <item>{base}</item>
</selector>''')
    n = t['icIn']
    w(f'drawable/w_ic_sel_{s}.xml', f'''
<selector {NS} android:enterFadeDuration="450" android:exitFadeDuration="450">
 <item android:state_checked="true"><layer-list><item android:width="{n}dp" android:height="{n}dp" android:drawable="@drawable/w_ic_split"/></layer-list></item>
 <item><layer-list><item android:width="{n}dp" android:height="{n}dp" android:drawable="@drawable/w_ic_split_off"/></layer-list></item>
</selector>''')
    k = t['knob']
    w(f'drawable/w_knob_{s}.xml', f'''
<selector {NS} android:enterFadeDuration="200" android:exitFadeDuration="260">
 <item android:state_checked="true" android:state_enabled="false"><layer-list><item android:width="{k}dp" android:height="{k}dp" android:drawable="@drawable/w_barra_bola_off"/></layer-list></item>
 <item android:state_checked="true"><layer-list><item android:width="{k}dp" android:height="{k}dp" android:drawable="@drawable/w_barra_bola"/></layer-list></item>
 <item><layer-list><item android:width="{k}dp" android:height="{k}dp"><shape><solid android:color="#00000000"/></shape></item></layer-list></item>
</selector>''')

CB = 'android:minWidth="0dp" android:minHeight="0dp" android:padding="0dp" android:button="@null"'

def layout(t):
    s = t['suf']
    def seg(i, txt, tam, ident):
        return f'''                <RadioButton android:id="@+id/{ident}" android:layout_width="0dp" android:layout_height="match_parent" android:layout_weight="1" {CB}
                    android:gravity="center" android:textSize="{tam}sp" android:maxLines="1" android:textColor="@color/w_seg_txt" android:includeFontPadding="false"
                    android:background="@drawable/w_seg_sel" android:text="{txt}"/>'''
    fills = '\n'.join(f'''                    <CheckBox android:id="@+id/f{i}" android:layout_width="0dp" android:layout_height="match_parent" android:layout_weight="1" {CB}
                        android:background="@drawable/w_fill_{i}" android:clickable="false" android:focusable="false" android:importantForAccessibility="no"/>''' for i in range(15))
    knobs = '\n'.join(f'''                    <RadioButton android:id="@+id/k{i}" android:layout_width="0dp" android:layout_height="match_parent" android:layout_weight="1" {CB}
                        android:background="@null" android:foreground="@drawable/w_knob_{s}" android:foregroundGravity="center"/>''' for i in range(15))
    tit = lambda i: f'''                        <TextView android:id="@+id/titulo{i}" android:layout_width="wrap_content" android:layout_height="wrap_content" android:text="Quarto"
                            android:textSize="{t['tit']}sp" android:fontFamily="sans-serif-medium" android:textColor="#FFEEF2F8" android:includeFontPadding="false"/>'''
    tmp = lambda i: f'''                <TextView android:id="@+id/temp{i}" android:layout_width="match_parent" android:layout_height="wrap_content" android:gravity="center"
                    android:textSize="{t['tempTxt']}sp" android:fontFamily="sans-serif-medium" android:textColor="#FFEEF2F8" android:includeFontPadding="false" android:text="--°"/>'''
    favs = '\n'.join(seg(i, '--°', t['fav'], f'fav{i}') for i in range(3))
    vents = '\n'.join(seg(i, x, t['vent'], f'v{i}') for i, x in enumerate(['1%', 'Sil.', 'Baixa', 'Média', 'Alta', 'Máx']))
    xml = f'''
<!-- GERADO por cascas/tools/gera_ar_widget.py: editar lá, não aqui -->
<FrameLayout {NS} android:id="@+id/raiz"
    android:layout_width="match_parent" android:layout_height="match_parent">
    <ImageView android:layout_width="match_parent" android:layout_height="match_parent" android:scaleType="fitXY" android:src="@drawable/{t['vidro']}"/>
    <LinearLayout android:layout_width="match_parent" android:layout_height="match_parent" android:orientation="vertical" android:clipChildren="false"
        android:paddingStart="{t['padH']}dp" android:paddingEnd="{t['padH']}dp" android:paddingTop="{t['padV']}dp" android:paddingBottom="{t['padV']}dp">
        <!-- topo: ícone (toque troca Quarto/Sala), nome, chave -->
        <LinearLayout android:layout_width="match_parent" android:layout_height="0dp" android:layout_weight="1" android:orientation="horizontal" android:gravity="center_vertical" android:clipChildren="false">
            <FrameLayout android:id="@+id/ic_fundo" android:layout_width="{t['ic']}dp" android:layout_height="{t['ic']}dp" android:foreground="@drawable/w_ic_toque">
                <CheckBox android:id="@+id/ic_estado" android:layout_width="match_parent" android:layout_height="match_parent" {CB}
                    android:background="@drawable/w_icone_sel" android:foreground="@drawable/w_ic_sel_{s}" android:foregroundGravity="center"
                    android:clickable="false" android:focusable="false" android:duplicateParentState="false"/>
            </FrameLayout>
            <LinearLayout android:id="@+id/centro" android:layout_width="0dp" android:layout_height="wrap_content" android:layout_weight="1" android:layout_marginStart="{t['centroM']}dp" android:orientation="vertical">
                <LinearLayout android:layout_width="wrap_content" android:layout_height="wrap_content" android:orientation="horizontal" android:gravity="center_vertical">
                    <ViewFlipper android:id="@+id/titulo" android:layout_width="wrap_content" android:layout_height="{t['titH']}dp" android:measureAllChildren="true"
                        android:inAnimation="@anim/w_tit_entra" android:outAnimation="@anim/w_tit_sai">
{tit(0)}
{tit(1)}
                    </ViewFlipper>
                    <TextView android:id="@+id/outro" android:layout_width="wrap_content" android:layout_height="wrap_content" android:layout_marginStart="8dp" android:text="⇄ Sala"
                        android:background="@drawable/w_chip_toque"
                        android:paddingStart="{t['chipH']}dp" android:paddingEnd="{t['chipH']}dp" android:paddingTop="{t['chipV']}dp" android:paddingBottom="{t['chipV']}dp"
                        android:textSize="{t['chip']}sp" android:textColor="#D9EEF2F8" android:includeFontPadding="false"/>
                </LinearLayout>
                <TextView android:id="@+id/sub" android:layout_width="wrap_content" android:layout_height="wrap_content" android:layout_marginTop="3dp"
                    android:textSize="{t['sub']}sp" android:textColor="#9EEEF2F8" android:maxLines="1" android:includeFontPadding="false" android:text="Carregando"/>
            </LinearLayout>
            <Switch android:id="@+id/pw" android:layout_width="wrap_content" android:layout_height="wrap_content" android:minWidth="0dp" android:minHeight="0dp" android:padding="0dp"
                android:background="@null" android:text="" android:textOn="" android:textOff="" android:showText="false" android:switchPadding="0dp"
                android:switchMinWidth="{2 * t['thumbW']}dp" android:thumb="@drawable/w_sw_thumb_{s}" android:track="@drawable/w_sw_track_{s}"
                android:thumbTint="#FFFFFFFF" android:thumbTintMode="multiply" android:trackTint="#FFFFFFFF" android:trackTintMode="multiply"/>
        </LinearLayout>
        <!-- barra de temperatura (toque na barra escolhe a temperatura) -->
        <LinearLayout android:layout_width="match_parent" android:layout_height="0dp" android:layout_weight="1" android:layout_marginTop="{t['gap']}dp" android:orientation="horizontal" android:gravity="center_vertical" android:clipChildren="false">
            <TextView android:id="@+id/menos" android:layout_width="{t['red']}dp" android:layout_height="{t['red']}dp" android:background="@drawable/w_redondo_toque" android:gravity="center"
                android:text="−" android:textSize="{t['redTxt']}sp" android:fontFamily="sans-serif-light" android:textColor="#FFEEF2F8" android:includeFontPadding="false"/>
            <FrameLayout android:layout_width="0dp" android:layout_height="{t['barH']}dp" android:layout_weight="1" android:layout_marginStart="{t['barM']}dp" android:layout_marginEnd="{t['barM']}dp" android:clipChildren="false">
                <LinearLayout android:layout_width="match_parent" android:layout_height="{t['fillH']}dp" android:layout_gravity="center_vertical" android:orientation="horizontal"
                    android:background="@drawable/w_trilho_barra">
{fills}
                </LinearLayout>
                <LinearLayout android:layout_width="match_parent" android:layout_height="match_parent" android:orientation="horizontal" android:clipChildren="false">
{knobs}
                </LinearLayout>
            </FrameLayout>
            <ViewFlipper android:id="@+id/temp" android:layout_width="{t['tempW']}dp" android:layout_height="wrap_content" android:layout_marginEnd="8dp" android:measureAllChildren="true"
                android:inAnimation="@anim/w_num_entra" android:outAnimation="@anim/w_num_sai" android:clipChildren="false">
{tmp(0)}
{tmp(1)}
            </ViewFlipper>
            <TextView android:id="@+id/mais" android:layout_width="{t['red']}dp" android:layout_height="{t['red']}dp" android:background="@drawable/w_redondo_toque" android:gravity="center"
                android:text="+" android:textSize="{t['redTxt']}sp" android:fontFamily="sans-serif-light" android:textColor="#FF6CCBFF" android:includeFontPadding="false"/>
        </LinearLayout>
        <!-- favoritos -->
        <LinearLayout android:layout_width="match_parent" android:layout_height="0dp" android:layout_weight="1" android:layout_marginTop="{t['gap']}dp" android:orientation="horizontal" android:gravity="center_vertical">
            <ImageView android:layout_width="{t['small']}dp" android:layout_height="{t['small']}dp" android:layout_marginEnd="{t['smallM']}dp" android:src="@drawable/w_ic_estrela"/>
            <LinearLayout android:layout_width="0dp" android:layout_height="match_parent" android:layout_weight="1" android:orientation="horizontal"
                android:background="@drawable/w_trilho" android:padding="{t['trPad']}dp">
{favs}
            </LinearLayout>
        </LinearLayout>
        <!-- ventilador -->
        <LinearLayout android:layout_width="match_parent" android:layout_height="0dp" android:layout_weight="1" android:layout_marginTop="{t['gap']}dp" android:orientation="horizontal" android:gravity="center_vertical">
            <ImageView android:layout_width="{t['small']}dp" android:layout_height="{t['small']}dp" android:layout_marginEnd="{t['smallM']}dp" android:src="@drawable/w_ic_vent"/>
            <LinearLayout android:layout_width="0dp" android:layout_height="match_parent" android:layout_weight="1" android:orientation="horizontal"
                android:background="@drawable/w_trilho" android:padding="{t['trPad']}dp">
{vents}
            </LinearLayout>
        </LinearLayout>
    </LinearLayout>
</FrameLayout>'''
    w(f"layout/{t['nome']}.xml", xml)

for t in (G, P):
    drawables_tam(t); layout(t)
print('ok')
