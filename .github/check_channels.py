import concurrent.futures as cf
import json
import subprocess

UA = "Mozilla/5.0 (Linux; Android 11; Android TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36"

channels = []
info = None
for raw in open("app/src/main/assets/canales.m3u", encoding="utf-8").read().splitlines():
    line = raw.strip()
    if line.startswith("#EXTINF"):
        info = line
        continue
    if not line or line.startswith("#") or info is None:
        continue
    q = info.rfind('"')
    name = info[info.find(",", q) + 1:].strip()
    channels.append((name, line))
    info = None


def probe(ch):
    name, url = ch
    cmd = ["ffprobe", "-v", "error", "-user_agent", UA, "-rw_timeout", "15000000",
           "-show_entries", "stream=codec_type,codec_name,width,height",
           "-of", "json", url]
    try:
        r = subprocess.run(cmd, capture_output=True, text=True, timeout=45)
    except subprocess.TimeoutExpired:
        return name, url, "FALLA", "tiempo agotado"
    if r.returncode == 0:
        try:
            streams = json.loads(r.stdout or "{}").get("streams", [])
        except ValueError:
            streams = []
        video = [s for s in streams if s.get("codec_type") == "video"]
        if video:
            v = video[0]
            return name, url, "OK", f"{v.get('codec_name')} {v.get('width')}x{v.get('height')}"
        if streams:
            return name, url, "AUDIO", "solo audio"
    err = (r.stderr.strip().splitlines() or ["sin respuesta"])[-1]
    return name, url, "FALLA", err[:90]


with cf.ThreadPoolExecutor(16) as ex:
    results = list(ex.map(probe, channels))

ok = sum(1 for r in results if r[2] == "OK")
audio = sum(1 for r in results if r[2] == "AUDIO")
print(f"## Resultado: {ok} con video, {audio} solo audio, {len(results) - ok - audio} sin respuesta (de {len(results)})\n")
print("| # | Canal | Estado | Detalle |")
print("|---|---|---|---|")
icon = {"OK": "OK", "AUDIO": "AUDIO", "FALLA": "FALLA"}
for i, (n, u, s, d) in enumerate(results, 1):
    print(f"| {i} | {n} | {icon[s]} | {d.replace('|', '/')} |")

with open("resultado_canales.json", "w", encoding="utf-8") as f:
    json.dump([{"canal": n, "url": u, "estado": s, "detalle": d} for n, u, s, d in results], f, ensure_ascii=False, indent=1)
