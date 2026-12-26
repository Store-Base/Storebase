package com.storebase.controller;

import com.storebase.model.Agendados.PastaContador;
import com.storebase.security.Acesso;
import com.storebase.service.AgendadosService;
import com.storebase.service.ContatoService;
import com.storebase.service.PacoteContadorService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

/** O que sai do sistema em arquivo: contatos para o celular e o pacote do contador. */
@RestController
public class ExportacaoController {

    @Autowired
    private ContatoService contatos;

    @Autowired
    private PacoteContadorService pacote;

    @Autowired
    private AgendadosService agendados;

    @GetMapping("/contatos/cliente/{id}")
    @PreAuthorize(Acesso.CLIENTES)
    public ResponseEntity<byte[]> cliente(@PathVariable int id) {
        return vcard(contatos.deCliente(id));
    }

    @GetMapping("/contatos/fornecedor/{id}")
    @PreAuthorize(Acesso.FORNECEDORES)
    public ResponseEntity<byte[]> fornecedor(@PathVariable int id) {
        return vcard(contatos.deFornecedor(id));
    }

    @GetMapping("/contatos/quantos")
    @PreAuthorize(Acesso.EXPORTAR_CONTATOS)
    public ContatoService.Quantos quantos() {
        return contatos.quantos();
    }

    @PostMapping("/contatos/exportar")
    @PreAuthorize(Acesso.EXPORTAR_CONTATOS)
    public ResponseEntity<byte[]> exportar(@RequestBody ContatoService.Pedido pedido, Authentication usuario) {
        return vcard(contatos.exportar(pedido, Integer.parseInt(usuario.getName())));
    }

    @PostMapping("/pacote-contador")
    @PreAuthorize(Acesso.PACOTE_CONTADOR)
    public ResponseEntity<byte[]> pacote(@RequestBody PacoteContadorService.Pedido pedido, Authentication usuario) {
        return arquivo(pacote.montar(pedido, Integer.parseInt(usuario.getName())), "application/zip",
                "contador.zip");
    }

    @GetMapping("/pacote-contador/pasta")
    @PreAuthorize(Acesso.PACOTE_CONTADOR)
    public PastaContador pasta() {
        return agendados.pastaContador();
    }

    /** Quem grava no disco e o servidor: escolher a pasta e so do administrador. */
    @PutMapping("/pacote-contador/pasta")
    @PreAuthorize(Acesso.ADMINISTRADOR)
    public void salvarPasta(@RequestBody PastaContador pasta) {
        agendados.salvarPastaContador(pasta);
    }

    private static ResponseEntity<byte[]> vcard(String texto) {
        return arquivo(texto.getBytes(StandardCharsets.UTF_8), "text/vcard;charset=UTF-8", "contatos.vcf");
    }

    private static ResponseEntity<byte[]> arquivo(byte[] bytes, String tipo, String nome) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(tipo))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + nome + "\"").body(bytes);
    }
}
