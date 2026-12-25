package com.storebase.repository;

import com.storebase.model.Integracoes.Feriado;
import com.storebase.model.Integracoes.Vencimentos;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Os nacionais sao do banco todo; os locais e a regra de vencimento, de cada empresa. */
@Repository
public class FeriadoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** O proprio dia, ou o proximo dia util quando a empresa pede para adiar. */
    public LocalDate diaUtil(LocalDate dia) {
        return jdbcTemplate.queryForObject("SELECT proximo_dia_util(?)", LocalDate.class, dia);
    }

    public List<Integer> anosBaixados() {
        return jdbcTemplate.queryForList(
                "SELECT DISTINCT EXTRACT(YEAR FROM data)::int FROM feriado_nacional ORDER BY 1", Integer.class);
    }

    /** Troca o ano inteiro de uma vez. */
    @Transactional
    public void substituirAno(int ano, List<Feriado> feriados) {
        jdbcTemplate.update("DELETE FROM feriado_nacional WHERE EXTRACT(YEAR FROM data) = ?", ano);
        feriados.forEach(f -> jdbcTemplate.update(
                "INSERT INTO feriado_nacional (data, nome) VALUES (?, ?) ON CONFLICT DO NOTHING", f.data(), f.nome()));
    }

    /** Nacionais e locais do periodo, com os de todo ano repetidos em cada ano dele. */
    public List<Feriado> entre(LocalDate de, LocalDate ate, boolean comNacionais) {
        List<Feriado> feriados = new ArrayList<>();
        if (comNacionais) {
            feriados.addAll(jdbcTemplate.query("SELECT data, nome FROM feriado_nacional WHERE data BETWEEN ? AND ?",
                    (rs, rowNum) -> new Feriado(null, rs.getObject("data", LocalDate.class), rs.getString("nome"),
                            false, false), de, ate));
        }
        for (Feriado local : locais()) {
            if (!local.todoAno()) {
                if (!local.data().isBefore(de) && !local.data().isAfter(ate)) {
                    feriados.add(local);
                }
                continue;
            }
            for (int ano = Math.max(de.getYear(), local.data().getYear()); ano <= ate.getYear(); ano++) {
                // 29 de fevereiro so existe nos anos bissextos.
                if (local.data().getMonthValue() == 2 && local.data().getDayOfMonth() == 29
                        && !java.time.Year.isLeap(ano)) {
                    continue;
                }
                LocalDate dia = local.data().withYear(ano);
                if (!dia.isBefore(de) && !dia.isAfter(ate)) {
                    feriados.add(new Feriado(local.id(), dia, local.nome(), true, true));
                }
            }
        }
        feriados.sort(java.util.Comparator.comparing(Feriado::data).thenComparing(Feriado::nome));
        return feriados;
    }

    public List<Feriado> locais() {
        return jdbcTemplate.query("SELECT * FROM feriado_local ORDER BY data, nome", (rs, rowNum) -> new Feriado(
                rs.getInt("id"), rs.getObject("data", LocalDate.class), rs.getString("nome"), true,
                rs.getBoolean("todo_ano")));
    }

    public int inserirLocal(LocalDate data, String nome, boolean todoAno) {
        return jdbcTemplate.queryForObject("INSERT INTO feriado_local (data, nome, todo_ano) VALUES (?, ?, ?) "
                + "RETURNING id", Integer.class, data, nome, todoAno);
    }

    public int excluirLocal(int id) {
        return jdbcTemplate.update("DELETE FROM feriado_local WHERE id = ?", id);
    }

    public Vencimentos configuracao() {
        return jdbcTemplate.query("SELECT * FROM configuracao_feriados", (rs, rowNum) -> new Vencimentos(
                rs.getBoolean("adiar_vencimento"), rs.getBoolean("carnaval"))).stream().findFirst()
                .orElse(Vencimentos.PADRAO);
    }

    public void salvarConfiguracao(Vencimentos v) {
        jdbcTemplate.update("INSERT INTO configuracao_feriados VALUES (1, ?, ?) ON CONFLICT (id) DO UPDATE SET "
                + "adiar_vencimento = EXCLUDED.adiar_vencimento, carnaval = EXCLUDED.carnaval",
                v.adiarVencimento(), v.carnaval());
    }
}
