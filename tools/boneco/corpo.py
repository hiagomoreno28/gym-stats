"""Leitura do corpo base do MakeHuman/MPFB2 (CC0) e funções de malha."""
import gzip, json, os
import numpy as np

N = 13380  # vértices do corpo (o resto do base.obj são peças auxiliares)

class Fonte:
    def __init__(self, pasta):
        self.p = pasta
        vs, vt, quads, uvq, olho, grupo = [], [], [], [], [], None
        for l in open(os.path.join(pasta, "3dobjs/base.obj")):
            if l.startswith("v "): vs.append([float(x) for x in l.split()[1:4]])
            elif l.startswith("vt "): vt.append([float(x) for x in l.split()[1:3]])
            elif l.startswith("g "): grupo = l.split()[1]
            elif l.startswith("f ") and grupo == "body":
                quads.append([int(t.split("/")[0]) - 1 for t in l.split()[1:]]); uvq.append([int(t.split("/")[1]) - 1 for t in l.split()[1:]])
            elif l.startswith("f ") and grupo == "helper-l-eye": olho.append([int(t.split("/")[0]) - 1 for t in l.split()[1:]])
        self.v = np.array(vs)          # x = esquerda do boneco, y = cima, z = frente (decímetros)
        self.quads, self.uvq, self.vt, self.olho = quads, uvq, np.array(vt), olho
        self.grupos = json.load(open(os.path.join(pasta, "mesh_metadata/basemesh_vertex_groups.json")))
        self.pesos = json.load(open(os.path.join(pasta, "rigs/standard/weights.game_engine.json")))["weights"]
        self.rig = json.load(open(os.path.join(pasta, "rigs/standard/rig.game_engine.json")))["bones"] \
            if "bones" in json.load(open(os.path.join(pasta, "rigs/standard/rig.game_engine.json"))) \
            else json.load(open(os.path.join(pasta, "rigs/standard/rig.game_engine.json")))

    def alvo(self, nome, k):
        for l in gzip.open(os.path.join(self.p, "targets", nome + ".target.gz"), "rt"):
            t = l.split()
            if len(t) == 4 and t[0] != "#": self.v[int(t[0])] += k * np.array([float(x) for x in t[1:]])

    def junta(self, nome):
        a = [i for r in self.grupos[nome] for i in (range(r[0], r[1] + 1) if isinstance(r, list) else [r])]
        return self.v[a].mean(0)

def vizinhos(quads, n):
    import scipy.sparse as sp
    i, j = [], []
    for q in quads:
        for a, b in zip(q, q[1:] + q[:1]): i += [a, b]; j += [b, a]
    A = sp.csr_matrix((np.ones(len(i)), (i, j)), shape=(n, n)); A.data[:] = 1
    return sp.diags(1 / np.maximum(np.asarray(A.sum(1)).ravel(), 1)) @ A

def normais(v, quads):
    t = np.array([[q[0], q[k], q[k + 1]] for q in quads for k in range(1, len(q) - 1)])
    f = np.cross(v[t[:, 1]] - v[t[:, 0]], v[t[:, 2]] - v[t[:, 0]])
    n = np.zeros_like(v)
    for k in range(3): np.add.at(n, t[:, k], f)
    return n / np.maximum(np.linalg.norm(n, axis=1, keepdims=True), 1e-12), t

def subdivide(quads, n, uvq, nuv, v):
    """Catmull-Clark de uma vez. Devolve posições, matriz linear (pesos e afins), quads, quads de textura e matriz linear da textura."""
    import scipy.sparse as sp
    q = np.array(quads); u = np.array(uvq); F = len(q)
    def linear(q, n):
        a = np.stack([q, np.roll(q, -1, 1)], 2).reshape(-1, 2); a.sort(1)
        e, ie = np.unique(a, axis=0, return_inverse=True); E = len(e); ie = ie.reshape(F, 4)
        r = np.concatenate([np.arange(n), np.repeat(n + np.arange(E), 2), np.repeat(n + E + np.arange(F), 4)])
        c = np.concatenate([np.arange(n), e.ravel(), q.ravel()]); d = np.concatenate([np.ones(n), np.full(2 * E, .5), np.full(4 * F, .25)])
        novos = np.stack([np.stack([q[:, k], n + ie[:, k], n + E + np.arange(F), n + ie[:, k - 1]], 1) for k in range(4)], 1).reshape(-1, 4)
        return sp.csr_matrix((d, (r, c)), shape=(n + E + F, n)), novos, e, ie
    L, Q, e, ie = linear(q, n); LU, U, _, _ = linear(u, nuv); E = len(e)
    f = v[q].mean(1); lados = np.bincount(ie.ravel(), minlength=E); som = np.zeros((E, 3)); np.add.at(som, ie.ravel(), np.repeat(f, 4, 0))
    meio = v[e].mean(1); borda = lados < 2
    ev = np.where(borda[:, None], meio, (v[e].sum(1) + som) / 4)
    val = np.bincount(q.ravel(), minlength=n); mf = np.zeros((n, 3)); np.add.at(mf, q.ravel(), np.repeat(f, 4, 0)); mf /= np.maximum(val, 1)[:, None]
    ve = np.bincount(e.ravel(), minlength=n); me = np.zeros((n, 3)); np.add.at(me, e.ravel(), np.repeat(meio, 2, 0)); me /= np.maximum(ve, 1)[:, None]
    k = np.maximum(ve, 3)[:, None]; vv = (mf + 2 * me + (k - 3) * v) / k
    vb = np.zeros(n, bool); vb[e[borda].ravel()] = True
    mb = np.zeros((n, 3)); cb = np.zeros(n); np.add.at(mb, e[borda].ravel(), np.repeat(meio[borda], 2, 0)); np.add.at(cb, e[borda].ravel(), 1)
    vv[vb] = v[vb] * .5 + (mb[vb] / cb[vb][:, None]) * .5; vv[val == 0] = v[val == 0]
    return np.concatenate([vv, ev, f]), L, Q, U, LU
