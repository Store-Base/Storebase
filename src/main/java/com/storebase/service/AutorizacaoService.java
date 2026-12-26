package com.storebase.service;

import com.storebase.model.Autorizacao;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.model.Autorizacao.Acao;
import com.storebase.model.Funcionario;
import com.storebase.repository.AutorizacaoRepository;
import com.storebase.util.Contexto;
import com.storebase.util.Dinheiro;
import com.storebase.util.Quantidade;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Senha do gerente: o servidor confere quem autorizou, guarda o pedido e so aceita a autorizacao uma vez, para
 * exatamente o que foi mostrado.
 */
@Service
public class AutorizacaoService {

    @Autowired
    private AuditoriaService auditoria;

    @Autowired
    private AutorizacaoRepository autorizacaoRepository;

    @Autowired
    private FuncionarioService funcionarioService;

    public Autorizacao.Configuracao buscarConfiguracao() {
        return autorizacaoRepository.buscarConfiguracao().orElseGet(() -> {
            Autorizacao.Configuracao padrao = Autorizacao.Configuracao.PADRAO;
            return new Autorizacao.Configuracao(padrao.desconto(), padrao.cancelarVenda(), padrao.cancelarItem(),
                    padrao.descartarVenda(), autorizacaoRepository.autorizadores());
        });
    }

    @Transactional
    public void salvarConfiguracao(Autorizacao.Configuracao nova) {
        Autorizacao.Configuracao atual = buscarConfiguracao();
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONFIGURACAO_SENHA, 1);
        autorizacaoRepository.salvar(new Autorizacao.Configuracao(
                nova.desconto() == null ? atual.desconto() : nova.desconto(),
                nova.cancelarVenda() == null ? atual.cancelarVenda() : nova.cancelarVenda(),
                nova.cancelarItem() == null ? atual.cancelarItem() : nova.cancelarItem(),
                nova.descartarVenda() == null ? atual.descartarVenda() : nova.descartarVenda(),
                nova.autorizadores() == null ? atual.autorizadores()
                        : nova.autorizadores().stream().distinct().toList()));
        auditoria.registrar(antes);
    }

    public Autorizacao.Dada autorizar(Autorizacao.Pedido pedido, int solicitanteId) {
        if (pedido.acao() == null) {
            throw new IllegalArgumentException("Informe o que precisa de autorização.");
        }
        Autorizacao.Configuracao configuracao = buscarConfiguracao();
        if (!configuracao.pede(pedido.acao())) {
            throw new IllegalArgumentException("Esta ação não está liberada para autorização por senha.");
        }
        String motivo = TextoUtil.limitar(pedido.motivo(), 255);
        if (motivo == null) {
            throw new IllegalArgumentException("Informe o motivo.");
        }
        // Mesmo limite de tentativas do login.
        Funcionario gerente = funcionarioService.autenticar(pedido.login(), pedido.senha());
        if (gerente.isTrocarSenha() || !podeAutorizar(gerente)) {
            throw new IllegalArgumentException(gerente.getNome() + " não pode autorizar nesta empresa.");
        }
        int id = autorizacaoRepository.inserir(pedido.acao(), solicitanteId, gerente.getId(), motivo,
                detalhe(pedido), chave(pedido.acao(), pedido.desconto(), pedido.itens(),
                        pedido.acao() == Acao.DESCARTAR_VENDA ? pedido.esperaId() : pedido.vendaId()));
        return new Autorizacao.Dada(id, gerente.getNome());
    }

    /** Administrador, ou quem foi escolhido em Configuracoes e trabalha nesta empresa. */
    public boolean podeAutorizar(Funcionario funcionario) {
        return "ADMINISTRADOR".equals(funcionario.getCargo())
                || (buscarConfiguracao().autorizadores().contains(funcionario.getId()) && daEmpresa(funcionario));
    }

    /** Consome a autorizacao. Roda na transacao de quem usa: se a acao falhar, ela continua valendo. */
    public void usar(Integer id, Acao acao, int solicitanteId, BigDecimal desconto, List<Autorizacao.Item> itens,
                     Integer registro, Integer vendaId) {
        if (id == null) {
            throw new IllegalArgumentException("Peça a senha do gerente para continuar.");
        }
        if (autorizacaoRepository.usar(id, acao, solicitanteId, chave(acao, desconto, itens, registro), vendaId) != 1) {
            throw new IllegalArgumentException(
                    "A autorização do gerente venceu ou o pedido de venda mudou. Peça a senha de novo.");
        }
    }

    /** Sem empresas gravadas, a pessoa trabalha em todas. */
    private static boolean daEmpresa(Funcionario funcionario) {
        return funcionario.semEmpresasInformadas() || funcionario.getEmpresas().contains(Contexto.empresa());
    }

    private static String chave(Acao acao, BigDecimal desconto, List<Autorizacao.Item> itens, Integer registro) {
        return switch (acao) {
            case DESCONTO -> Dinheiro.arredondar(desconto == null ? BigDecimal.ZERO : desconto) + "|"
                    + (itens == null ? "" : itens.stream()
                    .sorted(Comparator.comparingInt(Autorizacao.Item::produtoId))
                    .map(item -> item.produtoId() + ":" + item.quantidade() + ":"
                            + Dinheiro.arredondar(item.descontoUnitario() == null ? BigDecimal.ZERO
                            : item.descontoUnitario()))
                    .collect(Collectors.joining(",")));
            case CANCELAR_VENDA, DESCARTAR_VENDA -> String.valueOf(registro);
            case CANCELAR_ITEM -> "";
            case PERDA -> itens == null ? "" : itens.stream()
                    .map(item -> item.produtoId() + ":" + Quantidade.formatar(item.quantidade()))
                    .collect(Collectors.joining(","));
        };
    }

    private static String detalhe(Autorizacao.Pedido pedido) {
        return TextoUtil.limitar(pedido.detalhe(), 500);
    }
}
