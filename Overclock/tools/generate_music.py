#!/usr/bin/env python3
"""Generate the three original OVERCLOCK chiptune/synthwave loops (no third-party songs).
Requires numpy + ffmpeg; the generated MP3 files are already included for deployment.
"""
import math
import subprocess
import tempfile
import wave
from pathlib import Path
import numpy as np

OUT = Path(__file__).resolve().parents[1] / 'public' / 'audio'
OUT.mkdir(parents=True, exist_ok=True)
RATE = 22050

def hz(note):
    return 440.0 * 2 ** ((note - 69) / 12)

def create_song(name, bpm, chords, lead, bass, mode):
    beats = 64
    secbeat = 60 / bpm
    length = beats * secbeat
    length_samples = round(length * RATE)
    left = np.zeros(length_samples, dtype=np.float32)
    right = np.zeros_like(left)
    rng = np.random.default_rng({'menu':2601, 'explore':2602, 'boss':2603}[name])

    def add_wave(note, start, duration, amplitude, wave_type, decay=1.0, stereo=0.0):
        if note is None: return
        offset = round(start * RATE)
        if offset >= length_samples:return
        n = min(round(duration * RATE), length_samples - offset)
        if n < 1: return
        t = np.arange(n, dtype=np.float32) / RATE
        f = hz(note)
        if wave_type == 'pad':
            signal = (np.sin(2*np.pi*f*t)+.38*np.sin(2*np.pi*(f*1.006)*t)+.2*np.sin(2*np.pi*f*.5*t))/1.58
        elif wave_type == 'lead':
            ph = np.mod(t*f,1.0)
            signal = (2*ph-1)*.45 + .55*np.sin(2*np.pi*f*t)
        elif wave_type == 'bass':
            signal = .74*np.sin(2*np.pi*f*t)+.22*np.sin(4*np.pi*f*t)+.07*np.sin(6*np.pi*f*t)
        else:
            signal = .75*np.sin(2*np.pi*f*t)+.25*np.sin(2*np.pi*f*2*t)
        attack = np.clip(t/.017,0,1)
        release = np.clip((duration-t)/(.18 if wave_type=='pad' else .09),0,1)
        env = attack * release * np.exp(-decay * t / max(.15,duration))
        sig = signal * env * amplitude
        left[offset:offset+n] += sig * (1-stereo)
        right[offset:offset+n] += sig * (1+stereo)

    def add_drum(kind, at, amp):
        offset = round(at * RATE)
        if offset>=length_samples:return
        duration = {'kick':.28,'snare':.2,'hat':.09}[kind]
        n = min(round(duration*RATE),length_samples-offset)
        t = np.arange(n,dtype=np.float32)/RATE
        noise = rng.uniform(-1,1,n)
        if kind=='kick':
            phase=2*np.pi*(100*t+(-47/0.28)*(t*t)/2)
            sound=np.sin(phase)*np.exp(-22*t)
        elif kind=='snare':
            sound=(.7*noise + .3*np.sin(2*np.pi*170*t))*np.exp(-22*t)
        else:
            # high-pass noise, small metallic hiss
            n2 = np.concatenate([[0],noise[1:]-noise[:-1]])
            sound=n2*np.exp(-55*t)
        left[offset:offset+n] += sound*amp
        right[offset:offset+n] += sound*amp*.93

    for bar in range(16):
        root, third, fifth = chords[bar%len(chords)]
        start = bar*4*secbeat
        pad_level = .085 if mode=='menu' else .052 if mode=='explore' else .06
        for note in (root+12,third+12,fifth+12):
            add_wave(note,start,4*secbeat,pad_level,'pad',.30, .035 if note==third+12 else -.035)
        # sustained but articulated low end
        for step in range(4):
            beat=start+step*secbeat
            note=bass[bar%len(bass)]+(7 if mode=='boss' and step==3 else 0)
            add_wave(note,beat,secbeat*.82,.14 if mode=='menu' else .17,'bass',1.4,-.015)
            if mode!='menu':
                add_drum('kick',beat,.19 if mode=='boss' else .14)
                if step in (1,3):add_drum('snare',beat,.075 if mode=='boss' else .052)
            elif step in (0,2):
                add_drum('kick',beat,.08)
        if mode!='menu':
            for step in range(8):
                add_drum('hat',start+step*secbeat/2,.017 if mode=='explore' else .025)
        else:
            for step in (1,3,5,7):
                add_drum('hat',start+step*secbeat/2,.01)
        melody = lead[bar%len(lead)]
        for step,note in enumerate(melody):
            if note is None:continue
            if mode=='menu':
                begin=start+step*secbeat
                add_wave(note,begin,secbeat*.88,.095,'soft',2.0,(-1)**step*.06)
            else:
                begin=start+step*secbeat/2
                add_wave(note,begin,secbeat*.48,.10 if mode=='explore' else .125,'lead',3.2,(-1)**step*.055)
    # small seamless crossfade on the last 0.15s against the first 0.15s
    f = int(.10 * RATE)
    for a in (left,right):
        a[-f:] = a[-f:]*np.linspace(1,0,f,endpoint=True) + a[:f]*np.linspace(0,1,f,endpoint=True)
    peak=max(np.abs(left).max(),np.abs(right).max())
    level = .79/max(peak,.001)
    samples = (np.stack([left,right],axis=1)*level*32767).astype(np.int16)
    with tempfile.NamedTemporaryFile(suffix='.wav') as tmp:
        with wave.open(tmp.name,'wb') as wf:
            wf.setnchannels(2);wf.setsampwidth(2);wf.setframerate(RATE);wf.writeframes(samples.tobytes())
        outfile=OUT/(name+'.mp3')
        subprocess.run(['ffmpeg','-hide_banner','-loglevel','error','-y','-i',tmp.name,'-codec:a','libmp3lame','-b:a','112k',str(outfile)],check=True)
    print(f'{name}: {length:.1f}s, {outfile.stat().st_size//1024} KB')

# Original progressions/melodies composed for OVERCLOCK; MIDI note numbers.
create_song('menu',108,
    [(45,48,52),(41,45,48),(43,47,50),(40,43,47)],
    [[72,None,69,None],[67,None,65,None],[70,None,67,None],[64,None,67,None]],
    [33,29,31,28], 'menu')
create_song('explore',124,
    [(45,48,52),(43,47,50),(41,45,48),(40,44,47)],
    [[69,72,76,72,69,67,64,67],[67,70,74,70,67,None,65,67],
     [65,69,72,69,65,64,60,64],[64,68,71,68,64,62,59,62]],
    [33,31,29,28],'explore')
create_song('boss',142,
    [(41,44,48),(42,45,49),(39,42,46),(40,44,47)],
    [[77,77,80,77,75,72,75,77],[78,78,81,78,76,73,76,78],
     [75,75,78,75,73,70,73,75],[76,79,83,79,76,74,72,74]],
    [29,30,27,28],'boss')
