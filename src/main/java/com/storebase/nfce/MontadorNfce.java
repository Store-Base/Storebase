package com.storebase.nfce;

import com.storebase.model.Emitente;
import com.storebase.model.ItemVenda;
import com.storebase.model.Produto;
import com.storebase.model.ResultadoImposto;
import com.storebase.model.SimulacaoTributos;
import com.storebase.util.DocumentoUtil;
import com.storebase.util.TextoUtil;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import static com.storebase.nfce.XmlUtil.NFE;
import static com.storebase.nfce.XmlUtil.no;

/** Monta a NFC-e (modelo 65, leiaute 4.00) de homologacao, ainda sem assinatura. */
public final class MontadorNfce {

    /** Textos que a SEFAZ exige em homologacao, no primeiro item e no destinatario. */
    public static final String ITEM_HOMOLOGACAO = "NOTA FISCAL EMITIDA EM AMBIENTE DE HOMOLOGACAO - SEM VALOR FISCAL";
    public static final String DESTINATARIO_HOMOLOGACAO = "NF-E EMITIDA EM AMBIENTE DE HOMOLOGACAO - SEM VALOR FISCAL";

    /** Endereco inexistente de proposito (.invalid): a nota nao esta em nenhuma SEFAZ para ser consultada. */
    public static final String URL_QRCODE = "https://nfce.simulacao.invalid/qrcode";
    public static final String URL_CONSULTA = "https://nfce.simulacao.invalid/consulta";

    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssxxx");

    /** @param avisos o que foi preenchido no lugar de um dado que faltava */
    public record Montada(Document documento, String chave, List<String> avisos) {
    }

    private MontadorNfce() {
    }

    /** As 43 posicoes da chave e o digito verificador (modulo 11, pesos de 2 a 9 da direita para a esquerda). */
    static String chave(Emitente emitente, int serie, int numero, int codigo, DadosNfce dados) {
        String base = emitente.codigoIbge().substring(0, 2)
                + dados.emissao().format(DateTimeFormatter.ofPattern("yyMM"))
                + DocumentoUtil.limpar(emitente.cnpj())
                + "65" + "%03d%09d".formatted(serie, numero) + "1" + "%08d".formatted(codigo);
        int soma = 0;
        for (int i = 0; i < base.length(); i++) {
            soma += (base.charAt(base.length() - 1 - i) - '0') * (2 + i % 8);
        }
        int resto = soma % 11;
        return base + (resto < 2 ? 0 : 11 - resto);
    }

    public static Montada montar(DadosNfce dados) {
        Emitente emitente = dados.emitente();
        var config = dados.configuracao();
        List<String> avisos = new ArrayList<>();
        String chave = chave(emitente, config.serie(), dados.numero(), dados.codigoNumerico(), dados);
        boolean simples = emitente.crt() == 1 || emitente.crt() == 4;

        Document documento = XmlUtil.novo();
        Element nfe = documento.createElementNS(NFE, "NFe");
        documento.appendChild(nfe);
        Element inf = no(nfe, "infNFe");
        inf.setAttribute("versao", "4.00");
        inf.setAttribute("Id", "NFe" + chave);

        Element ide = no(inf, "ide");
        no(ide, "cUF", emitente.codigoIbge().substring(0, 2));
        no(ide, "cNF", "%08d".formatted(dados.codigoNumerico()));
        no(ide, "natOp", "VENDA AO CONSUMIDOR");
        no(ide, "mod", "65");
        no(ide, "serie", config.serie());
        no(ide, "nNF", dados.numero());
        no(ide, "dhEmi", dados.emissao().format(DATA_HORA));
        no(ide, "tpNF", "1");
        no(ide, "idDest", "1");
        no(ide, "cMunFG", emitente.codigoIbge());
        no(ide, "tpImp", "4");
        no(ide, "tpEmis", "1");
        no(ide, "cDV", chave.substring(43));
        no(ide, "tpAmb", "2");
        no(ide, "finNFe", "1");
        no(ide, "indFinal", "1");
        no(ide, "indPres", "1");
        no(ide, "procEmi", "0");
        no(ide, "verProc", "StoreBase 2.9");

        Element emit = no(inf, "emit");
        no(emit, "CNPJ", DocumentoUtil.limpar(emitente.cnpj()));
        no(emit, "xNome", texto(emitente.razaoSocial(), 60));
        Element endereco = no(emit, "enderEmit");
        no(endereco, "xLgr", texto(config.logradouro(), 60));
        no(endereco, "nro", texto(config.numero(), 60));
        no(endereco, "xBairro", texto(config.bairro(), 60));
        no(endereco, "cMun", emitente.codigoIbge());
        no(endereco, "xMun", texto(config.municipio(), 60));
        no(endereco, "UF", emitente.uf());
        no(endereco, "CEP", config.cep());
        no(endereco, "cPais", "1058");
        no(endereco, "xPais", "BRASIL");
        no(emit, "IE", config.inscricaoEstadual());
        no(emit, "CRT", emitente.crt());

        destinatario(inf, dados);

        BigDecimal vProd = BigDecimal.ZERO;
        BigDecimal vDesc = BigDecimal.ZERO;
        BigDecimal vOutro = BigDecimal.ZERO;
        BigDecimal baseIcms = BigDecimal.ZERO;
        BigDecimal valorIcms = BigDecimal.ZERO;
        BigDecimal baseReforma = BigDecimal.ZERO;
        BigDecimal ibsUf = BigDecimal.ZERO;
        BigDecimal ibsMun = BigDecimal.ZERO;
        BigDecimal cbs = BigDecimal.ZERO;
        boolean temReforma = false;
        boolean ibsCbsNoSimples = "SIMPLES".equals(emitente.regimeIbsCbs());

        for (int i = 0; i < dados.venda().getItens().size(); i++) {
            ItemVenda item = dados.venda().getItens().get(i);
            Produto produto = dados.produtos().get(i);
            SimulacaoTributos.Item tributos = dados.tributos().get(produto.getId());
            BigDecimal bruto = dinheiro(item.getSubtotal());
            BigDecimal desconto = bruto.subtract(dinheiro(dados.liquidos().get(i)));
            BigDecimal outros = dinheiro(dados.pagos().get(i)).subtract(dinheiro(dados.liquidos().get(i)));
            vProd = vProd.add(bruto);
            vDesc = vDesc.add(desconto);
            vOutro = vOutro.add(outros);

            Element det = no(inf, "det");
            det.setAttribute("nItem", String.valueOf(i + 1));
            Element prod = no(det, "prod");
            String gtin = gtin(produto.getCodigoBarras());
            String ncm = produto.getNcm() == null ? "" : produto.getNcm().replaceAll("\\D", "");
            if (ncm.length() != 8) {
                avisos.add(produto.getNome() + ": sem NCM de 8 dígitos no cadastro; saiu 00000000.");
                ncm = "00000000";
            }
            String unidade = texto(produto.getUnidadeTributavel(), 6);
            unidade = unidade == null ? "UN" : unidade;
            BigDecimal unitario = bruto.divide(BigDecimal.valueOf(item.getQuantidade()), 2, RoundingMode.HALF_UP);
            String quantidade = item.getQuantidade() + ".0000";
            no(prod, "cProd", texto(produto.getCodigo(), 60));
            no(prod, "cEAN", gtin);
            no(prod, "xProd", i == 0 ? ITEM_HOMOLOGACAO : texto(produto.getNome(), 120));
            no(prod, "NCM", ncm);
            String cest = produto.getCest() == null ? "" : produto.getCest().replaceAll("\\D", "");
            if (cest.length() == 7) {
                no(prod, "CEST", cest);
            }
            no(prod, "CFOP", item.getCfop() == null ? "5102" : item.getCfop().replaceAll("\\D", ""));
            no(prod, "uCom", unidade);
            no(prod, "qCom", quantidade);
            no(prod, "vUnCom", unitario.toPlainString());
            no(prod, "vProd", bruto.toPlainString());
            no(prod, "cEANTrib", gtin);
            no(prod, "uTrib", unidade);
            no(prod, "qTrib", quantidade);
            no(prod, "vUnTrib", unitario.toPlainString());
            if (desconto.signum() > 0) {
                no(prod, "vDesc", desconto.toPlainString());
            }
            if (outros.signum() > 0) {
                no(prod, "vOutro", outros.toPlainString());
            }
            no(prod, "indTot", "1");

            Element imposto = no(det, "imposto");
            BigDecimal base = dinheiro(dados.liquidos().get(i));
            ResultadoImposto t = tributos == null ? null : tributos.tributos();
            Element icms = no(imposto, "ICMS");
            String origem = String.valueOf(produto.getOrigem() == null ? 0 : produto.getOrigem());
            String cst = item.getCst() == null ? "" : item.getCst();
            if (simples) {
                String csosn = cst.matches("102|103|300|400|500|900") ? cst : "102";
                Element grupo = no(icms, csosn.equals("500") ? "ICMSSN500"
                        : csosn.equals("900") ? "ICMSSN900" : "ICMSSN102");
                no(grupo, "orig", origem);
                no(grupo, "CSOSN", csosn);
            } else if (cst.matches("40|41|50")) {
                Element grupo = no(icms, "ICMS40");
                no(grupo, "orig", origem);
                no(grupo, "CST", cst);
            } else if (cst.equals("60")) {
                Element grupo = no(icms, "ICMS60");
                no(grupo, "orig", origem);
                no(grupo, "CST", cst);
            } else {
                BigDecimal valor = t == null ? BigDecimal.ZERO : dinheiro(t.valorIcms());
                BigDecimal aliquota = base.signum() == 0 ? BigDecimal.ZERO
                        : valor.multiply(BigDecimal.valueOf(100)).divide(base, 4, RoundingMode.HALF_UP);
                boolean tributado = cst.equals("00") && valor.signum() > 0;
                Element grupo = no(icms, tributado ? "ICMS00" : "ICMS90");
                no(grupo, "orig", origem);
                no(grupo, "CST", tributado ? "00" : "90");
                if (tributado || valor.signum() > 0) {
                    no(grupo, "modBC", "3");
                    no(grupo, "vBC", base.toPlainString());
                    no(grupo, "pICMS", aliquota.setScale(4).toPlainString());
                    no(grupo, "vICMS", valor.toPlainString());
                    baseIcms = baseIcms.add(base);
                    valorIcms = valorIcms.add(valor);
                }
                if (!tributado) {
                    avisos.add(produto.getNome() + ": CST " + (cst.isEmpty() ? "não informado" : cst)
                            + " saiu como 90 (outras) nesta simulação.");
                }
            }
            // PIS e Cofins nao sao calculados pelo sistema: saem como "outras operacoes", zerados.
            for (String nome : List.of("PIS", "COFINS")) {
                Element grupo = no(no(imposto, nome), nome + "Outr");
                no(grupo, "CST", "49");
                no(grupo, "vBC", "0.00");
                no(grupo, "p" + nome, "0.0000");
                no(grupo, "v" + nome, "0.00");
            }
            if (t != null && tributos.cstIbsCbs() != null && tributos.cClassTrib() != null
                    && dinheiro(t.valorCbs()).add(dinheiro(t.valorIbsUf())).add(dinheiro(t.valorIbsMun())).signum() > 0) {
                temReforma = true;
                BigDecimal baseItem = dinheiro(t.baseCalculo());
                BigDecimal vUf = dinheiro(t.valorIbsUf());
                BigDecimal vMun = dinheiro(t.valorIbsMun());
                BigDecimal vCbs = dinheiro(t.valorCbs());
                baseReforma = baseReforma.add(baseItem);
                ibsUf = ibsUf.add(vUf);
                ibsMun = ibsMun.add(vMun);
                cbs = cbs.add(vCbs);
                Element ibscbs = no(imposto, "IBSCBS");
                no(ibscbs, "CST", tributos.cstIbsCbs());
                no(ibscbs, "cClassTrib", tributos.cClassTrib());
                if (ibsCbsNoSimples) {
                    Element sn = no(ibscbs, "gTribSN");
                    Element ibs = no(sn, "gIBSSN");
                    no(ibs, "pIBSSN", aliquota(t.aliqIbsUf().add(t.aliqIbsMun())));
                    no(ibs, "vIBSSN", vUf.add(vMun).toPlainString());
                    Element gCbs = no(sn, "gCBSSN");
                    no(gCbs, "pCBSSN", aliquota(t.aliqCbs()));
                    no(gCbs, "vCBSSN", vCbs.toPlainString());
                } else {
                    Element grupo = no(ibscbs, "gIBSCBS");
                    no(grupo, "vBC", baseItem.toPlainString());
                    Element uf = no(grupo, "gIBSUF");
                    no(uf, "pIBSUF", aliquota(t.aliqIbsUf()));
                    no(uf, "vIBSUF", vUf.toPlainString());
                    Element mun = no(grupo, "gIBSMun");
                    no(mun, "pIBSMun", aliquota(t.aliqIbsMun()));
                    no(mun, "vIBSMun", vMun.toPlainString());
                    no(grupo, "vIBS", vUf.add(vMun).toPlainString());
                    Element gCbs = no(grupo, "gCBS");
                    no(gCbs, "pCBS", aliquota(t.aliqCbs()));
                    no(gCbs, "vCBS", vCbs.toPlainString());
                }
            }
        }

        BigDecimal vNF = vProd.subtract(vDesc).add(vOutro);
        Element total = no(inf, "total");
        Element icmsTot = no(total, "ICMSTot");
        no(icmsTot, "vBC", dinheiro(baseIcms).toPlainString());
        no(icmsTot, "vICMS", dinheiro(valorIcms).toPlainString());
        for (String zero : List.of("vICMSDeson", "vFCP", "vBCST", "vST", "vFCPST", "vFCPSTRet")) {
            no(icmsTot, zero, "0.00");
        }
        no(icmsTot, "vProd", vProd.toPlainString());
        no(icmsTot, "vFrete", "0.00");
        no(icmsTot, "vSeg", "0.00");
        no(icmsTot, "vDesc", dinheiro(vDesc).toPlainString());
        for (String zero : List.of("vII", "vIPI", "vIPIDevol", "vPIS", "vCOFINS")) {
            no(icmsTot, zero, "0.00");
        }
        no(icmsTot, "vOutro", dinheiro(vOutro).toPlainString());
        no(icmsTot, "vNF", vNF.toPlainString());
        if (temReforma) {
            totaisDaReforma(total, ibsCbsNoSimples, baseReforma, ibsUf, ibsMun, cbs);
        }

        no(no(inf, "transp"), "modFrete", "9");

        Element pag = no(inf, "pag");
        for (DadosNfce.Pagamento pagamento : dados.pagamentos()) {
            Element det = no(pag, "detPag");
            no(det, "indPag", pagamento.aPrazo() ? "1" : "0");
            no(det, "tPag", pagamento.codigo());
            if (pagamento.codigo().equals("99")) {
                no(det, "xPag", texto(pagamento.nome(), 60));
            }
            no(det, "vPag", dinheiro(pagamento.valor()).toPlainString());
            if (pagamento.codigo().equals("03") || pagamento.codigo().equals("04")) {
                no(no(det, "card"), "tpIntegra", "2");
            }
        }

        Element supl = no(nfe, "infNFeSupl");
        no(supl, "qrCode", URL_QRCODE + "?p=" + chave + "|3|2");
        no(supl, "urlChave", URL_CONSULTA);
        return new Montada(documento, chave, avisos);
    }

    private static void destinatario(Element inf, DadosNfce dados) {
        if (dados.cliente() == null) {
            return;
        }
        String documento = DocumentoUtil.limpar(dados.cliente().getCpf());
        DocumentoUtil.Tipo tipo = DocumentoUtil.tipo(documento);
        if (tipo == null || !DocumentoUtil.valido(documento)) {
            return;
        }
        Element dest = no(inf, "dest");
        no(dest, tipo.name(), documento);
        no(dest, "xNome", DESTINATARIO_HOMOLOGACAO);
        no(dest, "indIEDest", "9");
    }

    private static void totaisDaReforma(Element total, boolean noSimples, BigDecimal base, BigDecimal ibsUf,
                                        BigDecimal ibsMun, BigDecimal cbs) {
        Element grupo = no(total, "IBSCBSTot");
        no(grupo, "vBCIBSCBS", dinheiro(base).toPlainString());
        if (noSimples) {
            Element sn = no(grupo, "gTribSN");
            no(sn, "vIBSSN", dinheiro(ibsUf.add(ibsMun)).toPlainString());
            no(sn, "vCBSSN", dinheiro(cbs).toPlainString());
            return;
        }
        Element ibs = no(grupo, "gIBS");
        Element uf = no(ibs, "gIBSUF");
        no(uf, "vDif", "0.00");
        no(uf, "vDevTrib", "0.00");
        no(uf, "vIBSUF", dinheiro(ibsUf).toPlainString());
        Element mun = no(ibs, "gIBSMun");
        no(mun, "vDif", "0.00");
        no(mun, "vDevTrib", "0.00");
        no(mun, "vIBSMun", dinheiro(ibsMun).toPlainString());
        no(ibs, "vIBS", dinheiro(ibsUf.add(ibsMun)).toPlainString());
        no(ibs, "vCredPres", "0.00");
        no(ibs, "vCredPresCondSus", "0.00");
        Element gCbs = no(grupo, "gCBS");
        no(gCbs, "vDif", "0.00");
        no(gCbs, "vDevTrib", "0.00");
        no(gCbs, "vCBS", dinheiro(cbs).toPlainString());
        no(gCbs, "vCredPres", "0.00");
        no(gCbs, "vCredPresCondSus", "0.00");
    }

    /** O codigo de barras, se for um GTIN valido; senao, "SEM GTIN". */
    static String gtin(String codigo) {
        if (codigo == null || !codigo.matches("\\d{8}|\\d{12,14}")) {
            return "SEM GTIN";
        }
        int soma = 0;
        for (int i = codigo.length() - 2, peso = 3; i >= 0; i--, peso = 4 - peso) {
            soma += (codigo.charAt(i) - '0') * peso;
        }
        return (10 - soma % 10) % 10 == codigo.charAt(codigo.length() - 1) - '0' ? codigo : "SEM GTIN";
    }

    /** Sem quebras de linha nem espacos nas pontas, que o leiaute recusa. */
    private static String texto(String valor, int maximo) {
        return TextoUtil.limitar(valor == null ? null : valor.replaceAll("\\s+", " "), maximo);
    }

    private static BigDecimal dinheiro(BigDecimal valor) {
        return (valor == null ? BigDecimal.ZERO : valor).setScale(2, RoundingMode.HALF_UP);
    }

    private static String aliquota(BigDecimal valor) {
        return valor.setScale(4, RoundingMode.HALF_UP).toPlainString();
    }
}
