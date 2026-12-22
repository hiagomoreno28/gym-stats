"""Leitura do corpo base do MakeHuman/MPFB2 (CC0) e funções de malha."""
import gzip, json, os
import numpy as np

N = 13380  # vértices do corpo (o resto do base.obj são peças auxiliares)

class Fonte:
    def __init__(self, pasta):
        self.p = pasta
        vs, quads, grupo = [], [], None
        for l in open(os.path.join(pasta, "3dobjs/base.obj")):
            if l.startswith("v "): vs.append([float(x) for x in l.split()[1:4]])
            elif l.startswith("g "): grupo = l.split()[1]
            elif l.startswith("f ") and grupo == "body":
                quads.append([int(t.split("/")[0]) - 1 for t in l.split()[1:]])
        self.v = np.array(vs)          # x = esquerda do boneco, y = cima, z = frente (decímetros)
        self.quads = quads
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
