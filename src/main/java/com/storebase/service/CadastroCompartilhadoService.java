package com.storebase.service;

import com.storebase.model.CadastroCompartilhado.Configuracao;
import com.storebase.model.CadastroCompartilhado.Conflito;
import com.storebase.model.CadastroCompartilhado.Escolha;
import com.storebase.model.CadastroCompartilhado.Parecido;
import com.storebase.model.CadastroCompartilhado.Revisao;
import com.storebase.model.CadastroCompartilhado.Tipo;
import com.storebase.model.CadastroCompartilhado.Unificacao;
import com.storebase.model.CadastroCompartilhado.Versao;
import com.storebase.model.Empresa;
import com.storebase.model.RegistroAuditoria.Alteracao;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.CadastroCompartilhadoRepository;
import com.storebase.repository.EmpresaRepository;
import com.storebase.repository.TransferenciaRepository;
import com.storebase.util.Contexto;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/** Liga e desliga o cadastro unico de produtos e de clientes entre as empresas. */
@Service
public class CadastroCompartilhadoService {

    private static final int TAMANHO_CODIGO = 50;

    /** Os campos comparados, com o nome que aparece na conferencia. */
    private static final Map<String, String> CAMPOS_PRODUTO = campos("nome", "nome", "categoria", "categoria",
            "codigo_barras", "código de barras", "marca", "marca", "unidade_tributavel", "unidade",
            "casas_quantidade", "casas da quantidade", "ncm", "NCM", "cfop", "CFOP", "cst", "CST", "cest", "CEST",
            "origem", "origem", "icms", "ICMS", "ipi", "IPI", "pis", "PIS", "cofins", "COFINS",
            "incide_imposto_seletivo", "Imposto Seletivo", "tamanho", "tamanho", "cor", "cor", "foto", "foto");

    private static final Map<String, String> CAMPOS_CLIENTE = campos("nome", "nome", "email", "e-mail",
            "telefone", "telefone", "celular", "celular", "endereco", "endereço", "cep", "CEP", "logradouro", "rua",
            "numero", "número", "complemento", "complemento", "bairro", "bairro", "cidade", "cidade", "uf", "UF",
            "codigo_ibge", "código IBGE", "indicador_ie", "indicador de IE", "inscricao_estadual",
            "inscrição estadual", "orgao_publico", "órgão público", "atividade", "atividade", "cnae", "CNAE",
            "regime_tributario", "regime tributário", "finalidade_compra", "finalidade da compra",
            "inscricao_municipal", "inscrição municipal", "data_nascimento", "nascimento", "aceita_mensagens",
            "aceita mensagens");

    @Autowired
    private CadastroCompartilhadoRepository repository;

    @Autowired
    private EmpresaRepository empresaRepository;

    @Autowired
    private TransferenciaRepository transferenciaRepository;

    @Autowired
    private AuditoriaService auditoria;

    private record Banco(int id, String nome, String esquema) {
    }

    private record Linha(Banco empresa, Map<String, Object> dados) {
        int id() {
            return ((Number) dados.get("id")).intValue();
        }

        String texto(String campo) {
            Object valor = dados.get(campo);
            return valor == null ? "" : valor.toString();
        }

        boolean ativo() {
            return !Boolean.FALSE.equals(dados.get("ativo"));
        }

        boolean kit() {
            return Boolean.TRUE.equals(dados.get("kit"));
        }
    }

    public Configuracao configuracao() {
        return new Configuracao(repository.porEmpresa(Tipo.PRODUTO), repository.porEmpresa(Tipo.CLIENTE),
                empresaRepository.listar().size());
    }

    @Transactional(readOnly = true)
    public Revisao revisar(Tipo tipo) {
        conferirPorEmpresa(tipo);
        List<Banco> empresas = bancos();
        List<Linha> linhas = linhas(tipo, empresas);
        Map<String, List<Linha>> grupos = grupos(linhas);
        List<Conflito> conflitos = new ArrayList<>();
        grupos.forEach((chave, versoes) -> {
            List<String> diferencas = diferencas(tipo, versoes);
            if (!diferencas.isEmpty()) {
                conflitos.add(new Conflito(chave, diferencas, versoes.stream().map(linha -> versao(tipo, linha))
                        .toList()));
            }
        });
        int novos = grupos.values().stream().mapToInt(versoes -> empresas.size() - versoes.size()).sum();
        return new Revisao(grupos.size(), novos, conflitos, parecidos(grupos), impedimentos(linhas));
    }

    /** Junta os cadastros: cada codigo (ou documento) vira um so, com os dados da empresa escolhida. */
    @Transactional
    public void unificar(Tipo tipo, Unificacao unificacao) {
        repository.travar();
        conferirPorEmpresa(tipo);
        repository.suspenderReplicacao();
        List<Banco> empresas = bancos();
        empresas.forEach(empresa -> repository.soltar(tipo, empresa.esquema()));
        List<Linha> linhas = linhas(tipo, empresas);
        List<String> impedimentos = impedimentos(linhas);
        if (!impedimentos.isEmpty()) {
            throw new IllegalArgumentException(impedimentos.get(0));
        }
        Map<String, Escolha> escolhas = new HashMap<>();
        if (unificacao != null && unificacao.escolhas() != null) {
            unificacao.escolhas().stream().filter(escolha -> escolha != null && escolha.chave() != null)
                    .forEach(escolha -> escolhas.put(escolha.chave(), escolha));
        }
        Set<String> usados = linhas.stream().map(linha -> linha.texto("chave")).collect(Collectors.toSet());

        record Grupo(long numero, Linha origem, List<Linha> versoes) {
        }
        List<Grupo> juntos = new ArrayList<>();
        for (Map.Entry<String, List<Linha>> grupo : grupos(linhas).entrySet()) {
            List<Linha> versoes = grupo.getValue();
            Escolha escolha = escolhas.get(grupo.getKey());
            if (!diferencas(tipo, versoes).isEmpty() && (escolha == null || escolha.empresaId() == null)) {
                throw new IllegalArgumentException("Escolha de qual empresa valem os dados de " + grupo.getKey()
                        + ". Se ele apareceu agora, faça a conferência de novo.");
            }
            Linha origem = origem(versoes, escolha);
            if (tipo == Tipo.PRODUTO && escolha != null && escolha.separar()) {
                for (Linha outra : versoes) {
                    if (outra != origem) {
                        String codigo = codigoLivre(grupo.getKey(), usados);
                        repository.trocarCodigo(outra.empresa().esquema(), outra.id(), codigo);
                        juntos.add(new Grupo(numerar(tipo, List.of(outra)), outra, List.of(outra)));
                    }
                }
                versoes = List.of(origem);
            }
            juntos.add(new Grupo(numerar(tipo, versoes), origem, versoes));
        }

        String tabela = tipo == Tipo.PRODUTO ? "produto" : "cliente";
        // Duas voltas: na primeira nascem todos, na segunda a variacao acha o modelo dela.
        for (int volta = 0; volta < 2; volta++) {
            for (Grupo grupo : juntos) {
                for (Banco empresa : empresas) {
                    if (empresa.id() != grupo.origem().empresa().id()) {
                        repository.copiar(tabela, grupo.origem().empresa().esquema(), empresa.esquema(),
                                grupo.numero());
                    }
                }
            }
        }
        if (tipo == Tipo.PRODUTO) {
            for (Grupo grupo : juntos) {
                // Sem foto na empresa escolhida, vale a de quem tem: juntar nunca apaga a unica foto.
                Linha comFoto = grupo.origem().dados().get("foto") != null ? grupo.origem()
                        : grupo.versoes().stream().filter(linha -> linha.dados().get("foto") != null).findFirst()
                        .orElse(null);
                if (comFoto != null) {
                    empresas.stream().filter(empresa -> empresa.id() != comFoto.empresa().id()).forEach(empresa ->
                            repository.copiarFoto(comFoto.empresa().esquema(), empresa.esquema(), grupo.numero()));
                }
            }
        } else {
            unificarEnderecos(empresas);
        }
        repository.definirPorEmpresa(tipo, false);
        repository.retomarReplicacao();
        registrar(tipo, false);
    }

    /** Volta a ser por empresa. Nada e apagado: cada uma fica com a copia que tem. */
    @Transactional
    public void separar(Tipo tipo) {
        repository.travar();
        if (repository.porEmpresa(tipo)) {
            return;
        }
        repository.definirPorEmpresa(tipo, true);
        bancos().forEach(empresa -> repository.soltar(tipo, empresa.esquema()));
        registrar(tipo, true);
    }

    /** A empresa que acabou de nascer recebe os cadastros que sao de todas. */
    @Transactional
    public void preencher(String esquema) {
        repository.travar();
        String base = repository.esquemaBase();
        repository.suspenderReplicacao();
        for (Tipo tipo : Tipo.values()) {
            if (repository.porEmpresa(tipo)) {
                continue;
            }
            List<String> tabelas = tipo == Tipo.PRODUTO ? List.of("produto") : List.of("cliente", "cliente_endereco");
            for (String tabela : tabelas) {
                List<Long> numeros = repository.numeros(tabela, base);
                for (int volta = 0; volta < (tipo == Tipo.PRODUTO ? 2 : 1); volta++) {
                    numeros.forEach(numero -> repository.copiar(tabela, base, esquema, numero));
                }
                if (tipo == Tipo.PRODUTO) {
                    numeros.forEach(numero -> repository.copiarFoto(base, esquema, numero));
                }
            }
        }
        repository.retomarReplicacao();
    }

    /**
     * Faz a mesma acao em cada empresa, dentro da transacao atual e sem copiar de uma para a outra: cada uma faz a sua
     * parte, como na juncao de dois clientes, em que o historico de cada empresa e dela.
     */
    public void emCadaEmpresa(Runnable acao) {
        repository.suspenderReplicacao();
        for (Banco empresa : bancos()) {
            na(empresa, () -> {
                acao.run();
                return null;
            });
        }
        repository.retomarReplicacao();
    }

    private <T> T na(Banco empresa, Supplier<T> acao) {
        Contexto.Local antes = Contexto.atual();
        String esquema = empresa.id() == Contexto.EMPRESA_PRINCIPAL ? null : empresa.esquema();
        Contexto.usar(new Contexto.Local(empresa.id(), esquema));
        transferenciaRepository.usarEsquema(esquema);
        try {
            T resultado = acao.get();
            transferenciaRepository.usarEsquema(antes.esquema());
            return resultado;
        } finally {
            Contexto.usar(antes);
        }
    }

    private void unificarEnderecos(List<Banco> empresas) {
        Map<String, List<Linha>> grupos = new LinkedHashMap<>();
        for (Banco empresa : empresas) {
            Map<String, Integer> repetidos = new HashMap<>();
            for (Map<String, Object> dados : repository.enderecos(empresa.esquema())) {
                Linha linha = new Linha(empresa, dados);
                String chave = String.join("|", linha.texto("dono"), linha.texto("nome").toLowerCase(),
                        linha.texto("logradouro").toLowerCase(), linha.texto("numero"), linha.texto("cep"));
                // Dois enderecos iguais na mesma empresa continuam dois.
                chave += "|" + repetidos.merge(chave, 1, Integer::sum);
                grupos.computeIfAbsent(chave, k -> new ArrayList<>()).add(linha);
            }
        }
        grupos.values().forEach(versoes -> {
            long numero = repository.novoNumero();
            versoes.forEach(linha -> repository.numerarEndereco(linha.empresa().esquema(), linha.id(), numero));
            Linha origem = origem(versoes, null);
            empresas.stream().filter(empresa -> empresa.id() != origem.empresa().id()).forEach(empresa -> repository
                    .copiar("cliente_endereco", origem.empresa().esquema(), empresa.esquema(), numero));
        });
    }

    private long numerar(Tipo tipo, List<Linha> versoes) {
        long numero = repository.novoNumero();
        versoes.forEach(linha -> repository.numerar(tipo, linha.empresa().esquema(), linha.id(), numero));
        return numero;
    }

    private static Linha origem(List<Linha> versoes, Escolha escolha) {
        if (escolha != null && escolha.empresaId() != null) {
            return versoes.stream().filter(linha -> linha.empresa().id() == escolha.empresaId()).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException(
                            "A empresa escolhida não tem o cadastro " + escolha.chave() + "."));
        }
        return versoes.stream().filter(Linha::ativo).findFirst().orElse(versoes.get(0));
    }

    private static String codigoLivre(String codigo, Set<String> usados) {
        for (int numero = 2; ; numero++) {
            String fim = "-" + numero;
            String novo = codigo.substring(0, Math.min(codigo.length(), TAMANHO_CODIGO - fim.length())) + fim;
            if (usados.add(novo)) {
                return novo;
            }
        }
    }

    private List<Banco> bancos() {
        String base = repository.esquemaBase();
        return empresaRepository.listar().stream().map(empresa -> new Banco(empresa.id(), empresa.nome(),
                empresa.esquema() == null ? base : empresa.esquema())).toList();
    }

    private List<Linha> linhas(Tipo tipo, List<Banco> empresas) {
        List<Linha> linhas = new ArrayList<>();
        for (Banco empresa : empresas) {
            List<Map<String, Object>> dados = tipo == Tipo.PRODUTO
                    ? repository.produtos(empresa.esquema())
                    : repository.clientes(empresa.esquema());
            dados.forEach(registro -> linhas.add(new Linha(empresa, registro)));
        }
        return linhas;
    }

    /** Por codigo ou documento. Os kits ficam de fora: cada empresa tem os seus. */
    private static Map<String, List<Linha>> grupos(List<Linha> linhas) {
        return linhas.stream().filter(linha -> !linha.kit()).collect(Collectors.groupingBy(
                linha -> linha.texto("chave"), LinkedHashMap::new, Collectors.toList()));
    }

    private static List<String> impedimentos(List<Linha> linhas) {
        Map<String, List<Linha>> grupos = grupos(linhas);
        return linhas.stream().filter(Linha::kit)
                .filter(kit -> grupos.getOrDefault(kit.texto("chave"), List.of()).stream()
                        .anyMatch(produto -> produto.empresa().id() != kit.empresa().id()))
                .map(kit -> "O código " + kit.texto("chave") + " é um kit em " + kit.empresa().nome()
                        + " e um produto em outra empresa. Mude um dos dois códigos antes de juntar.")
                .distinct().toList();
    }

    private static List<String> diferencas(Tipo tipo, List<Linha> versoes) {
        Map<String, String> campos = tipo == Tipo.PRODUTO ? CAMPOS_PRODUTO : CAMPOS_CLIENTE;
        List<String> diferentes = new ArrayList<>();
        campos.forEach((coluna, nome) -> {
            if (versoes.stream().map(linha -> comparavel(coluna, linha.dados().get(coluna))).distinct().count() > 1) {
                diferentes.add(nome);
            }
        });
        return diferentes;
    }

    private static Object comparavel(String coluna, Object valor) {
        if (valor instanceof BigDecimal numero) {
            return numero.stripTrailingZeros();
        }
        if (valor instanceof String texto) {
            // A categoria e a mesma com outra caixa: cada empresa escreve a sua.
            return "categoria".equals(coluna) ? texto.toLowerCase() : texto.isEmpty() ? null : texto;
        }
        return Objects.requireNonNullElse(valor, "");
    }

    private static Versao versao(Tipo tipo, Linha linha) {
        List<String> partes = new ArrayList<>();
        if (tipo == Tipo.PRODUTO) {
            acrescentar(partes, "categoria", linha.texto("categoria"));
            acrescentar(partes, "NCM", linha.texto("ncm"));
            acrescentar(partes, "barras", linha.texto("codigo_barras"));
        } else {
            acrescentar(partes, "e-mail", linha.texto("email"));
            acrescentar(partes, "telefone", linha.texto("celular").isEmpty() ? linha.texto("telefone")
                    : linha.texto("celular"));
            acrescentar(partes, "cidade", linha.texto("cidade"));
        }
        if (!linha.ativo()) {
            partes.add("inativo");
        }
        return new Versao(linha.empresa().id(), linha.empresa().nome(), linha.texto("nome"), String.join(" · ", partes));
    }

    private static void acrescentar(List<String> partes, String nome, String valor) {
        if (!valor.isBlank()) {
            partes.add(nome + ": " + valor);
        }
    }

    private static List<Parecido> parecidos(Map<String, List<Linha>> grupos) {
        Map<String, Set<String>> chaves = new LinkedHashMap<>();
        Map<String, String> nomes = new HashMap<>();
        Map<String, Set<Integer>> empresas = new HashMap<>();
        grupos.forEach((chave, versoes) -> versoes.forEach(linha -> {
            String nome = linha.texto("nome").trim().toLowerCase() + "|" + linha.texto("tamanho").toLowerCase()
                    + "|" + linha.texto("cor").toLowerCase();
            chaves.computeIfAbsent(nome, k -> new java.util.LinkedHashSet<>()).add(chave);
            empresas.computeIfAbsent(nome, k -> new HashSet<>()).add(linha.empresa().id());
            nomes.putIfAbsent(nome, linha.texto("nome"));
        }));
        return chaves.entrySet().stream()
                .filter(entrada -> entrada.getValue().size() > 1 && empresas.get(entrada.getKey()).size() > 1)
                .map(entrada -> new Parecido(nomes.get(entrada.getKey()), List.copyOf(entrada.getValue())))
                .toList();
    }

    private void conferirPorEmpresa(Tipo tipo) {
        if (!repository.porEmpresa(tipo)) {
            throw new IllegalArgumentException("O cadastro de " + nome(tipo) + " já é único.");
        }
    }

    private void registrar(Tipo tipo, boolean porEmpresa) {
        auditoria.registrarJuncao(Entidade.EMPRESA, Contexto.EMPRESA_PRINCIPAL, List.of(new Alteracao(
                (tipo == Tipo.PRODUTO ? "produto" : "cliente") + "_por_empresa", !porEmpresa, porEmpresa)));
    }

    private static String nome(Tipo tipo) {
        return tipo == Tipo.PRODUTO ? "produtos" : "clientes";
    }

    private static Map<String, String> campos(String... pares) {
        Map<String, String> campos = new LinkedHashMap<>();
        for (int i = 0; i < pares.length; i += 2) {
            campos.put(pares[i], pares[i + 1]);
        }
        return campos;
    }
}
