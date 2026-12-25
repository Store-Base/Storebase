package com.storebase.service;

import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.ExportacaoRepository;
import com.storebase.repository.ExportacaoRepository.Contato;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/** Contatos em vCard 3.0, para a agenda do celular. CPF e CNPJ nunca vao no arquivo. */
@Service
public class ContatoService {

    @Autowired
    private ExportacaoRepository repository;

    @Autowired
    private IntegracoesService integracoes;

    @Autowired
    private AuditoriaService auditoria;

    public record Pedido(boolean clientes, boolean fornecedores, boolean endereco) {
    }

    public record Quantos(int clientes, int fornecedores) {
    }

    public String deCliente(int id) {
        return um(repository.cliente(id), "Cliente não encontrado.");
    }

    public String deFornecedor(int id) {
        return um(repository.fornecedor(id), "Fornecedor não encontrado.");
    }

    public Quantos quantos() {
        return new Quantos(repository.clientes().size(), repository.fornecedores().size());
    }

    /** Muitos de uma vez fica registrado na Auditoria. */
    @Transactional
    public String exportar(Pedido pedido, int usuarioId) {
        exigir();
        List<Contato> contatos = new ArrayList<>();
        if (pedido.clientes()) {
            contatos.addAll(repository.clientes());
        }
        if (pedido.fornecedores()) {
            contatos.addAll(repository.fornecedores());
        }
        if (contatos.isEmpty()) {
            throw new IllegalArgumentException("Nenhum contato com telefone ou e-mail para exportar.");
        }
        String quem = pedido.clientes() && pedido.fornecedores() ? "clientes e fornecedores"
                : pedido.clientes() ? "clientes" : "fornecedores";
        int id = repository.registrar(usuarioId, "Exportação de " + contatos.size() + " contatos (" + quem + ")"
                + (pedido.endereco() ? ", com endereço" : ""));
        auditoria.registrarCadastro(Entidade.EXPORTACAO, id);
        StringBuilder arquivo = new StringBuilder();
        contatos.forEach(contato -> escrever(arquivo, contato, pedido.endereco()));
        return arquivo.toString();
    }

    private String um(List<Contato> achado, String falta) {
        exigir();
        if (achado.isEmpty()) {
            throw new IllegalArgumentException(falta);
        }
        StringBuilder arquivo = new StringBuilder();
        escrever(arquivo, achado.get(0), true);
        return arquivo.toString();
    }

    private void exigir() {
        IntegracoesService.exigir(integracoes.chaves().contatos(), "A exportação de contatos");
    }

    static void escrever(StringBuilder arquivo, Contato c, boolean comEndereco) {
        linha(arquivo, "BEGIN:VCARD");
        linha(arquivo, "VERSION:3.0");
        linha(arquivo, "N:;" + escapar(c.nome()) + ";;;");
        linha(arquivo, "FN:" + escapar(c.nome()));
        if (tem(c.celular())) {
            linha(arquivo, "TEL;TYPE=CELL:" + escapar(c.celular()));
        }
        if (tem(c.telefone())) {
            linha(arquivo, "TEL;TYPE=VOICE:" + escapar(c.telefone()));
        }
        if (tem(c.email())) {
            linha(arquivo, "EMAIL;TYPE=INTERNET:" + escapar(c.email()));
        }
        if (comEndereco && (tem(c.rua()) || tem(c.cidade()) || tem(c.cep()))) {
            linha(arquivo, "ADR;TYPE=HOME:;;" + escapar(c.rua()) + ";" + escapar(c.cidade()) + ";"
                    + escapar(c.uf()) + ";" + escapar(c.cep()) + ";Brasil");
        }
        linha(arquivo, "END:VCARD");
    }

    private static boolean tem(String texto) {
        return texto != null && !texto.isBlank();
    }

    private static void linha(StringBuilder arquivo, String texto) {
        arquivo.append(texto).append("\r\n");
    }

    /** Quebra de linha no nome criaria um campo novo no arquivo. */
    private static String escapar(String texto) {
        return texto == null ? "" : texto.strip().replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,")
                .replaceAll("\\r\\n|\\r|\\n", "\\\\n");
    }
}
