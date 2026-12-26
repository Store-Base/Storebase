package com.storebase.service;

import com.storebase.model.RecursosVenda;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.RecursosVendaRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/** Quais funcoes de venda estao ligadas. Desligar so esconde: os dados continuam guardados. */
@Service
public class RecursosVendaService {

    private static final BigDecimal VALOR_MAXIMO = new BigDecimal("999999.99");

    @Autowired
    private RecursosVendaRepository repository;

    @Autowired
    private AuditoriaService auditoria;

    public RecursosVenda buscar() {
        return repository.buscar().orElse(RecursosVenda.PADRAO);
    }

    @Transactional
    public RecursosVenda salvar(RecursosVenda novo) {
        RecursosVenda atual = buscar();
        String mensagem = TextoUtil.limitar(ou(novo.mensagemTelaCliente(), atual.mensagemTelaCliente()), 160);
        RecursosVenda juntado = new RecursosVenda(ou(novo.telaCliente(), atual.telaCliente()),
                mensagem == null ? RecursosVenda.PADRAO.mensagemTelaCliente() : mensagem,
                ou(novo.fotoTelaCliente(), atual.fotoTelaCliente()),
                ou(novo.vendaRepetida(), atual.vendaRepetida()),
                ou(novo.versoesOrcamento(), atual.versoesOrcamento()), ou(novo.indicacao(), atual.indicacao()),
                valor(ou(novo.indicacaoValor(), atual.indicacaoValor())),
                valor(ou(novo.indicacaoCompraMinima(), atual.indicacaoCompraMinima())),
                ou(novo.leveJunto(), atual.leveJunto()));
        if (juntado.indicacao() && juntado.indicacaoValor().signum() == 0) {
            throw new IllegalArgumentException("Informe o crédito que quem indicou vai ganhar.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONFIGURACAO_RECURSOS_VENDA, 1);
        repository.salvar(juntado);
        auditoria.registrar(antes);
        return juntado;
    }

    /** Recusa o que so vale com a funcao ligada. */
    static void exigir(boolean ligado, String nome) {
        if (!ligado) {
            throw new IllegalArgumentException("\"" + nome + "\" está desligado. Ligue em Configurações, na aba Vendas.");
        }
    }

    private static <T> T ou(T novo, T atual) {
        return novo != null ? novo : atual;
    }

    private static BigDecimal valor(BigDecimal valor) {
        BigDecimal arredondado = Dinheiro.arredondar(valor);
        if (arredondado.signum() < 0 || arredondado.compareTo(VALOR_MAXIMO) > 0) {
            throw new IllegalArgumentException("Informe um valor válido.");
        }
        return arredondado;
    }
}
