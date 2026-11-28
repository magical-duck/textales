from pathlib import Path
import sys,json
ROOT=Path(__file__).resolve().parents[1];sys.path.insert(0,str(ROOT/'.tools/video'))
import imageio_ffmpeg,numpy as np
OUT=ROOT/'outputs/texas-marker-video'
report=[]
for seconds in (5,7):
    reader=imageio_ffmpeg.read_frames(str(OUT/f'texas-300-markers-{seconds}s-popping.mp4'),pix_fmt='rgb24')
    metadata=next(reader);count=0;last=None
    for pixels in reader:count+=1;last=pixels
    assert count==seconds*30 and metadata['size']==(1920,1080)
    frame=np.frombuffer(last,dtype=np.uint8).reshape(1080,1920,3)
    red=(frame[:,:,0]>150)&(frame[:,:,1]<110)&(frame[:,:,2]<130)
    components=0
    for y,x in zip(*np.where(red)):
        if not red[y,x]:continue
        components+=1;stack=[(int(y),int(x))];red[y,x]=False
        while stack:
            a,b=stack.pop()
            for dy,dx in [(0,1),(0,-1),(1,0),(-1,0)]:
                ay,bx=a+dy,b+dx
                if 0<=ay<1080 and 0<=bx<1920 and red[ay,bx]:red[ay,bx]=False;stack.append((ay,bx))
    assert components==300,components
    report.append({'file':f'texas-300-markers-{seconds}s-popping.mp4','seconds':metadata['duration'],'frames':count,'red_markers_in_decoded_final_frame':components,'dimensions':metadata['size']})
(OUT/'verification-popping.json').write_text(json.dumps(report,indent=2));print(json.dumps(report,indent=2))

