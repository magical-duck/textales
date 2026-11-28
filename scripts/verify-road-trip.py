from pathlib import Path
import json, sqlite3, math, subprocess
root=Path(__file__).resolve().parents[1]
out=root/'reports/road-trip-check';out.mkdir(exist_ok=True)
route=json.loads((root/'reports/road-trip-live-route.json').read_text())['routes'][0]
def distance(a,b):
    la,lb=map(math.radians,[a[1],b[1]]);dlat=lb-la;dlon=math.radians(b[0]-a[0]);h=math.sin(dlat/2)**2+math.cos(la)*math.cos(lb)*math.sin(dlon/2)**2
    return 6371000*2*math.asin(math.sqrt(min(1,h)))
lines=[];time=0
for leg in route['legs']:
    for step in leg['steps']:
        coords=step['geometry']['coordinates'];lengths=[0]+[distance(a,b) for a,b in zip(coords,coords[1:])];total=sum(lengths);along=0
        for p,length in zip(coords,lengths):
            along+=length;lines.append(f'{p[1]}\t{p[0]}\t{time+(step["duration"]*along/total if total else 0)}')
        time+=step['duration']
(out/'points.tsv').write_text('\n'.join(lines))
with sqlite3.connect(root/'android/app/src/main/assets/markers.sqlite') as db:
    rows=db.execute('select id,lat,lon,title from markers where eligible=1').fetchall()
(out/'markers.tsv').write_text('\n'.join(f'{r[0]}\t{r[1]}\t{r[2]}\t{r[3].replace(chr(9)," ")}' for r in rows),encoding='utf-8')
jdk=next((root/'.tools/jdk').iterdir())/'bin'
sources=[str(root/'android/app/src/main/java/org/pasttracks'/name) for name in ['TourEngine.java','RoutePlanner.java']]
subprocess.run([str(jdk/'javac.exe'),'-encoding','UTF-8','-d',str(out),*sources,str(root/'scripts/RouteLiveCheck.java')],check=True)
subprocess.run([str(jdk/'java.exe'),'-cp',str(out),'RouteLiveCheck',str(out)],check=True)
