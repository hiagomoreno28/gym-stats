# Assa as duas texturas do corpo (roda dentro do gerar.py). Um ponto = 1 a 1,5 mm de pele.
#   relevo_t : inclinação do relevo (2 bytes), sombra dos sulcos, estria da fibra
#   pintura_t: músculo (0 = nenhum), distância até o contorno do músculo, claridade da tinta, quanto é laranja
def rasteriza(uv, tri, campos):
    """Interpola campos por vértice em cada ponto da textura."""
    m = np.zeros((ALT, LARG), bool); s = {k: np.zeros((ALT, LARG, x.shape[1]), "f4") for k, x in campos.items()}
    A, B, C = (uv[tri[:, k]] for k in range(3)); det = (B[:, 0] - A[:, 0]) * (C[:, 1] - A[:, 1]) - (C[:, 0] - A[:, 0]) * (B[:, 1] - A[:, 1])
    for i in np.where(np.abs(det) > 1e-9)[0]:
        a, b, c = A[i], B[i], C[i]; x0, y0 = np.floor(np.minimum(np.minimum(a, b), c) - .5).astype(int); x1, y1 = np.ceil(np.maximum(np.maximum(a, b), c)).astype(int)
        X, Y = np.meshgrid(np.arange(max(x0, 0), min(x1 + 1, LARG)), np.arange(max(y0, 0), min(y1 + 1, ALT))); px, py = X + .5 - a[0], Y + .5 - a[1]
        l1 = (px * (c[1] - a[1]) - (c[0] - a[0]) * py) / det[i]; l2 = ((b[0] - a[0]) * py - px * (b[1] - a[1])) / det[i]
        d = (l1 >= -1e-4) & (l2 >= -1e-4) & (l1 + l2 <= 1.0001)
        if not d.any(): continue
        yy, xx = Y[d], X[d]; l1, l2 = l1[d][:, None], l2[d][:, None]; m[yy, xx] = True
        for k, x in campos.items(): s[k][yy, xx] = x[tri[i, 0]] * (1 - l1 - l2) + x[tri[i, 1]] * l1 + x[tri[i, 2]] * l2
    return m, s

v0 = par[:, 0]; tk = tc[:len(qc) * 2]; esq_t = SA[v0][tk][:, :, 0].mean(1) > 0
semcab = SA - nA * (L @ esp)[:, None]
m_, s_ = rasteriza(pc["uv"][:corpo_n], tk[esq_t], dict(p=SA[v0], n=nA[v0], p0=semcab[v0], ao=ao2[v0][:, None], sh=short2[v0][:, None], cab=cab2[v0][:, None], ore=orelha2[v0][:, None], mao=mao2[v0][:, None], esp=(L @ esp)[v0][:, None]))
yy, xx = np.where(m_); g = {k: x[yy, xx] for k, x in s_.items()}; p = g["p"].astype(float); nn = g["n"].astype(float); nn /= np.linalg.norm(nn, axis=1, keepdims=True)
print("pontos de pele", len(p))
mus, dentro, folga, D = [], [], [], []
for i in range(0, len(p), 200000):
    a, b, c, d, _ = avalia(p[i:i + 200000], nn[i:i + 200000], fb); mus.append(a); dentro.append(b); folga.append(c); D.append(d)
mus, dentro, folga, D = map(np.concatenate, (mus, dentro, folga, D))
cab_, mao_, ore_ = g["cab"][:, 0], g["mao"][:, 0], g["ore"][:, 0]
fora = (cab_ > 0.6) | (mao_ > 0.5) | (p[:, 1] < 0.07); dentro = np.where(fora, -0.02, dentro)
borda = np.minimum(dentro, folga)
grupo_id = np.array([0 if q[1] is None else GRUPOS.index(q[1]) + 1 for q in MUSCULOS])[mus]
gm = np.where(dentro > -0.006, grupo_id, 0)
# no short só acendem os músculos que ele cobre por inteiro: a coxa acende da barra para baixo, sem pontas em cima do tecido
no_short = g["sh"][:, 0] > .5; gm = np.where(no_short & ~np.isin(gm, [GRUPOS.index("gluteo") + 1, GRUPOS.index("abdutor") + 1]), 0, gm)
# contorno do GRUPO: entre dois músculos do mesmo grupo não há corte na cor, só o sulco
rede = np.random.default_rng(5).random((64, 64, 64)).astype("f4")
def ruido(q):
    i = np.floor(q).astype(int); t = q - i; t = t * t * (3 - 2 * t); o = 0
    for a in (0, 1):
        for b in (0, 1):
            for c in (0, 1):
                o = o + rede[(i[:, 0] + a) % 64, (i[:, 1] + b) % 64, (i[:, 2] + c) % 64] * (t[:, 0] if a else 1 - t[:, 0]) * (t[:, 1] if b else 1 - t[:, 1]) * (t[:, 2] if c else 1 - t[:, 2])
    return o
def estria(p, D, passo, onda, n=5): return sum(ruido((p + D * (k * passo)) / onda) for k in range(-n, n + 1)) / (2 * n + 1)
fibra_ = estria(p, D, 0.0028, 0.0024) - .5; fibra_ += .6 * (estria(p, D, 0.004, 0.0055) - .5)
fibra_ = np.clip(fibra_ * 3.2, -1, 1)
tem = ss(-0.001, 0.006, dentro)
# relevo: barriga do músculo (sulco nas bordas) + estrias bem leves
neutro = grupo_id == 0; ALTURA = np.where(neutro, .0018, .0040) * np.where(cab_ + (p[:, 1] > 1.47) > .3, .6, 1)
fam = np.interp(np.abs(p[:, 0]), [0, .006], [0, 1])
h = ALTURA * (1 - np.exp(-np.maximum(borda, 0) / .0078)) + 0.00016 * fibra_ * tem * ss(0.001, 0.008, borda)
sulco = 1 - 0.36 * np.where(neutro, .5, 1) * tem * np.exp(-np.maximum(borda, 0) / .0022)
# pele, short, cabelo, sobrancelha, boca
clar = np.full(len(p), .60); lar = np.zeros(len(p)); gru = ruido(p / 0.0011) - .5
sh = ss(.47, .53, g["sh"][:, 0]); 
barra_ = np.exp(-((g["sh"][:, 0] - .62) / .05) ** 2) * (p[:, 1] < 0.95); cos_ = np.exp(-((p[:, 1] - 0.995) / .0035) ** 2) * (np.abs(p[:, 0]) < .3)
hc, topo_t = cabelo(g["p0"].astype(float)); mc = (cab_ > .5) * (ore_ < .30)
fio = estria(g["p0"], np.stack([g["p0"][:, 0] * 2, np.full(len(p), .02), g["p0"][:, 2] - cz + .06], 1) / 0.12, .003, .0016) - .5
hair = mc * ss(-0.003, 0.007, hc + 0.010 * fio)
cor_c = np.interp(topo_t, [0, .5, 1], [.24, .11, .075]) * (1 + 1.1 * fio)
clar = clar * (1 + .02 * gru); clar = clar * (1 - hair) + cor_c * hair
ey = J("l-eye"); dx = np.abs(p[:, 0]) - ey[0]; dy = p[:, 1] - ey[1]
sob = mc * (p[:, 2] > cz + .04) * ss(.0052, .0022, np.abs(dy - .0235 - .10 * dx + 5.5 * np.maximum(dx - .004, 0) ** 2)) * ss(-.021, -.014, dx) * ss(.028, .016, dx)
clar = clar * (1 - .72 * np.clip(sob * (1 + 1.2 * fio), 0, 1))
cil = mc * (p[:, 2] > cz + .04) * ss(.0065, .003, np.hypot(dx * .42, dy)) ; clar *= 1 - .45 * cil
by = f.v[:N][(np.abs(f.v[:N, 0]) < .004) & (cab > .5)]
lab = J("mouth") if "joint-mouth" in f.grupos else None
h = h + mc * hair * .0011 * fio * 2
h = np.where(sh > .5, h * .62 + .0009, h); h = h + .0008 * np.exp(-((g["sh"][:, 0] - .70) / .035) ** 2) * (sh > .5)
clar = clar * (1 - sh) + sh * (.12 + .03 * gru) ; lar = np.maximum(lar, sh * 0)
sombra_ = g["ao"][:, 0] * np.where(mc > 0, 1 - .0 * hair, sulco)

rel = np.zeros((ALT, LARG), "f4"); rel[yy, xx] = h
campos = [np.zeros((ALT, LARG), "f4") for _ in range(6)]
SOM, FIB, BOR, CLA, LAR, IDS = campos
SOM[yy, xx] = sombra_; FIB[yy, xx] = fibra_ * tem * (1 - hair) * .5 + .5; BOR[yy, xx] = np.clip(borda / .012, -1, 1) * .5 + .5; CLA[yy, xx] = clar; LAR[yy, xx] = lar; IDS[yy, xx] = gm

# tênis (cada ponto = posição ao redor x comprimento) e olho
pt, st = rasteriza(uvt, tt3, dict(p=geo[ids])); y_, x_ = np.where(pt); q = st["p"][y_, x_]
tz = (q[:, 2] - z0) / (z1 - z0); fk = (x_ + .5 - TEN[0] - 3) / (TEN[2] - TEN[0] - 6); lado_ = np.abs(((fk - .5 + .5) % 1) - .5) * 2   # 0 no peito do pé, 1 na sola
yq = q[:, 1] + .012; subida = .007 * ss(.8, 1, tz)
sola = ss(.0265, .0245, yq - subida * .6 - .006 * ss(.25, .0, tz)); friso = np.exp(-((yq - .0265 - subida * .6 - .006 * ss(.25, .0, tz)) / .0018) ** 2)
cad = ss(.33, .37, tz) * ss(.70, .66, tz) * ss(.30, .26, lado_); linha = cad * ss(.35, .62, np.abs(np.sin((tz - .33) / .37 * np.pi * 6)))
lingua = cad * (1 - linha); biq = ss(.80, .82, tz)
faixa = ss(.017, .012, np.abs((tz - .47) * .27 + (yq - .05) * .55)) * ss(.38, .44, lado_) * (1 - sola)
c_ = np.full(len(q), .20); c_ = np.where(biq > .5, .25, c_); c_ = c_ * (1 - lingua) + .12 * lingua; c_ = c_ * (1 - linha) + .85 * linha; c_ = c_ * (1 - sola) + .88 * sola
c_ *= 1 - .25 * (sola > .5) * ss(.6, 1, np.sin(yq * 2600)) * (lado_ < .85); c_ = np.where((sola > .5) & (yq < .006), .16, c_)
h_t = .0016 * linha + .0012 * sola - .0012 * friso + .0010 * faixa - .0008 * np.exp(-((tz - .81) / .008) ** 2) * (1 - sola)
rel[y_, x_] = h_t; SOM[y_, x_] = (1 - .35 * friso) * (.72 + .28 * ss(0, .03, yq)); FIB[y_, x_] = .5; CLA[y_, x_] = c_; LAR[y_, x_] = faixa
X, Y = np.meshgrid(np.arange(OLHO[0], OLHO[2]), np.arange(OLHO[1], OLHO[3])); r = np.hypot(X + .5 - 620, Y + .5 - 1962) / 74 * 90
o_ = np.where(r < 12, .03, np.where(r < 33, .17 + .10 * ss(12, 30, r), .58)); o_ = np.where((r > 30) & (r < 35), .09, o_)
CLA[Y, X] = o_; SOM[Y, X] = .86; FIB[Y, X] = .5; m_[Y, X] = True; m_ |= pt; BOR[~m_] = 0

# preenche em volta das ilhas para a borda não vazar
from scipy.ndimage import distance_transform_edt
ii = distance_transform_edt(~m_, return_distances=False, return_indices=True); cheio = lambda a: a[ii[0], ii[1]]
du = np.zeros_like(rel); dv = np.zeros_like(rel); R = cheio(rel); du[:, 1:-1] = (R[:, 2:] - R[:, :-2]) / 2; dv[1:-1] = (R[2:] - R[:-2]) / 2
du[~m_] = 0; dv[~m_] = 0
ESC = 0.0016   # inclinação máxima guardada: metros por ponto
print("inclinação", np.percentile(np.abs(du[m_]), [50, 90, 99, 99.9]), np.percentile(np.abs(dv[m_]), [50, 90, 99, 99.9]))
b8 = lambda a: np.clip(np.round(a * 255), 0, 255).astype("u1"); s8 = lambda a: np.clip(np.round(a / ESC * 127) + 128, 1, 255).astype("u1")
fq = np.round(cheio(FIB) * 15) / 15
relevo_t = np.stack([s8(du), s8(dv), b8(cheio(SOM)), b8(fq)], -1)
pintura_t = np.stack([cheio(IDS).astype("u1"), b8(cheio(BOR)), b8(cheio(CLA)), b8(cheio(LAR))], -1)
if os.environ.get("DEPURAR"):
    from PIL import Image
    Image.fromarray(relevo_t[..., :3]).save(os.environ["DEPURAR"] + "_relevo.png"); Image.fromarray(np.stack([pintura_t[..., 0] * 13, pintura_t[..., 1], pintura_t[..., 2]], -1)).save(os.environ["DEPURAR"] + "_pintura.png")
