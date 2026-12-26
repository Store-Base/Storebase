package com.storebase.service;

import com.storebase.model.Pagina;
import com.storebase.model.RegistroAuditoria;
import com.storebase.model.RegistroAuditoria.Acao;
import com.storebase.model.RegistroAuditoria.Alteracao;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.AuditoriaRepository;
import com.storebase.repository.AuditoriaRepository.Linha;
import com.storebase.util.AvisoDesfazer;
import com.storebase.util.UsuarioAtual;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Registro de quem mudou cada cadastro. Quem altera chama {@link #fotografar} antes de gravar e {@link #registrar}
 * depois, na mesma transacao: sem a mudanca, nao fica o registro dela, e vice-versa.
 */
@Service
public class AuditoriaService {

    private static final String SENHA = "senha";
    /** Estoque e credito tem historico proprio; os outros sao controle interno. */
    private static final Set<String> IGNORADOS =
            Set.of("id", "quantidade_estoque", "saldo_credito", "versao_sessao", "trocar_senha",
                    "ultimo_envio", "ultimo_erro", "posicao", "alterada_em", "token", "copia_senha", "falha_avisada", "coluna_id", "versao_vista", "esquema", "conteudo", "logo", "ligado_em",
                    "gerada_ate", "enviado_em", "ultimo_mes", "ultimo_arquivo", "ligada_em");

    @Autowired
    private AuditoriaRepository auditoriaRepository;

    /** @param linha nula quando o registro ainda nao existe */
    public record Foto(Entidade entidade, String id, Linha linha) {
    }

    public Foto fotografar(Entidade entidade, Object id) {
        return new Foto(entidade, id.toString(), auditoriaRepository.ler(entidade, id.toString()).orElse(null));
    }

    public void registrarCadastro(Entidade entidade, Object id) {
        registrar(new Foto(entidade, id.toString(), null));
    }

    public void registrarRestauracao(Entidade entidade, Object id) {
        auditoriaRepository.ler(entidade, id.toString()).ifPresent(linha -> gravar(
                new Foto(entidade, id.toString(), null), linha.descricao(), Acao.RESTAURACAO, List.of()));
    }

    /** Compara com o que esta gravado agora. Salvar sem mudar nada nao deixa registro. */
    public void registrar(Foto antes) {
        Linha anterior = antes.linha();
        Optional<Linha> atual = auditoriaRepository.ler(antes.entidade(), antes.id());
        if (atual.isEmpty()) {
            if (anterior != null) {
                gravar(antes, anterior.descricao(), Acao.EXCLUSAO, List.of());
            }
            return;
        }
        String descricao = atual.get().descricao();
        if (anterior == null && !antes.entidade().ehConfiguracao()) {
            gravar(antes, descricao, Acao.CADASTRO, List.of());
            return;
        }
        List<Alteracao> alteracoes = comparar(anterior == null ? Map.of() : anterior.campos(), atual.get().campos());
        if (!alteracoes.isEmpty()) {
            gravar(antes, descricao, definirAcao(alteracoes), alteracoes);
        }
    }

    /** Dois cadastros de cliente viraram um: fica no cadastro mantido, com o que passou de um para o outro. */
    public void registrarJuncao(Entidade entidade, Object id, List<Alteracao> detalhes) {
        auditoriaRepository.ler(entidade, id.toString()).ifPresent(linha -> gravar(
                new Foto(entidade, id.toString(), null), linha.descricao(), Acao.JUNCAO, detalhes));
    }

    /** O que nao e a mudanca de um cadastro, como fechar o mes ou produzir. */
    public void registrarAcontecimento(Entidade entidade, Object id, String descricao, Acao acao,
                                       List<Alteracao> detalhes) {
        auditoriaRepository.inserir(UsuarioAtual.id(), entidade, id.toString(), descricao, acao, detalhes);
    }

    public Pagina<RegistroAuditoria> listar(RegistroAuditoria.Filtro filtro, int page, int size) {
        return auditoriaRepository.listar(filtro, page, size);
    }

    private void gravar(Foto foto, String descricao, Acao acao, List<Alteracao> alteracoes) {
        Long id = auditoriaRepository.inserir(UsuarioAtual.id(), foto.entidade(), foto.id(), descricao, acao,
                alteracoes);
        AvisoDesfazer.registrar(Reversiveis.aceita(foto.entidade(), acao) ? id : null);
    }

    private static List<Alteracao> comparar(Map<String, Object> antes, Map<String, Object> depois) {
        List<Alteracao> alteracoes = new ArrayList<>();
        for (String campo : new TreeSet<>(depois.keySet())) {
            Object velho = antes.get(campo);
            Object novo = depois.get(campo);
            if (IGNORADOS.contains(campo) || Objects.equals(velho, novo)) {
                continue;
            }
            // Nem o hash da senha: so o fato de ter mudado.
            alteracoes.add(campo.equals(SENHA) ? new Alteracao(SENHA, null, null) : new Alteracao(campo, velho, novo));
        }
        return alteracoes;
    }

    private static Acao definirAcao(List<Alteracao> alteracoes) {
        if (alteracoes.size() == 1 && alteracoes.get(0).campo().equals("ativo")) {
            return Boolean.TRUE.equals(alteracoes.get(0).depois()) ? Acao.REATIVACAO : Acao.INATIVACAO;
        }
        return Acao.ALTERACAO;
    }
}
