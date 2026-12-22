package com.hiago.forja.ui.demo

import android.opengl.GLES30.*
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** Malha do corpo (assets/boneco.bin), gerada por tools/boneco/gerar.py. */
class BodyMesh(input: InputStream) {
    val vertices: Int
    val handVertices: Int
    val triangles: Int
    val muscles: Int
    /** posição + normal (6 shorts por vértice) com a mão fechada */
    val shape: ByteBuffer
    /** o mesmo, só dos vértices das mãos (os últimos), com a mão aberta */
    val openHands: ByteBuffer
    /** 4 ossos + 4 pesos por vértice */
    val skin: ByteBuffer
    /** sombra dos sulcos, short, tênis e 1 byte livre por vértice */
    val paint: ByteBuffer
    val index: ByteBuffer
    /** articulações em repouso gravadas junto com a malha (quadril, coluna, lado esquerdo, lado direito) */
    val joints: List<V>
    private val muscle: ByteArray

    init {
        val b = ByteBuffer.wrap(input.use { it.readBytes() }).order(ByteOrder.LITTLE_ENDIAN)
        val magic = ByteArray(4).also { b.get(it) }
        require(String(magic) == "BNC1") { "boneco.bin inválido" }
        vertices = b.getInt(); handVertices = b.getInt(); triangles = b.getInt()
        require(b.getInt() == Bone.COUNT) { "ossos" }
        muscles = b.getInt()
        joints = List(22) { V(b.getFloat(), b.getFloat(), b.getFloat()) }
        b.position(b.position() + 24 * 4) // eixos das mãos, só para consulta
        fun shorts(n: Int) = ShortArray(n).also { a -> for (i in a.indices) a[i] = b.getShort() }
        fun bytes(n: Int) = ByteArray(n).also { b.get(it) }
        fun mix(n: Int): ByteBuffer {
            val p = shorts(n * 3); val q = shorts(n * 3)
            val o = direct(n * 12)
            for (i in 0 until n) { for (k in 0..2) o.putShort(p[i * 3 + k]); for (k in 0..2) o.putShort(q[i * 3 + k]) }
            o.position(0)
            return o
        }
        shape = mix(vertices)
        openHands = mix(handVertices)
        val ids = bytes(vertices * 4); val ws = bytes(vertices * 4)
        skin = direct(vertices * 8)
        for (i in 0 until vertices) { skin.put(ids, i * 4, 4); skin.put(ws, i * 4, 4) }
        skin.position(0)
        val ao = bytes(vertices); val shorts = bytes(vertices); val shoes = bytes(vertices)
        paint = direct(vertices * 4)
        for (i in 0 until vertices) paint.put(ao[i]).put(shorts[i]).put(shoes[i]).put(0)
        paint.position(0)
        muscle = bytes(vertices * muscles)
        index = direct(triangles * 6)
        repeat(triangles * 3) { index.putShort(b.getShort()) }
        index.position(0)
    }

    /** Intensidade do destaque de cada vértice para os músculos pedidos. */
    fun highlight(main: Set<Muscle>, help: Set<Muscle>): ByteBuffer {
        val o = direct(vertices)
        for (i in 0 until vertices) {
            var h = 0f
            for (m in main) h = maxOf(h, (muscle[m.ordinal * vertices + i].toInt() and 255) / 255f)
            for (m in help) h = maxOf(h, (muscle[m.ordinal * vertices + i].toInt() and 255) / 255f * 0.42f)
            o.put((h * 255).toInt().toByte())
        }
        o.position(0)
        return o
    }
}

private fun direct(n: Int): ByteBuffer = ByteBuffer.allocateDirect(n).order(ByteOrder.nativeOrder())

/**
 * Desenha o corpo e o equipamento com OpenGL ES 3: malha deformada pelos ossos na placa de vídeo, luz com sombra
 * projetada e fundo transparente. Tudo precisa ser chamado na thread do contexto OpenGL.
 */
class BodyRenderer(private val mesh: BodyMesh) {
    private val program = link(VERTEX, FRAGMENT)
    private val shadowProgram = link(VERTEX_SHADOW, "#version 300 es\nvoid main(){}")
    private val uniforms = HashMap<String, Int>()
    private val vbo = IntArray(6)
    private val vao = IntArray(3)
    private val shadowTex = IntArray(1)
    private val shadowFbo = IntArray(1)
    private val solidCount = IntArray(2)
    private var openHands = false
    private var highlighted: Pair<Set<Muscle>, Set<Muscle>>? = null

    init {
        glGenBuffers(6, vbo, 0)
        glGenVertexArrays(3, vao, 0)
        glBindVertexArray(vao[0])
        buffer(GL_ARRAY_BUFFER, vbo[0], mesh.shape, GL_DYNAMIC_DRAW)
        glEnableVertexAttribArray(0); glVertexAttribPointer(0, 3, GL_SHORT, false, 12, 0)
        glEnableVertexAttribArray(1); glVertexAttribPointer(1, 3, GL_SHORT, true, 12, 6)
        buffer(GL_ARRAY_BUFFER, vbo[1], mesh.skin, GL_STATIC_DRAW)
        glEnableVertexAttribArray(2); glVertexAttribIPointer(2, 4, GL_UNSIGNED_BYTE, 8, 0)
        glEnableVertexAttribArray(3); glVertexAttribPointer(3, 4, GL_UNSIGNED_BYTE, true, 8, 4)
        buffer(GL_ARRAY_BUFFER, vbo[2], mesh.paint, GL_STATIC_DRAW)
        glEnableVertexAttribArray(4); glVertexAttribPointer(4, 4, GL_UNSIGNED_BYTE, true, 4, 0)
        buffer(GL_ARRAY_BUFFER, vbo[3], direct(mesh.vertices), GL_DYNAMIC_DRAW)
        glEnableVertexAttribArray(5); glVertexAttribPointer(5, 1, GL_UNSIGNED_BYTE, true, 1, 0)
        buffer(GL_ELEMENT_ARRAY_BUFFER, vbo[4], mesh.index, GL_STATIC_DRAW)
        solid(vao[1], boxShape(), 0)
        solid(vao[2], cylinderShape(), 1)
        glBindVertexArray(0)

        glGenTextures(1, shadowTex, 0)
        glBindTexture(GL_TEXTURE_2D, shadowTex[0])
        glTexImage2D(GL_TEXTURE_2D, 0, GL_DEPTH_COMPONENT24, SHADOW, SHADOW, 0, GL_DEPTH_COMPONENT, GL_UNSIGNED_INT, null)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_COMPARE_MODE, GL_COMPARE_REF_TO_TEXTURE)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_COMPARE_FUNC, GL_LEQUAL)
        glGenFramebuffers(1, shadowFbo, 0)
    }

    private fun buffer(target: Int, id: Int, data: ByteBuffer, usage: Int) {
        glBindBuffer(target, id)
        glBufferData(target, data.remaining(), data, usage)
    }

    /** Peça unitária: normal + canto. O shader monta a peça do tamanho certo sem deformar o arredondado. */
    private fun solid(vao: Int, tri: FloatArray, k: Int) {
        val id = IntArray(1)
        glGenBuffers(1, id, 0)
        glBindVertexArray(vao)
        val b = direct(tri.size * 4)
        for (f in tri) b.putFloat(f)
        b.position(0)
        buffer(GL_ARRAY_BUFFER, id[0], b, GL_STATIC_DRAW)
        glEnableVertexAttribArray(0); glVertexAttribPointer(0, 3, GL_FLOAT, false, 24, 0)
        glEnableVertexAttribArray(1); glVertexAttribPointer(1, 3, GL_FLOAT, false, 24, 12)
        solidCount[k] = tri.size / 6
    }

    private fun u(p: Int, name: String) = uniforms.getOrPut("$p$name") { glGetUniformLocation(p, name) }

    /**
     * Desenha um quadro no framebuffer [target] (0 = a superfície atual). [yaw] em graus.
     */
    fun draw(demo: Demo, body: Body, pieces: List<Piece>, frame: Frame, yaw: Float, width: Int, height: Int, target: Int = 0, open: Boolean, floor: Boolean = true) {
        val key = demo.main to demo.help
        if (highlighted != key) {
            glBindBuffer(GL_ARRAY_BUFFER, vbo[3])
            glBufferSubData(GL_ARRAY_BUFFER, 0, mesh.vertices, mesh.highlight(demo.main, demo.help))
            highlighted = key
        }
        if (openHands != open) {
            glBindBuffer(GL_ARRAY_BUFFER, vbo[0])
            val from = (mesh.vertices - mesh.handVertices) * 12
            val data = if (open) mesh.openHands.duplicate() else mesh.shape.duplicate().also { it.position(from) }
            glBufferSubData(GL_ARRAY_BUFFER, from, mesh.handVertices * 12, data)
            openHands = open
        }

        val yr = rad(yaw)
        val pitch = rad(11f)
        // câmera
        val back = V(sin(yr) * cos(pitch), sin(pitch), cos(yr) * cos(pitch))
        val size = maxOf(frame.halfHeight, frame.radius)
        val dist = size * 4.4f + frame.radius * 0.5f
        val eye = frame.center + back * dist
        val aspect = width.toFloat() / height
        // o cilindro que envolve o movimento cabe na altura e na largura, em qualquer giro da câmera
        val near0 = dist - frame.radius * 0.55f
        val f = minOf(near0 / (frame.halfHeight * cos(pitch) + frame.radius * sin(pitch) * 0.9f), near0 * aspect / (frame.radius * 0.95f)) * 0.98f
        val view = look(eye, frame.center)
        val near = dist * 0.3f
        val far = dist * 2.5f
        val proj = floatArrayOf(f / aspect, 0f, 0f, 0f, 0f, f, 0f, 0f, 0f, 0f, (far + near) / (near - far), -1f, 0f, 0f, 2 * far * near / (near - far), 0f)
        val vp = mul(proj, view)

        // luz principal: alta, à esquerda da câmera
        val lyaw = yr - rad(48f)
        val light = V(sin(lyaw) * 0.62f, 0.95f, cos(lyaw) * 0.62f).norm()
        val r = size * 1.25f + 0.35f
        val lview = look(frame.center + light * (r * 2), frame.center)
        val lproj = floatArrayOf(1 / r, 0f, 0f, 0f, 0f, 1 / r, 0f, 0f, 0f, 0f, -1 / (r * 1.9f), 0f, 0f, 0f, -1.05f, 1f)
        val lvp = mul(lproj, lview)

        // 1) profundidade vista da luz
        glEnable(GL_DEPTH_TEST)
        glDepthMask(true)
        glDisable(GL_BLEND)
        glDisable(GL_CULL_FACE)
        glBindFramebuffer(GL_FRAMEBUFFER, shadowFbo[0])
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_TEXTURE_2D, shadowTex[0], 0)
        glViewport(0, 0, SHADOW, SHADOW)
        glClear(GL_DEPTH_BUFFER_BIT)
        glEnable(GL_POLYGON_OFFSET_FILL)
        glPolygonOffset(2f, 4f)
        glUseProgram(shadowProgram)
        glUniformMatrix4fv(u(shadowProgram, "uVP"), 1, false, lvp, 0)
        geometry(shadowProgram, body, pieces)
        glDisable(GL_POLYGON_OFFSET_FILL)

        // 2) imagem
        glBindFramebuffer(GL_FRAMEBUFFER, target)
        glViewport(0, 0, width, height)
        glClearColor(0f, 0f, 0f, 0f)
        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        glUseProgram(program)
        glActiveTexture(GL_TEXTURE0)
        glBindTexture(GL_TEXTURE_2D, shadowTex[0])
        glUniform1i(u(program, "uShadow"), 0)
        glUniformMatrix4fv(u(program, "uVP"), 1, false, vp, 0)
        glUniformMatrix4fv(u(program, "uLVP"), 1, false, lvp, 0)
        glUniform3f(u(program, "uEye"), eye.x, eye.y, eye.z)
        glUniform3f(u(program, "uLight"), light.x, light.y, light.z)
        val right = V(view[0], view[4], view[8])
        glUniform3f(u(program, "uRight"), right.x, right.y, right.z)
        geometry(program, body, pieces)

        // 3) chão: só a sombra e um brilho leve, sobre o fundo do app
        if (floor) {
            glEnable(GL_BLEND)
            glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA)
            glDepthMask(false)
            glUniform1i(u(program, "uMode"), 2)
            val e = size * 1.5f
            glUniform3f(u(program, "uCenter"), frame.center.x, -0.0125f, frame.center.z)
            glUniform3f(u(program, "uHalf"), e, 0f, e)
            glBindVertexArray(vao[1])
            glDrawArrays(GL_TRIANGLES, 0, 6)
            glDepthMask(true)
            glDisable(GL_BLEND)
        }
        glBindVertexArray(0)
    }

    private val bones = FloatArray(Bone.COUNT * 12)

    private fun geometry(p: Int, body: Body, pieces: List<Piece>) {
        glUniform1i(u(p, "uMode"), 0)
        body.bones.copyInto(bones)
        glUniform4fv(u(p, "uBones"), Bone.COUNT * 3, bones, 0)
        glBindVertexArray(vao[0])
        glDrawElements(GL_TRIANGLES, mesh.triangles * 3, GL_UNSIGNED_SHORT, 0)
        glUniform1i(u(p, "uMode"), 1)
        for (box in listOf(true, false)) {
            glBindVertexArray(vao[if (box) 1 else 2])
            for (s in pieces) if (s.box == box) {
                glUniform3f(u(p, "uCenter"), s.center.x, s.center.y, s.center.z)
                glUniform3f(u(p, "uHalf"), s.half.x, s.half.y, s.half.z)
                glUniform1f(u(p, "uRound"), s.round)
                val m = s.rot
                glUniformMatrix3fv(u(p, "uRot"), 1, false, floatArrayOf(m.a.x, m.a.y, m.a.z, m.b.x, m.b.y, m.b.z, m.c.x, m.c.y, m.c.z), 0)
                if (p == program) {
                    glUniform4f(u(p, "uColor"), (s.color shr 16 and 255) / 255f, (s.color shr 8 and 255) / 255f, (s.color and 255) / 255f, s.gloss)
                }
                val first = if (box) 6 else 0
                glDrawArrays(GL_TRIANGLES, first, solidCount[if (box) 0 else 1] - first)
            }
        }
    }

    companion object {
        private const val SHADOW = 1024

        private fun look(eye: V, at: V): FloatArray {
            val z = (eye - at).norm()
            val x = V.UP.cross(z).norm()
            val y = z.cross(x)
            return floatArrayOf(x.x, y.x, z.x, 0f, x.y, y.y, z.y, 0f, x.z, y.z, z.z, 0f, -x.dot(eye), -y.dot(eye), -z.dot(eye), 1f)
        }

        private fun mul(a: FloatArray, b: FloatArray) = FloatArray(16) { i ->
            val c = i / 4; val r = i % 4
            (0..3).fold(0f) { s, k -> s + a[k * 4 + r] * b[c * 4 + k] }
        }

        /** Primeiros 6 vértices: quadrado do chão. Depois, cubo de cantos arredondados (normal, canto). */
        private fun boxShape(): FloatArray {
            val o = ArrayList<Float>()
            for ((x, z) in listOf(-1f to -1f, -1f to 1f, 1f to 1f, -1f to -1f, 1f to 1f, 1f to -1f)) o.addAll(listOf(0f, 1f, 0f, x, 0f, z))
            val n = 4 // divisões do arredondado por canto
            for (axis in 0..2) for (sign in listOf(-1f, 1f)) {
                // cada face é uma grade em que a metade de fora do canto curva até 45 graus
                val steps = (0..n).map { -1f to (it.toFloat() / n - 1f) } + (0..n).map { 1f to (it.toFloat() / n) }
                fun p(i: Int, j: Int): List<Float> {
                    val (cu, u) = steps[i]; val (cv, v) = steps[j]
                    val a = tan(u * PI.toFloat() / 4); val b = tan(v * PI.toFloat() / 4)
                    val l = sqrt(1 + a * a + b * b)
                    val nn = FloatArray(3); val cc = FloatArray(3)
                    nn[axis] = sign / l; nn[(axis + 1) % 3] = a / l; nn[(axis + 2) % 3] = b / l
                    cc[axis] = sign; cc[(axis + 1) % 3] = cu; cc[(axis + 2) % 3] = cv
                    return nn.toList() + cc.toList()
                }
                for (i in 0 until steps.size - 1) for (j in 0 until steps.size - 1) {
                    o += p(i, j); o += p(i + 1, j); o += p(i + 1, j + 1); o += p(i, j); o += p(i + 1, j + 1); o += p(i, j + 1)
                }
            }
            return o.toFloatArray()
        }

        private fun cylinderShape(): FloatArray {
            val o = ArrayList<Float>()
            val seg = 40
            val n = 5
            // perfil: centro da tampa, arredondado, lateral, arredondado, centro da outra tampa -> (normal radial, normal y, canto radial, canto y)
            val prof = ArrayList<FloatArray>()
            prof += floatArrayOf(0f, 1f, 0f, 1f)
            for (i in 0..n) { val a = (PI / 2 * (1 - i / n.toFloat())).toFloat(); prof += floatArrayOf(cos(a), sin(a), 1f, 1f) }
            for (i in 0..n) { val a = (-PI / 2 * i / n.toFloat()).toFloat(); prof += floatArrayOf(cos(a), sin(a), 1f, -1f) }
            prof += floatArrayOf(0f, -1f, 0f, -1f)
            fun p(i: Int, k: Int): List<Float> {
                val a = (2 * PI * k / seg).toFloat(); val q = prof[i]
                return listOf(q[0] * cos(a), q[1], q[0] * sin(a), q[2] * cos(a), q[3], q[2] * sin(a))
            }
            for (i in 0 until prof.size - 1) for (k in 0 until seg) {
                o += p(i, k); o += p(i + 1, k); o += p(i + 1, k + 1); o += p(i, k); o += p(i + 1, k + 1); o += p(i, k + 1)
            }
            return o.toFloatArray()
        }

        private fun link(vs: String, fs: String): Int {
            val p = glCreateProgram()
            for ((type, src) in listOf(GL_VERTEX_SHADER to vs, GL_FRAGMENT_SHADER to fs)) {
                val s = glCreateShader(type)
                glShaderSource(s, src)
                glCompileShader(s)
                val ok = IntArray(1)
                glGetShaderiv(s, GL_COMPILE_STATUS, ok, 0)
                check(ok[0] != 0) { "shader: " + glGetShaderInfoLog(s) }
                glAttachShader(p, s)
            }
            glLinkProgram(p)
            val ok = IntArray(1)
            glGetProgramiv(p, GL_LINK_STATUS, ok, 0)
            check(ok[0] != 0) { "programa: " + glGetProgramInfoLog(p) }
            return p
        }

        /** Posição e normal no mundo, tanto do corpo (ossos) quanto das peças. */
        private const val GEOMETRY = """
layout(location=0) in vec3 aPos;
layout(location=1) in vec3 aNor;
layout(location=2) in uvec4 aBone;
layout(location=3) in vec4 aWeight;
uniform mat4 uVP;
uniform int uMode;
uniform vec4 uBones[96];
uniform vec3 uCenter;
uniform vec3 uHalf;
uniform float uRound;
uniform mat3 uRot;
void place(out vec3 p, out vec3 n){
  if(uMode==0){
    vec4 q=vec4(aPos/15000.0,1.0);
    vec4 r0=vec4(0.0),r1=vec4(0.0),r2=vec4(0.0);
    for(int i=0;i<4;i++){
      int b=int(aBone[i])*3; float w=aWeight[i];
      r0+=uBones[b]*w; r1+=uBones[b+1]*w; r2+=uBones[b+2]*w;
    }
    p=vec3(dot(r0,q),dot(r1,q),dot(r2,q));
    n=normalize(vec3(dot(r0.xyz,aNor),dot(r1.xyz,aNor),dot(r2.xyz,aNor)));
  }else if(uMode==1){
    p=uCenter+uRot*(aNor*(uHalf-vec3(uRound))+aPos*uRound);
    n=uRot*aPos;
  }else{
    p=uCenter+aNor*uHalf;
    n=vec3(0.0,1.0,0.0);
  }
}
"""

        private const val VERTEX_SHADOW = "#version 300 es\nprecision highp float;\nprecision highp int;\n" + GEOMETRY + """
void main(){ vec3 p,n; place(p,n); gl_Position=uVP*vec4(p,1.0); }
"""

        private const val VERTEX = "#version 300 es\nprecision highp float;\nprecision highp int;\n" + GEOMETRY + """
layout(location=4) in vec4 aPaint;
layout(location=5) in float aHot;
uniform mat4 uLVP;
out vec3 vPos;
out vec3 vNor;
out vec4 vPaint;
out float vHot;
out vec3 vSh;
void main(){
  vec3 p,n; place(p,n);
  vPos=p; vNor=n; vPaint=aPaint; vHot=aHot;
  vec4 s=uLVP*vec4(p+n*0.006,1.0);
  vSh=s.xyz*0.5+0.5;
  gl_Position=uVP*vec4(p,1.0);
}
"""

        private const val FRAGMENT = """#version 300 es
precision highp float;
precision highp int;
precision highp sampler2DShadow;
in vec3 vPos;
in vec3 vNor;
in vec4 vPaint;
in float vHot;
in vec3 vSh;
uniform sampler2DShadow uShadow;
uniform int uMode;
uniform vec3 uEye;
uniform vec3 uLight;
uniform vec3 uRight;
uniform vec3 uCenter;
uniform vec3 uHalf;
uniform vec4 uColor;
out vec4 oColor;
float lit(float spread){
  if(any(lessThan(vSh.xy,vec2(0.0)))||any(greaterThan(vSh.xy,vec2(1.0)))) return 1.0;
  float s=0.0; float t=spread/1024.0;
  // disco de 12 amostras, girado por pixel para a borda ficar macia
  float a=fract(sin(dot(gl_FragCoord.xy,vec2(12.9898,78.233)))*43758.5453)*6.2832;
  for(int i=0;i<12;i++){
    float r=sqrt((float(i)+0.5)/12.0); float b=a+float(i)*2.39996;
    s+=texture(uShadow,vec3(vSh.xy+vec2(cos(b),sin(b))*r*t,vSh.z-0.0012));
  }
  return s/12.0;
}
vec3 lin(vec3 c){ return pow(c,vec3(2.2)); }
void main(){
  if(uMode==2){
    vec2 q=(vPos.xz-uCenter.xz)/uHalf.x;
    float fade=1.0-smoothstep(0.35,1.0,length(q));
    float dark=(1.0-lit(7.0))*0.62*fade;
    float glow=0.075*fade*fade;
    float a=dark+glow*(1.0-dark);
    oColor=vec4(vec3(glow*(1.0-dark)),a);
    return;
  }
  vec3 n=normalize(vNor);
  vec3 v=normalize(uEye-vPos);
  if(uMode==1&&dot(n,v)<0.0) n=-n;
  vec3 base; float gloss; float ao=1.0; float hot=0.0; float metal=0.0;
  if(uMode==0){
    float shorts=smoothstep(0.42,0.58,vPaint.g);
    float shoe=smoothstep(0.42,0.58,vPaint.b);
    base=lin(vec3(0.70,0.71,0.735));
    base=mix(base,lin(vec3(0.17,0.18,0.205)),shorts);
    base=mix(base,lin(vec3(0.20,0.21,0.235)),shoe);
    if(shoe>0.5&&vPaint.b>0.9&&vNor.y<-0.2) base=lin(vec3(0.75));
    gloss=mix(0.38,0.15,max(shorts,shoe));
    ao=vPaint.r;
    hot=smoothstep(0.12,0.75,vHot)*min(1.0,vHot*1.25+0.12);
    hot*=1.0-0.25*shorts;
    vec3 orange=mix(lin(vec3(1.0,0.36,0.06)),lin(vec3(1.0,0.56,0.16)),clamp(n.y*0.5+0.5,0.0,1.0));
    base=mix(base,orange,hot);
  }else{
    base=lin(uColor.rgb); gloss=uColor.a; metal=smoothstep(0.7,0.9,gloss);
  }
  float sh=lit(2.6);
  float nl=dot(n,uLight);
  float key=smoothstep(-0.08,1.0,nl)*mix(0.12,1.0,sh);
  vec3 fillDir=normalize(uRight*0.8+vec3(0.0,0.15,0.0)+v*0.55);
  float fill=max(dot(n,fillDir),0.0);
  float sky=n.y*0.5+0.5;
  vec3 amb=mix(vec3(0.085,0.08,0.085),vec3(0.24,0.255,0.29),sky)*ao;
  vec3 c=base*(amb+vec3(1.0,0.965,0.91)*key*1.28*mix(ao,1.0,0.45)+vec3(0.42,0.50,0.66)*fill*0.34*ao);
  vec3 h=normalize(uLight+v);
  float p=mix(14.0,90.0,gloss);
  float spec=pow(max(dot(n,h),0.0),p)*(p+8.0)/25.0*gloss*0.16*sh*step(0.0,nl);
  float fr=pow(1.0-max(dot(n,v),0.0),3.5);
  vec3 r=reflect(-v,n);
  float env=smoothstep(-0.2,0.9,r.y)*0.55+0.12;
  c+=mix(vec3(1.0),base*2.2,metal)*spec+base*metal*env*0.9;
  c+=vec3(0.62,0.72,0.95)*fr*(0.20+0.25*sky)*ao*mix(1.0,0.5,hot);
  c+=base*hot*0.10;
  c=c/(1.0+c*0.22);
  oColor=vec4(pow(clamp(c,0.0,1.0),vec3(1.0/2.2)),1.0);
}
"""
    }
}
