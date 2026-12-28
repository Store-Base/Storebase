package com.storebase.service;

import com.storebase.model.Sped;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * O nome de cada registro e de cada campo, na ordem do arquivo. Guia Pratico da EFD ICMS/IPI, versao 3.2.4.
 */
final class SpedRegistros {

    private record Registro(String titulo, String[] campos) {
    }

    private static final Map<String, Registro> REGISTROS = Map.ofEntries(
            registro("0000", "Abertura do arquivo e identificação da empresa", "Versão do leiaute", "Finalidade",
                    "Data inicial", "Data final", "Nome", "CNPJ", "CPF", "UF", "Inscrição estadual",
                    "Código do município", "Inscrição municipal", "Inscrição Suframa", "Perfil", "Tipo de atividade"),
            registro("0001", "Abertura do bloco 0", "Tem dados? (0 sim, 1 não)"),
            registro("0005", "Dados complementares da empresa", "Nome fantasia", "CEP", "Endereço", "Número",
                    "Complemento", "Bairro", "Telefone", "Fax", "E-mail"),
            registro("0150", "Participante (cliente ou fornecedor)", "Código", "Nome", "País", "CNPJ", "CPF",
                    "Inscrição estadual", "Código do município", "Inscrição Suframa", "Endereço", "Número",
                    "Complemento", "Bairro"),
            registro("0190", "Unidade de medida", "Unidade", "Descrição"),
            registro("0200", "Produto", "Código", "Descrição", "Código de barras", "Código anterior",
                    "Unidade de estoque", "Tipo do item", "NCM", "Exceção do IPI", "Gênero", "Código do serviço",
                    "Alíquota do ICMS", "CEST"),
            registro("0990", "Encerramento do bloco 0", "Linhas do bloco"),
            registro("B001", "Abertura do bloco B (ISS, só no DF)", "Tem dados? (0 sim, 1 não)"),
            registro("B990", "Encerramento do bloco B", "Linhas do bloco"),
            registro("C001", "Abertura do bloco C (mercadorias)", "Tem dados? (0 sim, 1 não)"),
            registro("C100", "Nota fiscal", "Operação (0 entrada, 1 saída)", "Emitente (0 própria, 1 terceiro)",
                    "Participante", "Modelo", "Situação", "Série", "Número", "Chave de acesso", "Data de emissão",
                    "Data de entrada ou saída", "Valor total", "Pagamento", "Desconto", "Abatimento",
                    "Valor das mercadorias", "Frete por conta", "Frete", "Seguro", "Outras despesas", "Base do ICMS",
                    "ICMS", "Base do ICMS ST", "ICMS ST", "IPI", "PIS", "Cofins", "PIS ST", "Cofins ST"),
            registro("C170", "Item da nota", "Número do item", "Produto", "Descrição complementar", "Quantidade",
                    "Unidade", "Valor do item", "Desconto", "Movimentou estoque (0 sim, 1 não)", "CST do ICMS",
                    "CFOP", "Natureza da operação", "Base do ICMS", "Alíquota do ICMS", "ICMS", "Base do ICMS ST",
                    "Alíquota ST", "ICMS ST", "Apuração do IPI", "CST do IPI", "Enquadramento do IPI", "Base do IPI",
                    "Alíquota do IPI", "IPI", "CST do PIS", "Base do PIS", "Alíquota do PIS (%)",
                    "Quantidade base do PIS", "Alíquota do PIS (R$)", "PIS", "CST da Cofins", "Base da Cofins",
                    "Alíquota da Cofins (%)", "Quantidade base da Cofins", "Alíquota da Cofins (R$)", "Cofins",
                    "Conta contábil", "Abatimento"),
            registro("C190", "Totais da nota por CST, CFOP e alíquota", "CST do ICMS", "CFOP", "Alíquota do ICMS",
                    "Valor da operação", "Base do ICMS", "ICMS", "Base do ICMS ST", "ICMS ST", "Redução da base",
                    "IPI", "Código da observação"),
            registro("C990", "Encerramento do bloco C", "Linhas do bloco"),
            registro("D001", "Abertura do bloco D (transporte e comunicação)", "Tem dados? (0 sim, 1 não)"),
            registro("D990", "Encerramento do bloco D", "Linhas do bloco"),
            registro("E001", "Abertura do bloco E (apuração)", "Tem dados? (0 sim, 1 não)"),
            registro("E100", "Período da apuração do ICMS", "Data inicial", "Data final"),
            registro("E110", "Apuração do ICMS próprio", "Total dos débitos", "Ajustes a débito dos documentos",
                    "Ajustes a débito da apuração", "Estornos de créditos", "Total dos créditos",
                    "Ajustes a crédito dos documentos", "Ajustes a crédito da apuração", "Estornos de débitos",
                    "Saldo credor anterior", "Saldo apurado", "Deduções", "ICMS a recolher",
                    "Saldo credor a transportar", "Débitos especiais"),
            registro("E990", "Encerramento do bloco E", "Linhas do bloco"),
            registro("G001", "Abertura do bloco G (ativo imobilizado)", "Tem dados? (0 sim, 1 não)"),
            registro("G990", "Encerramento do bloco G", "Linhas do bloco"),
            registro("H001", "Abertura do bloco H (inventário)", "Tem dados? (0 sim, 1 não)"),
            registro("H990", "Encerramento do bloco H", "Linhas do bloco"),
            registro("K001", "Abertura do bloco K (produção e estoque)", "Tem dados? (0 sim, 1 não)"),
            registro("K990", "Encerramento do bloco K", "Linhas do bloco"),
            registro("1001", "Abertura do bloco 1 (outras informações)", "Tem dados? (0 sim, 1 não)"),
            registro("1010", "Obrigatoriedade dos registros do bloco 1", "Exportação", "Créditos de ICMS controlados",
                    "Combustíveis", "Usina de açúcar ou álcool", "Valores agregados", "Energia elétrica",
                    "Vendas com cartão", "Documentos em papel", "Transporte aéreo", "GIAF 1", "GIAF 3", "GIAF 4",
                    "Ressarcimento ou complemento de ST"),
            registro("1990", "Encerramento do bloco 1", "Linhas do bloco"),
            registro("9001", "Abertura do bloco 9 (controle)", "Tem dados? (0 sim, 1 não)"),
            registro("9900", "Quantas linhas há de cada registro", "Registro", "Quantidade"),
            registro("9990", "Encerramento do bloco 9", "Linhas do bloco"),
            registro("9999", "Fim do arquivo", "Total de linhas"));

    private static Map.Entry<String, Registro> registro(String codigo, String titulo, String... campos) {
        return Map.entry(codigo, new Registro(titulo, campos));
    }

    /** A linha traduzida. Os valores precisam ser um para cada campo do registro. */
    static Sped.Linha traduzir(int numero, String codigo, String[] valores) {
        Registro registro = REGISTROS.get(codigo);
        if (registro.campos().length != valores.length) {
            throw new IllegalStateException("Registro " + codigo + " com " + valores.length + " campos.");
        }
        List<Sped.Campo> campos = new ArrayList<>(valores.length);
        for (int i = 0; i < valores.length; i++) {
            campos.add(new Sped.Campo(registro.campos()[i], valores[i]));
        }
        return new Sped.Linha(numero, codigo, registro.titulo(), campos);
    }

    private SpedRegistros() {}
}
