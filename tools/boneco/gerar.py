"""Gera app/src/main/assets/boneco.bin: corpo atlético com esqueleto (pesos), músculos desenhados fibra por fibra em
textura (musculos.py), cabelo, tênis e mão aberta/fechada.

Uso: python3 gerar.py <pasta mpfb2> [saida.bin]
A pasta mpfb2 é a de assets do MakeHuman/MPFB2 (CC0), que vem por exemplo dentro do pacote PyPI "anny" 0.6.2
(baixe o .whl, descompacte e aponte para anny/data/mpfb2).
"""
import gzip, struct, sys, os
import numpy as np
from corpo import Fonte, N, vizinhos, normais, subdivide
from musculos import GRUPOS, MUSCULOS, Lugares, fibras, avalia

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
M = 0.80
f.alvo("macrodetails/universal-male-young-maxmuscle-averageweight", M)
f.alvo("macrodetails/universal-male-young-averagemuscle-averageweight", 1 - M)
f.alvo("macrodetails/proportions/male-young-maxmuscle-averageweight-idealproportions", 0.8)
f.alvo("torso/torso-vshape-incr", 0.10)
f.alvo("torso/torso-muscle-pectoral-incr", 0.35)
f.alvo("torso/torso-muscle-dorsi-incr", 0.15)
f.alvo("stomach/stomach-tone-incr", 0.8)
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
for s in (1, -1):
    q = np.where((v[:, 0] * s > 0.06) & (v[:, 0] * s < 0.15) & (np.abs(v[:, 1] - 1.255) < 0.045))[0]
    v = apaga(v, v[q[np.argmax(v[q, 2])]], 0.028, 60)


frente = ss(0.0, 0.05, v[:, 2]) * ss(0.02, 0.0, np.abs(v[:, 0]) - 0.05) * ss(0.80, 0.84, v[:, 1]) * ss(1.0, 0.95, v[:, 1])
m = suave(frente, 4)[:, None]; v = v * (1 - m) + suave(v, 60) * m
Y = v[:, 1]
n0, _ = normais(v, quads)
# short justo
coxa = W["thigh_l"] + W["thigh_r"]
sL = (j["qual"][1] - Y) / 0.42
barra = 0.20
short = np.where((mao + W["lowerarm_l"] + W["lowerarm_r"] + W["upperarm_l"] + W["upperarm_r"] > 0.3) | (np.abs(v[:, 0]) > 0.30), 0, ss(1.02, 1.0, Y) * ss(barra + 0.012, barra - 0.012, sL))
n1, _ = normais(v, quads); v += n1 * (0.004 * suave(short.astype(float), 1))[:, None]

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


# ---------- sombra dos sulcos (oclusão) ----------
from mathutils import Vector
from mathutils.bvhtree import BVHTree
bvh = BVHTree.FromPolygons([tuple(p) for p in aberta], [tuple(q) for q in quads])
rng = np.random.default_rng(1)
dirs = rng.normal(size=(64, 3)); dirs /= np.linalg.norm(dirs, axis=1, keepdims=True)
na, _ = normais(aberta, quads); ao = np.zeros(N)
for i in range(N):
    o = Vector(aberta[i] + na[i] * 0.002); t = c = 0
    for d in dirs:
        k = d.dot(na[i])
        if k <= 0.05: continue
        t += k
        if bvh.ray_cast(o, Vector(d), 0.16)[0] is None: c += k
    ao[i] = c / t
ao = 0.30 + 0.70 * suave(ao, 1)

# ---------- músculos ----------
bracoW = sum(W[k + "_" + l] for k in ("upperarm", "lowerarm", "hand") for l in "lr"); pernaW = W["thigh_l"] + W["calf_l"] + W["foot_l"]
fb = fibras(Lugares(aberta, quads, j, bracoW, pernaW, quadro["l"][2], quadro["l"][1]))

# ---------- cabelo curto: contorno e espessura ao redor da cabeça ----------
orelha = np.zeros(N, bool); base = os.path.join(pasta, "targets", "ears")
for a in os.listdir(base):
    if a.endswith(".target.gz"):
        for l in gzip.open(os.path.join(base, a), "rt"):
            t = l.split()
            if len(t) == 4 and t[0] != "#" and int(t[0]) < N and max(abs(float(x)) for x in t[1:]) > 0.12: orelha[int(t[0])] = True
olho_y = J("l-eye")[1]; cz = j["cabeca"][2] + 0.01
def cabelo(p):
    """distância até a linha do cabelo (m, positivo dentro) e altura relativa (0 nas laterais raspadas, 1 no topo)"""
    az = np.degrees(np.arctan2(np.abs(p[:, 0]), p[:, 2] - cz))
    linha = olho_y + np.interp(az, [0, 25, 42, 52, 62, 74, 84, 92, 104, 120, 150, 180], [.070, .068, .056, .034, .012, -.012, -.014, .010, .004, -.030, -.046, -.048])
    return p[:, 1] - linha, ss(olho_y + 0.018, olho_y + 0.062, p[:, 1])
h_, topo = cabelo(aberta); so = (cab > 0.5) & (suave(orelha.astype(float), 1) < 0.35)
esp = so * ss(-0.002, 0.014, h_) * (0.0025 + 0.0095 * topo)
esp = suave(esp, 2)
for q in (aberta, punho): q += na * esp[:, None]

# ---------- malha final: subdividida, sem o pé (o tênis entra no lugar) ----------
f.uvq = [list(q) for q in f.uvq]
import scipy.sparse as sp
from scipy.sparse.csgraph import connected_components
U0 = np.array(f.uvq); Q0 = np.array(quads); nuv = len(f.vt)
_, ilha = connected_components(sp.csr_matrix((np.ones(3 * len(U0)), (np.repeat(U0[:, 0], 3), U0[:, 1:].ravel())), shape=(nuv, nuv)))
cx = f.v[Q0].mean(1)[:, 0]
base0 = f.v[Q0]
def ilha_de(teste): return np.unique(ilha[U0[teste]][:, 0])
pe_f = (pe[Q0].min(1) > 0.5) & (aberta[Q0][:, :, 1].max(1) < 0.062)
boca = ilha[U0[:, 0]] == ilha[U0[np.argmin(np.abs(f.vt[U0].mean(1) - [0.84, 0.05]).sum(1))][0]]
fica = ~pe_f & ~boca
Q1, U1 = Q0[fica], U0[fica]
# textura só do lado esquerdo: a face da direita usa a da esquerda, espelhada
ref = f.v[:N]; from scipy.spatial import cKDTree
esp_v = cKDTree(ref).query(ref * [-1, 1, 1])[1]
chave = {tuple(sorted(q)): i for i, q in enumerate(Q1.tolist())}
UV = f.vt.copy()
for i, q in enumerate(Q1):
    if cx[fica][i] < 0:
        k = chave[tuple(sorted(esp_v[q].tolist()))]; lado_e = dict(zip(Q1[k].tolist(), U1[k].tolist()))
        for a, b in zip(q, U1[i]): UV[b] = f.vt[lado_e[esp_v[a]]]
LARG, ALT = 1024, 2048
# (ilha contém este ponto da textura original) -> retângulo de destino em pixels
def caixa(u, v_, x0, y0, x1, y1): return dict(p=(u, v_), r=(x0, y0, x1, y1))
CAIXAS = [caixa(.60, .55, 8, 8, 1016, 1500), caixa(.80, .68, 8, 1516, 480, 2040), caixa(.65, .10, 492, 1516, 748, 1772), caixa(.30, .06, 760, 1516, 1016, 1772), caixa(.12, .59, 492, 1784, 560, 1872)]
esq_f = cx[fica] > 0; destino = np.zeros_like(UV); feito = np.zeros(nuv, bool)
for c in CAIXAS:
    perto = np.where(esq_f)[0][np.argmin(np.abs(f.vt[U1[esq_f]].mean(1) - c["p"]).sum(1))]; il = ilha[U1[perto][0]]
    us = np.unique(U1[esq_f][ilha[U1[esq_f][:, 0]] == il]); a, b = f.vt[us].min(0), f.vt[us].max(0)
    x0, y0, x1, y1 = c["r"]
    dentro_ = (UV >= a - 1e-6).all(1) & (UV <= b + 1e-6).all(1) & ~feito
    usados = np.zeros(nuv, bool); usados[us] = True
    # os da direita foram copiados dos da esquerda: iguais a algum ponto desta ilha
    d, _ = cKDTree(f.vt[us]).query(UV); m = (d < 1e-7) & ~feito
    destino[m] = np.stack([x0 + (UV[m, 0] - a[0]) / (b[0] - a[0]) * (x1 - x0), y0 + (b[1] - UV[m, 1]) / (b[1] - a[1]) * (y1 - y0)], 1); feito[m] = True
falta = np.unique(U1)[~feito[np.unique(U1)]]
if len(falta): raise SystemExit(("faltou lugar na textura", len(falta), np.unique(ilha[falta], return_counts=True), f.vt[falta][:5], UV[falta][:5]))

SA, L, Q2, U2, LU = subdivide(Q1, N, U1, nuv, aberta); SP = subdivide(Q1, N, U1, nuv, punho)[0]
uv2 = LU @ destino; P2 = L @ P; ao2 = L @ ao; short2 = L @ short; cab2 = L @ cab; orelha2 = L @ orelha.astype(float); mao2 = L @ mao
nA, _ = normais(SA, Q2.tolist()); nP, _ = normais(SP, Q2.tolist())
# vértice final = (vértice, ponto de textura)
par, inv_ = np.unique(np.stack([Q2.ravel(), U2.ravel()], 1), axis=0, return_inverse=True)
pc = dict(aberta=SA[par[:, 0]], punho=SP[par[:, 0]], na=nA[par[:, 0]], np=nP[par[:, 0]], uv=uv2[par[:, 1]], w=P2[par[:, 0]])
qc = inv_.reshape(-1, 4); tc = np.concatenate([qc[:, [0, 1, 2]], qc[:, [0, 2, 3]]])
corpo_n = len(par)

# ---------- olhos ----------
io = np.unique(f.olho); mapa = {a: i for i, a in enumerate(io)}
eo = f.v[io]; co = eo.mean(0); eq = [[mapa[a] for a in q] for q in f.olho]
OLHO = (492, 1884, 748, 2040)
pecas = []
ro = np.linalg.norm(eo - co, axis=1).max()
for s in (1, -1):
    p = eo * [s, 1, 1]; c = co * [s, 1, 1]; n = (p - c) / np.linalg.norm(p - c, axis=1, keepdims=True)
    d = n * [s, 1, 1]; r = np.degrees(np.arccos(np.clip(d[:, 2], -1, 1))) / 90; a = np.arctan2(d[:, 1], d[:, 0]); r = np.minimum(r, 1.0)
    uv = np.stack([620 + np.cos(a) * r * 74, 1962 - np.sin(a) * r * 74], 1)
    t = [[q[0], q[k], q[k + 1]] for q in eq for k in range(1, len(q) - 1)]
    w = np.zeros((len(p), len(OSSOS))); w[:, OSSOS.index("cabeca")] = 1
    pecas.append((p, n, uv, w, np.array(t)[:, ::s]))

# ---------- tênis: seções do calcanhar à ponta, em volta do pé ----------
qpe = np.where((pe > 0.5) & (aberta[:, 0] > 0) & (aberta[:, 1] < 0.12))[0]; pv = aberta[qpe]
z0, z1 = pv[:, 2].min() - 0.010, pv[:, 2].max() + 0.012; NZ, NF = 34, 40
TEN = (760, 1784, 1016, 2040)
tt = (1 - np.cos(np.linspace(0, np.pi, NZ))) / 2
def perfil(z):
    q = pv[np.abs(pv[:, 2] - z) < 0.014]; b = q[q[:, 1] < 0.07]
    return b[:, 0].min(), b[:, 0].max(), q[:, 1].max()
prof = np.array([perfil(np.clip(z0 + t * (z1 - z0), pv[:, 2].min() + .012, pv[:, 2].max() - .012)) for t in tt])
from scipy.ndimage import gaussian_filter1d
prof = gaussian_filter1d(prof, 2.0, axis=0, mode="nearest")
xm = (prof[:, 0] + prof[:, 1]) / 2; xm = gaussian_filter1d(xm, 3, mode="nearest"); hw = (prof[:, 1] - prof[:, 0]) / 2 + 0.005
i7 = np.argmin(np.abs(tt - .72)); hw[i7:] = hw[i7] * np.interp(tt[i7:], [.72, 1], [1, .93]); xm[i7:] = xm[i7] + (tt[i7:] - tt[i7]) * (-.012)
ponta = np.sqrt(np.clip(1 - np.clip((tt - 0.79) / 0.21, 0, 1) ** 2.1, 0, 1)); tras = np.sqrt(np.clip(1 - np.clip((0.20 - tt) / 0.20, 0, 1) ** 2.4, 0, 1))
hw = hw * ponta * tras
topo_ = np.minimum(prof[:, 2] + 0.007, np.interp(tt, [0, .10, .22, .38, .50, .62, .80, 1], [.086, .090, .084, .086, 0.078, .063, .052, .046]))
CH = -0.012; geo = []
for i in range(NZ):
    z = z0 + tt[i] * (z1 - z0); H = (topo_[i] - CH); m = ponta[i] * tras[i]
    fecha = 0.42 + 0.58 * m; alto = H * (0.74 + 0.26 * np.sqrt(m)) if tt[i] > .5 else H * (0.80 + 0.20 * m)
    for k in range(NF):
        a = 2 * np.pi * k / NF - np.pi / 2; c, s_ = np.cos(a), np.sin(a)
        e = 0.62 if s_ < 0 else 0.86
        x = np.sign(c) * abs(c) ** e; y = np.sign(s_) * abs(s_) ** (0.50 if s_ < 0 else 0.80)
        largura = hw[i] * np.interp(y, [-1, -.55, -.35, 0.0, .5, 1], [1.0, 1.06, 1.0, .99, .90, .80])
        yy = CH + (y + 1) / 2 * alto
        # bico levemente levantado
        yy += 0.007 * ss(0.80, 1.0, tt[i]) * (1 - (y + 1) / 2)
        geo.append((xm[i] + x * largura, yy, z))
geo = np.array(geo)
def grade(i, k): return i * NF + k % NF
qt = [[grade(i, k), grade(i + 1, k), grade(i + 1, k + 1), grade(i, k + 1)] for i in range(NZ - 1) for k in range(NF)]
n_t, _ = normais(geo, qt)
if (n_t * (geo - geo.mean(0))).sum() < 0: qt = [q[::-1] for q in qt]; n_t = -n_t
n_t[:NF] = [0, .15, -1]; n_t[-NF:] = [0, .15, 1]; n_t /= np.linalg.norm(n_t, axis=1, keepdims=True)
ids, uvt = [], []
for i in range(NZ):
    for k in range(NF + 1): ids.append(grade(i, k)); uvt.append((TEN[0] + 3 + (TEN[2] - TEN[0] - 6) * k / NF, TEN[1] + 3 + (TEN[3] - TEN[1] - 6) * tt[i]))
ids = np.array(ids); uvt = np.array(uvt); g2 = lambda i, k: i * (NF + 1) + k
inv_t = qt[0][0] != grade(0, 0)
tq = [[g2(i, k), g2(i + 1, k), g2(i + 1, k + 1), g2(i, k + 1)][::-1 if inv_t else 1] for i in range(NZ - 1) for k in range(NF)]
tt3 = np.array([[q[0], q[a], q[a + 1]] for q in tq for a in (1, 2)])
bz = j["bolal"][2]
for s, l in ((1, "l"), (-1, "r")):
    p = geo[ids] * [s, 1, 1]; n = n_t[ids] * [s, 1, 1]; w = np.zeros((len(p), len(OSSOS))); k = ss(bz - 0.030, bz + 0.022, p[:, 2])
    w[:, OSSOS.index("pe" + l)] = 1 - k; w[:, OSSOS.index("bola" + l)] = k
    pecas.append((p, n, uvt, w, tt3[:, ::s]))

for p, n, uv, w, t in pecas:
    b = len(pc["uv"]); tc = np.concatenate([tc, t + b])
    for k, x in dict(aberta=p, punho=p, na=n, np=n, uv=uv, w=w).items(): pc[k] = np.concatenate([pc[k], x])
print("vértices", len(pc["uv"]), "triângulos", len(tc))

exec(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "textura.py")).read())

# ---------- grava ----------
NV = len(pc["uv"]); assert NV < 65536
eh_mao = np.linalg.norm(pc["punho"] - pc["aberta"], axis=1) > 1e-6
ordem = np.concatenate([np.where(~eh_mao)[0], np.where(eh_mao)[0]]); nh = int(eh_mao.sum()); inv = np.empty(NV, int); inv[ordem] = np.arange(NV)
Pw = pc["w"]; idx = np.argsort(-Pw, 1)[:, :4]; pw = np.take_along_axis(Pw, idx, 1); pw /= pw.sum(1, keepdims=True)
pq = np.floor(pw * 255 + 0.5).astype(int); pq[:, 0] += 255 - pq.sum(1)
i16 = lambda a, k: np.clip(np.round(a * k), -32767, 32767).astype("<i2").tobytes()
juntas = ["quadril", "esp1", "esp2", "esp3", "pescoco", "cabeca"] + [a + l for l in "lr" for a in ("clav", "omb", "cot", "pul", "qua", "joe", "tor", "bola")]
# triângulos em ordem que aproveita o cache de vértices da placa de vídeo
tf = inv[tc]; tf = tf[np.argsort(tf.min(1), kind="stable")]
with open(saida, "wb") as o:
    o.write(b"BNC2" + struct.pack("<7i", NV, nh, len(tf), len(OSSOS), len(GRUPOS), LARG, ALT))
    o.write(np.array([j[k] for k in juntas], "<f4").tobytes())
    for l in "lr": o.write(np.array(quadro[l], "<f4").tobytes())     # direção, polegar, palma, centro da pega
    o.write(i16(pc["punho"][ordem], 15000)); o.write(i16(pc["np"][ordem], 32767))
    o.write(i16(pc["aberta"][ordem][-nh:], 15000)); o.write(i16(pc["na"][ordem][-nh:], 32767))
    o.write(idx[ordem].astype("u1").tobytes()); o.write(pq[ordem].astype("u1").tobytes())
    o.write(np.clip(np.round(pc["uv"][ordem] / [LARG, ALT] * 65535), 0, 65535).astype("<u2").tobytes())
    o.write(tf.astype("<u2").tobytes())
    o.write(relevo_t.tobytes()); o.write(pintura_t.tobytes())
import zlib
print("mãos", nh, "bytes", os.path.getsize(saida), "comprimido", len(zlib.compress(open(saida, "rb").read(), 6)))
print("ossos", OSSOS); print("músculos", GRUPOS); print("juntas", {k: j[k].round(4).tolist() for k in juntas}); print({l: [q.round(3).tolist() for q in quadro[l]] for l in "lr"})
