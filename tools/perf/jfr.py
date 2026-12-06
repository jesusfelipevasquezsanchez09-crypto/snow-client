r"""Análisis de grabaciones JFR del juego (perfil de CPU y memoria del hilo de render).

uso:
  python tools/perf/jfr.py top <archivo.jfr> [hilo]              métodos con más tiempo (propio e incluido)
  python tools/perf/jfr.py callers <archivo.jfr> <método> [prof]  quién llama a un método (sufijo, p. ej. Draw.drawBaked)
  python tools/perf/jfr.py alloc <archivo.jfr> [hilo]            quién reserva memoria (basura por fotograma)

Busca jfr.exe en JAVA_HOME, luego en el PATH y luego en C:\Program Files\Java\jdk-*.
"""
import collections, glob, json, os, shutil, subprocess, sys


def jfr_exe():
    home = os.environ.get("JAVA_HOME")
    for c in ([os.path.join(home, "bin", "jfr.exe"), os.path.join(home, "bin", "jfr")] if home else []) + [shutil.which("jfr") or ""] \
            + sorted(glob.glob(r"C:\Program Files\Java\jdk-*\bin\jfr.exe"), reverse=True):
        if c and os.path.exists(c):
            return c
    sys.exit("no encuentro jfr: pon JAVA_HOME a un JDK 17+")


def events(f, kinds, depth):
    out = subprocess.run([jfr_exe(), "print", "--json", "--stack-depth", str(depth), "--events", kinds, f],
                         capture_output=True, text=True, encoding="utf-8").stdout
    return json.loads(out)["recording"]["events"]


def frames(v, lines=False):
    fr = (v.get("stackTrace") or {}).get("frames") or []
    return [x["method"]["type"]["name"].split("/")[-1] + "." + x["method"]["name"] + (":" + str(x.get("lineNumber", "")) if lines else "") for x in fr]


def top(f, thread="Render thread", n_self=25, n_incl=45):
    selfc, incl, tot = collections.Counter(), collections.Counter(), 0
    for e in events(f, "jdk.ExecutionSample,jdk.NativeMethodSample", 96):
        v = e["values"]
        if (v.get("sampledThread") or {}).get("javaName") != thread:
            continue
        names = frames(v)
        if not names:
            continue
        tot += 1
        selfc[names[0]] += 1
        for m in set(names):
            incl[m] += 1
    print("muestras", tot)
    print("\n== propio (arriba de la pila)")
    for m, c in selfc.most_common(n_self):
        print(f"{100 * c / tot:5.1f}%  {m}")
    print("\n== incluido")
    for m, c in incl.most_common(n_incl):
        print(f"{100 * c / tot:5.1f}%  {m}")


def callers(f, target, depth=4):
    c, tot = collections.Counter(), 0
    for e in events(f, "jdk.ExecutionSample,jdk.NativeMethodSample", 96):
        v = e["values"]
        if (v.get("sampledThread") or {}).get("javaName") != "Render thread":
            continue
        tot += 1
        names = frames(v, True)
        for i, m in enumerate(names):
            if m.split(":")[0].endswith(target):
                c[" <- ".join(names[i:i + depth])] += 1
                break
    for k, n in c.most_common(12):
        print(f"{100 * n / tot:5.1f}%  {k}")


def alloc(f, thread="Render thread"):
    c, tot = collections.Counter(), 0
    for e in events(f, "jdk.ObjectAllocationSample", 12):
        v = e["values"]
        if (v.get("eventThread") or {}).get("javaName") != thread:
            continue
        w = v.get("weight", 0)
        tot += w
        c[(v["objectClass"]["name"].split("/")[-1], " <- ".join(frames(v, True)[:5]))] += w
    print(f"total {tot / 1e6:.0f} MB")
    for (cls, st), w in c.most_common(30):
        print(f"{100 * w / tot:5.1f}% {w / 1e6:8.1f}MB {cls:22s} {st}")


if __name__ == "__main__":
    if len(sys.argv) < 3:
        sys.exit(__doc__)
    cmd, args = sys.argv[1], sys.argv[2:]
    if cmd == "top":
        top(*args[:2])
    elif cmd == "callers":
        callers(args[0], args[1], int(args[2]) if len(args) > 2 else 4)
    elif cmd == "alloc":
        alloc(*args[:2])
    else:
        sys.exit(__doc__)
