package com.storebase.service;

import com.storebase.model.Apuracao;
import com.storebase.model.ConfiguracaoNfce;
import com.storebase.model.Emitente;
import com.storebase.model.Sped;
import com.storebase.nfce.XmlUtil;
import com.storebase.repository.NfceRepository;
import com.storebase.repository.SpedRepository;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.w3c.dom.Element;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Gera um arquivo no formato da EFD ICMS/IPI a partir dos XML das notas do mes. E um exercicio de estudo e
 * conferencia: nao passou pelo validador da Receita e nao pode ser entregue.
 */
@Service
public class SpedService {

    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("ddMMyyyy");

    @Autowired
    private SpedRepository repository;

    @Autowired
    private EmitenteService emitenteService;

    @Autowired
    private NfceRepository nfceRepository;

    @Autowired
    private ApuracaoService apuracaoService;

    public Sped.Arquivo gerar(LocalDate mes) {
        LocalDate inicio = ApuracaoService.competencia(mes);
        LocalDate fim = inicio.withDayOfMonth(inicio.lengthOfMonth());
        Emitente emitente = emitenteService.buscar().orElseThrow(() -> new IllegalArgumentException(
                "Cadastre os dados fiscais da empresa em Configurações antes de gerar o arquivo."));
        ConfiguracaoNfce loja = nfceRepository.buscarConfiguracao();
        Montagem m = new Montagem(emitente);
        lerDocumentos(m, inicio, fim);
        escrever(m, inicio, fim, loja);
        conferir(m, inicio, fim, loja);
        String nome = "SIMULACAO_EFD_ICMS_IPI_" + DocumentoSped.digitos(emitente.cnpj()) + "_"
                + inicio.format(DateTimeFormatter.ofPattern("yyyy-MM")) + ".txt";
        return new Sped.Arquivo(inicio, nome, m.texto.toString(), m.linhas, m.conferencias);
    }

    /** O que se junta antes de escrever: os cadastros do bloco 0 saem das notas do bloco C. */
    private static final class Montagem {
        private final Emitente emitente;
        private final Map<String, String[]> participantes = new TreeMap<>();
        private final Map<String, String> unidades = new TreeMap<>();
        private final Map<String, String[]> produtos = new TreeMap<>();
        private final List<Object[]> blocoC = new ArrayList<>();
        private final List<Sped.Linha> linhas = new ArrayList<>();
        private final StringBuilder texto = new StringBuilder();
        private final List<Sped.Conferencia> conferencias = new ArrayList<>();
        private final Map<String, Integer> porRegistro = new LinkedHashMap<>();
        private BigDecimal debitos = Dinheiro.ZERO;
        private BigDecimal creditos = Dinheiro.ZERO;

        private Montagem(Emitente emitente) {
            this.emitente = emitente;
        }

        private void linha(String registro, String... valores) {
            linhas.add(SpedRegistros.traduzir(linhas.size() + 1, registro, valores));
            texto.append('|').append(registro);
            for (String valor : valores) {
                texto.append('|').append(valor);
            }
            texto.append("|\r\n");
            porRegistro.merge(registro, 1, Integer::sum);
        }

        private void aviso(String mensagem) {
            Sped.Conferencia c = new Sped.Conferencia(false, mensagem);
            if (!conferencias.contains(c)) {
                conferencias.add(c);
            }
        }

        private void grave(String mensagem) {
            Sped.Conferencia c = new Sped.Conferencia(true, mensagem);
            if (!conferencias.contains(c)) {
                conferencias.add(c);
            }
        }
    }

    /** CST, CFOP e aliquota do C190, com os totais dos itens. */
    private static final class Total {
        private BigDecimal operacao = Dinheiro.ZERO;
        private BigDecimal base = Dinheiro.ZERO;
        private BigDecimal icms = Dinheiro.ZERO;
        private BigDecimal baseSt = Dinheiro.ZERO;
        private BigDecimal st = Dinheiro.ZERO;
        private BigDecimal ipi = Dinheiro.ZERO;
    }

    private void lerDocumentos(Montagem m, LocalDate inicio, LocalDate fim) {
        Map<String, SpedRepository.Produto> proprios = repository.produtos();
        for (SpedRepository.Documento documento : repository.documentos(inicio, fim)) {
            try {
                Element raiz = XmlUtil.ler(documento.xml()).getDocumentElement();
                nota(m, documento, raiz, documento.entradaId() == null ? proprios
                        : repository.produtosDaEntrada(documento.entradaId()));
            } catch (IllegalStateException | NumberFormatException e) {
                m.grave("O XML da nota " + documento.chave() + " não pôde ser lido; ela ficou de fora.");
            }
        }
    }

    private static void nota(Montagem m, SpedRepository.Documento documento, Element raiz,
                             Map<String, SpedRepository.Produto> catalogo) {
        boolean terceiro = documento.entradaId() != null;
        String modelo = XmlUtil.texto(raiz, "mod");
        String serie = preencher(XmlUtil.texto(raiz, "serie"), 3);
        String numero = XmlUtil.texto(raiz, "nNF");
        String chave = documento.chave() == null ? "" : documento.chave();
        // Na nota do fornecedor a saida dele e a entrada da empresa.
        boolean saida = !terceiro && !"0".equals(XmlUtil.texto(raiz, "tpNF"));
        if (documento.cancelada()) {
            m.blocoC.add(new Object[] {"C100", new String[] {saida ? "1" : "0", "0", "", modelo, "02", serie, numero,
                    chave, "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", ""}});
            return;
        }
        boolean consumidor = "65".equals(modelo);
        String participante = consumidor ? "" : participante(m, raiz, terceiro ? "emit" : "dest", numero);
        LocalDate emissao = data(XmlUtil.texto(raiz, "dhEmi"), documento.data());
        Element total = primeiro(raiz, "ICMSTot");
        String pagamento = XmlUtil.todos(raiz, "dup").isEmpty() ? "0" : "1";
        m.blocoC.add(new Object[] {"C100", new String[] {saida ? "1" : "0", terceiro ? "1" : "0", participante, modelo,
                "00", serie, numero, chave, emissao.format(DIA), documento.data().format(DIA),
                valor(total, "vNF"), pagamento, valor(total, "vDesc"), "0", valor(total, "vProd"),
                frete(XmlUtil.texto(raiz, "modFrete")), valor(total, "vFrete"), valor(total, "vSeg"),
                valor(total, "vOutro"), valor(total, "vBC"), valor(total, "vICMS"),
                consumidor ? "" : valor(total, "vBCST"), consumidor ? "" : valor(total, "vST"),
                consumidor ? "" : valor(total, "vIPI"), "", "", "", ""}});

        Map<List<String>, Total> totais = new LinkedHashMap<>();
        int item = 0;
        for (Element det : XmlUtil.todos(raiz, "det")) {
            item++;
            item(m, det, item, terceiro, catalogo, totais);
        }
        for (Map.Entry<List<String>, Total> grupo : totais.entrySet()) {
            Total t = grupo.getValue();
            m.blocoC.add(new Object[] {"C190", new String[] {grupo.getKey().get(0), grupo.getKey().get(1),
                    grupo.getKey().get(2), numero(t.operacao), numero(t.base), numero(t.icms), numero(t.baseSt),
                    numero(t.st), "0", numero(t.ipi), ""}});
            if (saida) {
                m.debitos = m.debitos.add(t.icms);
            } else {
                m.creditos = m.creditos.add(t.icms);
            }
        }
    }

    private static void item(Montagem m, Element det, int numero, boolean terceiro,
                             Map<String, SpedRepository.Produto> catalogo, Map<List<String>, Total> totais) {
        Element prod = primeiro(det, "prod");
        Element icms = primeiro(det, "ICMS");
        String codigoNota = XmlUtil.texto(prod, "cProd");
        SpedRepository.Produto produto = catalogo.get(codigoNota);
        String codigo = produto != null ? produto.codigo() : terceiro ? "F-" + codigoNota : codigoNota;
        if (terceiro && produto == null) {
            m.aviso("Item " + codigoNota + " de nota de fornecedor sem produto ligado: entrou com o código dele.");
        }
        String descricao = produto != null ? produto.nome() : XmlUtil.texto(prod, "xProd");
        String unidade = limpar(XmlUtil.texto(prod, "uCom"), 6).toUpperCase();
        String ncm = DocumentoSped.digitos(produto != null && produto.ncm() != null ? produto.ncm()
                : XmlUtil.texto(prod, "NCM"));
        if (ncm.length() != 8 || ncm.equals("00000000")) {
            m.grave("Produto " + limpar(descricao, 60) + " sem NCM válido no cadastro.");
            ncm = "";
        }
        String barras = XmlUtil.texto(prod, "cEAN");
        String cest = DocumentoSped.digitos(XmlUtil.texto(prod, "CEST"));
        m.unidades.putIfAbsent(unidade, unidade);
        m.produtos.putIfAbsent(codigo, new String[] {limpar(codigo, 60), limpar(descricao, 255),
                barras != null && barras.matches("\\d{8,14}") ? barras : "", "", unidade, "00", ncm, "",
                ncm.isEmpty() ? "" : ncm.substring(0, 2), "", "", cest});

        // CST com a origem na frente; no Simples, o CSOSN da propria nota.
        String cst = XmlUtil.texto(icms, "CST");
        String origem = XmlUtil.texto(icms, "orig");
        String csosn = XmlUtil.texto(icms, "CSOSN");
        String situacao = csosn != null ? csosn : (origem == null ? "0" : origem) + (cst == null ? "90" : cst);
        String cfop = DocumentoSped.digitos(XmlUtil.texto(prod, "CFOP"));
        if (terceiro && cfop.length() == 4) {
            // O CFOP de saida do fornecedor vira o de entrada: 5 em 1, 6 em 2, 7 em 3.
            cfop = (cfop.charAt(0) >= '5' ? String.valueOf((char) (cfop.charAt(0) - 4)) : cfop.substring(0, 1))
                    + cfop.substring(1);
        }
        BigDecimal aliquota = lido(icms, "pICMS");
        BigDecimal valorItem = lido(prod, "vProd");
        BigDecimal desconto = lido(prod, "vDesc");
        Element ipiGrupo = primeiro(det, "IPI");
        BigDecimal ipi = ipiGrupo == null ? Dinheiro.ZERO : lido(ipiGrupo, "vIPI");
        BigDecimal st = lido(icms, "vICMSST");
        BigDecimal operacao = valorItem.subtract(desconto).add(lido(prod, "vFrete")).add(lido(prod, "vSeg"))
                .add(lido(prod, "vOutro")).add(st).add(ipi);

        Total total = totais.computeIfAbsent(List.of(situacao, cfop, numero(aliquota)), chave -> new Total());
        total.operacao = total.operacao.add(operacao);
        total.base = total.base.add(lido(icms, "vBC"));
        total.icms = total.icms.add(lido(icms, "vICMS")).add(lido(icms, "vFCP"));
        total.baseSt = total.baseSt.add(lido(icms, "vBCST"));
        total.st = total.st.add(st).add(lido(icms, "vFCPST"));
        total.ipi = total.ipi.add(ipi);

        // Nas notas emitidas pela propria empresa o guia dispensa os itens (C170).
        if (terceiro) {
            String[] campos = new String[37];
            Arrays.fill(campos, "");
            campos[0] = String.valueOf(numero);
            campos[1] = limpar(codigo, 60);
            campos[3] = quantidade(lido(prod, "qCom"));
            campos[4] = unidade;
            campos[5] = numero(valorItem);
            campos[6] = numero(desconto);
            campos[7] = "0";
            campos[8] = situacao;
            campos[9] = cfop;
            campos[11] = numero(lido(icms, "vBC"));
            campos[12] = numero(aliquota);
            campos[13] = numero(lido(icms, "vICMS"));
            campos[14] = numero(lido(icms, "vBCST"));
            campos[15] = numero(lido(icms, "pICMSST"));
            campos[16] = numero(st);
            campos[22] = numero(ipi);
            m.blocoC.add(new Object[] {"C170", campos});
        }
    }

    private static String participante(Montagem m, Element raiz, String grupo, String nota) {
        Element pessoa = primeiro(raiz, grupo);
        String cnpj = pessoa == null ? "" : DocumentoSped.digitos(XmlUtil.texto(pessoa, "CNPJ"));
        String cpf = pessoa == null ? "" : DocumentoSped.digitos(XmlUtil.texto(pessoa, "CPF"));
        String codigo = cnpj.isEmpty() ? cpf : cnpj;
        if (codigo.isEmpty()) {
            m.grave("A NF-e " + nota + " não tem CNPJ nem CPF do participante.");
            return "";
        }
        Element endereco = primeiro(pessoa, grupo.equals("emit") ? "enderEmit" : "enderDest");
        String pais = endereco == null ? null : XmlUtil.texto(endereco, "cPais");
        m.participantes.putIfAbsent(codigo, new String[] {codigo, limpar(XmlUtil.texto(pessoa, "xNome"), 100),
                pais == null ? "1058" : pais, cnpj, cpf, DocumentoSped.digitos(XmlUtil.texto(pessoa, "IE")),
                texto(endereco, "cMun"), "", texto(endereco, "xLgr"), texto(endereco, "nro"),
                texto(endereco, "xCpl"), texto(endereco, "xBairro")});
        return codigo;
    }

    private void escrever(Montagem m, LocalDate inicio, LocalDate fim, ConfiguracaoNfce loja) {
        Emitente e = m.emitente;
        boolean temLoja = loja != null;
        // Leiaute 020 em 2026 e 021 em 2027, conforme a Nota Tecnica; o validador e quem confirma.
        m.linha("0000", inicio.getYear() >= 2027 ? "021" : "020", "0", inicio.format(DIA), fim.format(DIA),
                limpar(e.razaoSocial(), 100), DocumentoSped.digitos(e.cnpj()), "", e.uf(),
                temLoja ? DocumentoSped.digitos(loja.inscricaoEstadual()) : "", e.codigoIbge(), "", "", "C", "1");
        m.linha("0001", "0");
        m.linha("0005", limpar(e.razaoSocial(), 60), temLoja ? DocumentoSped.digitos(loja.cep()) : "",
                temLoja ? limpar(loja.logradouro(), 60) : "", temLoja ? limpar(loja.numero(), 10) : "", "",
                temLoja ? limpar(loja.bairro(), 60) : "", "", "", "");
        m.participantes.values().forEach(p -> m.linha("0150", p));
        m.unidades.keySet().forEach(u -> m.linha("0190", u, "Unidade " + u));
        m.produtos.values().forEach(p -> m.linha("0200", p));
        encerrar(m, "0990", "0");

        abrirVazio(m, "B001", "B990");

        m.linha("C001", m.blocoC.isEmpty() ? "1" : "0");
        m.blocoC.forEach(l -> m.linha((String) l[0], (String[]) l[1]));
        encerrar(m, "C990", "C");

        abrirVazio(m, "D001", "D990");

        m.linha("E001", "0");
        m.linha("E100", inicio.format(DIA), fim.format(DIA));
        BigDecimal anterior = apuracaoService.apurar(inicio).linhas().stream()
                .filter(l -> l.imposto() == Apuracao.Imposto.ICMS).map(Apuracao.Linha::saldoAnterior)
                .findFirst().orElse(Dinheiro.ZERO);
        BigDecimal saldo = m.debitos.subtract(m.creditos).subtract(anterior);
        BigDecimal devido = saldo.max(Dinheiro.ZERO);
        m.linha("E110", numero(m.debitos), "0", "0", "0", numero(m.creditos), "0", "0", "0", numero(anterior),
                numero(devido), "0", numero(devido), numero(saldo.negate().max(Dinheiro.ZERO)), "0");
        if (devido.signum() > 0) {
            m.grave("Há ICMS a recolher e falta o registro E116 (guia de recolhimento): o código de receita muda "
                    + "em cada estado e o sistema não o tem.");
        }
        encerrar(m, "E990", "E");

        abrirVazio(m, "G001", "G990");
        abrirVazio(m, "H001", "H990");
        abrirVazio(m, "K001", "K990");

        m.linha("1001", "0");
        m.linha("1010", "N", "N", "N", "N", "N", "N", "N", "N", "N", "N", "N", "N", "N");
        encerrar(m, "1990", "1");

        m.linha("9001", "0");
        // O bloco 9 conta a si mesmo: 9900, 9990 e 9999 entram na lista antes de serem escritos.
        Map<String, Integer> contagem = new LinkedHashMap<>(m.porRegistro);
        contagem.put("9900", contagem.size() + 3);
        contagem.put("9990", 1);
        contagem.put("9999", 1);
        contagem.forEach((registro, quantidade) -> m.linha("9900", registro, String.valueOf(quantidade)));
        int linhasDoBloco9 = contagem.size() + 3;
        m.linha("9990", String.valueOf(linhasDoBloco9));
        m.linha("9999", String.valueOf(m.linhas.size() + 1));
    }

    private static void abrirVazio(Montagem m, String abertura, String fim) {
        m.linha(abertura, "1");
        m.linha(fim, "2");
    }

    /** O total de linhas do bloco, contando a propria linha de encerramento. */
    private static void encerrar(Montagem m, String registro, String bloco) {
        long linhas = m.linhas.stream().filter(l -> l.registro().startsWith(bloco)).count();
        m.linha(registro, String.valueOf(linhas + 1));
    }

    private void conferir(Montagem m, LocalDate inicio, LocalDate fim, ConfiguracaoNfce loja) {
        String inscricao = loja == null ? "" : DocumentoSped.digitos(loja.inscricaoEstadual());
        if (inscricao.isEmpty() || inscricao.matches("(\\d)\\1+")) {
            m.grave("A inscrição estadual da empresa está vazia ou é a de exemplo (Configurações, NFC-e).");
        }
        if (DocumentoSped.digitos(m.emitente.cnpj()).length() != 14) {
            m.grave("O CNPJ da empresa não tem 14 dígitos.");
        }
        int semNota = repository.vendasSemNota(inicio, fim);
        if (semNota > 0) {
            m.aviso(semNota + " pedido(s) de venda do mês sem nota emitida: não entram no arquivo.");
        }
        int semXml = repository.entradasSemXml(inicio, fim);
        if (semXml > 0) {
            m.aviso(semXml + " entrada(s) lançada(s) sem XML: não entram no arquivo nem nos créditos dele.");
        }
        apuracaoService.apurar(inicio).linhas().stream().filter(l -> l.imposto() == Apuracao.Imposto.ICMS)
                .findFirst().ifPresent(l -> {
                    if (!l.noSimples() && (l.debitos().compareTo(m.debitos) != 0
                            || l.creditos().compareTo(m.creditos) != 0)) {
                        m.aviso("A apuração do mês tem débitos de " + Dinheiro.formatar(l.debitos()) + " e créditos de "
                                + Dinheiro.formatar(l.creditos()) + "; o arquivo, que sai só das notas, tem "
                                + Dinheiro.formatar(m.debitos) + " e " + Dinheiro.formatar(m.creditos)
                                + ". Ajustes feitos à mão não entram (registro E111).");
                    }
                    if (l.noSimples()) {
                        m.aviso("Empresa no Simples Nacional ou MEI: a obrigação de entregar a EFD depende do estado.");
                    }
                });
        m.aviso("Não são gerados: contabilista (0100), inutilizações, IPI (E500), inventário (bloco H) e produção "
                + "(bloco K). O perfil e o tipo de atividade do registro 0000 são fixos.");
        m.aviso("Arquivo de estudo: não passou pelo programa validador (PVA) e não pode ser enviado ao Fisco.");
    }

    private static Element primeiro(Element raiz, String nome) {
        if (raiz == null) {
            return null;
        }
        List<Element> todos = XmlUtil.todos(raiz, nome);
        return todos.isEmpty() ? null : todos.get(0);
    }

    private static String texto(Element raiz, String nome) {
        return raiz == null ? "" : limpar(XmlUtil.texto(raiz, nome), 60);
    }

    private static BigDecimal lido(Element raiz, String nome) {
        String texto = raiz == null ? null : XmlUtil.texto(raiz, nome);
        return texto == null ? Dinheiro.ZERO : new BigDecimal(texto);
    }

    private static String valor(Element raiz, String nome) {
        return numero(lido(raiz, nome));
    }

    /** Virgula decimal, sem separador de milhar; zero e "0". */
    private static String numero(BigDecimal valor) {
        return valor.signum() == 0 ? "0"
                : valor.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }

    private static String quantidade(BigDecimal valor) {
        return valor.setScale(5, RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }

    /** Sem a barra vertical, que separa os campos, nem quebras de linha. */
    private static String limpar(String texto, int maximo) {
        if (texto == null) {
            return "";
        }
        String limpo = texto.replaceAll("[|\\r\\n]+", " ").strip();
        return limpo.length() > maximo ? limpo.substring(0, maximo) : limpo;
    }

    private static String preencher(String texto, int tamanho) {
        String digitos = DocumentoSped.digitos(texto);
        return "0".repeat(Math.max(0, tamanho - digitos.length())) + digitos;
    }

    private static String frete(String modalidade) {
        return modalidade == null ? "9" : modalidade;
    }

    private static LocalDate data(String emissao, LocalDate padrao) {
        return emissao != null && emissao.length() >= 10 ? LocalDate.parse(emissao.substring(0, 10)) : padrao;
    }

    private static final class DocumentoSped {
        private static String digitos(String texto) {
            return texto == null ? "" : texto.replaceAll("\\D", "");
        }
    }
}
