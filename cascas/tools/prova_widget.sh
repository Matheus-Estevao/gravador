#!/bin/bash
# Prova do widget do Ar no emulador: fixa o widget, toca em cada botão (com pressão de 250 ms) e grava a tela.
# Saída: pasta prova-widget/ (vídeo mp4 + prints + dumps). Usa estado falso no cache (sem motor).
set -x
OUT=prova-widget; mkdir -p $OUT
PKG=br.mev.casca.ar
adb install -r teste.apk
adb root; sleep 4; adb wait-for-device
python3 - <<'PY'
import json, html
fav=[{"alvo":23,"modo":"COOL","vent":"1"},{"alvo":26,"modo":"COOL","vent":"1"},{"alvo":16,"modo":"COOL","vent":"HIGH"}]
q={"id":"quarto","ligado":True,"alvo":23,"modo":"COOL","vent":"1","interna":24.6,"min":16,"max":30,"favoritos":fav}
s={"id":"sala","ligado":False,"alvo":25,"modo":"COOL","vent":"AUTO","interna":27.1,"min":16,"max":30,"favoritos":fav}
x="<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n<string name=\"ar\">quarto</string>\n"
for k,v in (("estado_quarto",q),("estado_sala",s)): x+=f'<string name="{k}">{html.escape(json.dumps(v))}</string>\n'
open("/tmp/widget_ar.xml","w").write(x+"</map>\n")
PY
U=$(adb shell stat -c %u /data/data/$PKG | tr -d '\r')
adb shell mkdir -p /data/data/$PKG/shared_prefs
adb push /tmp/widget_ar.xml /data/data/$PKG/shared_prefs/widget_ar.xml
adb shell chown $U:$U /data/data/$PKG/shared_prefs /data/data/$PKG/shared_prefs/widget_ar.xml
adb shell chmod 771 /data/data/$PKG/shared_prefs; adb shell chmod 660 /data/data/$PKG/shared_prefs/widget_ar.xml
adb shell restorecon -R /data/data/$PKG/shared_prefs
adb shell settings put global window_animation_scale 1; adb shell settings put global transition_animation_scale 1; adb shell settings put global animator_duration_scale 1
adb shell input keyevent HOME; sleep 3
adb shell am start -n $PKG/$PKG.FixarWidget; sleep 4
adb exec-out screencap -p > $OUT/00-dialogo.png
adb shell uiautomator dump /sdcard/d.xml; adb pull /sdcard/d.xml $OUT/d-dialogo.xml
# bounds: python3 acha nó por id ou texto e devolve centro
centro() { python3 - "$1" "$2" <<'PY'
import sys,re
f,q=sys.argv[1],sys.argv[2]
for m in re.finditer(r'<node [^>]*>', open(f).read()):
    n=m.group(0)
    rid=re.search(r'resource-id="([^"]*)"',n).group(1); t=re.search(r' text="([^"]*)"',n).group(1)
    if rid.endswith(':id/'+q) or (q.startswith('txt=') and re.fullmatch(q[4:],t,re.I)):
        a=list(map(int,re.findall(r'\d+',re.search(r'bounds="([^"]*)"',n).group(1))))
        print((a[0]+a[2])//2,(a[1]+a[3])//2,a[0],a[1],a[2],a[3]); break
PY
}
read X Y _ < <(centro $OUT/d-dialogo.xml 'txt=(add to home screen|add|adicionar.*)')
[ -n "$X" ] && adb shell input tap $X $Y
sleep 4; adb shell input keyevent HOME; sleep 2
# o widget 4x3 pode ter ido pra outra página: passa as páginas até achar
for pg in 1 2 3 4; do
  adb shell uiautomator dump /sdcard/d.xml; adb pull /sdcard/d.xml $OUT/d-pg$pg.xml
  grep -q "$PKG:id/raiz" $OUT/d-pg$pg.xml && break
  adb shell input swipe 950 1300 130 1300 300; sleep 2
done
adb exec-out screencap -p > $OUT/01-tela.png
toque() { adb shell input tap $1 $2; }   # motionevent separado passa de 400 ms (cada input sobe uma JVM) e vira arrastar
rodada() { # $1 = prefixo
  P=$1
  for pg in 1 2 3 4; do
    adb shell uiautomator dump /sdcard/d.xml; adb pull /sdcard/d.xml $OUT/d-$P.xml
    grep -q "$PKG:id/raiz" $OUT/d-$P.xml && break
    adb shell input swipe 950 1300 130 1300 300; sleep 2
  done
  adb exec-out screencap -p > $OUT/$P-0-inicio.png
  adb shell "screenrecord --time-limit 60 --bit-rate 12000000 /sdcard/$P.mp4" & REC=$!
  sleep 2
  n=1
  for alvo in mais mais menos fav2 fav0 v3 v5 pw pw k10 k4 ic_fundo ic_fundo; do
    read X Y _ < <(centro $OUT/d-$P.xml $alvo)
    if [ -n "$X" ]; then toque $X $Y; sleep 0.12; adb exec-out screencap -p > $OUT/$P-$n-$alvo-a.png; sleep 1.3; adb exec-out screencap -p > $OUT/$P-$n-$alvo-b.png; fi
    n=$((n+1))
  done
  sleep 1; adb shell pkill -INT screenrecord; sleep 3; wait $REC
  adb pull /sdcard/$P.mp4 $OUT/$P.mp4
}
rodada grande
# reduz para 2 fileiras: segura o widget, solta (abre moldura), puxa a alça de cima 1 célula pra baixo
read X Y L T R B < <(centro $OUT/d-grande.xml raiz)
adb shell input motionevent DOWN $X $Y; sleep 1.2; adb shell input motionevent UP $X $Y; sleep 1.5
adb exec-out screencap -p > $OUT/02-moldura.png
adb shell uiautomator dump /sdcard/d.xml; adb pull /sdcard/d.xml $OUT/d-moldura.xml
read HX HY _ < <(centro $OUT/d-moldura.xml widget_resize_top_handle)
[ -z "$HX" ] && HX=$X && HY=$T
H=$(( (B-T)/3 ))
adb shell input swipe $HX $HY $HX $((HY+H+20)) 900; sleep 1.5
adb shell input keyevent BACK; sleep 1; adb shell input keyevent HOME; sleep 2
adb exec-out screencap -p > $OUT/03-compacto.png
rodada compacto
adb exec-out screencap -p > $OUT/99-fim.png
ls -la $OUT
