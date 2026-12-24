package com.storebase.repository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** As ligacoes com o Notion (por empresa) e com o Google (por pessoa). Segredos entram e saem cifrados. */
@Repository
public class IntegracaoRepository {

    @Autowired
    private JdbcTemplate jdbc;

    public record Notion(byte[] token, String fonteId, String titulo, String mapa, boolean enviarVinculo,
                         boolean ligado, LocalDateTime ultima, String erro, int donoId, int intervaloMinutos) {
    }

    public record Google(String clientId, byte[] segredo, int intervaloMinutos, boolean enviarVinculo) {
    }

    public record Conta(int usuarioId, byte[] token, String agendaId, LocalDateTime ultima, String erro) {
    }

    /** @param removida apagado no outro lado: nao e criado de novo */
    public record Ligacao(int tarefaId, String externoId, String base, boolean removida) {
    }

    public Optional<Notion> notion() {
        return jdbc.query("SELECT * FROM integracao_notion", (rs, n) -> new Notion(rs.getBytes("token"),
                rs.getString("fonte_id"), rs.getString("titulo"), rs.getString("mapa"),
                rs.getBoolean("enviar_vinculo"), rs.getBoolean("ligado"),
                rs.getObject("ultima", LocalDateTime.class), rs.getString("erro"), rs.getInt("dono_id"),
                rs.getInt("intervalo_minutos"))).stream().findFirst();
    }

    public void salvarTokenNotion(byte[] token, int dono) {
        jdbc.update("INSERT INTO integracao_notion (id, token, dono_id) VALUES (1, ?, ?) ON CONFLICT (id) DO UPDATE "
                + "SET token = EXCLUDED.token, dono_id = EXCLUDED.dono_id, erro = NULL", token, dono);
    }

    /** Trocar de quadro desliga e esquece as ligacoes dos cartoes com o anterior. */
    public void definirFonte(String fonteId, String titulo, String mapa) {
        jdbc.update("DELETE FROM tarefa_notion");
        jdbc.update("UPDATE integracao_notion SET fonte_id = ?, titulo = ?, mapa = ?, ligado = FALSE, ultima = NULL, "
                + "erro = NULL", fonteId, titulo, mapa);
    }

    public void salvarOpcoesNotion(String mapa, boolean enviarVinculo, int intervalo) {
        jdbc.update("UPDATE integracao_notion SET mapa = ?, enviar_vinculo = ?, intervalo_minutos = ?", mapa,
                enviarVinculo, intervalo);
    }

    public void ligarNotion(boolean ligado) {
        jdbc.update("UPDATE integracao_notion SET ligado = ?", ligado);
    }

    public void registrarNotion(String erro) {
        jdbc.update("UPDATE integracao_notion SET ultima = clock_timestamp(), erro = ?", curto(erro));
    }

    public void desligarNotion() {
        jdbc.update("DELETE FROM tarefa_notion");
        jdbc.update("DELETE FROM integracao_notion");
    }

    public List<Ligacao> ligacoesNotion() {
        return jdbc.query("SELECT * FROM tarefa_notion", (rs, n) -> new Ligacao(rs.getInt("tarefa_id"),
                rs.getString("pagina_id"), rs.getString("base"), rs.getBoolean("removida")));
    }

    public void gravarNotion(int tarefa, String pagina, String url, String base) {
        jdbc.update("INSERT INTO tarefa_notion (tarefa_id, pagina_id, url, base) VALUES (?, ?, ?, ?) "
                + "ON CONFLICT (tarefa_id) DO UPDATE SET pagina_id = EXCLUDED.pagina_id, "
                + "url = COALESCE(EXCLUDED.url, tarefa_notion.url), base = EXCLUDED.base", tarefa, pagina, url, base);
    }

    public void removidaNoNotion(int tarefa) {
        jdbc.update("UPDATE tarefa_notion SET removida = TRUE WHERE tarefa_id = ?", tarefa);
    }

    public void esquecerNotion(int tarefa) {
        jdbc.update("DELETE FROM tarefa_notion WHERE tarefa_id = ?", tarefa);
    }

    /** Quando cada tarefa mudou pela ultima vez. */
    public Map<Integer, LocalDateTime> alteracoes() {
        return jdbc.query("SELECT id, alterada_em FROM tarefa", (rs, n) -> Map.entry(rs.getInt("id"),
                rs.getObject("alterada_em", LocalDateTime.class))).stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    /** Grava o que veio de fora. A coluna e as etiquetas sao tratadas a parte. */
    public void aplicar(int tarefa, String titulo, String descricao, java.time.LocalDate data,
                        java.time.LocalTime hora, String prioridade) {
        jdbc.update("UPDATE tarefa SET titulo = ?, descricao = ?, data = ?, hora = ?, prioridade = ?, "
                + "alterada_em = clock_timestamp() WHERE id = ?", titulo, descricao, data, hora, prioridade, tarefa);
    }

    public Optional<Google> google() {
        return jdbc.query("SELECT * FROM configuracao_google", (rs, n) -> new Google(rs.getString("client_id"),
                rs.getBytes("segredo"), rs.getInt("intervalo_minutos"), rs.getBoolean("enviar_vinculo")))
                .stream().findFirst();
    }

    public void salvarGoogle(Google g) {
        jdbc.update("INSERT INTO configuracao_google VALUES (1, ?, ?, ?, ?) ON CONFLICT (id) DO UPDATE SET "
                + "client_id = EXCLUDED.client_id, segredo = EXCLUDED.segredo, "
                + "intervalo_minutos = EXCLUDED.intervalo_minutos, enviar_vinculo = EXCLUDED.enviar_vinculo",
                g.clientId(), g.segredo(), g.intervaloMinutos(), g.enviarVinculo());
    }

    private static Conta conta(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new Conta(rs.getInt("usuario_id"), rs.getBytes("token"), rs.getString("agenda_id"),
                rs.getObject("ultima", LocalDateTime.class), rs.getString("erro"));
    }

    public Optional<Conta> conta(int usuario) {
        return jdbc.query("SELECT * FROM conta_google WHERE usuario_id = ?", (rs, n) -> conta(rs), usuario).stream()
                .findFirst();
    }

    /** So de quem continua ativo. */
    public List<Conta> contas() {
        return jdbc.query("SELECT c.* FROM conta_google c JOIN usuario u ON u.id = c.usuario_id WHERE u.ativo",
                (rs, n) -> conta(rs));
    }

    public void ligarConta(int usuario, byte[] token) {
        jdbc.update("INSERT INTO conta_google (usuario_id, token) VALUES (?, ?) ON CONFLICT (usuario_id) DO UPDATE "
                + "SET token = EXCLUDED.token, erro = NULL", usuario, token);
    }

    public void definirAgenda(int usuario, String agenda) {
        jdbc.update("UPDATE conta_google SET agenda_id = ? WHERE usuario_id = ?", agenda, usuario);
    }

    public void registrarConta(int usuario, String erro) {
        jdbc.update("UPDATE conta_google SET ultima = clock_timestamp(), erro = ? WHERE usuario_id = ?", curto(erro),
                usuario);
    }

    public void desligarConta(int usuario) {
        jdbc.update("DELETE FROM conta_google WHERE usuario_id = ?", usuario);
    }

    public List<Ligacao> ligacoesGoogle(int usuario) {
        return jdbc.query("SELECT * FROM tarefa_google WHERE usuario_id = ?", (rs, n) -> new Ligacao(
                rs.getInt("tarefa_id"), rs.getString("evento_id"), rs.getString("base"), rs.getBoolean("removida")),
                usuario);
    }

    public void gravarGoogle(int tarefa, int usuario, String evento, String base) {
        jdbc.update("INSERT INTO tarefa_google (tarefa_id, usuario_id, evento_id, base) VALUES (?, ?, ?, ?) "
                + "ON CONFLICT (tarefa_id, usuario_id) DO UPDATE SET evento_id = EXCLUDED.evento_id, "
                + "base = EXCLUDED.base, removida = FALSE", tarefa, usuario, evento, base);
    }

    public void removidaNoGoogle(int tarefa, int usuario) {
        jdbc.update("UPDATE tarefa_google SET removida = TRUE WHERE tarefa_id = ? AND usuario_id = ?", tarefa,
                usuario);
    }

    public void esquecerGoogle(int tarefa, int usuario) {
        jdbc.update("DELETE FROM tarefa_google WHERE tarefa_id = ? AND usuario_id = ?", tarefa, usuario);
    }

    public void esquecerGoogleDe(int usuario) {
        jdbc.update("DELETE FROM tarefa_google WHERE usuario_id = ?", usuario);
    }

    private static String curto(String erro) {
        return erro == null || erro.length() <= 500 ? erro : erro.substring(0, 500);
    }
}
