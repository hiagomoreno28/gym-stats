package com.hiago.forja.ui.demo

/** Equipamentos: cada função devolve uma [Prop], que desenha as peças a partir do corpo já posicionado. */
internal object Gear {
    /** Barra com anilhas atravessando as duas mãos. [plate] = raio da anilha (0 = barra sem peso). */
    fun barbell(plate: Float = 0.2f, half: Float = 0.78f): Prop = { b -> inHand(3) { bar(b.handL, b.handR, plate, half) } }

    private fun Scene.bar(l: V, r: V, plate: Float, half: Float) {
        val mid = (l + r) * 0.5f
        val ax = (l - r).let { if (it.len() < 0.05f) V.SIDE else it.norm() }
        rod(mid - ax * half, mid + ax * half, 0.013f)
        if (plate > 0f) for (s in listOf(-1f, 1f)) plates(mid, ax * s, half, plate)
    }

    private fun Scene.plates(mid: V, ax: V, half: Float, plate: Float) {
        rod(mid + ax * (half - 0.2f), mid + ax * half, 0.022f)
        disc(mid + ax * (half - 0.2f), ax, 0.034f, 0.008f, STEEL, 0.9f)
        disc(mid + ax * (half - 0.165f), ax, plate, 0.022f)
        disc(mid + ax * (half - 0.165f), ax, plate * 0.80f, 0.0245f, 0x24262C)
        disc(mid + ax * (half - 0.165f), ax, plate * 0.34f, 0.027f, ACCENT, 0.4f)
        disc(mid + ax * (half - 0.115f), ax, plate * 0.72f, 0.018f)
        disc(mid + ax * (half - 0.09f), ax, 0.034f, 0.010f, STEEL, 0.9f)
    }

    /** Barra apoiada no corpo (costas, frente dos ombros, quadril) num ponto dado. */
    fun barAt(plate: Float = 0.2f, half: Float = 0.78f, padded: Boolean = false, at: (Body) -> V): Prop = { b ->
        val c = at(b)
        bar(c + V.SIDE * 0.3f, c - V.SIDE * 0.3f, plate, half)
        if (padded) rod(c - V.SIDE * 0.17f, c + V.SIDE * 0.17f, 0.04f, PAD, 0.1f)
    }

    /** Barra em trilhos verticais (Smith). */
    fun smith(at: (Body) -> V = { (it.handL + it.handR) * 0.5f }): Prop = { b ->
        val c = at(b)
        inHand(3) { bar(c + V.SIDE * 0.3f, c - V.SIDE * 0.3f, 0.2f, 0.84f) }
        for (s in listOf(-0.56f, 0.56f)) {
            beam(V(s, 0.02f, c.z + 0.03f), V(s, 2.1f, c.z + 0.03f), 0.02f)
            box(V(s, 0.02f, c.z), V(0.03f, 0.02f, 0.4f), color = FRAME, gloss = 0.5f)
            disc(V(s, c.y, c.z), V.SIDE, 0.035f, 0.03f, STEEL, 0.9f)
        }
        beam(V(-0.56f, 2.1f, c.z + 0.03f), V(0.56f, 2.1f, c.z + 0.03f), 0.02f)
    }

    private fun Scene.dumbbell(c: V, ax: V, size: Float) {
        rod(c - ax * 0.075f, c + ax * 0.075f, 0.014f)
        for (s in listOf(-1f, 1f)) {
            disc(c + ax * (s * (0.078f + 0.036f)), ax, 0.058f * size, 0.036f)
            disc(c + ax * (s * (0.078f + 0.073f)), ax, 0.040f * size, 0.004f, ACCENT, 0.4f)
        }
    }

    /** Um halter em cada mão, alinhado com a pega. */
    fun dumbbells(size: Float = 1f, left: Boolean = true, right: Boolean = true): Prop = { b ->
        if (left) inHand(1) { dumbbell(b.handL, b.thumbL.norm(), size) }
        if (right) inHand(2) { dumbbell(b.handR, b.thumbR.norm(), size) }
    }

    /** Um halter só, seguro pelas duas mãos, pendurado abaixo delas. */
    fun oneDumbbell(axis: V = V.DOWN, offset: Float = 0.06f): Prop = { b ->
        inHand(3) { dumbbell((b.handL + b.handR) * 0.5f + axis.norm() * offset, axis.norm(), 1.3f) }
    }

    private fun Scene.bell(grip: V, down: V, ax: V) {
        val a = ax.norm()
        val d = down.perp(a)
        rod(grip - a * 0.05f, grip + a * 0.05f, 0.015f, IRON, 0.5f)
        for (s in listOf(-1f, 1f)) rod(grip + a * (s * 0.052f), grip + d * 0.085f + a * (s * 0.068f), 0.015f, IRON, 0.5f)
        ball(grip + d * 0.145f, 0.095f, IRON, 0.5f)
        disc(grip + d * 0.145f + a.cross(d) * 0.088f, a.cross(d), 0.045f, 0.012f, ACCENT, 0.4f)
    }

    /** Um kettlebell entre as duas mãos, ou um em cada. */
    fun kettlebell(down: (Body) -> V = { V.DOWN }): Prop = { b -> inHand(3) { bell((b.handL + b.handR) * 0.5f, down(b), V.SIDE) } }
    /** Para onde pende o kettlebell: para baixo, ou deitado nas costas do antebraço quando a mão está por cima do punho. */
    private fun hang(wrist: V, hand: V, s: Float): V {
        val d = (hand - wrist).norm()
        val x = ((d.y - 0.1f) / 0.6f).coerceIn(0f, 1f); val k = x * x * (3 - 2 * x)
        val back = (V.SIDE * (0.8f * s) + V.FWD * 0.6f).perp(d)
        return (d + V.DOWN * 0.8f) * (1 - k) + (back + V.DOWN * 0.25f) * k
    }
    fun kettlebells(): Prop = { b ->
        inHand(1) { bell(b.handL, hang(b.wristL, b.handL, 1f), b.thumbL) }
        inHand(2) { bell(b.handR, hang(b.wristR, b.handR, -1f), b.thumbR) }
    }

    fun plate(axis: V = V.FWD): Prop = { b -> val c = (b.handL + b.handR) * 0.5f; inHand(3) { disc(c, axis, 0.17f, 0.018f); disc(c, axis, 0.055f, 0.022f, ACCENT, 0.4f) } }

    /** Pegadores soltos nas mãos (máquina, polia). */
    fun grips(left: Boolean = true, right: Boolean = true): Prop = { b ->
        if (left) rod(b.handL - b.thumbL.norm() * 0.06f, b.handL + b.thumbL.norm() * 0.06f, 0.016f, RUBBER, 0.2f)
        if (right) rod(b.handR - b.thumbR.norm() * 0.06f, b.handR + b.thumbR.norm() * 0.06f, 0.016f, RUBBER, 0.2f)
    }

    /** Braços da máquina: do pegador até o eixo [pivot] (lado esquerdo; o direito é espelhado). */
    fun lever(pivot: V, mid: V? = null): Prop = { b ->
        for ((h, s) in listOf(b.handL to 1f, b.handR to -1f)) {
            val p = V(pivot.x * s, pivot.y, pivot.z)
            val out = h + V(0.075f * s, 0f, 0f)
            rod(h - V(0.05f * s, 0f, 0f), out, 0.016f, RUBBER, 0.2f)
            val m = mid?.let { V(it.x * s, it.y, it.z) }
            if (m != null) { beam(out, m, 0.017f); beam(m, p, 0.017f) } else beam(out, p, 0.017f)
            disc(p, V.SIDE, 0.045f, 0.03f, STEEL, 0.9f)
            // o eixo fica preso numa coluna em pé no chão, do lado de fora
            val o = V(p.x + 0.045f * s, 0f, p.z)
            beam(V(o.x, 0.03f, o.z), V(o.x, p.y + 0.05f, o.z), 0.022f)
            beam(V(o.x, 0.022f, o.z - 0.22f), V(o.x, 0.022f, o.z + 0.22f), 0.022f)
        }
    }

    /** Torre com a bateria de placas: as de cima do pino sobem [lift] metros junto com o cabo. */
    private fun Scene.column(x: Float, z: Float, top: Float, lift: Float) {
        beam(V(x - 0.13f, 0.02f, z), V(x - 0.13f, top, z), 0.022f)
        beam(V(x + 0.13f, 0.02f, z), V(x + 0.13f, top, z), 0.022f)
        beam(V(x - 0.13f, top, z), V(x + 0.13f, top, z), 0.022f)
        box(V(x, 0.02f, z), V(0.19f, 0.02f, 0.16f), color = FRAME, gloss = 0.5f)
        // bateria de placas
        for (i in 0 until 9) {
            val y = 0.09f + i * 0.055f + if (i >= 5) lift else 0f
            box(V(x, y, z), V(0.095f, 0.024f, 0.045f), round = 0.006f, color = if (i == 5) ACCENT else IRON, gloss = 0.4f)
        }
        for (s in listOf(-0.062f, 0.062f)) rod(V(x + s, 0.05f, z), V(x + s, top, z), 0.007f)
        rod(V(x, 0.55f + lift, z), V(x, top, z), 0.0045f, 0xAEB4BE, 0.6f)
    }

    /**
     * Torre de polia. O cabo sai de [anchor] até o meio das mãos ([both] = um cabo por mão).
     * [column] desenha a torre atrás da polia, do lado [away] (+1 = à frente do boneco).
     */
    fun cable(anchor: V, both: Boolean = false, column: Boolean = true, away: Float = 1f, from: (Body) -> List<V> = { if (both) listOf(it.handL, it.handR) else listOf((it.handL + it.handR) * 0.5f) }): Prop = { b ->
        for (p in from(b)) rod(p, anchor, 0.0045f, 0xAEB4BE, 0.6f)
        disc(anchor, V.SIDE, 0.05f, 0.014f, STEEL, 0.9f)
        val travel = pulled(b) { m -> from(m).maxOf { (it - anchor).len() } }
        cableTravel = maxOf(cableTravel, travel)
        if (column) {
            val z = anchor.z + away * 0.16f
            column(anchor.x, z, maxOf(anchor.y + 0.12f, 1.9f), minOf(travel, 1.1f))
            beam(V(anchor.x, anchor.y + 0.02f, anchor.z), V(anchor.x, anchor.y + 0.02f, z), 0.02f)
        }
    }

    /** Duas torres de polia, uma de cada lado (crossover). [cross] = cada mão puxa o cabo do lado oposto. */
    fun crossover(x: Float, y: Float, z: Float, cross: Boolean = false, left: Boolean = true, right: Boolean = true): Prop = { b ->
        for (s in listOf(1f, -1f)) {
            val a = V(x * s, y, z)
            val h = if ((s > 0) != cross) b.handL else b.handR
            val used = if ((s > 0) != cross) left else right
            if (used) rod(h, a, 0.0045f, 0xAEB4BE, 0.6f)
            disc(a, V.FWD, 0.05f, 0.014f, STEEL, 0.9f)
            // torre: duas colunas com a bateria de placas no meio, que sobe quando a mão puxa
            val lift = if (used) pulled(b) { m -> ((if ((s > 0) != cross) m.handL else m.handR) - a).len() } else 0f
            cableTravel = maxOf(cableTravel, lift)
            val tx = (x + 0.06f) * s
            for (d in listOf(-0.125f, 0.125f)) beam(V(tx, 0.02f, z + d), V(tx, 2.0f, z + d), 0.022f)
            beam(V(tx, 2.0f, z - 0.125f), V(tx, 2.0f, z + 0.125f), 0.022f)
            beam(V(tx, y, z - 0.125f), V(tx, y, z + 0.125f), 0.012f)
            for (i in 0 until 9) {
                val py = 0.09f + i * 0.055f + if (i >= 5) minOf(lift, 1.1f) else 0f
                box(V(tx, py, z), V(0.045f, 0.024f, 0.09f), round = 0.006f, color = if (i == 5) ACCENT else IRON, gloss = 0.4f)
            }
            rod(V(tx, 0.55f + minOf(lift, 1.1f), z), V(tx, 2.0f, z), 0.0045f, 0xAEB4BE, 0.6f)
            box(V((x + 0.06f) * s, 0.02f, z), V(0.12f, 0.02f, 0.2f), color = FRAME, gloss = 0.5f)
        }
    }

    /** Barra curta presa num cabo. */
    fun shortBar(half: Float = 0.25f): Prop = { b -> inHand(3) { bar(b.handL, b.handR, 0f, half) } }

    /** Corda: duas pontas saindo do cabo e passando pelas mãos. */
    fun rope(anchor: V): Prop = { b ->
        val m = (b.handL + b.handR) * 0.5f
        val k = m + (anchor - m).norm() * 0.09f
        for ((h, t) in listOf(b.handL to b.thumbL, b.handR to b.thumbR)) {
            val d = (h - k).norm()
            rod(k, h + d * 0.05f, 0.012f, 0xC9BDA4, 0.05f)
            ball(h + d * 0.065f, 0.02f, RUBBER, 0.1f)
        }
        ball(k, 0.016f)
    }

    /** Elástico: das mãos até um ponto fixo (ou até os pés). */
    fun band(to: (Body) -> List<Pair<V, V>>): Prop = { b -> for ((p, q) in to(b)) rod(p, q, 0.008f, ACCENT, 0.1f) }

    // ---------- bancos e apoios ----------
    /** Banco reto com tampo em [top], de [z0] a [z1]. */
    fun bench(top: Float = 0.42f, z0: Float = -0.95f, z1: Float = 0.16f, x: Float = 0f): Prop = {
        box(V(x, top - 0.035f, (z0 + z1) / 2), V(0.14f, 0.035f, (z1 - z0) / 2), round = 0.022f)
        for (z in listOf(z0 + 0.12f, z1 - 0.12f)) {
            beam(V(x, 0.03f, z), V(x, top - 0.09f, z))
            beam(V(x - 0.2f, 0.022f, z), V(x + 0.2f, 0.022f, z), 0.022f)
        }
        beam(V(x, top - 0.09f, z0 + 0.12f), V(x, top - 0.09f, z1 - 0.12f), 0.022f)
    }

    /** Banco lateral (deitado de atravessado): comprido no eixo x. */
    fun benchAcross(top: Float, z: Float, half: Float = 0.5f, depth: Float = 0.15f): Prop = {
        box(V(0f, top - 0.04f, z), V(half, 0.04f, depth), round = 0.022f)
        for (x in listOf(-half + 0.12f, half - 0.12f)) {
            beam(V(x, 0.03f, z), V(x, top - 0.1f, z))
            beam(V(x, 0.022f, z - 0.18f), V(x, 0.022f, z + 0.18f), 0.022f)
        }
    }

    /** Assento, com encosto se [back] não for nulo (inclinação do tronco). [p] = quadril. */
    fun seat(p: V, back: Float? = null, length: Float = 0.38f, backLen: Float = 0.72f, post: Boolean = true, front: Boolean = false): Prop = {
        val y = p.y - 0.155f
        pad(V(0f, y, p.z - 0.13f), V(0f, y, p.z - 0.13f + length), V.UP, 0.32f)
        if (post) {
            beam(V(0f, 0.03f, p.z + 0.04f), V(0f, y - 0.05f, p.z + 0.04f), 0.03f)
            box(V(0f, 0.02f, p.z + 0.02f), V(0.2f, 0.02f, 0.28f), color = FRAME, gloss = 0.5f)
        }
        if (back != null) {
            val u = torsoUp(back); val f = torsoFwd(back) * (if (front) -1f else 1f)
            val a = p + u * 0.06f - f * 0.165f
            val c = p + u * backLen - f * 0.165f
            pad(a, c, f, 0.30f)
            beam(p + u * 0.35f - f * 0.215f, V(0f, 0.03f, p.z - 0.32f * (if (front) -1f else 1f)), 0.024f)
            beam(V(0f, 0.03f, p.z), V(0f, 0.03f, p.z - 0.32f * (if (front) -1f else 1f)), 0.024f)
        }
    }

    /** Colchonete no chão. */
    fun mat(z0: Float, z1: Float, half: Float = 0.33f): Prop = {
        box(V(0f, -0.004f, (z0 + z1) / 2), V(half, 0.008f, (z1 - z0) / 2), round = 0.007f, color = 0x3A3F4A, gloss = 0.05f)
    }

    /** Rolo acolchoado na frente ou atrás das canelas, com o braço da máquina até [pivot]. */
    fun roller(side: Float, pivot: V? = null, along: Float = 0.06f): Prop = { b ->
        val a = (b.ankleL + b.ankleR) * 0.5f
        val k = (b.kneeL + b.kneeR) * 0.5f
        val d = (a - k).norm()
        val n = d.cross(V.SIDE).norm() * side
        val c = a - d * along + n * 0.098f
        rod(c - V.SIDE * 0.27f, c + V.SIDE * 0.27f, 0.048f, PAD, 0.12f)
        rod(c - V.SIDE * 0.31f, c + V.SIDE * 0.31f, 0.014f)
        if (pivot != null) for (s in listOf(-0.31f, 0.31f)) {
            beam(c + V.SIDE * s, V(s, pivot.y, pivot.z), 0.016f)
            disc(V(s, pivot.y, pivot.z), V.SIDE, 0.045f, 0.022f, STEEL, 0.9f)
        }
    }

    /** Plataforma sob os pés, perpendicular à sola. */
    fun footPlate(half: V = V(0.3f, 0.24f, 0f), rails: Boolean = false, carriage: Boolean = false): Prop = { b ->
        val n = b.soleL
        val mid = (b.toeL + b.toeR + b.ankleL + b.ankleR) * 0.25f + n * 0.095f
        val c = V(0f, mid.y, mid.z)
        val up = V.UP.perp(n)
        box(c, V(half.x, half.y, 0.014f), Rot(up.cross(n), up, n), 0.008f, FRAME, 0.55f)
        if (carriage) for (s in listOf(-1f, 1f)) {
            rod(c + n * 0.05f + V.SIDE * (0.2f * s), c + n * 0.05f + V.SIDE * (0.52f * s), 0.02f)
            disc(c + n * 0.05f + V.SIDE * (0.40f * s), V.SIDE, 0.19f, 0.022f)
            disc(c + n * 0.05f + V.SIDE * (0.45f * s), V.SIDE, 0.19f, 0.022f)
        }
        if (rails) for (s in listOf(-0.24f, 0.24f)) beam(c + n * 0.55f + V.SIDE * s, c - n * 0.45f + V.SIDE * s, 0.02f)
    }

    /** Degrau ou caixa com a face de cima em [top]. */
    fun step(top: Float, z: Float, halfZ: Float = 0.15f, halfX: Float = 0.3f, x: Float = 0f): Prop = {
        box(V(x, top / 2 - 0.006f, z), V(halfX, top / 2 - 0.006f, halfZ), round = 0.015f, color = 0x3A3F4A, gloss = 0.15f)
    }

    /** Barra fixa com as duas colunas. */
    fun pullBar(y: Float, z: Float = 0f): Prop = {
        rod(V(-0.7f, y, z), V(0.7f, y, z), 0.016f)
        for (s in listOf(-0.7f, 0.7f)) {
            beam(V(s, 0.03f, z), V(s, y + 0.03f, z), 0.028f)
            box(V(s, 0.02f, z), V(0.035f, 0.02f, 0.32f), color = FRAME, gloss = 0.5f)
        }
    }

    /** Barras paralelas na altura [y]. */
    fun dipBars(y: Float, x: Float, z0: Float = -0.32f, z1: Float = 0.3f): Prop = {
        for (s in listOf(-x, x)) {
            rod(V(s, y, z0), V(s, y, z1), 0.018f)
            for (z in listOf(z0 + 0.04f, z1 - 0.04f)) beam(V(s, 0.02f, z), V(s, y - 0.02f, z), 0.02f)
            box(V(s, 0.02f, (z0 + z1) / 2), V(0.035f, 0.02f, (z1 - z0) / 2 + 0.1f), color = FRAME, gloss = 0.5f)
        }
    }

    /** Fita de suspensão ou argolas presas em [anchor]. */
    fun straps(anchor: V, spread: Float = 0f): Prop = { b ->
        for ((h, t, s) in listOf(Triple(b.handL, b.thumbL, 1f), Triple(b.handR, b.thumbR, -1f))) {
            rod(h, anchor + V(spread * s, 0f, 0f), 0.007f, ACCENT, 0.1f)
            rod(h - t.norm() * 0.06f, h + t.norm() * 0.06f, 0.016f, RUBBER, 0.2f)
        }
    }

    fun raw(draw: Scene.() -> Unit): Prop = { draw() }

    /** Apoio de coxas/ombros: rolo atravessado num ponto do corpo. */
    /** Rolo no vão de trás dos joelhos, encostado na coxa e na panturrilha. */
    fun kneePit(r: Float): Prop = pads(r) { b ->
        val k = (b.kneeL + b.kneeR) * 0.5f
        val up = (b.pelvis - k).norm(); val down = ((b.ankleL + b.ankleR) * 0.5f - k).norm()
        k + (up + down).norm() * ((r + 0.07f) / ((up - down).len() * 0.5f).coerceAtLeast(0.45f))
    }

    fun pads(r: Float = 0.05f, half: Float = 0.24f, at: (Body) -> V): Prop = { b ->
        val c = at(b)
        rod(c - V.SIDE * half, c + V.SIDE * half, r, PAD, 0.12f)
    }
}
