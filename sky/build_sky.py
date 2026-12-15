#!/usr/bin/env python3
"""Builds the four sky-window videos for Calm Room from the Mixkit clips in src/video.

Each reel chains clips with 2 s crossfades, slows cloud time-lapses down (with frame blending),
adds reversed copies of cloud clips so the loop is longer, crops away horizons for a
looking-up-through-a-skylight feel, and is cut so the end flows into the start (seamless loop).

    python3 sky/build_sky.py            # all reels -> sky/out/*.mp4
    python3 sky/build_sky.py rain       # one reel
Push to the projector: sky/push.sh

Sources: Mixkit free stock video licence (https://mixkit.co/license/#videoFree). Clip ids = file names.
"""
import os, subprocess, sys, tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
SRC, OUT = os.path.join(HERE, 'src', 'video'), os.path.join(HERE, 'out')
XF = 2.0                    # crossfade seconds
W, H, FPS = 1280, 720, 30

COLD = 'eq=saturation=0.35:brightness=0.05:contrast=0.95,colorbalance=bs=0.07:bm=0.04'   # winter grey, a touch blue

# (clip id, start s, length s or None, slow-down factor, reversed, keep top fraction of the frame[, extra filter])
REELS = {
    'clear': [  # blue sky, white clouds, an eagle and gulls passing over
        ('26108', 0, None, 1.6, False, 1), ('51105', 0, None, 1.6, False, 1), ('1706', 0, None, 1.0, False, 1),
        ('26112', 0, None, 1.6, False, 1), ('118', 0, None, 1.6, False, 1), ('17978', 4, 12, 1.0, False, 1),
        ('21584', 0, None, 1.6, False, 1), ('51102', 0, None, 1.6, False, .8),
        ('26108', 0, None, 1.6, True, 1), ('51105', 0, None, 1.6, True, 1), ('26112', 0, None, 1.6, True, 1), ('118', 0, None, 1.6, True, 1),
    ],
    'cloudy': [  # soft grey and white clouds, no rain
        ('21585', 0, None, 1.6, False, 1), ('32463', 0, None, 1.5, False, 1), ('21576', 0, None, 1.6, False, 1),
        ('118', 0, None, 1.6, False, 1), ('9680', 0, None, 1.6, False, 1), ('21584', 0, None, 1.6, False, 1),
        ('32463', 0, None, 1.5, True, 1), ('21585', 0, None, 1.6, True, 1), ('21576', 0, None, 1.6, True, 1), ('9680', 0, None, 1.6, True, 1),
    ],
    'rain': [  # heavy grey rain clouds
        ('48328', 0, None, 1.3, False, .9), ('9680', 0, None, 1.6, False, 1), ('20749', 0, None, 1.3, False, .92),
        ('9606', 0, None, 1.3, False, .8), ('48918', 0, None, 1.0, False, .75), ('32463', 0, None, 1.5, False, 1),
        ('20749', 0, None, 1.3, True, .92), ('9680', 0, None, 1.6, True, 1),
    ],
    'storm': [  # dark storm clouds with real lightning
        ('9704', 0, None, 1.3, False, .92), ('47698', 0, None, 1.0, False, 1), ('20749', 0, None, 1.3, False, .92),
        ('47947', 0, None, 1.0, False, 1), ('9624', 0, None, 1.3, False, .8), ('48328', 0, 32, 1.3, False, .9),
        ('9704', 0, None, 1.3, True, .92), ('20749', 0, None, 1.3, True, .92),
    ],
    'snow': [  # winter-grey sky (snowflakes are drawn by the app on top) and looking up through snowy pines
        ('21576', 0, None, 1.8, False, 1, COLD), ('3352', 0, None, 1.4, False, 1), ('9680', 0, None, 1.8, False, 1, COLD),
        ('32463', 0, None, 1.7, False, 1, COLD), ('21585', 0, None, 1.8, False, 1, COLD), ('3352', 0, None, 1.4, True, 1),
        ('21576', 0, None, 1.8, True, 1, COLD), ('9680', 0, None, 1.8, True, 1, COLD), ('32463', 0, None, 1.7, True, 1, COLD),
    ],
    'fog': [  # inside a cloud: thick white mist
        ('50936', 0, None, 1.5, False, 1), ('50943', 0, None, 1.4, False, 1), ('50944', 0, None, 1.5, False, 1),
        ('50936', 0, None, 1.5, True, 1), ('50943', 0, None, 1.4, True, 1), ('50944', 0, None, 1.5, True, 1),
    ],
    'night': [  # stars and the Milky Way
        ('46101', 0, None, 1.6, False, 1), ('39770', 0, None, 1.6, False, 1), ('46203', 0, None, 1.6, False, .7),
        ('39768', 0, None, 1.6, False, 1), ('46101', 0, None, 1.6, True, 1), ('39770', 0, None, 1.6, True, 1),
        ('46203', 0, None, 1.6, True, .7), ('39768', 0, None, 1.6, True, 1),
    ],
    'aurora': [  # northern lights
        ('4038', 0, None, 1.4, False, 1), ('4037', 0, None, 1.4, False, .6), ('4033', 0, None, 1.4, False, .55),
        ('4038', 0, None, 1.4, True, 1), ('4037', 0, None, 1.4, True, .6), ('4033', 0, None, 1.4, True, .55),
    ],
}


def run(cmd):
    subprocess.run(cmd, check=True)


def probe(path):
    out = subprocess.run(['ffprobe', '-v', 'error', '-show_entries', 'format=duration', '-of', 'csv=p=0', path],
                         check=True, capture_output=True, text=True).stdout
    return float(out.strip())


def segment(tmp, n, spec):
    """Normalises one clip to 1280x720@30, cropped, slowed, maybe reversed. Returns (path, seconds)."""
    cid, ss, ln, slow, rev, keep, *extra = spec
    src = os.path.join(SRC, cid + '.mp4')
    dur = ln or (probe(src) - ss)
    vf = [f'crop=iw:ih*{keep}:0:0', f'scale={W}:{H}:force_original_aspect_ratio=increase', f'crop={W}:{H}', 'setsar=1']
    if slow != 1: vf += [f'setpts=PTS*{slow}', f'framerate=fps={FPS}']
    else: vf += [f'fps={FPS}']
    vf += extra
    if rev: vf += ['reverse']
    vf += ['format=yuv420p']
    out = os.path.join(tmp, f'{n:02d}.mp4')
    run(['ffmpeg', '-v', 'error', '-y', '-ss', str(ss), '-t', str(dur), '-i', src, '-an', '-vf', ','.join(vf),
         '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '17', out])   # crf 17: the Mac disk is nearly full
    return out, probe(out)


def build(name):
    os.makedirs(OUT, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=OUT) as tmp:
        segs = [segment(tmp, i, s) for i, s in enumerate(REELS[name])]
        # seamless loop: first clip starts XF s in; its first XF s are appended at the end, under the last crossfade
        (p0, d0) = segs[0]
        parts = [(p0, XF, d0 - XF)] + [(p, 0, d) for p, d in segs[1:]] + [(p0, 0, XF)]
        args, chains = [], []
        for i, (p, ss, d) in enumerate(parts):
            args += ['-i', p]
            chains.append(f'[{i}:v]trim=start={ss}:duration={d},setpts=PTS-STARTPTS[s{i}]')
        last, t = 's0', parts[0][2]
        for i in range(1, len(parts)):
            off = t - XF
            chains.append(f'[{last}][s{i}]xfade=transition=fade:duration={XF}:offset={off:.3f}[x{i}]')
            last, t = f'x{i}', off + parts[i][2]
        out = os.path.join(OUT, f'sky-{name}.mp4')
        run(['ffmpeg', '-v', 'error', '-y', *args, '-filter_complex', ';'.join(chains), '-map', f'[{last}]',
             '-c:v', 'libx264', '-preset', 'slow', '-crf', '21', '-profile:v', 'high', '-level', '4.0', '-pix_fmt', 'yuv420p',
             '-g', '60', '-maxrate', '5M', '-bufsize', '10M', '-movflags', '+faststart', '-an', out])
        print(f'{out}  {probe(out):.0f} s  {os.path.getsize(out) / 1e6:.0f} MB')


if __name__ == '__main__':
    for n in (sys.argv[1:] or REELS):
        build(n)
