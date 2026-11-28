from pathlib import Path
import sys, io, zipfile, sqlite3, json, math, subprocess, wave
ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/'.tools/video'))
import shapefile, imageio_ffmpeg
import numpy as np
from PIL import Image, ImageDraw

OUT=ROOT/'outputs/texas-marker-video'
W,H,S,FPS=1920,1080,2,30
with zipfile.ZipFile(OUT/'state-boundaries.zip') as z:
    stem='cb_2024_us_state_500k'
    reader=shapefile.Reader(shp=io.BytesIO(z.read(stem+'.shp')),shx=io.BytesIO(z.read(stem+'.shx')),dbf=io.BytesIO(z.read(stem+'.dbf')))
    shape=next(r.shape for r in reader.iterShapeRecords() if r.record.as_dict()['STUSPS']=='TX')

cos=math.cos(math.radians(31))
xy=np.array([(lon*cos,-lat) for lon,lat in shape.points])
low=xy.min(axis=0);high=xy.max(axis=0)
scale=min((W-240)/(high[0]-low[0]),(H-130)/(high[1]-low[1]))
offset=np.array([(W-(high[0]-low[0])*scale)/2,(H-(high[1]-low[1])*scale)/2])
def project(lon,lat): return (np.array([lon*cos,-lat])-low)*scale+offset

base=Image.new('RGB',(W*S,H*S),'#F8FAFC');draw=ImageDraw.Draw(base)
mask=Image.new('L',(W,H));md=ImageDraw.Draw(mask)
parts=list(shape.parts)+[len(shape.points)]
for a,b in zip(parts,parts[1:]):
    ring=[tuple(project(*p)) for p in shape.points[a:b]]
    md.polygon(ring,fill=255)
    big=[(round(x*S),round(y*S)) for x,y in ring]
    draw.polygon(big,fill='#E4EBF2')
    draw.line(big+[big[0]],fill='#173652',width=3*S,joint='curve')

with sqlite3.connect(ROOT/'android/app/src/main/assets/markers.sqlite') as db:
    rows=db.execute('select id,title,lat,lon from markers where eligible=1 order by id').fetchall()
candidates=[]
for row in rows:
    x,y=project(row[3],row[2]);r=6
    if all(0<=int(x+dx)<W and 0<=int(y+dy)<H and mask.getpixel((int(x+dx),int(y+dy))) for dx,dy in [(0,0),(r,0),(-r,0),(0,r),(0,-r)]):
        candidates.append((row,float(x),float(y)))
positions=np.array([(c[1],c[2]) for c in candidates])
# Random catalog sampling preserves natural regional concentrations. Only reject
# immediately overlapping dots, rather than maximizing statewide separation.
rng=np.random.default_rng(20261011);chosen=[]
for index in rng.permutation(len(positions)):
    if chosen and np.min(((positions[chosen]-positions[index])**2).sum(axis=1))<10**2:continue
    chosen.append(int(index))
    if len(chosen)==300:break
rng.shuffle(chosen)
points=[candidates[i] for i in chosen]
assert len({p[0][0] for p in points})==300
(OUT/'marker-locations.json').write_text(json.dumps([{'atlas_id':p[0][0],'title':p[0][1],'latitude':p[0][2],'longitude':p[0][3]} for p in points],indent=2),encoding='utf-8')

ffmpeg=imageio_ffmpeg.get_ffmpeg_exe()
def frame(progress):
    image=base.copy();d=ImageDraw.Draw(image)
    for i,(_,x,y) in enumerate(points):
        # All 300 markers settle before the final hold; no blinking or disappearing dots.
        age=(progress-i/300)/.032
        if age<=0:continue
        ease=min(1,age);ease=1-(1-ease)**3
        radius=4.4*S*ease;cx=x*S;cy=y*S
        d.ellipse((cx-radius,cy-radius,cx+radius,cy+radius),fill='#C82F40',outline='#FFFFFF',width=max(1,round(.75*S*ease)))
    return image.resize((W,H),Image.Resampling.LANCZOS)

for duration in (5,7):
    target=OUT/f'texas-300-markers-{duration}s-popping.mp4'
    rate=48000;audio=np.zeros(duration*rate);sound_rng=np.random.default_rng(71)
    for i in range(300):
        # Match each pop to the first video frame showing its marker.
        onset=math.floor((.15+(i/300)*(duration-.85)/1.033)*FPS)+1
        start=round(onset/FPS*rate)
        t=np.arange(round(.055*rate))/rate
        frequency=sound_rng.uniform(550,950)
        phase=2*np.pi*frequency*.014*(1-np.exp(-t/.014))
        pop=np.sin(phase)*np.exp(-t/.011)*(1-np.exp(-t/.0007))
        pop+=sound_rng.normal(0,.045,len(t))*np.exp(-t/.003)
        end=min(len(audio),start+len(pop));audio[start:end]+=pop[:end-start]
    audio*=.65/max(1,np.max(np.abs(audio)))
    sound=OUT/f'pops-{duration}s.wav'
    with wave.open(str(sound),'wb') as wav:
        wav.setnchannels(1);wav.setsampwidth(2);wav.setframerate(rate)
        wav.writeframes((audio*32767).astype('<i2').tobytes())
    command=[ffmpeg,'-y','-f','rawvideo','-vcodec','rawvideo','-pix_fmt','rgb24','-s',f'{W}x{H}','-r',str(FPS),'-i','-','-i',str(sound),'-c:a','aac','-b:a','160k','-c:v','libx264','-preset','fast','-crf','18','-pix_fmt','yuv420p','-movflags','+faststart',str(target)]
    with (OUT/f'encode-{duration}s.log').open('wb') as log:
        process=subprocess.Popen(command,stdin=subprocess.PIPE,stderr=log)
        frames=duration*FPS
        for n in range(frames):
            progress=max(0,(n/FPS-.15)/(duration-.85))*1.033
            process.stdin.write(frame(progress).tobytes())
        process.stdin.close()
        if process.wait()!=0:raise RuntimeError('Video encoding failed')
    print(f'{target.name}: {frames} frames, {target.stat().st_size} bytes',flush=True)
frame(1.04).save(OUT/'texas-300-markers-final.png')
contact=Image.new('RGB',(1280,720),'white')
for i,p in enumerate([0,.33,.67,1.04]):contact.paste(frame(p).resize((640,360)),((i%2)*640,(i//2)*360))
contact.save(OUT/'animation-contact-sheet.png')
(OUT/'README.txt').write_text('1920 x 1080, 30 fps, H.264 MP4 with synthesized synchronized popping audio. Updated files end in -popping.mp4; original silent videos retained. Exactly 300 distinct historical-marker locations from the supplied Texas Historical Commission catalog, randomly sampled with only a small overlap exclusion to preserve regional clusters. Texas boundary: U.S. Census Bureau 2024 cartographic boundary, 1:500,000. Source: https://www2.census.gov/geo/tiger/GENZ2024/shp/cb_2024_us_state_500k.zip\n5-second and 7-second versions provided because the request specified both durations.\n')
