package com.storebase.controller;

import com.storebase.model.RecursosVenda;
import com.storebase.security.Acesso;
import com.storebase.service.RecursosVendaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/** A tela virada para o cliente. So o que ela mostra alem do pedido que o caixa envia pelo proprio navegador. */
@RestController
@RequestMapping("/segunda-tela")
@PreAuthorize(Acesso.SEGUNDA_TELA)
public class SegundaTelaController {

    @Autowired
    private RecursosVendaService recursosService;

    public record Aparencia(boolean ligada, String mensagem, boolean foto) {
    }

    @GetMapping
    public Aparencia aparencia() {
        RecursosVenda recursos = recursosService.buscar();
        return new Aparencia(recursos.telaCliente(), recursos.mensagemTelaCliente(), recursos.fotoTelaCliente());
    }
}
