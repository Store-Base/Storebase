package com.storebase.service;

import com.storebase.model.RegistroAuditoria.Acao;
import com.storebase.model.RegistroAuditoria.Alteracao;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.AuditoriaRepository;
import com.storebase.repository.AuditoriaRepository.Linha;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuditoriaServiceTest {

    @Mock
    private AuditoriaRepository repository;

    @InjectMocks
    private AuditoriaService service;

    private void mudar(Entidade entidade, Map<String, Object> antes, Map<String, Object> depois) {
        when(repository.ler(entidade, "7")).thenReturn(linha(antes), linha(depois));
        service.registrar(service.fotografar(entidade, 7));
    }

    private static Optional<Linha> linha(Map<String, Object> campos) {
        return campos == null ? Optional.empty() : Optional.of(new Linha("Ana", campos));
    }

    private void conferir(Entidade entidade, Acao acao, Alteracao... alteracoes) {
        verify(repository).inserir(null, entidade, "7", "Ana", acao, List.of(alteracoes));
    }

    @Test
    void aSenhaEntraSemNenhumValor() {
        mudar(Entidade.FUNCIONARIO, Map.of("senha", "hash1", "versao_sessao", 1, "salario", 10),
                Map.of("senha", "hash2", "versao_sessao", 2, "salario", 20));
        conferir(Entidade.FUNCIONARIO, Acao.ALTERACAO, new Alteracao("salario", 10, 20), new Alteracao("senha", null, null));
    }

    @Test
    void salvarSemMudarOuSoComOEstoqueNaoRegistra() {
        mudar(Entidade.PRODUTO, Map.of("nome", "A", "quantidade_estoque", 1), Map.of("nome", "A", "quantidade_estoque", 2));
        verify(repository, never()).inserir(any(), any(), any(), any(), any(), any());
    }

    @Test
    void reconheceInativacaoEExclusao() {
        mudar(Entidade.CLIENTE, Map.of("ativo", true), Map.of("ativo", false));
        conferir(Entidade.CLIENTE, Acao.INATIVACAO, new Alteracao("ativo", true, false));
        mudar(Entidade.CATEGORIA, Map.of("nome", "A"), null);
        conferir(Entidade.CATEGORIA, Acao.EXCLUSAO);
    }

    @Test
    void cadastroNovoNaoListaCamposMasConfiguracaoSim() {
        mudar(Entidade.PRODUTO, null, Map.of("nome", "A"));
        conferir(Entidade.PRODUTO, Acao.CADASTRO);
        mudar(Entidade.CONFIGURACAO_VENDA, null, Map.of("regime_caixa", true));
        conferir(Entidade.CONFIGURACAO_VENDA, Acao.ALTERACAO, new Alteracao("regime_caixa", null, true));
    }
}
