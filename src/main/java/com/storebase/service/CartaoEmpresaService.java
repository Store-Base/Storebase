package com.storebase.service;

import com.storebase.model.Cartao;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.CartaoEmpresaRepository;
import com.storebase.repository.CartaoEmpresaRepository.Parcela;
import com.storebase.repository.ContaPagarRepository;
import com.storebase.repository.FeriadoRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.Parcelas;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Cartao de credito da empresa. A compra entra na fatura do mes em que fecha; fechar a fatura cria uma conta a pagar,
 * paga como as outras.
 */
@Service
public class CartaoEmpresaService {

    private static final DateTimeFormatter MES = DateTimeFormatter.ofPattern("MM/yyyy");

    @Autowired
    private CartaoEmpresaRepository repository;

    @Autowired
    private ContaPagarRepository contaRepository;

    @Autowired
    private FornecedorService fornecedorService;

    @Autowired
    private PlanoContaService planoService;

    @Autowired
    private FeriadoRepository feriados;

    @Autowired
    private AuditoriaService auditoria;

    public List<Cartao.DaEmpresa> listar() {
        return repository.listar().stream().map(c -> new Cartao.DaEmpresa(c.id(), c.apelido(), c.bandeira(),
                c.bancoCodigo(), c.bancoNome(), c.finalNumero(), c.limite(), c.diaFechamento(), c.diaVencimento(),
                c.cor(), c.imagem(), c.ativo(), c.usado(), proximoVencimento(c))).toList();
    }

    /** O da fatura que ainda falta pagar e vence antes; sem nenhuma, o da que esta aberta agora. */
    private LocalDate proximoVencimento(Cartao.DaEmpresa cartao) {
        return faturas(cartao).stream().filter(f -> !f.situacao().equals("PAGA")).map(Cartao.Fatura::vencimento)
                .findFirst().orElseGet(() -> vencimento(cartao, mesDaCompra(cartao, LocalDate.now())));
    }

    private Cartao.DaEmpresa buscar(int id) {
        return repository.listar().stream().filter(c -> c.id() == id).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Cartão não encontrado."));
    }

    @Transactional
    public int cadastrar(Cartao.DaEmpresa dados) {
        int id = repository.inserir(conferir(0, dados));
        auditoria.registrarCadastro(Entidade.CARTAO_EMPRESA, id);
        return id;
    }

    @Transactional
    public void atualizar(int id, Cartao.DaEmpresa dados) {
        buscar(id);
        Cartao.DaEmpresa novo = conferir(id, dados);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CARTAO_EMPRESA, id);
        repository.atualizar(id, novo);
        auditoria.registrar(antes);
    }

    private Cartao.DaEmpresa conferir(int id, Cartao.DaEmpresa d) {
        String apelido = TextoUtil.limitar(d.apelido(), 60);
        if (apelido == null) {
            throw new IllegalArgumentException("Dê um nome para o cartão.");
        }
        if (repository.listar().stream().anyMatch(c -> c.id() != id && c.apelido().equalsIgnoreCase(apelido))) {
            throw new IllegalArgumentException("Já existe um cartão com este nome.");
        }
        String bandeira = MaquininhaService.bandeira(d.bandeira());
        if (bandeira == null) {
            throw new IllegalArgumentException("Escolha a bandeira.");
        }
        // So os quatro ultimos: o numero completo e o codigo de seguranca nao sao pedidos nem guardados.
        String fim = TextoUtil.limitar(d.finalNumero(), 4);
        if (fim != null && !fim.matches("\\d{4}")) {
            throw new IllegalArgumentException("Informe só os 4 últimos números do cartão.");
        }
        if (dia(d.diaFechamento()) || dia(d.diaVencimento())) {
            throw new IllegalArgumentException("Os dias de fechamento e vencimento vão de 1 a 31.");
        }
        BigDecimal limite = Dinheiro.arredondar(d.limite());
        if (limite.signum() < 0 || limite.compareTo(BancoService.VALOR_MAXIMO) > 0) {
            throw new IllegalArgumentException("Limite inválido.");
        }
        return new Cartao.DaEmpresa(id, apelido, bandeira, TextoUtil.limitar(d.bancoCodigo(), 10),
                TextoUtil.limitar(d.bancoNome(), 120), fim, limite, d.diaFechamento(), d.diaVencimento(),
                BancoService.conferirCor(d.cor()), BancoService.conferirImagem(d.imagem()),
                d.ativo() == null || d.ativo(), null, null);
    }

    private static boolean dia(Integer dia) {
        return dia == null || dia < 1 || dia > 31;
    }

    /** O dia dentro do mes; 31 em fevereiro vira o ultimo dia. */
    private static LocalDate noMes(YearMonth mes, int dia) {
        return mes.atDay(Math.min(dia, mes.lengthOfMonth()));
    }

    /** A compra do dia do fechamento ainda entra na fatura que fecha. */
    static YearMonth mesDaCompra(Cartao.DaEmpresa cartao, LocalDate data) {
        YearMonth mes = YearMonth.from(data);
        return data.isAfter(noMes(mes, cartao.diaFechamento())) ? mes.plusMonths(1) : mes;
    }

    private LocalDate vencimento(Cartao.DaEmpresa cartao, YearMonth mes) {
        YearMonth pagamento = cartao.diaVencimento() > cartao.diaFechamento() ? mes : mes.plusMonths(1);
        return feriados.diaUtil(noMes(pagamento, cartao.diaVencimento()));
    }

    @Transactional
    public void comprar(Cartao.Compra pedido, int usuarioId) {
        if (pedido.cartaoId() == null) {
            throw new IllegalArgumentException("Escolha o cartão.");
        }
        repository.travar(pedido.cartaoId());
        Cartao.DaEmpresa cartao = buscar(pedido.cartaoId());
        if (!cartao.ativo()) {
            throw new IllegalArgumentException("Este cartão está desativado.");
        }
        String descricao = TextoUtil.limitar(pedido.descricao(), 160);
        if (descricao == null) {
            throw new IllegalArgumentException("Descreva a compra.");
        }
        BigDecimal valor = BancoService.valorPositivo(pedido.valor());
        int parcelas = pedido.parcelas() == null ? 1 : pedido.parcelas();
        if (parcelas < 1 || parcelas > 48
                || valor.compareTo(new BigDecimal("0.01").multiply(BigDecimal.valueOf(parcelas))) < 0) {
            throw new IllegalArgumentException("Confira o número de parcelas (1 a 48).");
        }
        LocalDate data = BancoService.conferirData(pedido.data());
        planoService.conferirTipo(pedido.planoContaId());
        if (pedido.fornecedorId() != null) {
            fornecedorService.buscar(pedido.fornecedorId());
        }
        int id = repository.inserirCompra(new Cartao.Compra(cartao.id(), data, descricao, valor, parcelas,
                pedido.planoContaId(), pedido.fornecedorId()), usuarioId);
        // Se a fatura daquele mes ja foi fechada, a compra vai para a proxima aberta.
        List<YearMonth> fechadas = repository.parcelas(cartao.id()).stream().filter(p -> p.contaPagarId() != null)
                .map(Parcela::mes).distinct().toList();
        YearMonth mes = mesDaCompra(cartao, data);
        List<BigDecimal> valores = Parcelas.dividir(valor, parcelas);
        for (int i = 0; i < parcelas; i++) {
            while (fechadas.contains(mes)) {
                mes = mes.plusMonths(1);
            }
            repository.inserirParcela(id, i + 1, valores.get(i), mes);
            mes = mes.plusMonths(1);
        }
    }

    @Transactional
    public void cancelarCompra(int compraId) {
        repository.compraLivre(compraId).orElseThrow(() -> new IllegalArgumentException(
                "A compra já está numa fatura fechada. Reabra a fatura antes."));
        repository.cancelarCompra(compraId);
    }

    public List<Cartao.Fatura> faturas(int cartaoId) {
        return faturas(buscar(cartaoId));
    }

    private List<Cartao.Fatura> faturas(Cartao.DaEmpresa cartao) {
        // Uma fatura fechada e a conta dela; o que sobrou do mes sem conta e a aberta.
        Map<String, List<Parcela>> grupos = new LinkedHashMap<>();
        repository.parcelas(cartao.id()).forEach(p -> grupos
                .computeIfAbsent(p.mes() + "/" + p.contaPagarId(), chave -> new ArrayList<>()).add(p));
        return grupos.values().stream().map(itens -> {
            Parcela primeira = itens.get(0);
            String situacao = primeira.contaPagarId() == null ? "ABERTA"
                    : primeira.saldo().signum() == 0 ? "PAGA" : "FECHADA";
            return new Cartao.Fatura(primeira.mes().toString(), noMes(primeira.mes(), cartao.diaFechamento()),
                    primeira.vencimento() != null ? primeira.vencimento() : vencimento(cartao, primeira.mes()),
                    Dinheiro.somar(itens, Parcela::valor), situacao, primeira.contaPagarId(),
                    itens.stream().map(p -> new Cartao.Item(p.compraId(), p.data(), p.descricao(), p.numero(),
                            p.parcelas(), p.valor())).toList());
        }).toList();
    }

    /** Cria a conta a pagar da fatura. */
    @Transactional
    public void fechar(int cartaoId, String mesTexto, int usuarioId) {
        repository.travar(cartaoId);
        Cartao.DaEmpresa cartao = buscar(cartaoId);
        Cartao.Fatura fatura = faturas(cartao).stream()
                .filter(f -> f.mes().equals(mesTexto) && f.situacao().equals("ABERTA")).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Não há fatura aberta neste mês."));
        if (LocalDate.now().isBefore(fatura.fechamento())) {
            throw new IllegalArgumentException("Esta fatura só fecha em "
                    + fatura.fechamento().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) + ".");
        }
        int conta = contaRepository.inserir(null, null,
                "Fatura do cartão " + cartao.apelido() + ", " + YearMonth.parse(mesTexto).format(MES), 1, 1,
                fatura.total(), fatura.vencimento(), usuarioId);
        repository.fecharFatura(cartaoId, YearMonth.parse(mesTexto), conta);
        auditoria.registrarCadastro(Entidade.CONTA_PAGAR, conta);
    }

    /** So a fatura sem pagamento: a conta e cancelada e as compras voltam a ficar abertas. */
    @Transactional
    public void reabrir(int cartaoId, int contaPagarId) {
        repository.travar(cartaoId);
        if (repository.parcelas(cartaoId).stream()
                .noneMatch(p -> Objects.equals(p.contaPagarId(), contaPagarId))) {
            throw new IllegalArgumentException("Fatura não encontrada.");
        }
        if (contaRepository.buscarPorId(contaPagarId).orElseThrow().valorPago().signum() > 0) {
            throw new IllegalArgumentException("A fatura já tem pagamento. Estorne a baixa em Baixa a pagar antes.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONTA_PAGAR, contaPagarId);
        repository.reabrirFatura(contaPagarId);
        contaRepository.cancelar(contaPagarId);
        auditoria.registrar(antes);
    }
}
