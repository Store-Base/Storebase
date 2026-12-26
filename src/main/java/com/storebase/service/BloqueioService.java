package com.storebase.service;

import com.storebase.util.Quantidade;
import com.storebase.exception.BloqueioException;
import com.storebase.model.Bloqueio;
import com.storebase.model.Bloqueio.Tipo;
import com.storebase.model.ItemVenda;
import com.storebase.model.Produto;
import com.storebase.model.Venda;
import com.storebase.repository.BloqueioRepository;
import com.storebase.repository.RelacionamentoRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.UsuarioAtual;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Venda abaixo do custo, cliente inadimplente e limites do dia por funcionario. Cada conferencia roda na transacao da
 * acao: barrada, nada e gravado; com a liberacao dada, ela e consumida junto. O administrador nao e barrado.
 */
@Service
public class BloqueioService {

    @Autowired
    private BloqueioRepository repository;

    @Autowired
    private RelacionamentoRepository relacionamento;

    @Autowired
    private FormaPagamentoService formaPagamentoService;

    public Bloqueio.Configuracao configuracao() {
        return repository.buscarConfiguracao().orElse(Bloqueio.Configuracao.PADRAO);
    }

    /** @param somaItens os itens antes do desconto; a venda ja tem o desconto, o pagamento e o total conferidos */
    public void conferirVenda(Venda venda, BigDecimal somaItens) {
        if (isento()) {
            return;
        }
        int usuario = venda.getFuncionario().getId();
        Bloqueio.Configuracao regras = configuracao();
        String chave = chave(venda);
        conferirCusto(venda, somaItens, regras, usuario, chave);
        if (venda.getCliente() != null
                && formaPagamentoService.buscarAPrazo(venda.getFormaPagamento()).isPresent()) {
            conferirInadimplencia(venda.getCliente().getId(), venda.getValorTotal(), regras, usuario,
                    "venda a prazo");
            conferirGrupo(venda.getCliente().getId(), venda.getValorTotal(), usuario, "venda a prazo");
        }
        BigDecimal limite = limiteDe(usuario, regras).desconto();
        if (limite != null && venda.getDesconto().signum() > 0) {
            BigDecimal hoje = repository.usoDeHoje(usuario).desconto();
            if (hoje.add(venda.getDesconto()).compareTo(limite) > 0) {
                exigir(Tipo.LIMITE_DESCONTO, usuario, chave, "Desconto de " + Dinheiro.formatar(venda.getDesconto())
                        + " numa venda de " + Dinheiro.formatar(venda.getValorTotal()) + ". Já deu "
                        + Dinheiro.formatar(hoje) + " hoje, e o limite é " + Dinheiro.formatar(limite) + ".",
                        venda.getDesconto(), false);
            }
        }
    }

    /** Venda ou servico que fica para pagar depois. */
    public void conferirAPrazo(int clienteId, BigDecimal valor, int usuario, String oQue) {
        if (!isento()) {
            conferirInadimplencia(clienteId, valor, configuracao(), usuario, oQue);
            conferirGrupo(clienteId, valor, usuario, oQue);
        }
    }

    public void conferirCancelamento(int vendaId, BigDecimal valor, int usuario) {
        if (isento()) {
            return;
        }
        Integer limite = limiteDe(usuario, configuracao()).cancelamentos();
        if (limite == null) {
            return;
        }
        int hoje = repository.usoDeHoje(usuario).cancelamentos();
        if (hoje + 1 > limite) {
            exigir(Tipo.LIMITE_CANCELAMENTOS, usuario, "venda:" + vendaId, "Cancelar o pedido de venda "
                    + String.format("%06d", vendaId) + ", de " + Dinheiro.formatar(valor) + ". Já cancelou " + hoje
                    + " hoje, e o limite é " + limite + ".", valor, false);
        }
    }

    public void conferirSangria(BigDecimal valor, int usuario) {
        if (isento()) {
            return;
        }
        BigDecimal limite = limiteDe(usuario, configuracao()).sangria();
        if (limite == null) {
            return;
        }
        BigDecimal hoje = repository.usoDeHoje(usuario).sangria();
        if (hoje.add(valor).compareTo(limite) > 0) {
            exigir(Tipo.LIMITE_SANGRIA, usuario, "sangria:" + Dinheiro.arredondar(valor), "Retirar "
                    + Dinheiro.formatar(valor) + " do caixa. Já retirou " + Dinheiro.formatar(hoje)
                    + " hoje, e o limite é " + Dinheiro.formatar(limite) + ".", valor, false);
        }
    }

    /** O limite da pessoa, completado pelo geral. */
    public Bloqueio.Limite limiteDe(int usuario, Bloqueio.Configuracao regras) {
        Bloqueio.Limite proprio = repository.limites().stream()
                .filter(limite -> limite.funcionarioId() == usuario).findFirst().orElse(null);
        return new Bloqueio.Limite(usuario, null,
                proprio != null && proprio.cancelamentos() != null ? proprio.cancelamentos()
                        : regras.limiteCancelamentos(),
                proprio != null && proprio.desconto() != null ? proprio.desconto() : regras.limiteDesconto(),
                proprio != null && proprio.sangria() != null ? proprio.sangria() : regras.limiteSangria());
    }

    private void conferirCusto(Venda venda, BigDecimal somaItens, Bloqueio.Configuracao regras, int usuario,
                               String chave) {
        if (regras.abaixoCusto() == Bloqueio.ModoCusto.DESLIGADO) {
            return;
        }
        List<String> abaixo = abaixoDoCusto(venda, somaItens, regras.liquidacaoLivre());
        if (!abaixo.isEmpty()) {
            exigir(Tipo.ABAIXO_CUSTO, usuario, chave, "Abaixo do custo: " + String.join("; ", abaixo) + ".",
                    venda.getValorTotal(), regras.abaixoCusto() == Bloqueio.ModoCusto.AVISAR);
        }
    }

    /**
     * Os produtos que saem por menos que o custo, ja com o desconto do item e a parte dele no desconto do total.
     * Os impostos somados e os juros nao contam.
     */
    static List<String> abaixoDoCusto(Venda venda, BigDecimal somaItens, boolean liquidacaoLivre) {
        BigDecimal nosItens = Dinheiro.somar(venda.getItens(),
                item -> Dinheiro.vezes(item.getDescontoUnitario(), item.getQuantidade()));
        BigDecimal noTotal = venda.getDesconto().subtract(nosItens).max(BigDecimal.ZERO);
        List<String> abaixo = new ArrayList<>();
        for (ItemVenda item : venda.getItens()) {
            Produto produto = item.getProduto();
            BigDecimal custo = produto.getCusto();
            if (custo == null || custo.signum() <= 0 || somaItens.signum() == 0
                    || (liquidacaoLivre && produto.getPrecoVigente().compareTo(produto.getPrecoVenda()) < 0)) {
                continue;
            }
            BigDecimal bruto = item.getSubtotal();
            BigDecimal rateio = noTotal.multiply(bruto).divide(somaItens, 2, RoundingMode.HALF_UP);
            BigDecimal liquido = bruto.subtract(Dinheiro.vezes(item.getDescontoUnitario(), item.getQuantidade()))
                    .subtract(rateio);
            if (liquido.compareTo(Dinheiro.vezes(custo, item.getQuantidade())) < 0) {
                abaixo.add(produto.getNome() + " (" + Quantidade.formatar(item.getQuantidade()) + " un. por "
                        + Dinheiro.formatar(liquido) + ")");
            }
        }
        return abaixo;
    }

    private void conferirInadimplencia(int clienteId, BigDecimal valor, Bloqueio.Configuracao regras, int usuario,
                                       String oQue) {
        if (!regras.inadimplencia()) {
            return;
        }
        BigDecimal vencido = repository.vencido(clienteId, regras.toleranciaDias());
        if (vencido == null || vencido.signum() <= 0 || vencido.compareTo(regras.valorMinimo()) < 0
                || repository.temExcecao(clienteId)) {
            return;
        }
        exigir(Tipo.INADIMPLENCIA, usuario, "cliente:" + clienteId + "|" + Dinheiro.arredondar(valor),
                repository.nomeDoCliente(clienteId) + " tem " + Dinheiro.formatar(vencido) + " vencidos há mais de "
                        + regras.toleranciaDias() + " dia(s). Só pode comprar à vista: esta " + oQue + " é de "
                        + Dinheiro.formatar(valor) + ".", valor, false);
    }

    /** A familia ou o grupo de empresas tem um limite em comum do que pode ficar devendo. */
    private void conferirGrupo(int clienteId, BigDecimal valor, int usuario, String oQue) {
        // A linha do grupo fica travada ate o fim: duas vendas ao mesmo tempo nao passam juntas do limite.
        RelacionamentoRepository.LimiteGrupo grupo = relacionamento.travarLimite(clienteId).orElse(null);
        if (grupo == null || grupo.limite() == null) {
            return;
        }
        BigDecimal devido = relacionamento.devidoPeloGrupo(grupo.id());
        if (devido.add(valor).compareTo(grupo.limite()) <= 0) {
            return;
        }
        exigir(Tipo.LIMITE_GRUPO, usuario, "cliente:" + clienteId + "|" + Dinheiro.arredondar(valor), "O grupo "
                + grupo.nome() + " deve " + Dinheiro.formatar(devido) + " e o limite é "
                + Dinheiro.formatar(grupo.limite()) + ": esta " + oQue + " de " + Dinheiro.formatar(valor)
                + " (" + repository.nomeDoCliente(clienteId) + ") passa dele.", valor, false);
    }

    private void exigir(Tipo tipo, int usuario, String chave, String descricao, BigDecimal valor, boolean soAviso) {
        if (repository.usar(tipo, usuario, chave)) {
            return;
        }
        String texto = descricao.length() > 500 ? descricao.substring(0, 497) + "..." : descricao;
        throw new BloqueioException(tipo, usuario, chave, texto, valor, soAviso);
    }

    /** O que foi vendido, a quanto e para quem: mudando qualquer parte, e outra liberacao. */
    static String chave(Venda venda) {
        String itens = venda.getItens().stream()
                .sorted(Comparator.comparingInt((ItemVenda item) -> item.getProduto().getId())
                        .thenComparing(ItemVenda::getQuantidade))
                .map(item -> item.getProduto().getId() + ":" + item.getQuantidade() + ":"
                        + Dinheiro.arredondar(item.getSubtotal()) + ":"
                        + Dinheiro.arredondar(item.getDescontoUnitario()))
                .collect(Collectors.joining(","));
        String chave = (venda.getCliente() == null ? "avulso" : venda.getCliente().getId()) + "|"
                + Dinheiro.arredondar(venda.getDesconto()) + "|" + itens;
        // A coluna tem 2000 caracteres; venda enorme vira um resumo.
        return chave.length() <= 2000 ? chave
                : chave.substring(0, 1900) + "|" + Integer.toHexString(chave.hashCode()) + "|" + chave.length();
    }

    private static boolean isento() {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        return autenticacao == null || UsuarioAtual.id() == null || UsuarioAtual.ehAdministrador(autenticacao);
    }
}
