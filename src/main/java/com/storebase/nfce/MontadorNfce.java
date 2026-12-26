package com.storebase.nfce;

import com.storebase.model.Emitente;
import com.storebase.model.ItemVenda;
import com.storebase.model.Produto;
import com.storebase.model.ResultadoImposto;
import com.storebase.model.SimulacaoTributos;
import com.storebase.model.Transporte;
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

/** Monta a NFC-e (modelo 65) e a NF-e (modelo 55), leiaute 4.00 de homologacao, ainda sem assinatura. */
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
    static String chave(Emitente emitente, String modelo, int serie, int numero, int codigo,
                       java.time.OffsetDateTime emissao) {
        String base = emitente.codigoIbge().substring(0, 2)
                + emissao.format(DateTimeFormatter.ofPattern("yyMM"))
                + DocumentoUtil.limpar(emitente.cnpj())
                + modelo + "%03d%09d".formatted(serie, numero) + "1" + "%08d".formatted(codigo);
        int soma = 0;
        for (int i = 0; i < base.length(); i++) {
            soma += (base.charAt(base.length() - 1 - i) - '0') * (2 + i % 8);
        }
        int resto = soma % 11;
        return base + (resto < 2 ? 0 : 11 - resto);
    }

    /** A NFC-e de uma venda. */
    public static Montada montar(DadosNfce dados) {
        List<DadosNota.Linha> linhas = new ArrayList<>();
        for (int i = 0; i < dados.venda().getItens().size(); i++) {
            ItemVenda item = dados.venda().getItens().get(i);
            Produto produto = dados.produtos().get(i);
            linhas.add(linha(item, produto, item.getQuantidade(), dinheiro(item.getSubtotal()),
                    dados.liquidos().get(i), dados.pagos().get(i), item.getCfop(), item.getCst(),
                    dados.tributos().get(produto.getId())));
        }
        return montar(new DadosNota(DadosNota.Operacao.VENDA_AO_CONSUMIDOR, dados.emitente(), dados.configuracao(),
                dados.configuracao().serie(), dados.numero(), dados.codigoNumerico(), dados.emissao(),
                consumidor(dados), linhas, null, dados.pagamentos()));
    }

    /** O item de uma venda como linha da nota. O ICMS vem dos tributos gravados, sobre o valor com os descontos. */
    public static DadosNota.Linha linha(ItemVenda item, Produto produto, BigDecimal quantidade, BigDecimal bruto,
                                        BigDecimal liquido, BigDecimal pago, String cfop, String cst,
                                        SimulacaoTributos.Item tributos) {
        ResultadoImposto t = tributos == null ? null : tributos.tributos();
        BigDecimal base = dinheiro(liquido);
        return new DadosNota.Linha(produto, quantidade, bruto, bruto.subtract(base),
                dinheiro(pago).subtract(base), cfop, cst, base,
                t == null ? BigDecimal.ZERO : dinheiro(t.valorIcms()), null, BigDecimal.ZERO, t,
                tributos == null ? null : tributos.cstIbsCbs(), tributos == null ? null : tributos.cClassTrib());
    }

    private static DadosNota.Destinatario consumidor(DadosNfce dados) {
        if (dados.cliente() == null) {
            return null;
        }
        String documento = DocumentoUtil.limpar(dados.cliente().getCpf());
        if (DocumentoUtil.tipo(documento) == null || !DocumentoUtil.valido(documento)) {
            return null;
        }
        return new DadosNota.Destinatario(documento, dados.cliente().getNome(), null, 9, null);
    }

    public static Montada montar(DadosNota dados) {
        Emitente emitente = dados.emitente();
        var config = dados.endereco();
        var operacao = dados.operacao();
        boolean nfce = "65".equals(operacao.modelo());
        List<String> avisos = new ArrayList<>();
        String chave = chave(emitente, operacao.modelo(), dados.serie(), dados.numero(), dados.codigoNumerico(),
                dados.emissao());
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
        no(ide, "natOp", operacao.natureza());
        no(ide, "mod", operacao.modelo());
        no(ide, "serie", dados.serie());
        no(ide, "nNF", dados.numero());
        no(ide, "dhEmi", dados.emissao().format(DATA_HORA));
        no(ide, "tpNF", operacao.saida() ? "1" : "0");
        no(ide, "idDest", operacao.interestadual() ? "2" : "1");
        no(ide, "cMunFG", emitente.codigoIbge());
        no(ide, "tpImp", nfce ? "4" : "1");
        no(ide, "tpEmis", "1");
        no(ide, "cDV", chave.substring(43));
        no(ide, "tpAmb", "2");
        no(ide, "finNFe", operacao.finalidade());
        no(ide, "indFinal", operacao.consumidorFinal() ? "1" : "0");
        // Devolucao nao tem presenca do comprador: "nao se aplica".
        no(ide, "indPres", operacao.finalidade() == 4 ? "0" : "1");
        no(ide, "procEmi", "0");
        no(ide, "verProc", "StoreBase 4.2.1");
        if (operacao.referencia() != null) {
            no(no(ide, "NFref"), "refNFe", operacao.referencia());
        }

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

        destinatario(inf, dados.destinatario());

        BigDecimal vProd = BigDecimal.ZERO;
        BigDecimal vDesc = BigDecimal.ZERO;
        BigDecimal vOutro = BigDecimal.ZERO;
        BigDecimal baseIcms = BigDecimal.ZERO;
        BigDecimal valorIcms = BigDecimal.ZERO;
        BigDecimal baseReforma = BigDecimal.ZERO;
        BigDecimal ibsUf = BigDecimal.ZERO;
        BigDecimal ibsMun = BigDecimal.ZERO;
        BigDecimal cbs = BigDecimal.ZERO;
        BigDecimal baseSt = BigDecimal.ZERO;
        BigDecimal valorSt = BigDecimal.ZERO;
        BigDecimal ipiDevolvido = BigDecimal.ZERO;
        BigDecimal difal = BigDecimal.ZERO;
        BigDecimal fcpDestino = BigDecimal.ZERO;
        boolean temDifal = false;
        boolean temReforma = false;
        boolean ibsCbsNoSimples = "SIMPLES".equals(emitente.regimeIbsCbs());

        for (int i = 0; i < dados.itens().size(); i++) {
            DadosNota.Linha item = dados.itens().get(i);
            Produto produto = item.produto();
            BigDecimal bruto = dinheiro(item.bruto());
            BigDecimal desconto = dinheiro(item.desconto());
            BigDecimal outros = dinheiro(item.outros());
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
            // Em fracao, o total arredondado dividido pela quantidade nao cabe em 2 casas; o leiaute aceita ate 10.
            BigDecimal unitario = bruto.divide(item.quantidade(), 10, RoundingMode.HALF_UP).stripTrailingZeros();
            if (unitario.scale() < 2) {
                unitario = unitario.setScale(2);
            }
            String quantidade = item.quantidade().setScale(4).toPlainString();
            no(prod, "cProd", texto(produto.getCodigo(), 60));
            no(prod, "cEAN", gtin);
            // So a NFC-e troca o nome do primeiro item; na NF-e quem muda e o nome do destinatario.
            no(prod, "xProd", nfce && i == 0 ? ITEM_HOMOLOGACAO : texto(produto.getNome(), 120));
            no(prod, "NCM", ncm);
            String cest = produto.getCest() == null ? "" : produto.getCest().replaceAll("\\D", "");
            if (cest.length() == 7) {
                no(prod, "CEST", cest);
            }
            no(prod, "CFOP", item.cfop() == null ? "5102" : item.cfop().replaceAll("\\D", ""));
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
            BigDecimal base = dinheiro(item.baseIcms());
            ResultadoImposto t = item.tributos();
            Element icms = no(imposto, "ICMS");
            String origem = String.valueOf(produto.getOrigem() == null ? 0 : produto.getOrigem());
            String cst = item.cst() == null ? "" : item.cst();
            BigDecimal icmsItem = dinheiro(item.valorIcms());
            if (item.st() != null) {
                baseSt = baseSt.add(dinheiro(item.st().base()));
                valorSt = valorSt.add(dinheiro(item.st().valor()));
                substituicao(icms, simples, origem, base, icmsItem, item.st());
                if (!simples && icmsItem.signum() > 0) {
                    baseIcms = baseIcms.add(base);
                    valorIcms = valorIcms.add(icmsItem);
                }
            } else if (simples) {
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
                BigDecimal valor = icmsItem;
                BigDecimal aliquota = base.signum() == 0 ? BigDecimal.ZERO
                        : valor.multiply(BigDecimal.valueOf(100)).divide(base, 4, RoundingMode.HALF_UP);
                boolean tributado = cst.equals("00") && valor.signum() > 0;
                Element grupo = no(icms, tributado ? "ICMS00" : "ICMS90");
                no(grupo, "orig", origem);
                no(grupo, "CST", tributado ? "00" : "90");
                if (item.interestadual() != null) {
                    aliquota = item.interestadual().aliquota();
                }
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
            ipiDevolvido = ipiDevolvido.add(dinheiro(item.ipiDevolvido()));
            // PIS e Cofins nao sao calculados pelo sistema: saem como "outras operacoes", zerados.
            for (String nome : List.of("PIS", "COFINS")) {
                Element grupo = no(no(imposto, nome), nome + "Outr");
                no(grupo, "CST", "49");
                no(grupo, "vBC", "0.00");
                no(grupo, "p" + nome, "0.0000");
                no(grupo, "v" + nome, "0.00");
            }
            DadosNota.Destino destino = item.interestadual() == null ? null : item.interestadual().destino();
            if (destino != null) {
                temDifal = true;
                difal = difal.add(destino.valorDifal());
                fcpDestino = fcpDestino.add(destino.valorFcp());
                Element grupo = no(imposto, "ICMSUFDest");
                no(grupo, "vBCUFDest", dinheiro(destino.base()).toPlainString());
                no(grupo, "vBCFCPUFDest", dinheiro(destino.base()).toPlainString());
                no(grupo, "pFCPUFDest", aliquota(destino.aliqFcp()));
                no(grupo, "pICMSUFDest", aliquota(destino.aliqInterna()));
                no(grupo, "pICMSInter", destino.aliqInterestadual().setScale(2).toPlainString());
                no(grupo, "pICMSInterPart", "100.0000");
                no(grupo, "vFCPUFDest", dinheiro(destino.valorFcp()).toPlainString());
                no(grupo, "vICMSUFDest", dinheiro(destino.valorDifal()).toPlainString());
                no(grupo, "vICMSUFRemet", "0.00");
            }
            if (t != null && item.cstIbsCbs() != null && item.cClassTrib() != null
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
                no(ibscbs, "CST", item.cstIbsCbs());
                no(ibscbs, "cClassTrib", item.cClassTrib());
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
            if (dinheiro(item.ipiDevolvido()).signum() > 0) {
                Element devolvido = no(det, "impostoDevol");
                no(devolvido, "pDevol", "100.00");
                no(no(devolvido, "IPI"), "vIPIDevol", dinheiro(item.ipiDevolvido()).toPlainString());
            }
        }

        BigDecimal vNF = vProd.subtract(vDesc).add(vOutro).add(valorSt).add(ipiDevolvido);
        Element total = no(inf, "total");
        Element icmsTot = no(total, "ICMSTot");
        no(icmsTot, "vBC", dinheiro(baseIcms).toPlainString());
        no(icmsTot, "vICMS", dinheiro(valorIcms).toPlainString());
        no(icmsTot, "vICMSDeson", "0.00");
        if (temDifal) {
            no(icmsTot, "vFCPUFDest", dinheiro(fcpDestino).toPlainString());
            no(icmsTot, "vICMSUFDest", dinheiro(difal).toPlainString());
            no(icmsTot, "vICMSUFRemet", "0.00");
        }
        no(icmsTot, "vFCP", "0.00");
        no(icmsTot, "vBCST", dinheiro(baseSt).toPlainString());
        no(icmsTot, "vST", dinheiro(valorSt).toPlainString());
        no(icmsTot, "vFCPST", "0.00");
        no(icmsTot, "vFCPSTRet", "0.00");
        no(icmsTot, "vProd", vProd.toPlainString());
        no(icmsTot, "vFrete", "0.00");
        no(icmsTot, "vSeg", "0.00");
        no(icmsTot, "vDesc", dinheiro(vDesc).toPlainString());
        no(icmsTot, "vII", "0.00");
        no(icmsTot, "vIPI", "0.00");
        no(icmsTot, "vIPIDevol", dinheiro(ipiDevolvido).toPlainString());
        no(icmsTot, "vPIS", "0.00");
        no(icmsTot, "vCOFINS", "0.00");
        no(icmsTot, "vOutro", dinheiro(vOutro).toPlainString());
        no(icmsTot, "vNF", vNF.toPlainString());
        if (temReforma) {
            totaisDaReforma(total, ibsCbsNoSimples, baseReforma, ibsUf, ibsMun, cbs);
        }

        transporte(inf, dados.transporte());

        Element pag = no(inf, "pag");
        for (DadosNfce.Pagamento pagamento : dados.pagamentos()) {
            Element det = no(pag, "detPag");
            if (!pagamento.codigo().equals("90")) {
                no(det, "indPag", pagamento.aPrazo() ? "1" : "0");
            }
            no(det, "tPag", pagamento.codigo());
            if (pagamento.codigo().equals("99")) {
                no(det, "xPag", texto(pagamento.nome(), 60));
            }
            no(det, "vPag", dinheiro(pagamento.valor()).toPlainString());
            if (pagamento.codigo().equals("03") || pagamento.codigo().equals("04")) {
                no(no(det, "card"), "tpIntegra", "2");
            }
        }

        String complemento = operacao.observacoes();
        if (temDifal) {
            // A NT 2015.003 pede os totais da UF de destino nas informacoes complementares, para o DANFE.
            String totais = "ICMS para a UF de destino (" + dados.destinatario().endereco().uf() + "): DIFAL R$ "
                    + reais(difal) + ", FCP R$ " + reais(fcpDestino)
                    + ", UF do remetente R$ 0,00.";
            complemento = complemento == null ? totais : totais + " " + complemento;
        }
        if (complemento != null) {
            no(no(inf, "infAdic"), "infCpl", texto(complemento, 2000));
        }
        if (nfce) {
            Element supl = no(nfe, "infNFeSupl");
            no(supl, "qrCode", URL_QRCODE + "?p=" + chave + "|3|2");
            no(supl, "urlChave", URL_CONSULTA);
        }
        return new Montada(documento, chave, avisos);
    }

    private static void destinatario(Element inf, DadosNota.Destinatario destinatario) {
        if (destinatario == null) {
            return;
        }
        Element dest = no(inf, "dest");
        no(dest, DocumentoUtil.tipo(destinatario.documento()).name(), destinatario.documento());
        no(dest, "xNome", DESTINATARIO_HOMOLOGACAO);
        var endereco = destinatario.endereco();
        if (endereco != null) {
            Element ender = no(dest, "enderDest");
            no(ender, "xLgr", texto(endereco.logradouro(), 60));
            no(ender, "nro", texto(endereco.numero(), 60));
            if (texto(endereco.complemento(), 60) != null) {
                no(ender, "xCpl", texto(endereco.complemento(), 60));
            }
            no(ender, "xBairro", texto(endereco.bairro(), 60));
            no(ender, "cMun", endereco.codigoIbge());
            no(ender, "xMun", texto(endereco.municipio(), 60));
            no(ender, "UF", endereco.uf());
            no(ender, "CEP", endereco.cep());
            no(ender, "cPais", "1058");
            no(ender, "xPais", "BRASIL");
        }
        no(dest, "indIEDest", destinatario.indicadorIe());
        if (destinatario.indicadorIe() == 1) {
            no(dest, "IE", destinatario.inscricaoEstadual());
        }
    }

    private static void transporte(Element inf, Transporte t) {
        Element transp = no(inf, "transp");
        if (t == null) {
            no(transp, "modFrete", "9");
            return;
        }
        no(transp, "modFrete", t.modalidade());
        if (t.transportadora() != null) {
            Element transporta = no(transp, "transporta");
            if (t.documento() != null) {
                no(transporta, DocumentoUtil.tipo(t.documento()).name(), t.documento());
            }
            no(transporta, "xNome", texto(t.transportadora(), 60));
            opcional(transporta, "IE", t.inscricaoEstadual());
            opcional(transporta, "xEnder", texto(t.endereco(), 60));
            opcional(transporta, "xMun", texto(t.municipio(), 60));
            opcional(transporta, "UF", t.uf());
        }
        if (t.placa() != null) {
            Element veiculo = no(transp, "veicTransp");
            no(veiculo, "placa", t.placa());
            opcional(veiculo, "UF", t.ufPlaca());
        }
        if (t.volumes() != null || t.especie() != null || t.pesoLiquido() != null || t.pesoBruto() != null) {
            Element volume = no(transp, "vol");
            opcional(volume, "qVol", t.volumes());
            opcional(volume, "esp", texto(t.especie(), 60));
            opcional(volume, "pesoL", peso(t.pesoLiquido()));
            opcional(volume, "pesoB", peso(t.pesoBruto()));
        }
    }

    private static String peso(BigDecimal valor) {
        return valor == null ? null : valor.setScale(3, RoundingMode.HALF_UP).toPlainString();
    }

    private static void opcional(Element pai, String nome, Object valor) {
        if (valor != null) {
            no(pai, nome, valor);
        }
    }

    /** Devolucao de item comprado com substituicao tributaria: a nota repete o que o fornecedor destacou. */
    private static void substituicao(Element icms, boolean simples, String origem, BigDecimal base,
                                     BigDecimal valorIcms, DadosNota.SubstituicaoTributaria st) {
        Element grupo = no(icms, simples ? "ICMSSN900" : "ICMS90");
        no(grupo, "orig", origem);
        no(grupo, simples ? "CSOSN" : "CST", simples ? "900" : "90");
        if (!simples && valorIcms.signum() > 0) {
            no(grupo, "modBC", "3");
            no(grupo, "vBC", base.toPlainString());
            no(grupo, "pICMS", percentual(valorIcms, base));
            no(grupo, "vICMS", valorIcms.toPlainString());
        }
        no(grupo, "modBCST", "4");
        no(grupo, "vBCST", dinheiro(st.base()).toPlainString());
        no(grupo, "pICMSST", percentual(dinheiro(st.valor()).add(valorIcms), dinheiro(st.base())));
        no(grupo, "vICMSST", dinheiro(st.valor()).toPlainString());
    }

    private static String percentual(BigDecimal valor, BigDecimal base) {
        BigDecimal p = base.signum() == 0 ? BigDecimal.ZERO
                : valor.multiply(BigDecimal.valueOf(100)).divide(base, 4, RoundingMode.HALF_UP);
        return p.setScale(4).toPlainString();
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

    private static String reais(BigDecimal valor) {
        return dinheiro(valor).toPlainString().replace('.', ',');
    }

    private static String aliquota(BigDecimal valor) {
        return valor.setScale(4, RoundingMode.HALF_UP).toPlainString();
    }
}
