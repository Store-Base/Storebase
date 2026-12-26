package com.storebase.service;

import com.storebase.model.AcessoTemporario;
import com.storebase.model.Funcionario;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.AcessoTemporarioRepository;
import com.storebase.security.Tela;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/**
 * Acesso a uma tela por um tempo, que acaba sozinho. A central de liberacoes e o chat ficam de fora: uma deixaria
 * aprovar pedidos, e o outro guarda conversas que continuariam na pessoa.
 */
@Service
public class AcessoTemporarioService {

    public static final Set<Tela> NAO_EMPRESTA = Set.of(Tela.LIBERACOES, Tela.CHAT);
    private static final int MINUTOS_MAXIMOS = 7 * 24 * 60;

    @Autowired
    private AcessoTemporarioRepository repository;

    @Autowired
    private FuncionarioService funcionarioService;

    @Autowired
    private AuditoriaService auditoria;

    public List<AcessoTemporario> listar() {
        return repository.listar();
    }

    public List<AcessoTemporario.Meu> valendo(int funcionarioId) {
        return repository.valendo(funcionarioId);
    }

    @Transactional
    public void liberar(AcessoTemporario.Pedido pedido, int quem) {
        if (pedido.funcionarioId() == null || pedido.tela() == null) {
            throw new IllegalArgumentException("Escolha o funcionário e a tela.");
        }
        if (NAO_EMPRESTA.contains(pedido.tela())) {
            throw new IllegalArgumentException("Esta tela não pode ser emprestada por um tempo.");
        }
        if (pedido.minutos() == null || pedido.minutos() < 1 || pedido.minutos() > MINUTOS_MAXIMOS) {
            throw new IllegalArgumentException("Escolha um tempo entre 1 minuto e 7 dias.");
        }
        String motivo = TextoUtil.limitar(pedido.motivo(), 255);
        if (motivo == null) {
            throw new IllegalArgumentException("Informe o motivo.");
        }
        Funcionario funcionario = funcionarioService.buscarPorId(pedido.funcionarioId());
        if (!funcionario.isAtivo() || "ADMINISTRADOR".equals(funcionario.getCargo())
                || funcionario.getTelas().contains(pedido.tela())) {
            throw new IllegalArgumentException(funcionario.getNome() + " já tem esta tela ou não está ativo.");
        }
        int id = repository.inserir(funcionario.getId(), pedido.tela(), pedido.minutos(), motivo, quem);
        auditoria.registrarCadastro(Entidade.ACESSO_TEMPORARIO, id);
    }

    @Transactional
    public void encerrar(int id, int quem) {
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.ACESSO_TEMPORARIO, id);
        if (!repository.encerrar(id, quem)) {
            throw new IllegalArgumentException("Este acesso já acabou.");
        }
        auditoria.registrar(antes);
    }
}
