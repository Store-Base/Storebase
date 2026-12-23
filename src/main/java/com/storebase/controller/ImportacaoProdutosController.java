package com.storebase.controller;

import com.storebase.security.Acesso;
import com.storebase.service.ImportacaoProdutosService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/importacao-produtos")
@PreAuthorize(Acesso.IMPORTACAO_PRODUTOS)
public class ImportacaoProdutosController {

    @Autowired
    private ImportacaoProdutosService importacaoService;

    @PostMapping("/previa")
    public List<ImportacaoProdutosService.Resultado> previa(@RequestBody ImportacaoProdutosService.Pedido pedido) {
        return importacaoService.simular(pedido);
    }

    @PostMapping
    public List<ImportacaoProdutosService.Resultado> importar(@RequestBody ImportacaoProdutosService.Pedido pedido) {
        return importacaoService.importar(pedido);
    }
}
