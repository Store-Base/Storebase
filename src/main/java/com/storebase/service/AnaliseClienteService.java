package com.storebase.service;

import com.storebase.model.CadastroCompartilhado.Tipo;
import com.storebase.repository.CadastroCompartilhadoRepository;
import com.storebase.model.AnaliseClientes;
import com.storebase.model.AnaliseClientes.Par;
import com.storebase.model.AnaliseClientes.Parte;
import com.storebase.model.AnaliseClientes.Pendencia;
import com.storebase.model.AnaliseClientes.Resumo;
import com.storebase.model.Cliente;
import com.storebase.model.RegistroAuditoria.Alteracao;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.ClienteRepository;
import com.storebase.repository.JuncaoClienteRepository;
import com.storebase.util.DocumentoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.util.Optional;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Procura o que arrumar no cadastro e junta dois cadastros da mesma pessoa. O sistema so sugere: nunca junta
 * sozinho.
 */
@Service
public class AnaliseClienteService {

    private static final int MAXIMO_DE_PARES = 200;
    /** Um grupo maior que isto com o mesmo telefone ou e-mail e um dado de preenchimento, e nao uma repeticao. */
    private static final int MAXIMO_NO_GRUPO = 6;

    @Autowired
    private CadastroCompartilhadoRepository cadastroRepository;

    @Autowired
    private CadastroCompartilhadoService cadastroService;

    @Autowired
    private JuncaoClienteRepository repository;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private ClienteService clienteService;

    @Autowired
    private AuditoriaService auditoria;

    public AnaliseClientes analisar() {
        List<Resumo> clientes = repository.ativos();
        List<Pendencia> pendencias = new ArrayList<>();
        for (Resumo cliente : clientes) {
            List<String> problemas = problemas(cliente);
            if (!problemas.isEmpty()) {
                pendencias.add(new Pendencia(cliente, problemas));
            }
        }
        return new AnaliseClientes(clientes.size(), pendencias, parecidos(clientes, repository.diferentes()));
    }

    @Transactional
    public void marcarDiferentes(int um, int outro, int funcionarioId) {
        conferirDois(um, outro);
        clienteService.buscarPorId(um);
        clienteService.buscarPorId(outro);
        repository.marcarDiferentes(Math.min(um, outro), Math.max(um, outro), funcionarioId);
    }

    /**
     * Tudo o que e do cliente removido passa para o mantido, e o cadastro dele vai para a Lixeira. Se for restaurado,
     * volta sem o historico, que fica com o mantido.
     */
    @Transactional
    public void juntar(AnaliseClientes.Juncao juncao) {
        if (juncao == null || juncao.manterId() == null || juncao.removerId() == null) {
            throw new IllegalArgumentException("Escolha os dois clientes.");
        }
        int manter = juncao.manterId();
        int remover = juncao.removerId();
        conferirDois(manter, remover);
        repository.travar(manter, remover);
        Cliente mantido = clienteService.buscarPorId(manter);
        Cliente removido = clienteService.buscarPorId(remover);
        List<Parte> partes = juncao.usarDoOutro() == null ? List.of() : juncao.usarDoOutro();

        AuditoriaService.Foto fotoMantido = auditoria.fotografar(Entidade.CLIENTE, manter);
        AuditoriaService.Foto fotoRemovido = auditoria.fotografar(Entidade.CLIENTE, remover);
        Map<String, Integer> movidos = new LinkedHashMap<>();
        Optional<Long> numeroMantido = cadastroRepository.porEmpresa(Tipo.CLIENTE)
                ? Optional.empty() : cadastroRepository.numeroDe(Tipo.CLIENTE, manter);
        Optional<Long> numeroRemovido = numeroMantido.isEmpty()
                ? Optional.empty() : cadastroRepository.numeroDe(Tipo.CLIENTE, remover);
        if (numeroMantido.isPresent() && numeroRemovido.isPresent()) {
            // O cliente e um so em todas as empresas: cada uma junta o historico que e dela.
            cadastroService.emCadaEmpresa(() -> {
                Optional<Integer> aqui = cadastroRepository.idDe(Tipo.CLIENTE, numeroMantido.get());
                Optional<Integer> outro = cadastroRepository.idDe(Tipo.CLIENTE, numeroRemovido.get());
                if (aqui.isPresent() && outro.isPresent()) {
                    passarTudo(clienteService.buscarPorId(aqui.get()), clienteService.buscarPorId(outro.get()), partes)
                            .forEach((nome, quantidade) -> movidos.merge(nome, quantidade, Integer::sum));
                }
            });
        } else {
            movidos.putAll(passarTudo(mantido, removido, partes));
        }

        List<Alteracao> detalhes = new ArrayList<>();
        detalhes.add(new Alteracao("cliente_juntado", null, removido.getNome() + " (código " + remover + ")"));
        if (removido.getSaldoCredito().signum() > 0) {
            detalhes.add(new Alteracao("credito_somado", null, removido.getSaldoCredito()));
        }
        movidos.forEach((nome, quantidade) -> detalhes.add(new Alteracao(nome, null, quantidade)));
        auditoria.registrarJuncao(Entidade.CLIENTE, manter, detalhes);
        auditoria.registrar(fotoMantido);
        auditoria.registrar(fotoRemovido);
    }

    /** Na empresa em uso: o que e do removido passa para o mantido, e o cadastro dele vai para a Lixeira. */
    private Map<String, Integer> passarTudo(Cliente mantido, Cliente removido, List<Parte> partes) {
        int manter = mantido.getId();
        int remover = removido.getId();
        repository.copiar(manter, remover, partes);
        if (partes.contains(Parte.DOCUMENTO)) {
            repository.trocarDocumentos(manter, remover, mantido.getCpf(), removido.getCpf());
        }
        repository.juntarObservacoes(manter, remover);
        repository.juntarRelacionamento(manter, remover);
        repository.juntarIndicacoes(manter, remover);
        repository.passarCredito(manter, remover);
        Map<String, Integer> movidos = repository.mover(manter, remover);
        clienteRepository.deletar(remover);
        return movidos;
    }

    private static void conferirDois(int um, int outro) {
        if (um == outro) {
            throw new IllegalArgumentException("Escolha dois clientes diferentes.");
        }
    }

    private static List<String> problemas(Resumo cliente) {
        List<String> problemas = new ArrayList<>();
        String documento = DocumentoUtil.limpar(cliente.cpf());
        if (!DocumentoUtil.valido(documento)) {
            problemas.add("CPF ou CNPJ inválido");
        }
        if (vazio(cliente.telefone()) && vazio(cliente.celular())) {
            problemas.add("Sem telefone");
        }
        if (vazio(cliente.email())) {
            problemas.add("Sem e-mail");
        }
        return problemas;
    }

    private static List<Par> parecidos(List<Resumo> clientes, Set<String> diferentes) {
        Map<String, Par> pares = new LinkedHashMap<>();
        agrupar(clientes, c -> DocumentoUtil.limpar(c.cpf()), "Mesmo CPF ou CNPJ", pares, diferentes);
        agrupar(clientes, c -> simplificar(c.nome()), "Mesmo nome", pares, diferentes);
        agrupar(clientes, c -> vazio(c.celular()) ? "" : c.celular(), "Mesmo celular", pares, diferentes);
        agrupar(clientes, c -> vazio(c.telefone()) ? "" : c.telefone(), "Mesmo telefone", pares, diferentes);
        agrupar(clientes, c -> vazio(c.email()) ? "" : c.email().strip().toLowerCase(Locale.ROOT), "Mesmo e-mail",
                pares, diferentes);
        nomesParecidos(clientes, pares, diferentes);
        // Quem tem mais motivos vem primeiro.
        return pares.values().stream().sorted(Comparator.comparingInt((Par par) -> par.motivos().size()).reversed())
                .limit(MAXIMO_DE_PARES).toList();
    }

    private static void agrupar(List<Resumo> clientes, Function<Resumo, String> chave, String motivo,
                                Map<String, Par> pares, Set<String> diferentes) {
        Map<String, List<Resumo>> grupos = new LinkedHashMap<>();
        for (Resumo cliente : clientes) {
            String valor = chave.apply(cliente);
            if (!valor.isEmpty()) {
                grupos.computeIfAbsent(valor, k -> new ArrayList<>()).add(cliente);
            }
        }
        for (List<Resumo> grupo : grupos.values()) {
            if (grupo.size() > MAXIMO_NO_GRUPO) {
                continue;
            }
            for (int i = 0; i < grupo.size(); i++) {
                for (int j = i + 1; j < grupo.size(); j++) {
                    anotar(pares, diferentes, grupo.get(i), grupo.get(j), motivo);
                }
            }
        }
    }

    /**
     * Nomes quase iguais (uma letra, ou duas nos nomes longos) ou com o mesmo primeiro e ultimo nome. So compara
     * quem comeca com a mesma letra, para nao comparar todos com todos.
     */
    private static void nomesParecidos(List<Resumo> clientes, Map<String, Par> pares, Set<String> diferentes) {
        Map<Character, List<Map.Entry<String, Resumo>>> porLetra = new LinkedHashMap<>();
        for (Resumo cliente : clientes) {
            String nome = simplificar(cliente.nome());
            if (!nome.isEmpty()) {
                porLetra.computeIfAbsent(nome.charAt(0), k -> new ArrayList<>()).add(Map.entry(nome, cliente));
            }
        }
        for (List<Map.Entry<String, Resumo>> grupo : porLetra.values()) {
            for (int i = 0; i < grupo.size(); i++) {
                for (int j = i + 1; j < grupo.size(); j++) {
                    String um = grupo.get(i).getKey();
                    String outro = grupo.get(j).getKey();
                    if (!um.equals(outro) && parecido(um, outro)) {
                        anotar(pares, diferentes, grupo.get(i).getValue(), grupo.get(j).getValue(),
                                "Nome muito parecido");
                    }
                }
            }
        }
    }

    private static boolean parecido(String um, String outro) {
        int menor = Math.min(um.length(), outro.length());
        int tolerancia = menor >= 12 ? 2 : menor >= 6 ? 1 : 0;
        if (Math.abs(um.length() - outro.length()) <= tolerancia && distancia(um, outro) <= tolerancia) {
            return true;
        }
        String[] a = um.split(" ");
        String[] b = outro.split(" ");
        return a.length > 1 && b.length > 1 && a.length != b.length && a[0].equals(b[0])
                && a[a.length - 1].equals(b[b.length - 1]);
    }

    /** Quantas letras trocar, tirar ou incluir para um nome virar o outro (Levenshtein). */
    private static int distancia(String um, String outro) {
        int[] anterior = new int[outro.length() + 1];
        int[] atual = new int[outro.length() + 1];
        for (int j = 0; j <= outro.length(); j++) {
            anterior[j] = j;
        }
        for (int i = 1; i <= um.length(); i++) {
            atual[0] = i;
            for (int j = 1; j <= outro.length(); j++) {
                int troca = anterior[j - 1] + (um.charAt(i - 1) == outro.charAt(j - 1) ? 0 : 1);
                atual[j] = Math.min(troca, Math.min(anterior[j], atual[j - 1]) + 1);
            }
            int[] guardar = anterior;
            anterior = atual;
            atual = guardar;
        }
        return anterior[outro.length()];
    }

    private static void anotar(Map<String, Par> pares, Set<String> diferentes, Resumo um, Resumo outro,
                               String motivo) {
        // O que tem mais compras vem primeiro: e o que a tela sugere manter.
        boolean inverter = outro.compras() > um.compras()
                || (outro.compras() == um.compras() && outro.id() < um.id());
        Resumo primeiro = inverter ? outro : um;
        Resumo segundo = inverter ? um : outro;
        String chave = Math.min(um.id(), outro.id()) + ":" + Math.max(um.id(), outro.id());
        if (!diferentes.contains(chave)) {
            pares.computeIfAbsent(chave, k -> new Par(primeiro, segundo, new ArrayList<>())).motivos().add(motivo);
        }
    }

    /** Sem acento, sem maiuscula e com um espaco so entre as palavras. */
    private static String simplificar(String nome) {
        return nome == null ? "" : Normalizer.normalize(nome, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").strip();
    }

    private static boolean vazio(String texto) {
        return texto == null || texto.isBlank();
    }
}
