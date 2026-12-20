"""
Calcule le tempo (BPM) de chaque morceau d'un dossier et l'écrit dans le tag du fichier :
FLAC / Opus / Ogg : commentaire Vorbis `BPM` ; MP3 : trame ID3 `TBPM` ; M4A : `tmpo`.

Méthode (proche de librosa.beat.tempo, en numpy seul) :
  1. ffmpeg décode 2 min 30 au milieu du morceau, en mono 11 025 Hz ;
  2. enveloppe d'attaques = flux spectral sur un spectre en bandes logarithmiques ;
  3. autocorrélation de l'enveloppe ; chaque tempo est noté par son pic, celui de sa moitié et de son double,
     pondéré par un a priori log-normal centré sur 110 BPM (une octave d'écart-type) ;
  4. pic affiné par interpolation parabolique ; correction des faux tempos « en triolets » (4/3 du vrai).
Réglé sur 10 morceaux de référence (EARFQUAKE 80, Lucid Dreams 84, Three Little Birds 74…) : 10/10.

Usage :
  python tools/bpm_tag.py "G:/Mon Drive/Life Music" --dry-run      # calcule et affiche, n'écrit rien
  python tools/bpm_tag.py "G:/Mon Drive/Life Music"                # écrit les tags (fichiers déjà tagués ignorés)
  python tools/bpm_tag.py FICHIER... --dry-run                     # quelques fichiers
Options : --force (recalcule même si un tag BPM existe), --jobs N (4 par défaut), --csv chemin.
Un CSV (fichier ; bpm ; confiance ; statut ; ancien tag) est tenu à jour pour pouvoir vérifier ou annuler.
"""
import argparse
import csv
import os
import subprocess
import sys
from concurrent.futures import ProcessPoolExecutor, as_completed

import numpy as np

EXTS = (".flac", ".mp3", ".opus", ".ogg", ".oga", ".m4a")
SR = 11025
N_FFT = 1024
HOP = 256
FPS = SR / HOP
PRIOR_BPM = 110.0


def decode(path, seconds=150):
    """Mono float32 à SR Hz, au milieu du morceau (début et fin sont souvent sans batterie)."""
    dur = duration(path)
    start = max(0.0, (dur - seconds) / 2) if dur else 0.0
    cmd = ["ffmpeg", "-v", "error", "-ss", f"{start:.2f}", "-t", str(seconds), "-i", path,
           "-ac", "1", "-ar", str(SR), "-f", "f32le", "-"]
    out = subprocess.run(cmd, capture_output=True, check=True).stdout
    return np.frombuffer(out, dtype=np.float32)


def duration(path):
    try:
        from mutagen import File
        f = File(path)
        return float(f.info.length) if f is not None and f.info else 0.0
    except Exception:
        return 0.0


def onset_envelope(y):
    n = 1 + (len(y) - N_FFT) // HOP
    if n < 64:
        raise ValueError("audio trop court")
    win = np.hanning(N_FFT).astype(np.float32)
    idx = np.arange(N_FFT)[None, :] + HOP * np.arange(n)[:, None]
    mag = np.abs(np.fft.rfft(y[idx] * win, axis=1))
    # Bandes logarithmiques (≈ 40 bandes de 30 Hz à 5 kHz).
    freqs = np.fft.rfftfreq(N_FFT, 1 / SR)
    edges = np.geomspace(30, 5000, 41)
    bands = np.stack([mag[:, (freqs >= lo) & (freqs < hi)].sum(axis=1) for lo, hi in zip(edges[:-1], edges[1:])], axis=1)
    logb = np.log1p(100 * bands)
    flux = np.maximum(0, np.diff(logb, axis=0)).sum(axis=1)
    # Retire la tendance lente (moyenne glissante sur ~1 s).
    k = int(FPS)
    trend = np.convolve(flux, np.ones(k) / k, mode="same")
    env = np.maximum(0, flux - trend)
    return env / (env.std() + 1e-9)


COMB = ((1.0, 1.0), (2.0, 0.5), (0.5, 0.5))
TRIPLET_RATIO = 0.75


def _score(ac, lag):
    """Soutien d'un tempo : le temps lui-même, plus la moitié et le double (même pulsation à d'autres niveaux)."""
    s = 0.0
    for k, w in COMB:
        kl = int(round(lag * k))
        if 0 < kl < len(ac):
            s += w * ac[kl]
    return s


def _prior(bpm):
    return float(np.exp(-0.5 * (np.log2(bpm / PRIOR_BPM) / 1.0) ** 2))


def tempo(env):
    env = env - env.mean()
    n = len(env)
    spec = np.fft.rfft(env, 2 * n)
    ac = np.fft.irfft(spec * np.conj(spec))[:n]
    ac /= ac[0] + 1e-9
    lags = np.arange(n)
    with np.errstate(divide="ignore"):
        bpm = 60.0 * FPS / lags
    valid = (bpm >= 50) & (bpm <= 220)
    comb = np.zeros(n)
    for k, w in COMB:
        kl = np.round(lags * k).astype(int)
        ok = (kl > 0) & (kl < n)
        comb[ok] += w * ac[kl[ok]]
    prior = np.exp(-0.5 * (np.log2(np.where(valid, bpm, 1) / PRIOR_BPM) / 1.0) ** 2)
    score = np.where(valid, comb * prior, -np.inf)
    i = int(np.argmax(score))
    # Interpolation parabolique autour du pic.
    lag = float(i)
    if 1 <= i < n - 1:
        a, b, c = ac[i - 1], ac[i], ac[i + 1]
        den = a - 2 * b + c
        if den != 0:
            lag = i + float(np.clip(0.5 * (a - c) / den, -0.5, 0.5))
    est = 60.0 * FPS / lag
    # Trap : les charlestons en triolets / croches pointées donnent souvent 4/3 du vrai tempo (Lucid Dreams : 112 au
    # lieu de 84). Si le tempo aux 3/4 est presque aussi bien soutenu, c'est lui le bon.
    alt = est * 0.75
    if alt >= 60 and _score(ac, 60.0 * FPS / alt) * _prior(alt) >= TRIPLET_RATIO * _score(ac, lag) * _prior(est):
        est = alt
    return est, float(ac[i])


def read_tag(path):
    from mutagen import File
    f = File(path)
    if f is None or f.tags is None:
        return None
    ext = os.path.splitext(path)[1].lower()
    try:
        if ext == ".mp3":
            fr = f.tags.get("TBPM")
            return fr.text[0] if fr else None
        if ext == ".m4a":
            v = f.tags.get("tmpo")
            return v[0] if v else None
        v = f.tags.get("BPM") or f.tags.get("bpm")
        return v[0] if v else None
    except Exception:
        return None


def write_tag(path, bpm):
    from mutagen import File
    ext = os.path.splitext(path)[1].lower()
    value = str(int(round(bpm)))
    if ext == ".mp3":
        from mutagen.id3 import ID3, TBPM, ID3NoHeaderError
        try:
            tags = ID3(path)
        except ID3NoHeaderError:
            tags = ID3()
        tags.setall("TBPM", [TBPM(encoding=3, text=[value])])
        tags.save(path, v2_version=tags.version[1] if tags.version[0] == 2 and tags.version[1] in (3, 4) else 4)
        return
    f = File(path)
    if f is None:
        raise ValueError("format non reconnu")
    if f.tags is None:
        f.add_tags()
    if ext == ".m4a":
        f.tags["tmpo"] = [int(value)]
    else:
        f.tags["BPM"] = [value]
    f.save()


def analyse(path, write, force):
    try:
        existing = read_tag(path)
        if existing and not force:
            return path, existing, None, "déjà tagué", existing
        bpm, conf = tempo(onset_envelope(decode(path)))
        status = "calculé"
        if write:
            write_tag(path, bpm)
            if str(read_tag(path)) != str(int(round(bpm))):
                return path, round(bpm, 1), conf, "ERREUR relecture", existing
            status = "écrit"
        return path, round(bpm, 1), round(conf, 3), status, existing
    except Exception as e:
        return path, None, None, f"ERREUR {type(e).__name__}: {e}"[:160], None


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("paths", nargs="+")
    ap.add_argument("--dry-run", action="store_true")
    ap.add_argument("--force", action="store_true")
    ap.add_argument("--jobs", type=int, default=4)
    ap.add_argument("--csv", default=os.path.join(os.path.dirname(os.path.abspath(__file__)), "bpm_resultats.csv"))
    a = ap.parse_args()

    files = []
    for p in a.paths:
        if os.path.isdir(p):
            for root, _, names in os.walk(p):
                files += [os.path.join(root, n) for n in sorted(names) if n.lower().endswith(EXTS)]
        elif p.lower().endswith(EXTS):
            files.append(p)
    files.sort()
    print(f"{len(files)} fichiers, {'simulation' if a.dry_run else 'écriture des tags'}", flush=True)

    done = 0
    with open(a.csv, "a", newline="", encoding="utf-8") as out, ProcessPoolExecutor(a.jobs) as pool:
        w = csv.writer(out, delimiter=";")
        futs = [pool.submit(analyse, f, not a.dry_run, a.force) for f in files]
        for fut in as_completed(futs):
            path, bpm, conf, status, old = fut.result()
            done += 1
            w.writerow([path, bpm, conf, status, old or ""])
            out.flush()
            print(f"[{done}/{len(files)}] {bpm!s:>6}  {status:10}  {os.path.relpath(path, a.paths[0]) if os.path.isdir(a.paths[0]) else os.path.basename(path)}", flush=True)


if __name__ == "__main__":
    main()
