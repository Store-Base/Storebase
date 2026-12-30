package com.storebase.service;

import com.storebase.model.PneuFrota;
import com.storebase.model.PneuFrota.*;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.model.Veiculo;
import com.storebase.repository.PneuFrotaRepository;
import com.storebase.repository.SaidaVeiculoRepository;
import com.storebase.repository.VeiculoRepository;
import com.storebase.util.UsuarioAtual;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
public class PneuFrotaService {
    private final PneuFrotaRepository repository;
    private final VeiculoRepository veiculos;
    private final SaidaVeiculoRepository saidas;
    private final EmpresaService empresas;
    private final AuditoriaService auditoria;

    public PneuFrotaService(PneuFrotaRepository repository, VeiculoRepository veiculos, SaidaVeiculoRepository saidas,
                            EmpresaService empresas, AuditoriaService auditoria) {
        this.repository = repository;
        this.veiculos = veiculos;
        this.saidas = saidas;
        this.empresas = empresas;
        this.auditoria = auditoria;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Painel painel() {
        empresas.conferirFrota();
        var registros = repository.listar().stream().map(p -> new Item(p, alerta(p.situacao(), p.condicao(), p.sulcoMm(), p.limiteSulcoMm()))).toList();
        return new Painel(registros, new Resumo(
                contar(registros, Situacao.ESTOQUE), contar(registros, Situacao.INSTALADO), contar(registros, Situacao.DESCARTADO),
                registros.stream().filter(i -> i.alerta() == Alerta.ATENCAO).count(),
                registros.stream().filter(i -> i.alerta() == Alerta.SUBSTITUIR).count()));
    }

    private static long contar(List<Item> registros, Situacao situacao) {
        return registros.stream().filter(i -> i.pneu().situacao() == situacao).count();
    }

    public List<VeiculoOpcao> opcoes() {
        empresas.conferirFrota();
        return repository.veiculos();
    }

    public List<Evento> historico(int id) {
        empresas.conferirFrota();
        buscar(id, false);
        return repository.historico(id);
    }

    @Transactional
    public PneuFrota cadastrar(Entrada entrada) {
        empresas.conferirFrota();
        Entrada e = validar(entrada, true);
        int id;
        try { id = repository.inserir(e); }
        catch (DuplicateKeyException ex) { throw duplicado(ex); }
        PneuFrota salvo = buscar(id, false);
        auditoria.registrarCadastro(Entidade.PNEU_FROTA, id);
        evento(salvo, Acao.CADASTRO, null, null, null, salvo.kmTotal(), null);
        return salvo;
    }

    @Transactional
    public PneuFrota editar(int id, Entrada entrada) {
        empresas.conferirFrota();
        Entrada e = validar(entrada, false);
        Trava t = travarAtual(id, e.revisao());
        exigirAtivo(t.pneu());
        var antes = auditoria.fotografar(Entidade.PNEU_FROTA, id);
        try { repository.atualizar(id, e); }
        catch (DuplicateKeyException ex) { throw duplicado(ex); }
        PneuFrota salvo = buscar(id, false);
        auditoria.registrar(antes);
        evento(salvo, Acao.EDICAO, t.veiculo(), salvo.posicao(), salvo.posicao(), salvo.kmTotal(), null);
        return salvo;
    }

    @Transactional
    public PneuFrota inspecionar(int id, Inspecao entrada) {
        empresas.conferirFrota();
        if (entrada == null || entrada.condicao() == null) throw new IllegalArgumentException("Informe a condição.");
        Inspecao e = new Inspecao(mm(entrada.sulcoMm()), entrada.condicao(), texto(entrada.detalhe(), 500, "Observações", false), entrada.revisao());
        Trava t = travarAtual(id, e.revisao());
        exigirAtivo(t.pneu());
        var antes = auditoria.fotografar(Entidade.PNEU_FROTA, id);
        repository.inspecionar(id, e);
        PneuFrota salvo = buscar(id, false);
        auditoria.registrar(antes);
        evento(salvo, Acao.INSPECAO, t.veiculo(), salvo.posicao(), salvo.posicao(), salvo.kmTotal(), e.detalhe());
        return salvo;
    }

    @Transactional
    public PneuFrota instalar(int id, Instalacao entrada) {
        empresas.conferirFrota();
        if (entrada == null || entrada.veiculoId() == null || entrada.veiculoId() <= 0)
            throw new IllegalArgumentException("Informe o veículo.");
        String posicao = posicao(entrada.posicao());
        String detalhe = texto(entrada.detalhe(), 500, "Observações", false);
        // Trava do veículo precede a do pneu em qualquer movimento, serializando a ocupação.
        Veiculo v = travarVeiculo(entrada.veiculoId());
        exigirParado(v, true);
        PneuFrota p = buscar(id, true);
        conferirRevisao(p, entrada.revisao());
        exigirSituacao(p, Situacao.ESTOQUE);
        if (p.condicao() == Condicao.SUBSTITUIR)
            throw new IllegalArgumentException("Pneu marcado para substituição; confira e registre uma inspeção antes de instalar.");
        if (repository.ocupante(v.id(), posicao).isPresent()) throw new IllegalArgumentException("Posição já ocupada por outro pneu.");
        var antes = auditoria.fotografar(Entidade.PNEU_FROTA, id);
        try { repository.instalar(id, v, posicao); }
        catch (DuplicateKeyException ex) { throw posicaoOcupada(ex); }
        PneuFrota salvo = buscar(id, false);
        auditoria.registrar(antes);
        evento(salvo, Acao.INSTALACAO, v, null, posicao, salvo.kmTotal(), detalhe);
        return salvo;
    }

    @Transactional
    public PneuFrota retirar(int id, Retirada entrada) {
        empresas.conferirFrota();
        if (entrada == null) throw new IllegalArgumentException("Confira a retirada.");
        String detalhe = texto(entrada.detalhe(), 500, "Observações", false);
        Trava t = travarAtual(id, entrada.revisao());
        PneuFrota p = t.pneu();
        exigirSituacao(p, Situacao.INSTALADO);
        exigirParado(t.veiculo(), false);
        var antes = auditoria.fotografar(Entidade.PNEU_FROTA, id);
        long total = total(p.kmAcumulado(), p.kmInstalacao(), t.veiculo().km(), p.posicao());
        repository.retirar(id, total);
        PneuFrota salvo = buscar(id, false);
        auditoria.registrar(antes);
        evento(salvo, Acao.RETIRADA, t.veiculo(), p.posicao(), null, total, detalhe);
        return salvo;
    }

    @Transactional
    public PneuFrota rodizio(int id, Rodizio entrada) {
        empresas.conferirFrota();
        if (entrada == null) throw new IllegalArgumentException("Confira o rodízio.");
        String destino = posicao(entrada.posicao());
        String detalhe = texto(entrada.detalhe(), 500, "Observações", false);
        Trava t = travarAtual(id, entrada.revisao());
        PneuFrota p = t.pneu();
        exigirSituacao(p, Situacao.INSTALADO);
        exigirParado(t.veiculo(), true);
        if (destino.equals(p.posicao())) throw new IllegalArgumentException("Escolha uma posição diferente.");
        PneuFrota outro = repository.ocupante(t.veiculo().id(), destino).orElse(null);
        if (!Objects.equals(entrada.outroPneuId(), outro == null ? null : outro.id()))
            throw new IllegalArgumentException("A ocupação da posição mudou. Atualize a lista e confirme novamente.");
        if (outro != null) conferirRevisao(outro, entrada.revisaoOutro());
        var antes = auditoria.fotografar(Entidade.PNEU_FROTA, id);
        var antesOutro = outro == null ? null : auditoria.fotografar(Entidade.PNEU_FROTA, outro.id());
        int km = t.veiculo().km();
        long total = total(p.kmAcumulado(), p.kmInstalacao(), km, p.posicao());
        Long totalOutro = outro == null ? null : total(outro.kmAcumulado(), outro.kmInstalacao(), km, outro.posicao());
        try { repository.rodizio(id, destino, outro, p.posicao(), km, total, totalOutro); }
        catch (DuplicateKeyException ex) { throw posicaoOcupada(ex); }
        PneuFrota salvo = buscar(id, false);
        auditoria.registrar(antes);
        evento(salvo, Acao.RODIZIO, t.veiculo(), p.posicao(), destino, salvo.kmTotal(), detalhe);
        if (outro != null) {
            PneuFrota salvoOutro = buscar(outro.id(), false);
            auditoria.registrar(antesOutro);
            evento(salvoOutro, Acao.RODIZIO, t.veiculo(), outro.posicao(), p.posicao(), salvoOutro.kmTotal(), detalhe);
        }
        return salvo;
    }

    @Transactional
    public PneuFrota descartar(int id, Descarte entrada) {
        empresas.conferirFrota();
        if (entrada == null) throw new IllegalArgumentException("Confira o descarte.");
        String motivo = texto(entrada.motivo(), 250, "Motivo", true);
        Trava t = travarAtual(id, entrada.revisao());
        exigirSituacao(t.pneu(), Situacao.ESTOQUE);
        var antes = auditoria.fotografar(Entidade.PNEU_FROTA, id);
        repository.descartar(id, motivo);
        PneuFrota salvo = buscar(id, false);
        auditoria.registrar(antes);
        evento(salvo, Acao.DESCARTE, null, null, null, salvo.kmTotal(), motivo);
        return salvo;
    }

    private record Trava(PneuFrota pneu, Veiculo veiculo) {}
    private Trava travarAtual(int id, Integer revisao) {
        var inicial = buscar(id, false);
        var v = inicial.veiculoId() == null ? null : travarVeiculo(inicial.veiculoId());
        var p = buscar(id, true);
        conferirRevisao(p, revisao);
        if (!Objects.equals(inicial.veiculoId(), p.veiculoId()))
            throw new IllegalArgumentException("O veículo do pneu mudou. Atualize a lista.");
        return new Trava(p, v);
    }

    private Veiculo travarVeiculo(int id) {
        return veiculos.travar(id).orElseThrow(() -> new IllegalArgumentException("Veículo não encontrado."));
    }

    private void exigirParado(Veiculo v, boolean exigirAtivo) {
        if (exigirAtivo && v.situacao() == Veiculo.Situacao.INATIVO) throw new IllegalArgumentException("Veículo inativo.");
        if (saidas.veiculoEmViagem(v.id())) throw new IllegalArgumentException("Aguarde o retorno ou encerramento da saída antes de movimentar pneus.");
    }

    private PneuFrota buscar(int id, boolean travar) {
        return repository.buscar(id, travar).orElseThrow(() -> new IllegalArgumentException("Pneu não encontrado."));
    }

    private void evento(PneuFrota p, Acao acao, Veiculo v, String anterior, String nova, long km, String detalhe) {
        repository.registrarEvento(p, acao, v, anterior, nova, km, detalhe, UsuarioAtual.id());
    }

    private static void conferirRevisao(PneuFrota p, Integer revisao) {
        if (!Objects.equals(p.revisao(), revisao)) throw new IllegalArgumentException("O pneu mudou. Atualize a lista.");
    }

    private static void exigirAtivo(PneuFrota p) {
        if (p.situacao() == Situacao.DESCARTADO) throw new IllegalArgumentException("Pneu descartado; o histórico é somente para consulta.");
    }

    private static void exigirSituacao(PneuFrota p, Situacao s) {
        exigirAtivo(p);
        if (p.situacao() != s) throw new IllegalArgumentException(s == Situacao.ESTOQUE
                ? "A operação exige um pneu fora do veículo." : "A operação exige um pneu instalado.");
    }

    static long total(long acumulado, int kmInstalacao, int kmAtual, String posicao) {
        if (kmAtual < kmInstalacao) throw new IllegalArgumentException("O hodômetro atual é menor que o registrado na instalação.");
        return posicao.equals("ESTEPE") || posicao.startsWith("ESTEPE-") ? acumulado : acumulado + (long) kmAtual - kmInstalacao;
    }

    static Alerta alerta(Situacao situacao, Condicao condicao, BigDecimal sulco, BigDecimal limite) {
        if (situacao == Situacao.DESCARTADO) return Alerta.ENCERRADO;
        if (condicao == Condicao.SUBSTITUIR) return Alerta.SUBSTITUIR;
        return condicao == Condicao.ATENCAO || sulco.compareTo(limite) <= 0 ? Alerta.ATENCAO : Alerta.NORMAL;
    }

    static Entrada validar(Entrada e, boolean cadastro) {
        if (e == null || (cadastro && e.condicao() == null)) throw new IllegalArgumentException("Confira os dados do pneu.");
        Long km = cadastro ? (e.kmInicial() == null ? 0L : e.kmInicial()) : null;
        if (km != null && (km < 0 || km > Integer.MAX_VALUE)) throw new IllegalArgumentException("Informe a rodagem inicial entre zero e 2.147.483.647 km.");
        if (!cadastro && (e.kmInicial() != null || e.sulcoMm() != null || e.condicao() != null))
            throw new IllegalArgumentException("Use a inspeção para mudar sulco e condição; a rodagem inicial não pode ser modificada.");
        String codigo = texto(texto(e.codigo(), 30, "Identificação", true).toUpperCase(Locale.ROOT), 30, "Identificação", true);
        return new Entrada(codigo,
                texto(e.marca(), 80, "Marca", true), texto(e.medida(), 40, "Medida", true),
                cadastro ? mm(e.sulcoMm()) : null, mm(e.limiteSulcoMm()), e.condicao(), km,
                texto(e.observacoes(), 500, "Observações", false), e.revisao());
    }

    static String posicao(String v) {
        String p = texto(v, 30, "Posição", true).toUpperCase(Locale.ROOT);
        if (!p.matches("[A-Z0-9]+(-[A-Z0-9]+)*")) throw new IllegalArgumentException("Use um código de posição, por exemplo E1-ESQ ou ESTEPE-1.");
        return p;
    }

    static BigDecimal mm(BigDecimal v) {
        if (v == null || v.signum() < 0 || v.compareTo(new BigDecimal("99.9")) > 0 || v.stripTrailingZeros().scale() > 1)
            throw new IllegalArgumentException("Informe sulco e limite de 0 a 99,9 mm, com até uma casa decimal.");
        return v.setScale(1);
    }

    private static String texto(String v, int limite, String campo, boolean obrigatorio) {
        String s = v == null ? "" : v.strip();
        if (s.length() > limite || obrigatorio && s.isEmpty()) throw new IllegalArgumentException("Confira o campo " + campo + ".");
        return s.isEmpty() ? null : s;
    }
    private static IllegalArgumentException duplicado(DuplicateKeyException e) {
        return new IllegalArgumentException("Identificação de pneu já cadastrada nesta empresa.", e);
    }
    private static IllegalArgumentException posicaoOcupada(DuplicateKeyException e) {
        return new IllegalArgumentException("A posição já está ocupada. Atualize a lista.", e);
    }
}
