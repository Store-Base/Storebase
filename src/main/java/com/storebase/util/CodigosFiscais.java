package com.storebase.util;

import com.storebase.model.CodigosVenda.Cst;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * CFOP de venda e os CST (ou CSOSN) que cada um aceita. Venda comum e substituido seguem as regras de validacao da
 * NFC-e (NT 2015.002, rejeicoes 382 e 386). As do substituto e as do cliente contribuinte vem da descricao
 * dos codigos e da rejeicao 508 da NF-e. As excecoes de cada estado nao estao aqui.
 */
public final class CodigosFiscais {

    public static final String CFOP_PADRAO = "5102";
    public static final String CFOP_SUBSTITUIDO = "5405";
    public static final String CFOP_SUBSTITUTO = "5403";

    private static final Set<String> NORMAIS = Set.of("00", "20", "40", "41", "90", "102", "103", "300", "400", "900");
    /** Numa venda comum, so servem para cliente contribuinte do ICMS. */
    private static final Set<String> DE_CONTRIBUINTE = Set.of("50", "51", "101");
    private static final Set<String> SUBSTITUIDO = Set.of("60", "500");
    private static final Set<String> SUBSTITUTO = Set.of("10", "30", "70", "90", "201", "202", "203", "900");
    private static final Set<String> CFOP_DO_MEI = Set.of("5102", "5910");
    private static final Set<String> CSOSN_DO_MEI = Set.of("102", "300", "400", "900");

    /** Codigos em que a loja nao destaca ICMS proprio. No Simples, ele vai na guia unica. */
    private static final Set<String> SEM_ICMS_PROPRIO = Set.of("30", "40", "41", "50", "51", "60",
            "101", "102", "103", "201", "202", "203", "300", "400", "500");

    private enum Grupo { NORMAL, SUBSTITUIDO, SUBSTITUTO, BONIFICACAO }

    /** @param naoContribuinte interestadual para quem nao e contribuinte, quando existe um proprio */
    public record Cfop(String interno, String interestadual, String naoContribuinte, String descricao, Grupo grupo) {

        public String codigo(boolean outroEstado, boolean clienteNaoContribuinte) {
            if (!outroEstado) {
                return interno;
            }
            return clienteNaoContribuinte && naoContribuinte != null ? naoContribuinte : interestadual;
        }

        /** Os dois interestaduais podem ser escolhidos; o sugerido sai de {@link #codigo}. */
        public List<String> codigos(boolean outroEstado) {
            if (!outroEstado) {
                return List.of(interno);
            }
            return naoContribuinte == null ? List.of(interestadual) : List.of(interestadual, naoContribuinte);
        }

        public String descricaoDe(String codigo) {
            return codigo.equals(naoContribuinte) ? descricao + ", para não contribuinte" : descricao;
        }

        public boolean cobraSubstituicao() {
            return grupo == Grupo.SUBSTITUTO;
        }

        public boolean aceita(String cst, boolean clienteNaoContribuinte) {
            return switch (grupo) {
                case NORMAL -> NORMAIS.contains(cst)
                        || (!clienteNaoContribuinte && DE_CONTRIBUINTE.contains(cst));
                case SUBSTITUIDO -> CodigosFiscais.SUBSTITUIDO.contains(cst);
                // Quem compra para uso proprio nao revende: nao ha imposto a antecipar.
                case SUBSTITUTO -> !clienteNaoContribuinte && CodigosFiscais.SUBSTITUTO.contains(cst);
                case BONIFICACAO -> NORMAIS.contains(cst) || CodigosFiscais.SUBSTITUIDO.contains(cst);
            };
        }
    }

    public static final List<Cfop> CFOPS = List.of(
            new Cfop("5102", "6102", "6108", "Venda de mercadoria comprada de terceiros", Grupo.NORMAL),
            new Cfop("5101", "6101", "6107", "Venda de produção própria", Grupo.NORMAL),
            new Cfop("5405", "6404", null, "Venda com ICMS-ST já recolhido antes", Grupo.SUBSTITUIDO),
            new Cfop("5403", "6403", null, "Venda de terceiros com ICMS-ST cobrado pela loja", Grupo.SUBSTITUTO),
            new Cfop("5401", "6401", null, "Venda de produção própria com ICMS-ST cobrado pela loja", Grupo.SUBSTITUTO),
            new Cfop("5104", "6104", null, "Venda de terceiros fora do estabelecimento", Grupo.NORMAL),
            new Cfop("5103", "6103", null, "Venda de produção própria fora do estabelecimento", Grupo.NORMAL),
            new Cfop("5115", "6115", null, "Venda de mercadoria recebida em consignação", Grupo.NORMAL),
            new Cfop("5656", "6656", null, "Venda de combustível a consumidor final", Grupo.SUBSTITUIDO),
            new Cfop("5910", "6910", null, "Bonificação, doação ou brinde", Grupo.BONIFICACAO));

    private static final List<Cst> CST = List.of(
            new Cst("00", "Tributada integralmente"),
            new Cst("10", "Tributada e com ICMS-ST"),
            new Cst("20", "Com redução da base"),
            new Cst("30", "Isenta ou não tributada, com ICMS-ST"),
            new Cst("40", "Isenta"),
            new Cst("41", "Não tributada"),
            new Cst("50", "Com suspensão"),
            new Cst("51", "Com diferimento"),
            new Cst("60", "ICMS-ST já cobrado antes"),
            new Cst("70", "Com redução da base e ICMS-ST"),
            new Cst("90", "Outras"));

    private static final List<Cst> CSOSN = List.of(
            new Cst("101", "Tributada com permissão de crédito"),
            new Cst("102", "Tributada sem permissão de crédito"),
            new Cst("103", "Isenta pela faixa de receita bruta"),
            new Cst("201", "Com permissão de crédito e com ICMS-ST"),
            new Cst("202", "Sem permissão de crédito e com ICMS-ST"),
            new Cst("203", "Isenta pela faixa de receita bruta, com ICMS-ST"),
            new Cst("300", "Imune"),
            new Cst("400", "Não tributada pelo Simples"),
            new Cst("500", "ICMS-ST já cobrado antes"),
            new Cst("900", "Outros"));

    /** Codigo mais proximo ao trocar de regime. E so sugestao: quem define e o contador. */
    private static final Map<String, String> EQUIVALENTES = Map.ofEntries(
            Map.entry("00", "102"), Map.entry("20", "102"), Map.entry("10", "202"), Map.entry("70", "202"),
            Map.entry("30", "203"), Map.entry("40", "400"), Map.entry("41", "400"), Map.entry("50", "900"),
            Map.entry("51", "900"), Map.entry("60", "500"), Map.entry("90", "900"),
            Map.entry("101", "00"), Map.entry("102", "00"), Map.entry("103", "00"), Map.entry("201", "10"),
            Map.entry("202", "10"), Map.entry("203", "30"), Map.entry("300", "41"), Map.entry("400", "41"),
            Map.entry("500", "60"), Map.entry("900", "90"));

    private CodigosFiscais() {
    }

    public static List<Cst> lista(boolean usaCsosn) {
        return usaCsosn ? CSOSN : CST;
    }

    /** Aceita com ponto e de dentro ou fora do estado: 5.102, 6102 e 6108 sao a mesma venda. */
    public static Optional<Cfop> buscarCfop(String codigo) {
        String limpo = soNumeros(codigo);
        return CFOPS.stream().filter(cfop -> limpo.equals(cfop.interno()) || limpo.equals(cfop.interestadual())
                || limpo.equals(cfop.naoContribuinte())).findFirst();
    }

    /**
     * Codigo no regime da loja. Aceita com o digito da origem na frente (060 e 0500) e traduz o do outro
     * regime. Vazio quando nao reconhece.
     */
    public static Optional<String> buscarCst(String codigo, boolean usaCsosn) {
        String limpo = soNumeros(codigo);
        if (limpo.length() == 4 || (limpo.length() == 3 && !existe(limpo, true))) {
            limpo = limpo.substring(1);
        }
        if (existe(limpo, usaCsosn)) {
            return Optional.of(limpo);
        }
        return Optional.ofNullable(EQUIVALENTES.get(limpo));
    }

    public static boolean existe(String cst, boolean usaCsosn) {
        return lista(usaCsosn).stream().anyMatch(item -> item.codigo().equals(cst));
    }

    /** O MEI tem uma lista menor nos dois codigos (rejeicoes 337 e 782). */
    public static boolean permitidoAoMei(Cfop cfop) {
        return CFOP_DO_MEI.contains(cfop.interno());
    }

    public static boolean permitidoAoMei(Cfop cfop, String csosn) {
        return CSOSN_DO_MEI.contains(csosn) && (!csosn.equals("102") || cfop.interno().equals("5102"));
    }

    public static boolean destacaIcmsProprio(String cst) {
        return !SEM_ICMS_PROPRIO.contains(cst);
    }

    /** O CST 30 e isento: nao ha ICMS proprio para abater da substituicao. */
    public static boolean abateIcmsDaSubstituicao(String cst) {
        return !"30".equals(cst);
    }

    public static boolean reduzBase(String cst) {
        return cst != null && Set.of("20", "70", "90", "900").contains(cst);
    }

    public static String soNumeros(String codigo) {
        return codigo == null ? "" : codigo.replaceAll("\\D", "");
    }
}
