package com.storebase.controller;

import com.storebase.model.Danfe;
import com.storebase.model.NotaFiscal;
import com.storebase.security.Acesso;
import com.storebase.service.CentralNotasService;
import com.storebase.service.EventoFiscalService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Central de notas: as emitidas e as recebidas, os eventos, as series e a inutilizacao. */
@RestController
@RequestMapping("/notas")
@PreAuthorize(Acesso.NOTAS_FISCAIS)
public class CentralNotasController {

    @Autowired
    private CentralNotasService centralService;
    @Autowired
    private EventoFiscalService eventoService;

    public record Texto(String texto) {
    }

    @GetMapping
    public List<NotaFiscal.Resumo> listar(CentralNotasService.Filtro filtro) {
        return centralService.listar(filtro);
    }

    @GetMapping("/{origem}/{id}/xml")
    public ResponseEntity<String> xml(@PathVariable String origem, @PathVariable int id) {
        String nome = "nota-" + origem.replaceAll("[^A-Za-z]", "").toLowerCase() + "-" + id + ".xml";
        return NfeController.arquivo(centralService.xml(origem, id), nome);
    }

    @GetMapping("/{origem}/{id}/danfe")
    public Danfe danfe(@PathVariable String origem, @PathVariable int id) {
        return centralService.danfe(origem, id);
    }

    @PostMapping("/{chave}/cancelar")
    public ResponseEntity<Void> cancelar(@PathVariable String chave, @RequestBody Texto pedido,
                                         Authentication usuario) {
        eventoService.cancelar(chave, pedido.texto(), Integer.parseInt(usuario.getName()));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{chave}/correcao")
    public ResponseEntity<Void> corrigir(@PathVariable String chave, @RequestBody Texto pedido,
                                         Authentication usuario) {
        eventoService.corrigir(chave, pedido.texto(), Integer.parseInt(usuario.getName()));
        return ResponseEntity.status(201).build();
    }

    @GetMapping("/eventos/{id}/xml")
    public ResponseEntity<String> xmlDoEvento(@PathVariable int id) {
        return NfeController.arquivo(eventoService.xmlDoEvento(id), "evento-" + id + ".xml");
    }

    @GetMapping("/series")
    public List<NotaFiscal.Serie> series() {
        return eventoService.series();
    }

    @GetMapping("/inutilizacoes")
    public List<NotaFiscal.Inutilizacao> inutilizacoes() {
        return eventoService.inutilizacoes();
    }

    @PostMapping("/inutilizacoes")
    public ResponseEntity<Void> inutilizar(@RequestBody EventoFiscalService.Inutilizar pedido,
                                           Authentication usuario) {
        eventoService.inutilizar(pedido, Integer.parseInt(usuario.getName()));
        return ResponseEntity.status(201).build();
    }

    @GetMapping("/inutilizacoes/{id}/xml")
    public ResponseEntity<String> xmlDaInutilizacao(@PathVariable int id) {
        return NfeController.arquivo(eventoService.xmlDaInutilizacao(id), "inutilizacao-" + id + ".xml");
    }
}
