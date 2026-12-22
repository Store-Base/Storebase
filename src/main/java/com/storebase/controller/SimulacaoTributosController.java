package com.storebase.controller;

import com.storebase.model.CodigosVenda;
import com.storebase.model.ConfiguracaoTributaria;
import com.storebase.model.SimulacaoEntrada;
import com.storebase.model.SimulacaoTributos;
import com.storebase.service.CodigosFiscaisService;
import com.storebase.service.SimulacaoTributosService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/** Liga e desliga o calculo dos impostos, simula os da venda e confere o CFOP e o CST. */
@RestController
@RequestMapping("/tributos")
public class SimulacaoTributosController {

    private static final String EXEMPLO_ENTRADA = """
            {"clienteId": 1, "entrega": false, "desconto": 10.00,
             "itens": [{"produtoId": 1, "quantidade": 2, "precoUnitario": 55.00}]}""";
    // Codigos e aliquotas ficticios (D20).
    private static final String EXEMPLO_SAIDA = """
            {"reformaAtiva": true,
             "itens": [{"produtoId": 1, "nomeProduto": "Produto de exemplo", "ncm": "12345678",
               "cstIbsCbs": "999", "cClassTrib": "999001", "cfop": "5102", "cstIcms": "00", "cstIpi": null, "valor": 100.00,
               "tributos": {"baseCalculo": 100.00, "aliqCbs": 5.0000, "aliqIbsUf": 2.0000, "aliqIbsMun": 1.0000,
                 "valorCbs": 5.00, "valorIbsUf": 2.00, "valorIbsMun": 1.00, "valorIs": 0.00,
                 "valorIcms": 0.00, "valorIpi": 0.00, "totalTributos": 8.00,
                 "valorIcmsSt": 0.00, "valorSomado": 8.00, "somados": ["CBS", "IBS"]}}],
             "totais": {"valorProdutos": 100.00, "valorCbs": 5.00, "valorIbsUf": 2.00, "valorIbsMun": 1.00,
               "valorIs": 0.00, "valorIcms": 0.00, "valorIcmsSt": 0.00, "valorIpi": 0.00, "totalReforma": 8.00,
               "totalLegado": 0.00, "totalSomado": 8.00, "totalComTributos": 108.00, "somados": ["CBS", "IBS"]},
             "avisos": [], "inicioCobranca": null}""";

    @Autowired
    private SimulacaoTributosService simulacaoService;

    @Autowired
    private CodigosFiscaisService codigosService;

    @GetMapping("/configuracao")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR','VENDEDOR')")
    public ConfiguracaoTributaria buscarConfiguracao() {
        return simulacaoService.buscarConfiguracao();
    }

    @PutMapping("/configuracao")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<Void> salvarConfiguracao(@RequestBody ConfiguracaoTributaria configuracao) {
        simulacaoService.salvarConfiguracao(configuracao);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "CFOP e CST que os produtos da loja podem ter",
            description = "Conforme o regime tributario da loja. Vem vazio enquanto os dados dela nao foram cadastrados.")
    @GetMapping("/codigos")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR','VENDEDOR','GERENTE_ESTOQUE')")
    public CodigosVenda listarCodigos() {
        return codigosService.listar();
    }

    @Operation(summary = "Confere o CFOP e o CST de cada item de uma venda ainda aberta",
            description = "Sem os codigos, sugere os do produto. O item com erro bloqueia a venda.")
    @PostMapping("/codigos")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR','VENDEDOR')")
    public CodigosVenda conferirCodigos(@RequestBody SimulacaoEntrada entrada) {
        return codigosService.conferir(entrada);
    }

    @Operation(summary = "Simula os tributos de uma venda, sem gravar nada",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
                    mediaType = "application/json", examples = @ExampleObject(EXEMPLO_ENTRADA))),
            responses = @ApiResponse(responseCode = "200", description = "Tributos por item, totais e avisos",
                    content = @Content(mediaType = "application/json", examples = @ExampleObject(EXEMPLO_SAIDA))))
    @PostMapping("/simular")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR','VENDEDOR')")
    public SimulacaoTributos simular(@RequestBody SimulacaoEntrada entrada) {
        return simulacaoService.simular(entrada);
    }
}
