package com.storebase.model;

import java.util.List;

/**
 * Como o comprovante e o orcamento saem no papel.
 *
 * @param nome        no alto do documento; vazio, o nome da empresa
 * @param dados       linhas livres abaixo do nome, como CNPJ, endereco e telefone
 * @param logo        imagem PNG ou JPEG em data URL; nulo, sem logo
 * @param papel       A4, A5, BOBINA_80 ou BOBINA_58
 * @param letra       PEQUENA, NORMAL ou GRANDE
 * @param blocos      ordem das partes do documento
 * @param ocultos     o que nao sai: blocos, dados da venda e colunas
 */
public record ModeloDocumento(String nome, String dados, String logo, String posicaoLogo, Integer alturaLogo,
                              String corPrincipal, String corTexto, String fonte, String letra, String papel,
                              String estiloTabela, List<String> blocos, List<String> ocultos, Textos comprovante,
                              Textos orcamento, Textos ordem) {

    /**
     * @param titulo  vazio, "Comprovante do pedido de venda", "Orçamento" ou "Ordem de serviço"; o numero sai sempre depois
     * @param blocos  ordem so deste documento; nula, a geral
     * @param ocultos o que nao sai so neste documento; nulo, o geral
     */
    public record Textos(String titulo, String mensagem, String rodape, List<String> blocos, List<String> ocultos) {

        public Textos(String titulo, String mensagem, String rodape) {
            this(titulo, mensagem, rodape, null, null);
        }
    }

    public static final List<String> BLOCOS =
            List.of("DADOS", "ITENS", "TOTAIS", "TRIBUTOS", "OBSERVACOES", "MENSAGEM", "ASSINATURA");

    /** Itens, com nome, quantidade e total, e os totais saem sempre. */
    public static final List<String> OCULTAVEIS = List.of("DADOS", "TRIBUTOS", "OBSERVACOES", "MENSAGEM",
            "ASSINATURA", "DATA", "CLIENTE", "DOCUMENTO", "ATENDIMENTO", "PAGAMENTO", "VALIDADE", "NCM",
            "CCLASSTRIB", "CFOP_CST", "PRECO", "DESCONTO", "PARCELAS");

    /** O documento como saia antes de haver personalizacao. */
    public static final ModeloDocumento PADRAO = new ModeloDocumento("", "", null, "ESQUERDA", 16, "#1e3a5f",
            "#56606b", "helvetica", "NORMAL", "A4", "LISTRADA", BLOCOS, List.of("ASSINATURA"),
            new Textos("", "", ""), new Textos("", "", ""), new Textos("", "", ""));

    /** @param padrao para o botao de restaurar; nomeEmpresa vale quando o modelo nao tem nome */
    public record Situacao(ModeloDocumento modelo, ModeloDocumento padrao, String nomeEmpresa) {
    }

    public ModeloDocumento comLogo(String imagem) {
        return new ModeloDocumento(nome, dados, imagem, posicaoLogo, alturaLogo, corPrincipal, corTexto, fonte, letra,
                papel, estiloTabela, blocos, ocultos, comprovante, orcamento, ordem);
    }
}
