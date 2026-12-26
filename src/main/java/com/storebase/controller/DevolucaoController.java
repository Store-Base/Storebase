package com.storebase.controller;

import com.storebase.model.Devolucao;
import com.storebase.model.NotaFiscal;
import com.storebase.repository.NfceRepository;
import com.storebase.repository.NfeRepository;
import com.storebase.security.Acesso;
import com.storebase.service.DevolucaoService;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/devolucoes")
@PreAuthorize(Acesso.DEVOLUCOES)
public class DevolucaoController {

    @Autowired
    private DevolucaoService devolucaoService;

    @Autowired
    private NfceRepository nfceRepository;

    @Autowired
    private NfeRepository nfeRepository;

    @GetMapping
    public List<Devolucao> listar() {
        return devolucaoService.listar();
    }

    @GetMapping("/{id}")
    public Devolucao buscarPorId(@PathVariable int id) {
        return devolucaoService.buscarPorId(id);
    }

    @Operation(summary = "O pedido de venda de uma NFC-e ou NF-e de venda, pela chave de acesso")
    @GetMapping("/venda-da-chave/{chave}")
    public Map<String, Integer> vendaDaChave(@PathVariable String chave) {
        return Map.of("vendaId", nfceRepository.vendaDaChave(chave)
                .or(() -> nfeRepository.buscarPorChave(chave).map(NotaFiscal::vendaId))
                .orElseThrow(() -> new NoSuchElementException("Nenhum pedido de venda com essa chave")));
    }

    @Operation(summary = "Itens do pedido de venda que ainda podem ser devolvidos, com o valor pago em cada um")
    @GetMapping("/venda/{vendaId}")
    public Devolucao.Disponivel buscarDisponivel(@PathVariable int vendaId) {
        return devolucaoService.buscarDisponivel(vendaId);
    }

    @PostMapping
    public ResponseEntity<Devolucao> registrar(@RequestBody Devolucao.Pedido pedido, Authentication usuario) {
        return ResponseEntity.status(201)
                .body(devolucaoService.registrar(pedido, Integer.parseInt(usuario.getName())));
    }
}
