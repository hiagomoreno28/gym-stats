"""Gera app/src/main/assets/boneco.bin: corpo atlético com pele (pesos), músculos pintados e mão aberta/fechada.

Uso: python3 gerar.py <pasta mpfb2> [saida.bin]
A pasta mpfb2 é a de assets do MakeHuman/MPFB2 (CC0), que vem por exemplo dentro do pacote PyPI "anny" 0.6.2
(baixe o .whl, descompacte e aponte para anny/data/mpfb2).
"""
import gzip, struct, sys, os
import numpy as np
from corpo import Fonte, N, vizinhos, normais

pasta = sys.argv[1]
saida = sys.argv[2] if len(sys.argv) > 2 else os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../app/src/main/assets/boneco.bin")

def ss(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t)
def unit(v): return v / np.linalg.norm(v)
def rot(eixo, ang):
    k = unit(eixo); K = np.array([[0, -k[2], k[1]], [k[2], 0, -k[0]], [-k[1], k[0], 0]])
    return np.eye(3) + np.sin(ang) * K + (1 - np.cos(ang)) * K @ K

# ---------- forma ----------
f = Fonte(pasta)
for r in ("caucasian", "african", "asian"): f.alvo(f"macrodetails/{r}-male-young", 1 / 3)
M = 1.0
f.alvo("macrodetails/universal-male-young-maxmuscle-averageweight", M)
f.alvo("macrodetails/universal-male-young-averagemuscle-averageweight", 1 - M)
f.alvo("macrodetails/proportions/male-young-maxmuscle-averageweight-idealproportions", 0.8)
f.alvo("torso/torso-vshape-incr", 0.5)
f.alvo("torso/torso-muscle-pectoral-incr", 0.5)
f.alvo("torso/torso-muscle-dorsi-incr", 0.4)
f.alvo("stomach/stomach-tone-incr", 0.6)
chao = f.v[:N, 1].min()
f.v = (f.v - [0, chao, 0]) * 0.1           # metros, pés no y = 0
J = lambda n: f.junta("joint-" + n)
v = f.v[:N].copy(); quads = f.quads
A = vizinhos(quads, N)
def suave(v, n):
    for _ in range(n): v = 0.5 * v + 0.5 * (A @ v)
    return v

W = {k: np.zeros(N) for k in f.pesos}
for k, ps in f.pesos.items():
    for i, w in ps:
        if i < N: W[k][int(i)] = w

j = {}
for lado, s in (("l", 1), ("r", -1)):
    for a, b in dict(clav="clavicle", omb="shoulder", cot="elbow", pul="hand", qua="upper-leg", joe="knee", tor="ankle", bola="foot-1").items():
        j[a + lado] = J(f"{lado}-{b}")
j["quadril"] = (j["qual"] + j["quar"]) / 2
j["pescoco"], j["cabeca"] = J("neck"), J("head")
j["esp1"], j["esp2"], j["esp3"] = J("spine-3"), J("spine-2"), J("spine-1")
# segue o rig do MPFB2: onde cada osso da coluna começa
for nome, osso in (("esp1", "spine_01"), ("esp2", "spine_02"), ("esp3", "spine_03"), ("pescoco", "neck_01"), ("cabeca", "head")):
    c = f.rig[osso]["head"].get("cube_name")
    if c: j[nome] = f.junta(c)
for k in ("quadril", "pescoco", "cabeca", "esp1", "esp2", "esp3"): j[k][0] = 0

# relevo muscular mais marcado no tronco, braços e pernas
mao = sum(W[k] for k in W if k[:-2] in ("hand",) or any(k.startswith(p) for p in ("index", "middle", "ring", "pinky", "thumb")))
pe = W["ball_l"] + W["ball_r"] + W["foot_l"] + W["foot_r"]
cab = W["head"]; pesc = W["neck_01"]
alvo = np.clip(1 - mao - pe * 1.2 - cab * 1.5 - 0.5 * pesc, 0, 1)
n0, _ = normais(v, quads)
relevo = ((v - suave(v, 60)) * n0).sum(1)
v += n0 * (np.clip(relevo, -0.012, 0.012) * 0.55 * suave(alvo, 6))[:, None]

def apaga(v, centro, raio, n=250):
    m = ss(raio, raio * 0.6, np.linalg.norm((v - centro) * [1, 1, 0.6], axis=1))[:, None]
    return v * (1 - m) + suave_fixo(v, m[:, 0] > 0, n) * m
def suave_fixo(v, livre, n):
    v = v.copy()
    for _ in range(n): v[livre] = (A @ v)[livre]
    return v
umb = [i for i in np.where((np.abs(v[:, 0]) < 0.01) & (np.abs(v[:, 1] - 1.04) < 0.05) & (v[:, 2] > 0.05))[0]]
v = apaga(v, v[umb].mean(0), 0.030, 80)
for s in (1, -1):
    q = np.where((v[:, 0] * s > 0.06) & (v[:, 0] * s < 0.15) & (np.abs(v[:, 1] - 1.255) < 0.045))[0]
    v = apaga(v, v[q[np.argmax(v[q, 2])]], 0.028, 60)

# cabeça de manequim: envelope liso visto do centro do crânio (sem olhos, boca e orelhas)
over = np.zeros((N, 3)); over_m = np.zeros(N)
def indices(pref):
    q = set()
    base = os.path.join(pasta, "targets", pref)
    for a in os.listdir(base):
        if a.endswith(".target.gz"):
            for l in gzip.open(os.path.join(base, a), "rt"):
                t = l.split()
                if len(t) == 4 and t[0] != "#" and int(t[0]) < N and max(abs(float(x)) for x in t[1:]) > 0.12: q.add(int(t[0]))
    return np.array(sorted(q))
orelha = np.zeros(N, bool); orelha[indices("ears")] = True
cc = np.array([0, J("l-eye")[1] + 0.015, j["cabeca"][2] + 0.015])
qh = np.where(cab > 0.02)[0]
D = v[qh] - cc; R0 = np.linalg.norm(D, axis=1); D = D / R0[:, None]
fonte = ~orelha[qh] & (cab[qh] > 0.6)
# descarta o que está atrás de outra superfície (dentro da boca, órbita dos olhos)
cs = D @ D[fonte].T
Rm = np.where(cs > np.cos(np.radians(7)), R0[fonte][None], 0).max(1)
bom = fonte & (R0 > Rm * 0.93)
def envelope(d):
    w = np.exp((d @ D[bom].T - 1) / (np.radians(9) ** 2 / 2)) + 1e-30
    return (w * R0[bom][None]).sum(1) / w.sum(1)
def envelope_normal(d):
    t1 = np.cross(d, [0.3, 0.9, 0.31]); t1 /= np.linalg.norm(t1, axis=1, keepdims=True); t2 = np.cross(d, t1); h = 0.03
    p = lambda a, b: (lambda q: q / np.linalg.norm(q, axis=1, keepdims=True))(d + h * a * t1 + h * b * t2)
    P_ = lambda a, b: p(a, b) * envelope(p(a, b))[:, None]
    n = np.cross(P_(1, 0) - P_(-1, 0), P_(0, 1) - P_(0, -1)); n /= np.linalg.norm(n, axis=1, keepdims=True)
    return n * np.sign((n * d).sum(1, keepdims=True))
k = ss(0.55, 0.92, cab[qh]) * ss(-0.93, -0.80, D[:, 1])
k = np.where(orelha[qh], np.maximum(k, ss(-0.75, -0.6, D[:, 1])), k)
v[qh] = v[qh] * (1 - k[:, None]) + (cc + D * (envelope(D) * np.where(bom | (R0 > Rm * 0.93), 1, 0.99))[:, None]) * k[:, None]
over[qh] = envelope_normal(D); over_m[qh] = k

frente = ss(0.0, 0.05, v[:, 2]) * ss(0.02, 0.0, np.abs(v[:, 0]) - 0.05) * ss(0.80, 0.84, v[:, 1]) * ss(1.0, 0.95, v[:, 1])
m = suave(frente, 4)[:, None]; v = v * (1 - m) + suave(v, 60) * m
Y = v[:, 1]
n0, _ = normais(v, quads)
tenis = ss(0.105, 0.085, Y) * (pe > 0.2)
from scipy.spatial import ConvexHull
n1, _ = normais(v, quads)
for l, s in (("l", 1), ("r", -1)):
    q = np.where((v[:, 0] * s > 0) & (Y < 0.115) & (pe > 0.2))[0]
    baixo_ = q[Y[q] < 0.075]
    casco = ConvexHull(v[baixo_]).equations
    calc = v[baixo_][np.argmin(v[baixo_][:, 2])]; pta = v[baixo_][np.argmax(v[baixo_][:, 2])]
    e0 = np.array([calc[0], 0.03, calc[2] + 0.035]); e1 = np.array([j["bola" + l][0], 0.02, pta[2] - 0.04])
    t = np.clip((v[q] - e0) @ (e1 - e0) / (e1 - e0).dot(e1 - e0), 0, 1); c = e0 + t[:, None] * (e1 - e0)
    d = v[q] - c; d /= np.maximum(np.linalg.norm(d, axis=1, keepdims=True), 1e-6)
    def casco_em(d, c):
        ang = d @ casco[:, :3].T; dist = np.where(ang > 1e-6, -(c @ casco[:, :3].T + casco[:, 3]) / np.maximum(ang, 1e-6), 9)
        r = dist.min(1); w = np.exp(-(dist - r[:, None]) / 0.006) * (ang > 1e-6)
        n = w @ casco[:, :3]; return r, n / np.linalg.norm(n, axis=1, keepdims=True), (w * np.minimum(dist, 1)).sum(1) / w.sum(1)
    r, n, rs = casco_em(d, c)
    k = ss(0.098, 0.070, Y[q])
    p = c + d * (rs[:, None] + 0.002) + n * 0.006
    p[:, 1] = np.maximum(p[:, 1], -0.012)
    v[q] = v[q] * (1 - k[:, None]) + p * k[:, None]
    n[p[:, 1] <= -0.0119] = [0, -1, 0]
    over[q] = n; over_m[q] = k
n1, _ = normais(v, quads)
v += n1 * (0.004 * tenis * (1 - over_m))[:, None]

# short justo
coxa = W["thigh_l"] + W["thigh_r"]
sL = (j["qual"][1] - Y) / 0.42
barra = 0.36
short = np.where((mao + W["lowerarm_l"] + W["lowerarm_r"] + W["upperarm_l"] + W["upperarm_r"] > 0.3) | (np.abs(v[:, 0]) > 0.30), 0, ss(1.02, 1.0, Y) * ss(barra + 0.012, barra - 0.012, sL))
v += n1 * (0.006 * short)[:, None]

# ---------- mãos: aberta e fechada ----------
aberta = v.copy(); punho = v.copy()
quadro = {}
for lado, s in (("l", 1), ("r", -1)):
    P = j["pul" + lado]
    k = {d: [J(f"{lado}-finger-{d}-{i}") for i in (1, 2, 3, 4)] for d in (1, 2, 3, 4, 5)}
    d0 = unit(k[3][0] - P); a0 = k[2][0] - k[5][0]; a0 = unit(a0 - d0 * a0.dot(d0))   # a0 aponta para o lado do polegar
    palma = np.cross(d0, a0) * s
    if palma.dot(k[1][1] - k[3][0]) < 0: palma = -palma
    nomes = {1: "thumb", 2: "index", 3: "middle", 4: "ring", 5: "pinky"}
    pos = np.zeros((N, 3)); tot = np.zeros(N)
    for d in (1, 2, 3, 4, 5):
        eixo = np.cross(d0, palma)     # dobra os dedos em direção à palma
        R, T = np.eye(3), np.zeros(3)
        angs = (62, 88, 50) if d > 1 else (0, 0, 0)
        for i in range(3):
            h = k[d][i]
            if d > 1: Ri = rot(eixo, np.radians(angs[i]))
            else:
                # polegar fecha por cima dos dedos: cruza a palma
                dirp = unit(k[1][i + 1] - k[1][i])
                quer = [unit(d0 * 0.75 + palma * 0.62 + a0 * 0.25), unit(d0 * 0.62 + palma * 0.55 - a0 * 0.35), unit(d0 * 0.15 + palma * 0.35 - a0 * 0.95)][i]
                cur = R @ dirp; ax = np.cross(cur, quer)
                Ri = rot(R.T @ ax, np.arcsin(np.clip(np.linalg.norm(ax), 0, 1)))
            # M_i = M_(i-1) * gira em torno de h
            T = R @ h + T - R @ Ri @ h; R = R @ Ri
            w = W[f"{nomes[d]}_0{i+1}_{lado}"]
            pos += w[:, None] * (v @ R.T + T); tot += w
            if d == 3 and i == 1: meio = R @ ((h + k[d][i + 1]) / 2) + T
    q = tot > 0
    punho[q] = (pos + (1 - tot)[:, None] * v)[q]
    pega = P + d0 * ((k[3][0] - P).dot(d0) - 0.002) + palma * 0.030
    quadro[lado] = (d0, a0, palma, pega)

# ---------- pesos nos ossos do app ----------
OSSOS = ["pelvis", "esp1", "esp2", "esp3", "pescoco", "cabeca"]
for l in "lr": OSSOS += [x + l for x in ("clav", "bracoA", "bracoM", "bracoB", "anteA", "anteM", "anteB", "mao", "coxaA", "coxaB", "canela", "pe", "bola")]
B = {o: np.zeros(N) for o in OSSOS}
B["pelvis"] += W["pelvis"] + W["Root"]
B["esp1"] += W["spine_01"]; B["esp2"] += W["spine_02"]; B["esp3"] += W["spine_03"]; B["pescoco"] += W["neck_01"]; B["cabeca"] += W["head"]
def corrige(n): n = n * (1 - over_m[:, None]) + over * over_m[:, None]; return n / np.maximum(np.linalg.norm(n, axis=1, keepdims=True), 1e-9)
def ao_longo(a, b): d = b - a; return np.clip((v - a) @ d / d.dot(d), 0, 1)
for l in "lr":
    B["clav" + l] += W["clavicle_" + l]
    t = ao_longo(j["omb" + l], j["cot" + l]); t = ss(0.0, 0.85, t); w = W["upperarm_" + l]
    B["bracoA" + l] += w * np.clip(1 - 2 * t, 0, 1); B["bracoM" + l] += w * (1 - abs(2 * t - 1)); B["bracoB" + l] += w * np.clip(2 * t - 1, 0, 1)
    t = ao_longo(j["cot" + l], j["pul" + l]); t = ss(0.12, 1.0, t); w = W["lowerarm_" + l]
    B["anteA" + l] += w * np.clip(1 - 2 * t, 0, 1); B["anteM" + l] += w * (1 - abs(2 * t - 1)); B["anteB" + l] += w * np.clip(2 * t - 1, 0, 1)
    B["mao" + l] += W["hand_" + l] + sum(W[k] for k in W if k.endswith("_" + l) and k.split("_")[0] in ("index", "middle", "ring", "pinky", "thumb"))
    t = ss(0.05, 0.75, ao_longo(j["qua" + l], j["joe" + l])); w = W["thigh_" + l]
    B["coxaA" + l] += w * (1 - t); B["coxaB" + l] += w * t
    B["canela" + l] += W["calf_" + l]; B["pe" + l] += W["foot_" + l]; B["bola" + l] += W["ball_" + l]
P = np.stack([B[o] for o in OSSOS], 1)
P /= P.sum(1, keepdims=True)

# ---------- músculos ----------
nrm, tri = normais(punho, quads); nrm = corrige(nrm)
nl, _ = normais(suave(v, 8), quads)
x, z = np.abs(v[:, 0]), v[:, 2]
nx, ny, nz = nl[:, 0] * np.sign(v[:, 0]), nl[:, 1], nl[:, 2]
tronco = P[:, :4].sum(1) + W["clavicle_l"] + W["clavicle_r"]
M = {}
braco = W["upperarm_l"] + W["upperarm_r"]; ante = W["lowerarm_l"] + W["lowerarm_r"]; canela = W["calf_l"] + W["calf_r"]
dobra = np.zeros(N); sb = np.zeros(N); sa = np.zeros(N); sc = np.zeros(N); sp_ = np.zeros(N); cf = np.zeros(N); cl = np.zeros(N); pf = np.zeros(N)
lat = np.zeros(N)
for l, s in (("l", 1), ("r", -1)):
    lado = v[:, 0] * s > 0
    O, C, H = j["omb" + l], j["cot" + l], j["pul" + l]
    d = unit(C - O); e = unit(H - C); b = unit(e - d * e.dot(d))
    s_ = (v - O) @ d / np.linalg.norm(C - O); r = v - O - ((v - O) @ d)[:, None] * d
    r /= np.maximum(np.linalg.norm(r, axis=1, keepdims=True), 1e-6)
    sb[lado] = s_[lado]; dobra[lado] = (r @ b)[lado]; lat[lado] = (r @ (np.cross(d, b) * (1 if np.cross(d, b)[0] * s > 0 else -1)))[lado]
    d = unit(H - C); sa[lado] = ((v - C) @ d / np.linalg.norm(H - C))[lado]
    Q, K, T = j["qua" + l], j["joe" + l], j["tor" + l]
    d = unit(K - Q); s_ = (v - Q) @ d / np.linalg.norm(K - Q); r = v - Q - ((v - Q) @ d)[:, None] * d
    r /= np.maximum(np.linalg.norm(r, axis=1, keepdims=True), 1e-6)
    sc[lado] = s_[lado]; cf[lado] = r[lado, 2]; cl[lado] = r[lado, 0] * s
    d = unit(T - K); s_ = (v - K) @ d / np.linalg.norm(T - K); r = v - K - ((v - K) @ d)[:, None] * d
    r /= np.maximum(np.linalg.norm(r, axis=1, keepdims=True), 1e-6)
    sp_[lado] = s_[lado]; pf[lado] = r[lado, 2]
ombro_y = j["ombl"][1]; ox = j["ombl"][0]
cima = braco + tronco
q_y = j["quadril"][1]
nao_braco = ss(0.75, 0.35, braco)
# deltoide: capa do ombro que afina até o meio do braço
limite = 0.52 - 0.22 * np.abs(dobra)
capa = ss(limite + 0.05, limite - 0.05, sb) * ss(ox - 0.055, ox - 0.025, x) * ss(ombro_y - 0.10, ombro_y - 0.06, Y + 0.25 * np.clip(x - ox, 0, 1)) * ss(-0.75, -0.35, lat + ny * 0.4) * (cima > 0.5) * ss(0.12, 0.3, braco + ss(ox - 0.03, ox, x))
M["deltFrente"] = capa * ss(-0.05, 0.25, dobra)
M["deltLado"] = capa * ss(0.75, 0.45, np.abs(dobra))
M["deltTras"] = capa * ss(0.05, -0.25, dobra)
M["biceps"] = (braco + ante * 0.6 > 0.45) * ss(0.30, 0.42, sb + 0.10 * dobra) * ss(1.0, 0.90, sb) * ss(0.0, 0.3, dobra)
M["triceps"] = (braco > 0.4) * ss(0.24, 0.36, sb) * ss(0.95, 0.84, sb) * ss(0.05, -0.2, dobra)
M["antebraco"] = (ante > 0.5) * ss(0.02, 0.12, sa) * ss(0.85, 0.65, sa)
baixo = ombro_y - 0.175 + 0.55 * np.clip(x - 0.10, 0, 1)
M["peito"] = nao_braco * (tronco > 0.3) * ss(0.05, 0.3, nz) * ss(baixo - 0.012, baixo + 0.012, Y) * ss(ombro_y + 0.045, ombro_y + 0.015, Y + 0.10 * x) * ss(0.002, 0.010, x) * ss(ox - 0.005, ox - 0.035, x)
M["abdomen"] = (tronco > 0.5) * ss(0.35, 0.6, nz) * ss(q_y - 0.015, q_y + 0.02, Y) * ss(ombro_y - 0.175, ombro_y - 0.195, Y + 0.35 * x) * ss(0.082, 0.068, x)
M["obliquos"] = (tronco > 0.5) * ss(-0.25, 0.0, nz) * ss(q_y + 0.03, q_y + 0.07, Y - 0.2 * x) * ss(ombro_y - 0.20, ombro_y - 0.23, Y) * ss(0.075, 0.09, x)
M["dorsal"] = nao_braco * (tronco > 0.4) * ss(0.30, 0.05, nz) * ss(q_y + 0.11, q_y + 0.16, Y + 0.45 * np.clip(x - 0.03, 0, 1)) * ss(ombro_y - 0.045, ombro_y - 0.075, Y - 0.12 * x) * ss(0.012, 0.03, x) * ss(-0.02, 0.02, 0.055 - z)
larg = np.interp(Y, [ombro_y - 0.22, ombro_y - 0.05, ombro_y + 0.02, ombro_y + 0.06, ombro_y + 0.12], [0.004, 0.075, 0.16, 0.10, 0.045])
M["trapezio"] = nao_braco * (cab < 0.4) * ss(0.35, -0.05, nz - 0.5 * ny) * ss(larg + 0.012, larg - 0.012, x) * ss(ombro_y - 0.21, ombro_y - 0.17, Y) * ss(ombro_y + 0.15, ombro_y + 0.11, Y)
M["lombar"] = (tronco > 0.5) * ss(-0.2, -0.5, nz) * ss(q_y + 0.045, q_y + 0.075, Y) * ss(q_y + 0.23, q_y + 0.18, Y) * ss(0.065, 0.045, x)
M["gluteo"] = ((tronco + coxa) > 0.5) * (mao + ante < 0.2) * ss(0.12, -0.2, nz) * ss(q_y - 0.115, q_y - 0.075, Y) * ss(q_y + 0.10, q_y + 0.06, Y) * ss(0.002, 0.010, x)
M["quadriceps"] = (coxa + canela * 0.7 > 0.4) * ss(0.12, 0.22, sc + 0.12 * (1 - cl)) * ss(1.0, 0.90, sc) * ss(-0.12, 0.15, cf + 0.25 * cl) * ss(-1.0, -0.62, cl)
M["posterior"] = (coxa + canela * 0.5 > 0.4) * ss(0.20, 0.30, sc) * ss(1.02, 0.90, sc) * ss(0.0, -0.25, cf)
M["adutor"] = (coxa > 0.3) * ss(-0.35, -0.65, cl) * ss(0.02, 0.12, sc) * ss(0.72, 0.52, sc)
M["abdutor"] = ((coxa + tronco) > 0.5) * (mao + ante < 0.2) * ss(0.45, 0.75, nx) * ss(q_y - 0.08, q_y - 0.03, Y) * ss(q_y + 0.10, q_y + 0.065, Y) * ss(0.75, 0.5, nz)
M["panturrilha"] = (canela > 0.4) * ss(0.02, 0.12, sp_) * ss(0.66, 0.48, sp_) * ss(0.25, -0.1, pf)
MUSC = list(M)
Mm = np.stack([np.clip(suave(M[k].astype(float), 1), 0, 1) for k in MUSC], 1)

# ---------- sombra dos sulcos (oclusão + cavidade) ----------
import bpy  # só para lançar raios (pip install bpy)
from mathutils import Vector
from mathutils.bvhtree import BVHTree
bvh = BVHTree.FromPolygons([tuple(p) for p in aberta], [tuple(q) for q in quads])
rng = np.random.default_rng(1)
dirs = rng.normal(size=(48, 3)); dirs /= np.linalg.norm(dirs, axis=1, keepdims=True)
na, _ = normais(aberta, quads); na = corrige(na)
ao = np.zeros(N)
for i in range(N):
    o = Vector(aberta[i] + na[i] * 0.002); t = c = 0
    for d in dirs:
        k = d.dot(na[i])
        if k <= 0.05: continue
        t += k
        if bvh.ray_cast(o, Vector(d), 0.25)[0] is None: c += k
    ao[i] = c / t
ao = suave(ao, 1); ao = np.where((cab > 0.5) & (v[:, 1] > cc[1] - 0.08), 1, ao); ao = np.where(tenis > 0.5, 0.95, ao)
rel = ((v - suave(v, 12)) * nrm).sum(1); cav = np.clip(1 + rel * 90 * alvo * (over_m < 0.5), 0.55, 1.15)
sombra = np.clip((0.35 + 0.65 * ao) * cav, 0, 1)

# ---------- grava ----------
# vértices das mãos no fim, para trocar só eles entre aberta e fechada
eh_mao = np.linalg.norm(punho - aberta, axis=1) > 1e-6
viz = (A @ eh_mao.astype(float)) > 0; eh_mao |= viz
ordem = np.concatenate([np.where(~eh_mao)[0], np.where(eh_mao)[0]]); nh = int(eh_mao.sum())
inv = np.empty(N, int); inv[ordem] = np.arange(N)
idx = np.argsort(-P, 1)[:, :4]; pw = np.take_along_axis(P, idx, 1); pw /= pw.sum(1, keepdims=True)
pq = np.floor(pw * 255 + 0.5).astype(int); pq[:, 0] += 255 - pq.sum(1)
i16 = lambda a, k: np.clip(np.round(a * k), -32767, 32767).astype("<i2").tobytes()
u8 = lambda a: np.clip(np.round(a * 255), 0, 255).astype("u1").tobytes()
juntas = ["quadril", "esp1", "esp2", "esp3", "pescoco", "cabeca"] + [a + l for l in "lr" for a in ("clav", "omb", "cot", "pul", "qua", "joe", "tor", "bola")]
with open(saida, "wb") as o:
    o.write(b"BNC1" + struct.pack("<5i", N, nh, len(tri), len(OSSOS), len(MUSC)))
    o.write(np.array([j[k] for k in juntas], "<f4").tobytes())
    for l in "lr": o.write(np.array(quadro[l], "<f4").tobytes())     # direção, polegar, palma, centro da pega
    o.write(i16(punho[ordem], 15000)); o.write(i16(nrm[ordem], 32767))
    o.write(i16(aberta[ordem][-nh:], 15000)); o.write(i16(na[ordem][-nh:], 32767))
    o.write(idx[ordem].astype("u1").tobytes()); o.write(pq[ordem].astype("u1").tobytes())
    o.write(u8(sombra[ordem])); o.write(u8(short[ordem])); o.write(u8(tenis[ordem]))
    for k in range(len(MUSC)): o.write(u8(Mm[ordem, k]))
    o.write(inv[tri].astype("<u2").tobytes())
print("vértices", N, "mãos", nh, "triângulos", len(tri), "bytes", os.path.getsize(saida))
print("ossos", OSSOS); print("músculos", MUSC); print("juntas", {k: j[k].round(4).tolist() for k in juntas}); print({l: [q.round(3).tolist() for q in quadro[l]] for l in "lr"})
if os.environ.get("DEPURAR"): np.savez(os.environ["DEPURAR"], punho=punho, aberta=aberta, M=Mm, nrm=nrm, short=short, tenis=tenis, ao=sombra, tri=tri)
