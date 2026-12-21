package com.hiago.forja.data

import java.nio.charset.Charset
import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertNull
import org.junit.Test

class HevyCsvParseTest {
    private val utc = ZoneOffset.UTC
    private fun ms(y: Int, mo: Int, d: Int, h: Int, mi: Int) = LocalDateTime.of(y, mo, d, h, mi).toInstant(utc).toEpochMilli()

    private val hevy = """
        title,start_time,end_time,description,exercise_title,superset_id,exercise_notes,set_index,set_type,weight_kg,reps,distance_km,duration_seconds,rpe
        "Push","15 Dec 2026, 18:00","15 Dec 2026, 19:05","nota, com QQaspasQQ","Bench Press (Barbell)",,"",0,"warmup",40,10,,,
        "Push","15 Dec 2026, 18:00","15 Dec 2026, 19:05","nota, com QQaspasQQ","Bench Press (Barbell)",,"",1,"normal",80,8,,,
        "Push","15 Dec 2026, 18:00","15 Dec 2026, 19:05","nota, com QQaspasQQ","Lateral Raise",,"",0,"dropset",10.5,12,,,
        "Pull","16 Dec 2026, 07:30","16 Dec 2026, 08:30","","Pull Up",,"",0,"failure",,9,,,
    """.trimIndent().replace("QQ", "\"\"") // "" dentro do campo = uma aspa

    @Test fun agrupaPorTreinoELeTudo() {
        val ws = HevyCsvImporter.parse(hevy, utc)
        assertEquals(listOf("Push", "Pull"), ws.map { it.title })

        val push = ws[0]
        assertEquals(ms(2026, 12, 15, 18, 0), push.start)
        assertEquals(ms(2026, 12, 15, 19, 5), push.end)
        assertEquals("nota, com \"aspas\"", push.notes)
        assertEquals(listOf(SetType.WARMUP, SetType.NORMAL, SetType.DROP), push.sets.map { it.type })
        assertEquals(listOf(40.0, 80.0, 10.5), push.sets.map { it.weightKg })
        assertEquals(listOf(10, 8, 12), push.sets.map { it.reps })
        assertEquals(listOf(0, 1, 0), push.sets.map { it.setIndex })

        val pull = ws[1].sets.single()
        assertEquals("Pull Up", pull.exercise)
        assertEquals(0.0, pull.weightKg, 0.0)
        assertEquals(SetType.FAILURE, pull.type)
    }

    @Test fun libras_bom_crlf_eQuebraDeLinhaNoCampo() {
        val csv = "\uFEFFtitle,start_time,end_time,description,exercise_title,set_type,weight_lbs,reps\r\n" +
            "Leg,2026-12-10 10:00:00,2026-12-10 11:00:00,\"linha 1\nlinha 2\",Squat,normal,100,5\r\n" +
            "Leg,2026-12-10 10:00:00,2026-12-10 11:00:00,\"linha 1\nlinha 2\",Squat,normal,100,5\r\n"
        val w = HevyCsvImporter.parse(csv, utc).single()
        assertEquals("linha 1\nlinha 2", w.notes)
        assertEquals(45.359237, w.sets[0].weightKg, 1e-6)
        // sem set_index: numera na ordem
        assertEquals(listOf(0, 1), w.sets.map { it.setIndex })
    }

    @Test fun consertaAcentosEmbaralhados() {
        val quebrado = String("Pêndulo".toByteArray(Charsets.UTF_8), Charset.forName("GBK"))
        val csv = "title,start_time,exercise_title,weight_kg,reps\nPernas,2026-12-10 10:00,Agachamento $quebrado,60,10\n"
        assertEquals("Agachamento Pêndulo", HevyCsvImporter.parse(csv, utc).single().sets.single().exercise)
    }

    @Test fun fimAntesDoInicioViraInicio() {
        val csv = "title,start_time,end_time,exercise_title,reps\nX,2026-12-10 10:00,2026-12-10 09:00,Remada,10\n"
        val w = HevyCsvImporter.parse(csv, utc).single()
        assertEquals(w.start, w.end)
    }

    @Test fun datas() {
        assertEquals(ms(2026, 12, 15, 18, 0), HevyCsvImporter.parseDate("15 Dec 2026, 18:00", utc))
        assertEquals(ms(2026, 12, 15, 8, 5), HevyCsvImporter.parseDate("15 Dec 2026, 8:05", utc))
        assertEquals(ms(2026, 12, 15, 18, 0), HevyCsvImporter.parseDate("2026-12-15T18:00:00", utc))
        assertEquals(ms(2026, 12, 15, 15, 0), HevyCsvImporter.parseDate("2026-12-15T18:00:00+03:00", utc))
        assertEquals(ms(2026, 12, 15, 18, 0), HevyCsvImporter.parseDate("15/12/2026 18:00", utc))
        assertNull(HevyCsvImporter.parseDate("", utc))
        assertNull(HevyCsvImporter.parseDate("ontem", utc))
    }

    @Test fun arquivoInvalido() {
        assertThrows(IllegalArgumentException::class.java) { HevyCsvImporter.parse("", utc) }
        assertThrows(IllegalArgumentException::class.java) { HevyCsvImporter.parse("a,b\n1,2\n", utc) }
    }
}
