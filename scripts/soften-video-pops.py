from pathlib import Path
import sys, math, wave, subprocess, json
import numpy as np
ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/'.tools/video'))
import imageio_ffmpeg
OUT=ROOT/'outputs/texas-marker-video'
ffmpeg=imageio_ffmpeg.get_ffmpeg_exe()
report=[]
for duration in (5,7):
    rate=48000
    audio=np.zeros(duration*rate)
    rng=np.random.default_rng(71)
    # Forty distinct plinks, with a gradual increase in frequency.
    indices=np.rint(299*np.linspace(0,1,40)**.7).astype(int)
    onsets=[]
    for i in indices:
        onset=(math.floor((.15+(i/300)*(duration-.85)/1.033)*30)+1)/30
        onsets.append(onset)
        start=round(onset*rate)
        t=np.arange(round(.14*rate))/rate
        frequency=1046.5
        # Rounded bubble attack plus a short bell-like pitched tail.
        attack=1-np.exp(-t/.0008)
        phase=2*np.pi*(frequency*t+frequency*.0009*(1-np.exp(-t/.003)))
        plink=(np.sin(phase)*np.exp(-t/.035)
               +.28*np.sin(2*np.pi*frequency*2.76*t)*np.exp(-t/.018))
        bubble=np.sin(2*np.pi*420*.008*(1-np.exp(-t/.008)))*np.exp(-t/.008)
        pop=attack*(.72*plink+.28*bubble)
        audio[start:start+len(pop)]+=pop*.12
    sound=OUT/f'pops-{duration}s-uniform-plinky.wav'
    with wave.open(str(sound),'wb') as wav:
        wav.setnchannels(1);wav.setsampwidth(2);wav.setframerate(rate)
        wav.writeframes((audio*32767).astype('<i2').tobytes())
    target=OUT/f'texas-300-markers-{duration}s-uniform-plinky.mp4'
    subprocess.run([ffmpeg,'-y','-v','error','-i',str(OUT/f'texas-300-markers-{duration}s-popping.mp4'),'-i',str(sound),'-map','0:v:0','-map','1:a:0','-c:v','copy','-c:a','aac','-b:a','160k','-t',str(duration),'-movflags','+faststart',str(target)],check=True)
    reader=imageio_ffmpeg.read_frames(str(target));meta=next(reader)
    count=sum(1 for _ in reader)
    assert count==duration*30 and abs(meta['duration']-duration)<.05
    decoded=subprocess.run([ffmpeg,'-v','error','-i',str(target),'-map','0:a:0','-f','f32le','-acodec','pcm_f32le','-'],capture_output=True,check=True)
    samples=np.frombuffer(decoded.stdout,dtype='<f4')
    assert 0<np.max(np.abs(samples))<.2
    assert len(set(onsets))==40
    report.append(dict(file=target.name,pops=40,seconds=meta['duration'],audio_peak=float(np.max(np.abs(samples)))))
(OUT/'uniform-plinky-verification.json').write_text(json.dumps(report,indent=2))
print(json.dumps(report,indent=2))
