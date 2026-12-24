package com.storebase.service;

import com.storebase.model.Backup;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BackupHorarioTest {

    /** Segundas e sextas ao meio-dia. 21/12/2026 e uma segunda. */
    private final Backup.Configuracao configuracao = new Backup.Configuracao(true,
            List.of(DayOfWeek.MONDAY, DayOfWeek.FRIDAY), LocalTime.NOON, "", 5);

    @Test
    void ultimoHorarioOlhaParaTras() {
        assertEquals(LocalDateTime.of(2026, 12, 21, 12, 0),
                BackupService.ultimoHorario(configuracao, LocalDateTime.of(2026, 12, 24, 9, 0)));
        assertEquals(LocalDateTime.of(2026, 12, 21, 12, 0),
                BackupService.ultimoHorario(configuracao, LocalDateTime.of(2026, 12, 21, 12, 0)));
        assertEquals(LocalDateTime.of(2026, 12, 18, 12, 0),
                BackupService.ultimoHorario(configuracao, LocalDateTime.of(2026, 12, 21, 11, 59)));
    }

    @Test
    void proximoHorarioOlhaParaFrente() {
        assertEquals(LocalDateTime.of(2026, 12, 25, 12, 0),
                BackupService.proximoHorario(configuracao, LocalDateTime.of(2026, 12, 21, 12, 0)));
        assertEquals(LocalDateTime.of(2026, 12, 21, 12, 0),
                BackupService.proximoHorario(configuracao, LocalDateTime.of(2026, 12, 19, 0, 0)));
    }
}
