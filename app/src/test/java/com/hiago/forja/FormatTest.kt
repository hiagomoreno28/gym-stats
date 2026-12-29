package com.hiago.forja

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {
    @Test fun e1rm_usaEpley() {
        assertEquals(0.0, e1rm(100.0, 0), 1e-9)
        assertEquals(100.0, e1rm(100.0, 1), 1e-9)
        assertEquals(100.0 * (1 + 10 / 30.0), e1rm(100.0, 10), 1e-9)
    }

    @Test fun fmtKg_semZerosInuteis() {
        assertEquals("80", fmtKg(80.0))
        assertEquals("82,5", fmtKg(82.5))
        assertEquals("10,3", fmtKg(10.25 + 0.05))
        assertEquals("82.5", fmtKgPonto(82.5))
    }

    @Test fun fmtDuration_horasEMinutos() {
        assertEquals("0min", fmtDuration(-5))
        assertEquals("45min", fmtDuration(45 * 60_000L))
        assertEquals("1h 05min", fmtDuration(65 * 60_000L))
    }

    @Test fun weekStart_eSegundaFeira() {
        assertEquals(LocalDate.of(2026, 12, 14), weekStart(LocalDate.of(2026, 12, 17))) // quinta
        assertEquals(LocalDate.of(2026, 12, 14), weekStart(LocalDate.of(2026, 12, 14))) // segunda
        assertEquals(LocalDate.of(2026, 12, 14), weekStart(LocalDate.of(2026, 12, 20))) // domingo
    }
}
