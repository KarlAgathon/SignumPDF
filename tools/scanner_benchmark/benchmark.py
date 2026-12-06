#!/usr/bin/env python3
"""SIGNUM 1.2.3 scanner benchmark harness (synthetic pages, no personal data).

Models the OpenCV document pipeline of OpenCvScanner.enhance before and after 1.2.3 and prints the metrics
recorded in docs/scanner-benchmark/MANIFEST.md. Optional: pass owner photos (non-confidential) to write
before/after images next to them for visual comparison.

    pip install opencv-python-headless numpy
    python tools/scanner_benchmark/benchmark.py                # synthetic cases
    python tools/scanner_benchmark/benchmark.py photo1.jpg ... # also writes photo1.signum123-bw.png etc.
"""
import sys
import numpy as np
import cv2

import numpy as np, cv2, sys
def page(seed, warm, fold, low, line=0.55):
    rng=np.random.default_rng(seed); w,h=900,1200
    refl=np.ones((h,w),np.float32); ink=np.zeros((h,w),bool)
    def rect(x0,y0,x1,y1,v):
        refl[y0:y1,x0:x1]=np.minimum(refl[y0:y1,x0:x1],v); ink[y0:y1,x0:x1]=True
    for k in range(9): rect(60,700+k*40,840,701+k*40,line)
    for k in range(5): rect(60+k*195,700,61+k*195,1021,line)
    for row in range(22):
        for c in range(70):
            if rng.random()<0.15: continue
            x=60+c*11;y=80+row*26;v=0.18+rng.random()*0.12
            rect(x,y,x+2,y+9,v)
            if rng.random()<.5: rect(x+2,y+7,x+6,y+9,v)
            if row%5==4: rect(x+4,y+2,x+5,y+3,0.35)
    yy,xx=np.mgrid[0:h,0:w].astype(np.float32)
    r=refl.copy(); foldm=np.zeros((h,w),bool)
    if fold:
        d=xx-450; dip=0.26*np.exp(-d*d/(2*49))-0.06*np.exp(-(d-14)**2/(2*36)); r*=1-dip
        dy=yy-300; r*=1-0.2*np.exp(-dy*dy/50)
        foldm=((abs(d)<12)|(abs(dy)<9))&~ink
    r*=1-0.04*np.sin(xx/23+yy/31)*np.cos(yy/17)
    light=0.95-0.35*(xx/w)*(yy/h)
    if low: light*=0.42
    noise=rng.normal(0,0.025 if low else 0.01,(h,w)).astype(np.float32)
    mult=(1,0.86,0.70) if warm else (1,1,1)
    rgb=np.stack([np.clip((r*light*m+noise)*255,0,255) for m in mult],-1).round().astype(np.uint8)
    return rgb,ink,foldm


def _paper(ch):
    red = cv2.resize(ch, (max(1, ch.shape[1] // 24), max(1, ch.shape[0] // 24)), interpolation=cv2.INTER_AREA)
    red = cv2.morphologyEx(red, cv2.MORPH_CLOSE, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (9, 9)))
    red = cv2.GaussianBlur(red, (5, 5), 0)
    return np.maximum(cv2.resize(red, (ch.shape[1], ch.shape[0]), interpolation=cv2.INTER_LINEAR), 45)

def _noise(a):
    med = cv2.medianBlur(a, 3); pm = med > 180
    return float(np.median(np.abs(a.astype(np.int32) - med.astype(np.int32))[pm])) * 1.48 if pm.any() else 0.0

def _gate(den, res, noise):
    """Port of ScanEnhance.ContrastGate."""
    h, w = den.shape; v = den.astype(np.int32)
    base = cv2.sepFilter2D(den, -1, np.array([.25, .5, .25]), np.array([.25, .5, .25])) if noise >= 3 else den
    u = max(1, round(min(h, w) / 900)); o = 2 * u
    rowm = cv2.dilate(base, np.ones((1, 2 * u + 1), np.uint8)).astype(np.int32)
    colm = cv2.dilate(base, np.ones((2 * u + 1, 1), np.uint8)).astype(np.int32)
    large = cv2.dilate(base, np.ones((24 * u + 1, 24 * u + 1), np.uint8)).astype(np.int32)
    thin = 1 - min(0.22, max(0.05, 3.5 * noise / 255))
    ink = (v < 128) | (v * 10 < large * 7)
    L = np.zeros_like(rowm); R = np.zeros_like(rowm); L[:, o:] = rowm[:, :-o]; R[:, :-o] = rowm[:, o:]
    U = np.zeros_like(colm); D = np.zeros_like(colm); U[o:, :] = colm[:-o, :]; D[:-o, :] = colm[o:, :]
    ink |= v < np.minimum(L, R) * thin; ink |= v < np.minimum(U, D) * thin
    out = res.copy(); out[(out < 128) & ~ink] = 255; out[v < 128] = 0
    return out

def enhance(rgb, mode, v123):
    gray = cv2.cvtColor(rgb, cv2.COLOR_RGB2GRAY)
    background = _paper(gray)
    norm = cv2.divide(gray, background, scale=245.0)
    if mode == "bw":
        block = max(9, min(99, min(gray.shape) // 70)) | 1
        den = cv2.bilateralFilter(norm, 5, 12.0, 2.0)
        res = cv2.adaptiveThreshold(den, 255, cv2.ADAPTIVE_THRESH_GAUSSIAN_C, cv2.THRESH_BINARY, block,
                                    11.0 if gray.mean() < 145 else 8.0)
        return _gate(den, res, _noise(norm)) if v123 else res
    out = np.empty_like(rgb)
    for i in range(3):
        out[..., i] = cv2.divide(rgb[..., i], _paper(rgb[..., i]) if v123 else background, scale=245.0)
    return out

CASES = {"flat": (1, 0, 0, 0, .55), "warm flash + fold": (2, 1, 1, 0, .55), "low light, wrinkles, fold": (3, 0, 1, 1, .55),
         "low light, warm, fold": (4, 1, 1, 1, .55), "pale table rules": (5, 0, 0, 0, .72), "low light, pale rules": (6, 0, 1, 1, .72)}

def synthetic():
    print("| case | version | ink kept | 1 px rules kept | fold black | speckle | paper R-G / G-B |")
    print("|---|---|---|---|---|---|---|")
    for name, (s, wm, f, l, line) in CASES.items():
        rgb, ink, foldm = page(s, wm, f, l, line)
        near = cv2.dilate(ink.astype(np.uint8), np.ones((7, 7), np.uint8)) > 0
        fm = foldm & ~near; paper = ~near & ~foldm
        for v in (0, 1):
            r = enhance(rgb, "bw", v) < 128
            rules = np.concatenate([r[700 + k * 40, 70:830] for k in range(9)])
            sc = enhance(rgb, "scan", v).astype(int); m = ~ink & ~foldm
            cast = f"{(sc[..., 0] - sc[..., 1])[m].mean():.1f} / {(sc[..., 1] - sc[..., 2])[m].mean():.1f}"
            fold = f"{r[fm].mean():.1%}" if fm.any() else "-"
            print(f"| {name} | {'1.2.3' if v else '1.2.2'} | {r[ink].mean():.1%} | {rules.mean():.1%} | {fold} | {r[paper].mean():.1%} | {cast} |")

if __name__ == "__main__":
    if len(sys.argv) == 1:
        synthetic()
    for path in sys.argv[1:]:
        bgr = cv2.imread(path)
        if bgr is None:
            print("cannot read", path); continue
        rgb = cv2.cvtColor(bgr, cv2.COLOR_BGR2RGB)
        stem = path.rsplit(".", 1)[0]
        for v, tag in ((0, "signum122"), (1, "signum123")):
            cv2.imwrite(f"{stem}.{tag}-bw.png", enhance(rgb, "bw", v))
            cv2.imwrite(f"{stem}.{tag}-scan.png", cv2.cvtColor(enhance(rgb, "scan", v), cv2.COLOR_RGB2BGR))
        print("written", stem + ".signum12[23]-{bw,scan}.png")
