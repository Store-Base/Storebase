package com.storebase.service;

import com.storebase.integracao.ClienteHttp;
import com.storebase.model.Integracoes.Empresa;
import com.storebase.util.DocumentoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

import java.util.Locale;
import java.util.Map;

/** Consulta um CNPJ na BrasilAPI. Nada e gravado: quem salva o cadastro confere e salva. */
@Service
public class CnpjService {

    @Value("${storebase.brasilapi.url:https://brasilapi.com.br}")
    private String endereco;

    @Autowired
    private ClienteHttp http;

    @Autowired
    private IntegracoesService integracoes;

    public Empresa consultar(String informado) {
        IntegracoesService.exigir(integracoes.chaves().cnpj(), "A busca por CNPJ");
        String cnpj = informado == null ? "" : informado.replaceAll("[^0-9A-Za-z]", "").toUpperCase(Locale.ROOT);
        // O formato tambem protege o endereco chamado: so letras e numeros entram nele.
        if (cnpj.length() != 14 || !DocumentoUtil.valido(cnpj)) {
            throw new IllegalArgumentException("CNPJ inválido. Confira os caracteres digitados.");
        }
        JsonNode r;
        try {
            r = http.enviar("BrasilAPI", "GET", endereco + "/api/cnpj/v1/" + cnpj,
                    Map.of("Accept", "application/json"), null);
        } catch (ClienteHttp.Falha e) {
            if (e.status() == 404) {
                throw new IllegalArgumentException("CNPJ não encontrado na base consultada. Preencha à mão.");
            }
            throw new IllegalArgumentException(e.getMessage() + " O cadastro pode ser preenchido à mão.");
        }
        String logradouro = (texto(r, "descricao_tipo_de_logradouro") + " " + texto(r, "logradouro")).strip();
        String telefone = texto(r, "ddd_telefone_1").replaceAll("\\D", "");
        return new Empresa(cnpj, texto(r, "razao_social"), texto(r, "nome_fantasia"),
                texto(r, "descricao_situacao_cadastral"), texto(r, "cep").replaceAll("\\D", ""), logradouro,
                texto(r, "numero"), texto(r, "complemento"), texto(r, "bairro"), texto(r, "municipio"),
                texto(r, "uf"), texto(r, "codigo_municipio_ibge"), telefone,
                texto(r, "email").toLowerCase(Locale.ROOT));
    }

    /** A base manda numeros e nulos em alguns campos. */
    private static String texto(JsonNode resposta, String campo) {
        JsonNode no = resposta.path(campo);
        return no.isNull() || no.isMissingNode() ? "" : no.asString("").strip();
    }
}
