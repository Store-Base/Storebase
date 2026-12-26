package com.storebase.service;

import com.storebase.model.Agenda;
import com.storebase.model.Simulador.Afetado;
import com.storebase.model.Simulador.NovaNovidade;
import com.storebase.model.Simulador.Novidade;
import com.storebase.repository.NovidadeFiscalRepository;
import com.storebase.util.UsuarioAtual;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/** Mudancas de lei, com a fonte. A lista vem com o sistema e cresce a cada versao: nada e buscado na internet. */
@Service
public class NovidadeFiscalService {

    @Autowired
    private NovidadeFiscalRepository repository;

    @Autowired
    private AgendaService agendaService;

    public List<Novidade> listar() {
        int produtos = repository.contarProdutos(false);
        int semNcm = repository.contarProdutos(true);
        int regras = repository.contarRegras();
        int empresas = repository.contarEmpresasClientes();
        return repository.listar().stream().map(n -> {
            List<Afetado> afetados = new ArrayList<>();
            for (String codigo : n.afeta().split(",")) {
                switch (codigo) {
                    case "MATRIZ" -> afetados.add(new Afetado(codigo, "Regras da matriz tributária", regras,
                            "/matriz-tributaria"));
                    case "PRODUTOS" -> afetados.add(new Afetado(codigo, "Produtos ativos", produtos, "/produtos"));
                    case "PRODUTOS_SEM_NCM" -> afetados.add(new Afetado(codigo, "Produtos sem NCM válido", semNcm,
                            "/produtos"));
                    case "CLIENTES" -> afetados.add(new Afetado(codigo, "Clientes com CNPJ", empresas, "/clientes"));
                    case "CONFIGURACAO" -> afetados.add(new Afetado(codigo, "Início da cobrança em Configurações",
                            null, "/configuracoes"));
                    case "EMITENTE" -> afetados.add(new Afetado(codigo, "Dados fiscais da empresa", null,
                            "/configuracoes"));
                    default -> {
                        // Sem cadastro a apontar.
                    }
                }
            }
            return new Novidade(n.id(), n.titulo(), n.resumo(), n.vigencia(), n.fonte(), n.url(), n.oficial(),
                    n.conferidoEm(), afetados, n.prazo(), n.prazoTitulo(), n.naAgenda(), n.codigo() == null);
        }).toList();
    }

    public int anotar(NovaNovidade nova) {
        String titulo = obrigatorio(TextoUtil.limitar(nova.titulo(), 160), "Informe o título.");
        String resumo = obrigatorio(TextoUtil.limitar(nova.resumo(), 600), "Escreva o que mudou.");
        String fonte = obrigatorio(TextoUtil.limitar(nova.fonte(), 200), "Informe a fonte.");
        return repository.inserir(new NovaNovidade(titulo, resumo, nova.vigencia(), fonte,
                SimuladorService.endereco(nova.url()), nova.prazo()));
    }

    public void excluir(int id) {
        if (repository.excluirDaEmpresa(id) == 0) {
            throw new IllegalArgumentException("Só as anotações da empresa podem ser excluídas.");
        }
    }

    /** Cria a tarefa na Agenda de quem clicou. */
    @Transactional
    public void agendar(int id) {
        NovidadeFiscalRepository.Linha n = repository.buscar(id)
                .orElseThrow(() -> new IllegalArgumentException("Novidade não encontrada."));
        if (n.prazo() == null) {
            throw new IllegalArgumentException("Esta novidade não tem prazo.");
        }
        if (n.naAgenda()) {
            throw new IllegalArgumentException("Este prazo já está na Agenda.");
        }
        String descricao = TextoUtil.limitar(n.titulo() + ". Fonte: " + n.fonte(), 500);
        repository.ligarTarefa(id, agendaService.cadastrar(new Agenda.Tarefa(0, n.prazoTitulo(), descricao,
                UsuarioAtual.id(), null, 0, null, n.prazo(), null, null, null, null, null, null, null)));
    }

    private static String obrigatorio(String texto, String erro) {
        if (texto == null || texto.isBlank()) {
            throw new IllegalArgumentException(erro);
        }
        return texto;
    }
}
