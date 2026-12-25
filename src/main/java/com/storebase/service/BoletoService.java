package com.storebase.service;

import com.storebase.model.Baixa;
import com.storebase.model.Boleto;
import com.storebase.model.ContaReceber;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.BoletoRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Boletos simulados das parcelas a receber. */
@Service
public class BoletoService {

    private static final int MAXIMO_POR_VEZ = 100;

    @Autowired
    private BoletoRepository repository;

    @Autowired
    private ContaReceberService contaService;

    @Autowired
    private BancoService bancoService;

    @Autowired
    private AuditoriaService auditoria;

    public List<Boleto.Titulo> listar() {
        LocalDate hoje = LocalDate.now();
        return repository.listar().stream().map(r -> montar(r, hoje)).toList();
    }

    /** As parcelas que ainda podem ganhar um boleto, das que vencem antes para as que vencem depois. */
    public List<ContaReceber> disponiveis() {
        Set<Integer> comBoleto = repository.contasComBoletoAberto();
        return contaService.listar().stream()
                .filter(c -> c.saldo().signum() > 0 && !comBoleto.contains(c.id()))
                .sorted(Comparator.comparing(ContaReceber::vencimento).thenComparing(ContaReceber::id))
                .toList();
    }

    public Boleto.Titulo buscar(int id) {
        return repository.buscar(id).map(r -> montar(r, LocalDate.now()))
                .orElseThrow(() -> new IllegalArgumentException("Boleto não encontrado."));
    }

    public Boleto.Configuracao configuracao() {
        return repository.buscarConfiguracao();
    }

    @Transactional
    public void salvarConfiguracao(Boleto.Configuracao dados) {
        Boleto.Configuracao nova = conferir(dados);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONFIGURACAO_BOLETO, 1);
        repository.salvarConfiguracao(nova);
        auditoria.registrar(antes);
    }

    private static Boleto.Configuracao conferir(Boleto.Configuracao dados) {
        BigDecimal multa = percentual(dados.multa(), "A multa");
        BigDecimal juros = percentual(dados.jurosMes(), "Os juros");
        BigDecimal desconto = percentual(dados.desconto(), "O desconto");
        if (desconto.compareTo(new BigDecimal("100")) >= 0) {
            throw new IllegalArgumentException("O desconto tem de ser menor que 100%.");
        }
        int dias = dados.descontoDias() == null ? 0 : dados.descontoDias();
        if (dias < 0 || dias > 365) {
            throw new IllegalArgumentException("Os dias do desconto vão de 0 a 365.");
        }
        return new Boleto.Configuracao(multa, juros, desconto, dias, TextoUtil.limitar(dados.instrucoes(), 500));
    }

    private static BigDecimal percentual(BigDecimal informado, String nome) {
        BigDecimal valor = Dinheiro.arredondar(informado);
        if (valor.signum() < 0 || valor.compareTo(new BigDecimal("100")) > 0) {
            throw new IllegalArgumentException(nome + " deve ficar entre 0 e 100%.");
        }
        return valor;
    }

    /** @return o id de cada boleto, um por parcela */
    @Transactional
    public List<Integer> emitir(Boleto.Emissao pedido, int usuarioId) {
        List<Integer> contas = pedido.contasReceber();
        if (contas == null || contas.isEmpty() || contas.size() > MAXIMO_POR_VEZ
                || new HashSet<>(contas).size() != contas.size()) {
            throw new IllegalArgumentException("Escolha de 1 a " + MAXIMO_POR_VEZ + " parcelas, sem repetir.");
        }
        if (pedido.contaBancariaId() == null) {
            throw new IllegalArgumentException("Escolha a conta bancária que vai receber.");
        }
        bancoService.ativa(pedido.contaBancariaId());
        Boleto.Configuracao condicoes = conferir(pedido.condicoes() == null
                ? repository.buscarConfiguracao() : pedido.condicoes());
        return contas.stream().map(id -> emitirUm(id, pedido.contaBancariaId(), condicoes, usuarioId)).toList();
    }

    private int emitirUm(int contaReceberId, int contaBancariaId, Boleto.Configuracao condicoes, int usuarioId) {
        ContaReceber conta = contaService.buscar(contaReceberId);
        if (conta.saldo().signum() <= 0) {
            throw new IllegalArgumentException("A conta \"" + conta.descricao() + "\" não tem saldo a receber.");
        }
        if (repository.temAberto(contaReceberId)) {
            throw new IllegalArgumentException("A parcela " + conta.parcela() + " de \"" + conta.descricao()
                    + "\" já tem um boleto em aberto. Cancele-o antes de emitir outro.");
        }
        LocalDate descontoAte = condicoes.desconto().signum() == 0 ? null
                : conta.vencimento().minusDays(condicoes.descontoDias());
        int id = repository.inserir(contaReceberId, contaBancariaId, conta.saldo(), conta.vencimento(), condicoes,
                descontoAte, usuarioId);
        auditoria.registrarCadastro(Entidade.BOLETO, id);
        return id;
    }

    @Transactional
    public void cancelar(int id) {
        buscar(id);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.BOLETO, id);
        if (!repository.cancelar(id)) {
            throw new IllegalArgumentException("Este boleto já foi pago ou cancelado.");
        }
        auditoria.registrar(antes);
    }

    /** Baixa manual: recebe a parcela na conta bancaria do boleto, ou em outra escolhida. */
    @Transactional
    public void receber(int id, Boleto.Recebimento dados, int usuarioId) {
        Boleto.Titulo boleto = buscar(id);
        BigDecimal juros = dados.juros() == null ? boleto.multaHoje().add(boleto.jurosHoje()) : dados.juros();
        BigDecimal desconto = dados.desconto() == null ? boleto.descontoHoje() : dados.desconto();
        baixar(boleto, juros, desconto,
                dados.contaBancariaId() == null ? boleto.contaBancariaId() : dados.contaBancariaId(), usuarioId);
    }

    /** Usado pela baixa manual e pelo retorno do banco simulado. Roda na transacao de quem chama. */
    void baixar(Boleto.Titulo boleto, BigDecimal juros, BigDecimal desconto, int contaBancariaId, int usuarioId) {
        if (!boleto.aberto()) {
            throw new IllegalArgumentException("Este boleto não está mais em aberto.");
        }
        ContaReceber conta = contaService.buscar(boleto.contaReceberId());
        // Parte da parcela pode ter sido recebida depois da emissao.
        BigDecimal principal = boleto.valor().min(conta.saldo());
        contaService.receberBoleto(new Baixa.Item(conta.id(), principal, juros, desconto), contaBancariaId, usuarioId);
        if (!repository.pagar(boleto.id(), conta.id())) {
            throw new IllegalArgumentException("Este boleto mudou. Atualize a lista.");
        }
    }

    static Boleto.Titulo montar(BoletoRepository.Registro r, LocalDate hoje) {
        Boleto.Situacao situacao = r.pagoEm() != null
                ? r.estornado() ? Boleto.Situacao.ESTORNADO : Boleto.Situacao.PAGO
                : r.cancelado() ? Boleto.Situacao.CANCELADO
                : r.contaCancelada() || r.saldo().signum() <= 0 ? Boleto.Situacao.ENCERRADO
                : r.vencimento().isBefore(hoje) ? Boleto.Situacao.VENCIDO : Boleto.Situacao.EMITIDO;
        boolean aberto = situacao == Boleto.Situacao.EMITIDO || situacao == Boleto.Situacao.VENCIDO;
        BigDecimal principal = aberto ? r.valor().min(r.saldo()) : Dinheiro.ZERO;
        BigDecimal multa = Dinheiro.ZERO;
        BigDecimal juros = Dinheiro.ZERO;
        BigDecimal desconto = Dinheiro.ZERO;
        if (aberto && situacao == Boleto.Situacao.VENCIDO) {
            long dias = ChronoUnit.DAYS.between(r.vencimento(), hoje);
            multa = fracao(principal, r.multa());
            // Juros ao mes contados por dia, com o mes de 30 dias.
            juros = principal.multiply(r.jurosMes()).multiply(BigDecimal.valueOf(dias))
                    .divide(BigDecimal.valueOf(3000), 2, RoundingMode.HALF_UP);
        } else if (aberto && r.descontoAte() != null && !hoje.isAfter(r.descontoAte())) {
            desconto = fracao(principal, r.desconto());
        }
        return new Boleto.Titulo(r.id(), r.nossoNumero(), r.contaReceberId(), r.contaBancariaId(), r.conta(),
                r.clienteId(), r.cliente(), r.documento(), r.endereco(), r.descricao(), r.valor(), r.vencimento(),
                r.multa(), r.jurosMes(), r.desconto(), r.descontoAte(), r.instrucoes(), r.emitidoEm(), r.pagoEm(),
                r.remessaId(), situacao, multa, juros, desconto, principal.add(multa).add(juros).subtract(desconto),
                codigoBarras(r.nossoNumero()), linhaDigitavel(r.nossoNumero()));
    }

    private static BigDecimal fracao(BigDecimal valor, BigDecimal percentual) {
        return valor.multiply(percentual).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    /**
     * 44 digitos que nenhum banco aceita: banco 000, moeda 0, digito verificador 0, sem vencimento e com o valor
     * zerado. Sobra so o nosso numero, para o papel ter o que mostrar.
     */
    static String codigoBarras(long nossoNumero) {
        return "000" + "0" + "0" + "0000" + "0000000000" + String.format("%025d", nossoNumero);
    }

    /** A linha digitavel do mesmo codigo, com os digitos verificadores zerados. */
    static String linhaDigitavel(long nossoNumero) {
        String livre = String.format("%025d", nossoNumero);
        return "00000." + livre.substring(0, 5) + "0 " + livre.substring(5, 10) + "." + livre.substring(10, 15)
                + "0 " + livre.substring(15, 20) + "." + livre.substring(20) + "0 0 00000000000000";
    }
}
