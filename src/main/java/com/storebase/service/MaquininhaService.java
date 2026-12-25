package com.storebase.service;

import com.storebase.model.Banco;
import com.storebase.model.Caixa;
import com.storebase.model.Cartao;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.BancoRepository;
import com.storebase.repository.MaquininhaRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.Parcelas;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * As maquininhas. Venda no cartao nao entra no banco na hora: vira valor a receber da operadora, com a taxa e a data
 * prevista. Sem maquininha cadastrada, nada muda.
 */
@Service
public class MaquininhaService {

    @Autowired
    private MaquininhaRepository repository;

    @Autowired
    private BancoRepository bancoRepository;

    @Autowired
    private AuditoriaService auditoria;

    public List<Cartao.Operadora> operadoras() {
        return repository.operadoras();
    }

    public Cartao.Opcoes opcoes() {
        return new Cartao.Opcoes(
                bancoRepository.destinos().stream().filter(d -> !d.cartao().equals("NAO"))
                        .map(Banco.Destino::formaPagamento).toList(),
                repository.operadoras().stream().filter(Cartao.Operadora::ativo)
                        .map(o -> new Cartao.OpcaoOperadora(o.id(), o.nome(), o.padrao())).toList(),
                repository.imagens());
    }

    @Transactional
    public int cadastrar(Cartao.Operadora dados) {
        Cartao.Operadora nova = conferir(0, dados);
        int id = repository.inserir(nova);
        gravarTaxas(id, nova);
        auditoria.registrarCadastro(Entidade.OPERADORA_CARTAO, id);
        return id;
    }

    @Transactional
    public void atualizar(int id, Cartao.Operadora dados) {
        if (repository.operadoras().stream().noneMatch(o -> o.id() == id)) {
            throw new IllegalArgumentException("Maquininha não encontrada.");
        }
        Cartao.Operadora nova = conferir(id, dados);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.OPERADORA_CARTAO, id);
        repository.atualizar(id, nova);
        gravarTaxas(id, nova);
        auditoria.registrar(antes);
    }

    private void gravarTaxas(int id, Cartao.Operadora operadora) {
        if (operadora.padrao()) {
            repository.tirarPadraoDasOutras(id);
        }
        repository.trocarTaxas(id, operadora.taxas());
    }

    private Cartao.Operadora conferir(int id, Cartao.Operadora dados) {
        String nome = TextoUtil.limitar(dados.nome(), 60);
        if (nome == null) {
            throw new IllegalArgumentException("Informe o nome da maquininha ou operadora.");
        }
        List<Cartao.Operadora> outras = repository.operadoras().stream().filter(o -> o.id() != id).toList();
        if (outras.stream().anyMatch(o -> o.nome().equalsIgnoreCase(nome))) {
            throw new IllegalArgumentException("Já existe uma maquininha com este nome.");
        }
        if (dados.contaBancariaId() != null && bancoRepository.buscar(dados.contaBancariaId()).isEmpty()) {
            throw new IllegalArgumentException("Conta bancária não encontrada.");
        }
        Set<String> vistas = new HashSet<>();
        List<Cartao.Taxa> taxas = (dados.taxas() == null ? List.<Cartao.Taxa>of() : dados.taxas()).stream()
                .map(MaquininhaService::conferirTaxa).toList();
        for (Cartao.Taxa taxa : taxas) {
            if (!vistas.add(taxa.modalidade() + taxa.bandeira() + taxa.parcelasAte())) {
                throw new IllegalArgumentException("Há duas taxas para a mesma bandeira e número de parcelas.");
            }
        }
        boolean ativo = dados.ativo() == null || dados.ativo();
        // A primeira maquininha vira a padrao.
        boolean padrao = ativo && (Boolean.TRUE.equals(dados.padrao())
                || outras.stream().noneMatch(o -> o.ativo() && o.padrao()));
        return new Cartao.Operadora(id, nome, dados.contaBancariaId(), padrao, ativo, taxas);
    }

    private static Cartao.Taxa conferirTaxa(Cartao.Taxa taxa) {
        if (!"DEBITO".equals(taxa.modalidade()) && !"CREDITO".equals(taxa.modalidade())) {
            throw new IllegalArgumentException("Escolha débito ou crédito em cada taxa.");
        }
        int parcelas = "DEBITO".equals(taxa.modalidade()) || taxa.parcelasAte() == null ? 1 : taxa.parcelasAte();
        BigDecimal percentual = Dinheiro.arredondar(taxa.taxa());
        if (parcelas < 1 || parcelas > 24 || percentual.signum() < 0
                || percentual.compareTo(BigDecimal.valueOf(100)) >= 0) {
            throw new IllegalArgumentException("Confira a taxa (0 a 99,99%) e as parcelas (1 a 24).");
        }
        if (taxa.prazoDias() == null || taxa.prazoDias() < 0 || taxa.prazoDias() > 365) {
            throw new IllegalArgumentException("O prazo deve ficar entre 0 e 365 dias.");
        }
        return new Cartao.Taxa(taxa.modalidade(), bandeira(taxa.bandeira()), parcelas, percentual, taxa.prazoDias(),
                Boolean.TRUE.equals(taxa.antecipado()));
    }

    static String bandeira(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        if (!Cartao.BANDEIRAS.contains(texto)) {
            throw new IllegalArgumentException("Bandeira inválida.");
        }
        return texto;
    }

    /** Guarda a maquininha e a bandeira escolhidas, antes de o dinheiro da venda ser registrado. */
    public void gravarEscolhas(int vendaId, List<Cartao.Escolha> escolhas) {
        if (escolhas == null || escolhas.isEmpty()) {
            return;
        }
        List<Cartao.Operadora> operadoras = repository.operadoras();
        Set<String> formas = new HashSet<>();
        for (Cartao.Escolha e : escolhas) {
            Cartao.Operadora operadora = operadoras.stream()
                    .filter(o -> e.operadoraId() != null && o.id() == e.operadoraId() && o.ativo()).findFirst()
                    .orElse(null);
            if (operadora != null && formas.add(e.formaPagamento())) {
                repository.gravarEscolha(vendaId,
                        new Cartao.Escolha(e.formaPagamento(), operadora.id(), bandeira(e.bandeira())));
            }
        }
    }

    /** @return falso quando nao ha maquininha, e o dinheiro segue para a conta da forma */
    boolean registrar(Caixa.Tipo tipo, Banco.Destino destino, BigDecimal valor, Integer vendaId, String descricao) {
        if (tipo == Caixa.Tipo.PAGAMENTO) {
            return false;
        }
        List<Cartao.Operadora> operadoras = repository.operadoras();
        if (valor.signum() < 0) {
            return estornar(operadoras, destino, valor, vendaId, descricao);
        }
        Cartao.Escolha escolha = vendaId == null ? null
                : repository.escolha(vendaId, destino.formaPagamento()).orElse(null);
        Cartao.Operadora operadora = operadoras.stream()
                .filter(o -> escolha == null ? o.ativo() && o.padrao() : o.id() == escolha.operadoraId())
                .findFirst().orElse(null);
        if (operadora == null) {
            return false;
        }
        int parcelas = vendaId == null || destino.cartao().equals("DEBITO") || tipo != Caixa.Tipo.VENDA
                ? 1 : repository.parcelasDaVenda(vendaId);
        inserir(operadora, destino.cartao(), escolha == null ? null : escolha.bandeira(), parcelas, valor, vendaId,
                descricao);
        return true;
    }

    private void inserir(Cartao.Operadora operadora, String modalidade, String bandeira, int parcelas,
                         BigDecimal valor, Integer vendaId, String descricao) {
        Cartao.Taxa taxa = taxaDe(operadora.taxas(), modalidade, bandeira, parcelas);
        int partes = taxa.antecipado() ? 1 : parcelas;
        List<BigDecimal> valores = Parcelas.dividir(valor, partes);
        for (int i = 0; i < partes; i++) {
            repository.inserirRecebivel(operadora.id(), bandeira, modalidade, vendaId, descricao, i + 1, partes,
                    LocalDate.now().plusDays((long) taxa.prazoDias() * (i + 1)), valores.get(i), taxa.taxa(),
                    cobrar(valores.get(i), taxa.taxa()));
        }
    }

    private static BigDecimal cobrar(BigDecimal valor, BigDecimal taxa) {
        return valor.multiply(taxa).movePointLeft(2).setScale(2, RoundingMode.HALF_UP);
    }

    /** A da bandeira vale sobre a geral; entre elas, a menor faixa de parcelas que cabe. Sem taxa, nada e cobrado. */
    static Cartao.Taxa taxaDe(List<Cartao.Taxa> taxas, String modalidade, String bandeira, int parcelas) {
        return taxas.stream()
                .filter(t -> t.modalidade().equals(modalidade) && t.parcelasAte() >= parcelas
                        && (t.bandeira() == null || t.bandeira().equals(bandeira)))
                .min(Comparator.<Cartao.Taxa>comparingInt(t -> t.bandeira() == null ? 1 : 0)
                        .thenComparingInt(Cartao.Taxa::parcelasAte))
                .orElseGet(() -> new Cartao.Taxa(modalidade, bandeira, parcelas, Dinheiro.ZERO,
                        modalidade.equals("DEBITO") ? 1 : 30, false));
    }

    /**
     * Devolucao, cancelamento ou estorno. Se o valor e tudo o que falta receber da venda, os previstos sao
     * cancelados; senao entra um valor negativo, que a operadora desconta.
     */
    private boolean estornar(List<Cartao.Operadora> operadoras, Banco.Destino destino, BigDecimal valor,
                             Integer vendaId, String descricao) {
        List<Cartao.Recebivel> daVenda = vendaId == null ? List.of() : repository.daVenda(vendaId).stream()
                .filter(r -> r.modalidade().equals(destino.cartao())).toList();
        if (!daVenda.isEmpty() && daVenda.stream().allMatch(r -> r.recebidoEm() == null)
                && Dinheiro.somar(daVenda, Cartao.Recebivel::bruto).compareTo(valor.negate()) == 0) {
            daVenda.forEach(r -> repository.cancelar(r.id()));
            return true;
        }
        Integer origem = daVenda.isEmpty() ? null : daVenda.get(0).operadoraId();
        Cartao.Operadora operadora = operadoras.stream()
                .filter(o -> origem == null ? o.ativo() && o.padrao() : o.id() == origem)
                .findFirst().orElse(null);
        // Venda que nao passou pela maquininha volta pela conta da forma.
        if (operadora == null || (vendaId != null && daVenda.isEmpty())) {
            return false;
        }
        inserir(operadora, destino.cartao(), daVenda.isEmpty() ? null : daVenda.get(0).bandeira(), 1, valor, vendaId,
                descricao);
        return true;
    }

    public List<Cartao.Recebivel> recebiveis(LocalDate inicio, LocalDate fim) {
        RelatorioService.conferirPeriodo(inicio, fim);
        return repository.listar(inicio, fim);
    }

    public List<Cartao.Recebivel> daVenda(int vendaId) {
        return repository.daVenda(vendaId);
    }

    /** A operadora depositou: o liquido de cada um entra na conta. */
    @Transactional
    public void receber(Cartao.Recebimento pedido, int usuarioId) {
        receber(pedido, null, usuarioId);
    }

    void receber(Cartao.Recebimento pedido, Long extratoId, int usuarioId) {
        if (pedido.ids() == null || pedido.ids().isEmpty()) {
            throw new IllegalArgumentException("Escolha ao menos um valor a receber.");
        }
        LocalDate data = BancoService.conferirData(pedido.data());
        for (Long id : new HashSet<>(pedido.ids())) {
            Cartao.Recebivel r = repository.travar(id)
                    .filter(x -> !x.cancelado() && x.recebidoEm() == null)
                    .orElseThrow(() -> new IllegalArgumentException("Um dos valores já foi recebido ou cancelado. "
                            + "Atualize a lista."));
            Integer conta = pedido.contaId() != null ? pedido.contaId()
                    : repository.contaDaOperadora(r.operadoraId());
            if (conta == null) {
                throw new IllegalArgumentException("Escolha a conta: a maquininha " + r.operadora()
                        + " não tem uma conta bancária no cadastro.");
            }
            repository.marcarRecebido(id, data);
            if (r.liquido().signum() != 0) {
                bancoRepository.movimentar(conta, data, r.liquido(), "CARTAO",
                        r.operadora() + ": " + r.descricao() + " (" + r.parcela() + "/" + r.parcelas() + ")", null,
                        r.vendaId(), id, null, null, extratoId, usuarioId);
            }
        }
    }

    @Transactional
    public void desfazerRecebimento(long id) {
        repository.travar(id).filter(r -> r.recebidoEm() != null)
                .orElseThrow(() -> new IllegalArgumentException("Este valor não está marcado como recebido."));
        if (bancoRepository.cancelarDoRecebivel(id) == 0) {
            throw new IllegalArgumentException("O recebimento está conciliado. Desfaça a conciliação antes.");
        }
        repository.marcarRecebido(id, null);
    }

    @Transactional
    public void salvarImagem(String bandeira, String imagem) {
        String escolhida = bandeira(bandeira);
        if (escolhida == null) {
            throw new IllegalArgumentException("Bandeira inválida.");
        }
        repository.salvarImagem(escolhida, BancoService.conferirImagem(imagem));
    }
}
