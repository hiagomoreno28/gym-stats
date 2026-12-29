"""Músculos superficiais do lado esquerdo do corpo, desenhados fibra por fibra (da origem à inserção) sobre a malha.

Cada fibra é uma linha de pontos presos à pele, com meia largura em cada ponto (metros). Um ponto da pele pertence ao
músculo da fibra mais próxima; daí saem o contorno, o relevo e a direção das estrias. Medidas de anatomia comum, sem
arquivo de terceiros.
"""
import bpy  # traz mathutils junto
import numpy as np
from mathutils import Vector
from mathutils.bvhtree import BVHTree
from scipy.spatial import cKDTree

GRUPOS = ["deltFrente", "deltLado", "deltTras", "biceps", "triceps", "antebraco", "peito", "abdomen", "obliquos", "dorsal",
          "trapezio", "lombar", "gluteo", "quadriceps", "posterior", "adutor", "abdutor", "panturrilha"]

def unit(a): return a / np.linalg.norm(a)

class Lugares:
    """Converte lugares do corpo (de frente, de costas, de lado, ao redor de um membro) em pontos da pele."""
    def __init__(self, v, quads, j, braco, perna, palma, polegar):
        self.j = j; q = np.array(quads)
        def bvh(sel): return BVHTree.FromPolygons([tuple(p) for p in v], [tuple(x) for x in q[sel]])
        b = braco[q].mean(1); p = perna[q].mean(1); esq = v[q][:, :, 0].mean(1) > -0.02
        self.tronco = bvh(b < 0.75); self.braco = bvh((b > 0.02) & esq); self.perna = bvh((p > 0.02) & esq); self.tudo = bvh(b < 9)
        O, C, H = j["ombl"], j["cotl"], j["pull"]; d = unit(C - O); e = unit(H - C)
        flex = unit(e - d * e.dot(d)); lat = np.cross(d, flex); lat *= np.sign(lat[0])
        d2 = e; r = unit(polegar - d2 * polegar.dot(d2)); pa = palma - d2 * palma.dot(d2); pa = unit(pa - r * pa.dot(r))
        Q, K, T = j["qual"], j["joel"], j["torl"]
        def base(a, c):
            d = unit(c - a); f = np.array([0, 0, 1.0]); f = unit(f - d * f.dot(d)); l = np.cross(d, f); return f, l * np.sign(l[0])
        self.eixos = {"UA": (self.braco, O, C, flex, lat), "FA": (self.braco, C, H, pa, r), "TH": (self.perna, Q, K, *base(Q, K)), "SH": (self.perna, K, T, *base(K, T))}
    def ponto(self, onde, a, b):
        if onde in self.eixos:
            m, A, B, f, l = self.eixos[onde]; t = np.radians(b); d = f * np.cos(t) + l * np.sin(t); o = A + (B - A) * a
            h = m.ray_cast(Vector(o), Vector(d), 0.3)
            if h[0] is None: h = m.find_nearest(Vector(o + d * 0.08))
            return np.array(h[0])
        o, d = {"Fr": ((a, b, 0.6), (0, 0, -1)), "Bk": ((a, b, -0.6), (0, 0, 1)), "Sd": ((0.6, b, a), (-1, 0, 0)), "Top": ((a, 1.8, b), (0, -1, 0))}[onde]
        h = (self.tudo if onde in ("Fr", "Bk") else self.tronco).ray_cast(Vector(o), Vector(d), 2)
        if h[0] is None: h = self.tronco.find_nearest(Vector((0.19, b, a) if onde == "Sd" else o))   # vão da axila
        return np.array(h[0])

# lugar, músculo, grupo, fibras: ([pontos], [meia largura em cada ponto, em mm])
def F(*a): return a
MUSCULOS = [
 ("peitoral clavicular", "peito", [
   ([("Fr", .022, 1.398), ("Fr", .11, 1.392), ("Fr", .205, 1.362)], [10, 14, 9]),
   ([("Fr", .065, 1.408), ("Fr", .14, 1.398), ("Fr", .212, 1.368)], [9, 12, 8])]),
 ("peitoral esternal", "peito", [
   ([("Fr", .011, 1.368), ("Fr", .10, 1.358), ("Fr", .205, 1.350)], [9, 14, 9]),
   ([("Fr", .011, 1.340), ("Fr", .10, 1.330), ("Fr", .205, 1.342)], [10, 14, 9]),
   ([("Fr", .011, 1.312), ("Fr", .10, 1.302), ("Fr", .20, 1.335)], [10, 14, 9]),
   ([("Fr", .013, 1.284), ("Fr", .10, 1.277), ("Fr", .195, 1.325)], [10, 14, 9]),
   ([("Fr", .020, 1.262), ("Fr", .07, 1.252), ("Fr", .13, 1.264), ("Fr", .19, 1.315)], [10, 13, 12, 8])]),
 ("deltoide anterior", "deltFrente", [
   ([("Fr", .125, 1.424), ("UA", .12, 25), ("UA", .30, 55), ("UA", .53, 84)], [9, 18, 14, 4]),
   ([("Fr", .150, 1.436), ("UA", .06, 52), ("UA", .28, 66), ("UA", .53, 86)], [9, 14, 11, 4])]),
 ("deltoide lateral", "deltLado", [
   ([("Top", .185, .012), ("UA", .05, 85), ("UA", .28, 88), ("UA", .55, 90)], [12, 18, 17, 4])]),
 ("deltoide posterior", "deltTras", [
   ([("Bk", .115, 1.405), ("UA", .05, 165), ("UA", .26, 135), ("UA", .53, 95)], [9, 17, 15, 4]),
   ([("Bk", .150, 1.425), ("UA", .05, 128), ("UA", .28, 115), ("UA", .53, 93)], [9, 15, 11, 4])]),
 ("bíceps cabeça longa", "biceps", [([("UA", .25, 30), ("UA", .45, 27), ("UA", .70, 20), ("UA", .94, 8)], [6, 15, 17, 5])]),
 ("bíceps cabeça curta", "biceps", [([("UA", .25, -12), ("UA", .45, -18), ("UA", .70, -14), ("UA", .94, 0)], [6, 15, 17, 5])]),
 ("braquial", "biceps", [([("UA", .52, 78), ("UA", .74, 70), ("UA", .97, 50)], [5, 10, 6])]),
 ("tríceps lateral", "triceps", [([("UA", .22, 142), ("UA", .42, 132), ("UA", .62, 132), ("UA", .84, 152)], [8, 19, 17, 6])]),
 ("tríceps longo", "triceps", [([("UA", .18, -150), ("UA", .42, -158), ("UA", .64, -165), ("UA", .82, -174)], [9, 20, 17, 6])]),
 ("tríceps medial", "triceps", [([("UA", .55, -115), ("UA", .78, -122), ("UA", .94, -140)], [6, 12, 6])]),
 ("braquiorradial", "antebraco", [([("UA", .80, 84), ("UA", .98, 72), ("FA", .22, 62), ("FA", .52, 74)], [6, 13, 14, 5])]),
 ("extensor radial", "antebraco", [([("UA", .92, 112), ("FA", .14, 104), ("FA", .36, 108), ("FA", .62, 118)], [6, 11, 11, 4])]),
 ("extensor dos dedos", "antebraco", [([("FA", .02, 138), ("FA", .22, 142), ("FA", .45, 152), ("FA", .72, 168)], [6, 12, 11, 5])]),
 ("extensor ulnar", "antebraco", [([("FA", .04, 168), ("FA", .25, 178), ("FA", .50, -172), ("FA", .74, -165)], [6, 9, 9, 4])]),
 ("flexor ulnar", "antebraco", [([("FA", .02, -128), ("FA", .25, -128), ("FA", .52, -115), ("FA", .82, -80)], [7, 13, 11, 4])]),
 ("flexor dos dedos", "antebraco", [([("FA", .03, -78), ("FA", .25, -72), ("FA", .50, -58), ("FA", .78, -22)], [7, 12, 10, 4])]),
 ("flexor radial", "antebraco", [([("UA", .97, -58), ("FA", .20, -26), ("FA", .45, -8), ("FA", .75, 14)], [6, 11, 10, 4])]),
 ("pronador", "antebraco", [([("UA", .97, -36), ("FA", .10, 2), ("FA", .26, 34)], [6, 9, 5])]),
 ("trapézio superior", "trapezio", [
   ([("Bk", .010, 1.560), ("Bk", .040, 1.505), ("Top", .085, .000), ("Top", .140, .012)], [6, 13, 13, 8]),
   ([("Bk", .010, 1.520), ("Bk", .045, 1.475), ("Bk", .100, 1.455), ("Bk", .155, 1.440)], [8, 13, 12, 7])]),
 ("trapézio médio", "trapezio", [
   ([("Bk", .008, 1.480), ("Bk", .065, 1.442), ("Bk", .135, 1.426)], [11, 11, 6]),
   ([("Bk", .008, 1.445), ("Bk", .060, 1.422), ("Bk", .115, 1.416)], [11, 11, 6])]),
 ("trapézio inferior", "trapezio", [
   ([("Bk", .008, 1.405), ("Bk", .045, 1.400), ("Bk", .092, 1.408)], [11, 11, 6]),
   ([("Bk", .008, 1.360), ("Bk", .040, 1.375), ("Bk", .078, 1.400)], [12, 11, 6]),
   ([("Bk", .008, 1.310), ("Bk", .032, 1.342), ("Bk", .064, 1.390)], [12, 11, 6]),
   ([("Bk", .007, 1.225), ("Bk", .018, 1.280), ("Bk", .048, 1.360)], [4, 10, 7])]),
 ("infraespinal", None, [
   ([("Bk", .075, 1.352), ("Bk", .120, 1.372), ("Bk", .165, 1.385)], [9, 17, 9]),
   ([("Bk", .085, 1.325), ("Bk", .125, 1.345), ("Bk", .172, 1.370)], [6, 11, 7])]),
 ("redondo maior", "dorsal", [([("Bk", .092, 1.302), ("Bk", .140, 1.322), ("Bk", .188, 1.346)], [8, 14, 9])]),
 ("dorsal", "dorsal", [
   ([("Bk", .020, 1.262), ("Bk", .075, 1.285), ("Bk", .140, 1.292), ("Bk", .195, 1.318)], [6, 13, 13, 9]),
   ([("Bk", .018, 1.225), ("Bk", .080, 1.250), ("Bk", .145, 1.268), ("Bk", .197, 1.305)], [8, 16, 15, 9]),
   ([("Bk", .030, 1.180), ("Bk", .085, 1.212), ("Bk", .145, 1.242), ("Sd", -.020, 1.300)], [8, 17, 15, 9]),
   ([("Bk", .055, 1.140), ("Bk", .095, 1.175), ("Bk", .140, 1.215), ("Sd", -.008, 1.290)], [8, 16, 14, 9]),
   ([("Bk", .080, 1.095), ("Bk", .110, 1.135), ("Sd", -.032, 1.190), ("Sd", .002, 1.275)], [6, 13, 12, 9])]),
 ("eretores", "lombar", [([("Bk", .022, 1.010), ("Bk", .030, 1.060), ("Bk", .034, 1.110), ("Bk", .030, 1.175)], [9, 19, 20, 8])]),
 ("serrátil 1", None, [([("Sd", .080, 1.262), ("Sd", .045, 1.275), ("Sd", .015, 1.290)], [5, 10, 6])]),
 ("serrátil 2", None, [([("Sd", .080, 1.232), ("Sd", .045, 1.248), ("Sd", .010, 1.266)], [5, 10, 6])]),
 ("serrátil 3", None, [([("Sd", .072, 1.202), ("Sd", .038, 1.220), ("Sd", .003, 1.240)], [5, 10, 6])]),
 ("serrátil 4", None, [([("Sd", .060, 1.172), ("Sd", .028, 1.190), ("Sd", -.006, 1.212)], [5, 10, 6])]),
 ("reto abdominal 1", "abdomen", [([("Fr", x, 1.232), ("Fr", x, 1.208), ("Fr", x, 1.186)], [9, 13, 10]) for x in (.020, .040, .056)]),
 ("reto abdominal 2", "abdomen", [([("Fr", x, 1.166), ("Fr", x, 1.146), ("Fr", x, 1.126)], [10, 13, 10]) for x in (.020, .038, .054)]),
 ("reto abdominal 3", "abdomen", [([("Fr", x, 1.106), ("Fr", x, 1.086), ("Fr", x, 1.066)], [10, 13, 10]) for x in (.020, .038, .054)]),
 ("reto abdominal 4", "abdomen", [([("Fr", x, 1.044), ("Fr", x * .95, 1.00), ("Fr", x * .7, .94), ("Fr", x * .4, .895)], [10, 14, 10, 5]) for x in (.020, .036, .050)]),
 ("oblíquo", "obliquos", [
   ([("Sd", .070, 1.142), ("Fr", .098, 1.120), ("Fr", .080, 1.090)], [9, 13, 7]),
   ([("Sd", .025, 1.160), ("Sd", .060, 1.105), ("Fr", .084, 1.045)], [9, 15, 8]),
   ([("Sd", -.012, 1.150), ("Sd", .025, 1.085), ("Sd", .065, 1.030), ("Fr", .074, .985)], [8, 15, 15, 7]),
   ([("Sd", -.032, 1.105), ("Sd", .000, 1.055), ("Sd", .040, 1.015), ("Fr", .082, .955)], [7, 13, 12, 6])]),
 ("glúteo máximo", "gluteo", [
   ([("Bk", .022, 1.018), ("Bk", .070, .995), ("Bk", .120, .955), ("TH", .10, 128)], [7, 15, 15, 8]),
   ([("Bk", .016, .985), ("Bk", .065, .965), ("Bk", .115, .925), ("TH", .14, 122)], [8, 18, 17, 8]),
   ([("Bk", .014, .950), ("Bk", .060, .930), ("Bk", .108, .895), ("TH", .18, 118)], [8, 18, 17, 8]),
   ([("Bk", .014, .915), ("Bk", .055, .895), ("Bk", .100, .870), ("TH", .21, 122)], [8, 17, 14, 6]),
   ([("Bk", .022, .885), ("Bk", .052, .870), ("Bk", .085, .862)], [8, 13, 9])]),
 ("glúteo médio", "abdutor", [
   ([("Bk", .085, 1.035), ("Sd", -.045, .995), ("Sd", -.022, .935)], [8, 15, 8]),
   ([("Sd", -.022, 1.035), ("Sd", -.012, .990), ("Sd", -.008, .930)], [8, 15, 8]),
   ([("Sd", .020, 1.022), ("Sd", .014, .980), ("Sd", .004, .930)], [8, 13, 8])]),
 ("tensor da fáscia lata", "abdutor", [([("Sd", .058, 1.000), ("Sd", .052, .950), ("TH", .10, 62)], [7, 13, 6])]),
 ("reto femoral", "quadriceps", [([("TH", -.02, 22), ("TH", .22, 14), ("TH", .50, 8), ("TH", .82, 0)], [8, 27, 29, 8])]),
 ("vasto lateral", "quadriceps", [
   ([("TH", .12, 72), ("TH", .38, 58), ("TH", .66, 48), ("TH", .90, 32)], [9, 24, 24, 9]),
   ([("TH", .16, 96), ("TH", .42, 86), ("TH", .68, 74), ("TH", .88, 58)], [8, 20, 19, 7])]),
 ("vasto medial", "quadriceps", [([("TH", .34, -30), ("TH", .66, -38), ("TH", .84, -44), ("TH", .97, -30)], [8, 24, 27, 9])]),
 ("sartório", None, [([("Fr", .130, .990), ("TH", .08, 14), ("TH", .30, -30), ("TH", .55, -64), ("TH", .85, -92), ("SH", .05, -62)], [6, 9, 9, 9, 8, 4])]),
 ("adutor longo", "adutor", [([("Fr", .040, .880), ("TH", .18, -46), ("TH", .42, -56)], [9, 19, 7])]),
 ("grácil e adutor magno", "adutor", [([("TH", .13, -88), ("TH", .30, -92), ("TH", .52, -92), ("TH", .85, -106)], [14, 22, 14, 5])]),
 ("bíceps femoral", "posterior", [([("TH", .20, 168), ("TH", .42, 156), ("TH", .70, 142), ("TH", .98, 116)], [11, 27, 20, 6])]),
 ("semitendíneo", "posterior", [([("TH", .20, -168), ("TH", .42, -166), ("TH", .70, -154), ("TH", .99, -124)], [11, 23, 17, 5])]),
 ("semimembranáceo", "posterior", [([("TH", .40, -130), ("TH", .65, -128), ("TH", .88, -140)], [7, 14, 9])]),
 ("gastrocnêmio medial", "panturrilha", [([("TH", .985, -162), ("SH", .12, -160), ("SH", .27, -152), ("SH", .46, -160)], [8, 24, 28, 9])]),
 ("gastrocnêmio lateral", "panturrilha", [([("TH", .985, 160), ("SH", .12, 158), ("SH", .25, 148), ("SH", .41, 156)], [8, 21, 23, 9])]),
 ("sóleo", "panturrilha", [([("SH", .22, 108), ("SH", .42, 114), ("SH", .62, 146), ("SH", .72, 168)], [6, 12, 12, 5]), ([("SH", .28, -98), ("SH", .46, -108), ("SH", .62, -146), ("SH", .72, -172)], [5, 11, 12, 5])]),
 ("fibular", None, [([("SH", .07, 86), ("SH", .30, 84), ("SH", .55, 92), ("SH", .82, 118)], [1.5, 10, 9, 4])]),
 ("extensor longo do pé", None, [([("SH", .10, 60), ("SH", .32, 58), ("SH", .60, 50), ("SH", .88, 25)], [1.5, 8, 8, 4])]),
 ("tibial anterior", None, [([("SH", .07, 34), ("SH", .28, 30), ("SH", .55, 20), ("SH", .86, -5)], [2, 14, 11, 4])]),
 ("esternocleidomastóideo", None, [([("Fr", .012, 1.425), ("Sd", .050, 1.482), ("Sd", .020, 1.555)], [5, 9, 7])]),
]

def catmull(P, n):
    P = np.asarray(P, float); k = len(P); Q = np.vstack([2 * P[0] - P[1], P, 2 * P[-1] - P[-2]]); o = []
    for i in range(k - 1):
        a, b, c, d = Q[i:i + 4]
        for t in np.linspace(0, 1, n, endpoint=(i == k - 2)):
            o.append(.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t ** 3))
    return np.array(o)

def fibras(lug):
    """Pontos densos de todas as fibras: posição, meia largura, direção, músculo, fibra, posição ao longo (0 a 1)."""
    pts, larg, dire, mus, fib, ao, nor = [], [], [], [], [], [], []; nf = 0
    for m, (nome, grupo, fs) in enumerate(MUSCULOS):
        for ps, ws in fs:
            P = catmull([lug.ponto(*p) for p in ps], 24); membro = ps[1][0] in ("UA", "FA") or ps[-2][0] in ("TH", "SH"); w = np.maximum(catmull([[x] for x in ws], 24)[:, 0], 2) * 1e-3 * (1.42 if membro else 1.30)
            malha = lug.tudo if ps[0][0] in ("Fr", "Bk") else lug.braco if ps[1][0] in ("UA", "FA") else lug.perna if ps[-2][0] in ("TH", "SH") else lug.tronco
            A = [malha.find_nearest(Vector(p)) for p in P]; P = np.array([a[0][:] for a in A]); nor.append(np.array([a[1][:] for a in A]))
            d = np.gradient(P, axis=0); d /= np.maximum(np.linalg.norm(d, axis=1, keepdims=True), 1e-9)
            pts.append(P); larg.append(w); dire.append(d); mus.append(np.full(len(P), m)); fib.append(np.full(len(P), nf)); ao.append(np.linspace(0, 1, len(P))); nf += 1
    return tuple(np.concatenate(a) for a in (pts, larg, dire, mus, fib, ao, nor))

def avalia(p, nor, fb):
    """Para cada ponto da pele: músculo, quanto está dentro (m), folga até o vizinho (m), direção da fibra."""
    pts, larg, dire, mus, fib, ao, nf = fb; M = mus.max() + 1; n = len(p); K = 0.007
    S = np.full((n, M), 9.0); D = np.zeros((n, 3)); melhor = np.full(n, 9.0)
    for m in range(M):
        soma = np.zeros(n); Dm = np.zeros((n, 3)); fs = np.unique(fib[mus == m])
        for f in fs:
            q = np.where(fib == f)[0]; d, i = cKDTree(pts[q]).query(p, 3)
            s = (d - larg[q][i] + 0.03 * np.clip(0.3 - np.einsum("ijk,ik->ij", nf[q][i], nor), 0, 1)).min(1); e = np.exp(np.clip(-s / K, -60, 60)); soma += e; Dm += e[:, None] * dire[q][i[:, 0]]
        S[:, m] = -K * np.log(np.maximum(soma, 1e-26)); q = S[:, m] < melhor; melhor[q] = S[q, m]; D[q] = Dm[q]
    o = np.argsort(S, 1)[:, :2]; r = np.arange(n); D /= np.maximum(np.linalg.norm(D, axis=1, keepdims=True), 1e-12)
    return o[:, 0], -S[r, o[:, 0]] + 0.002, (S[r, o[:, 1]] - S[r, o[:, 0]]) / 2, D, S
