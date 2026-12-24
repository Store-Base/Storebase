package com.storebase.service;

import com.storebase.model.Lixeira.Item;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.LixeiraRepository;
import com.storebase.security.Tela;
import com.storebase.util.UsuarioAtual;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Excluidos que podem voltar. Cada tipo so aparece para quem tambem tem a tela dele; funcionario, so para o
 * administrador. Nada e apagado de vez.
 */
@Service
public class LixeiraService {

    /** Tipos que so ficam inativos. Os outros sao apagados da tabela e guardados na lixeira. */
    private static final List<Entidade> INATIVADOS =
            List.of(Entidade.PRODUTO, Entidade.CLIENTE, Entidade.FUNCIONARIO);

    /** A tela que da acesso a cada tipo. Nula: so o administrador. */
    private static final Map<Entidade, Optional<Tela>> TIPOS = new EnumMap<>(Entidade.class);

    static {
        TIPOS.put(Entidade.PRODUTO, Optional.of(Tela.PRODUTOS));
        TIPOS.put(Entidade.CLIENTE, Optional.of(Tela.CLIENTES));
        TIPOS.put(Entidade.FUNCIONARIO, Optional.empty());
        TIPOS.put(Entidade.FORNECEDOR, Optional.of(Tela.FORNECEDORES));
        TIPOS.put(Entidade.CATEGORIA, Optional.of(Tela.CATEGORIAS));
        TIPOS.put(Entidade.PLANO_CONTA, Optional.of(Tela.PLANO_CONTAS));
        TIPOS.put(Entidade.MODELO_ETIQUETA, Optional.of(Tela.ETIQUETAS));
        TIPOS.put(Entidade.ORCAMENTO, Optional.of(Tela.ORCAMENTOS));
        TIPOS.put(Entidade.TAREFA, Optional.of(Tela.AGENDA));
    }

    @Autowired
    private LixeiraRepository repository;

    @Autowired
    private AuditoriaService auditoria;

    /** Chamado por quem apaga, antes de apagar e na mesma transacao. */
    public void guardar(Entidade entidade, int id) {
        repository.guardar(entidade, id, UsuarioAtual.id());
    }

    /** Do excluido mais recente para o mais antigo. */
    public List<Item> listar() {
        List<Item> itens = new ArrayList<>();
        TIPOS.keySet().stream().filter(LixeiraService::podeVer).forEach(entidade -> itens.addAll(
                INATIVADOS.contains(entidade) ? repository.inativos(entidade) : repository.guardados(entidade)));
        itens.sort(Comparator.comparing(Item::data, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(Item::descricao));
        return itens;
    }

    @Transactional
    public void restaurar(Entidade entidade, int id) {
        if (!podeVer(entidade)) {
            throw new IllegalArgumentException("Você não tem acesso para restaurar este cadastro.");
        }
        if (INATIVADOS.contains(entidade)) {
            if (!repository.reativar(entidade, id)) {
                throw naoEsta();
            }
        } else {
            String dados = repository.dados(entidade, id).orElseThrow(LixeiraService::naoEsta);
            try {
                repository.regravar(entidade, id, dados);
            } catch (DuplicateKeyException e) {
                throw new IllegalArgumentException("Já existe outro cadastro com o mesmo nome, código ou documento. "
                        + "Mude ou exclua o atual e restaure de novo.");
            } catch (DataIntegrityViolationException e) {
                throw new IllegalArgumentException("Este cadastro depende de outro que foi excluído. "
                        + "Restaure o outro primeiro.");
            }
        }
        auditoria.registrarRestauracao(entidade, id);
    }

    private static IllegalArgumentException naoEsta() {
        return new IllegalArgumentException("Esse cadastro não está mais na Lixeira.");
    }

    private static boolean podeVer(Entidade entidade) {
        Optional<Tela> tela = TIPOS.get(entidade);
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        if (tela == null || autenticacao == null) {
            return false;
        }
        if (UsuarioAtual.ehAdministrador(autenticacao)) {
            return true;
        }
        return tela.isPresent() && autenticacao.getAuthorities().stream().map(GrantedAuthority::getAuthority)
                .anyMatch(tela.get().autoridade()::equals);
    }
}
