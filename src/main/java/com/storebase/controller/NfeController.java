package com.storebase.controller;

import com.storebase.model.Danfe;
import com.storebase.model.Difal;
import com.storebase.model.NotaFiscal;
import com.storebase.security.Acesso;
import com.storebase.service.CentralNotasService;
import com.storebase.service.DifalService;
import com.storebase.service.NfeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** A emissao da NF-e, da venda e das devolucoes. Sem nota, as buscas respondem 204. */
@RestController
public class NfeController {

    @Autowired
    private NfeService nfeService;
    @Autowired
    private CentralNotasService centralService;
    @Autowired
    private DifalService difalService;

    @GetMapping("/nfe/configuracao")
    @PreAuthorize(Acesso.VENDER + " or " + Acesso.CONFIGURACOES + " or " + Acesso.NOTAS_FISCAIS)
    public NotaFiscal.Configuracao configuracao() {
        return nfeService.configuracao();
    }

    @PutMapping("/nfe/configuracao")
    @PreAuthorize(Acesso.CONFIGURACOES)
    public ResponseEntity<Void> salvar(@RequestBody NotaFiscal.Configuracao configuracao) {
        nfeService.salvarConfiguracao(configuracao);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/nfe/aliquotas-uf")
    @PreAuthorize(Acesso.CONFIGURACOES)
    public List<Difal.Aliquota> aliquotas() {
        return difalService.listar();
    }

    @PutMapping("/nfe/aliquotas-uf")
    @PreAuthorize(Acesso.CONFIGURACOES)
    public ResponseEntity<Void> salvarAliquota(@RequestBody Difal.Aliquota aliquota) {
        difalService.salvar(aliquota);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/nfe/aliquotas-uf/{uf}/{ncm}")
    @PreAuthorize(Acesso.CONFIGURACOES)
    public ResponseEntity<Void> excluirAliquota(@PathVariable String uf, @PathVariable String ncm) {
        difalService.excluir(uf, ncm);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/nfe/difal")
    @PreAuthorize(Acesso.NOTAS_FISCAIS)
    public List<Difal.Resumo> resumoDifal(@RequestParam LocalDate inicio, @RequestParam LocalDate fim) {
        return nfeService.resumoDifal(inicio, fim);
    }

    @GetMapping("/vendas/{id}/nota-revisao")
    @PreAuthorize(Acesso.EMITIR_DA_VENDA)
    public List<NotaFiscal.Pendencia> revisar(@PathVariable int id, @RequestParam(defaultValue = "65") int modelo,
                                              @RequestParam(required = false) Integer clienteId,
                                              @RequestParam(defaultValue = "false") boolean retirada) {
        return nfeService.revisar(id, modelo, clienteId, retirada);
    }

    @PostMapping("/vendas/{id}/nfe")
    @PreAuthorize(Acesso.EMITIR_DA_VENDA)
    public ResponseEntity<NotaFiscal> emitir(@PathVariable int id,
                                             @RequestBody(required = false) NotaFiscal.Emissao emissao,
                                             Authentication usuario) {
        return ResponseEntity.status(201)
                .body(nfeService.emitirDaVenda(id, emissao, Integer.parseInt(usuario.getName())));
    }

    @GetMapping("/vendas/{id}/nfe")
    @PreAuthorize(Acesso.LER_VENDA)
    public ResponseEntity<NotaFiscal> daVenda(@PathVariable int id) {
        return talvez(nfeService.buscarDaVenda(id));
    }

    @PostMapping("/devolucoes/{id}/nfe")
    @PreAuthorize(Acesso.DEVOLUCOES)
    public ResponseEntity<NotaFiscal> emitirDaDevolucao(@PathVariable int id,
                                                        @RequestBody(required = false) NotaFiscal.Emissao emissao,
                                                        Authentication usuario) {
        return ResponseEntity.status(201)
                .body(nfeService.emitirDevolucaoCliente(id, emissao, Integer.parseInt(usuario.getName())));
    }

    @GetMapping("/devolucoes/{id}/nfe")
    @PreAuthorize(Acesso.DEVOLUCOES)
    public ResponseEntity<NotaFiscal> daDevolucao(@PathVariable int id) {
        return talvez(nfeService.buscarDaDevolucao(id));
    }

    @PostMapping("/devolucoes-fornecedor/{id}/nfe")
    @PreAuthorize(Acesso.DEVOLUCAO_FORNECEDOR)
    public ResponseEntity<NotaFiscal> emitirAoFornecedor(@PathVariable int id,
                                                         @RequestBody(required = false) NotaFiscal.Emissao emissao,
                                                         Authentication usuario) {
        return ResponseEntity.status(201)
                .body(nfeService.emitirDevolucaoFornecedor(id, emissao, Integer.parseInt(usuario.getName())));
    }

    @GetMapping("/devolucoes-fornecedor/{id}/nfe")
    @PreAuthorize(Acesso.DEVOLUCAO_FORNECEDOR)
    public ResponseEntity<NotaFiscal> daDevolucaoAoFornecedor(@PathVariable int id) {
        return talvez(nfeService.buscarDaDevolucaoFornecedor(id));
    }

    @GetMapping("/nfe/{id}/danfe")
    @PreAuthorize(Acesso.LER_NFE)
    public Danfe danfe(@PathVariable int id) {
        return centralService.danfe("NFE", id);
    }

    @GetMapping("/nfe/{id}/xml")
    @PreAuthorize(Acesso.LER_NFE)
    public ResponseEntity<String> xml(@PathVariable int id) {
        NotaFiscal nota = nfeService.buscar(id);
        return arquivo(nota.xml(), nota.chave() + "-procNFe.xml");
    }

    static ResponseEntity<String> arquivo(String xml, String nome) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_XML)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + nome + "\"").body(xml);
    }

    private static ResponseEntity<NotaFiscal> talvez(Optional<NotaFiscal> nota) {
        return nota.map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }
}
