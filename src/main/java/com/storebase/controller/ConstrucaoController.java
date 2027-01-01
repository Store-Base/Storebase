package com.storebase.controller;

import com.storebase.model.Construcao.*;
import com.storebase.security.Acesso;
import com.storebase.service.ConstrucaoService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@Tag(name="Material de construção")
@RestController
@RequestMapping("/construcao")
public class ConstrucaoController {
    private static final String MATERIAIS=Acesso.CONSTRUCAO_MATERIAIS+" and "+Acesso.PRODUTOS;
    private static final String OBRAS=Acesso.CONSTRUCAO_OBRAS+" and "+Acesso.ORCAMENTOS;
    private final ConstrucaoService service;
    public ConstrucaoController(ConstrucaoService service){this.service=service;}
    @GetMapping("/materiais") @PreAuthorize(MATERIAIS)
    public List<ProdutoOpcao> materiais(){return service.materiais();}
    @PutMapping("/materiais/{id}") @PreAuthorize(MATERIAIS)
    public ProdutoOpcao configurar(@PathVariable int id,@RequestBody EntradaMaterial entrada){return service.configurar(id,entrada);}
    @GetMapping("/opcoes") @PreAuthorize(OBRAS)
    public Opcoes opcoes(){return service.opcoes();}
    @PostMapping("/simular") @PreAuthorize(OBRAS)
    public Calculo simular(@RequestBody EntradaItem entrada){return service.simular(entrada);}
    @GetMapping("/obras") @PreAuthorize(OBRAS)
    public List<Obra> obras(){return service.obras();}
    @GetMapping("/obras/{id}") @PreAuthorize(OBRAS)
    public Detalhe detalhe(@PathVariable int id){return service.detalhe(id);}
    @PostMapping("/obras") @PreAuthorize(OBRAS) @ResponseStatus(HttpStatus.CREATED)
    public Detalhe criar(@RequestBody EntradaObra entrada){return service.criar(entrada);}
    @PutMapping("/obras/{id}") @PreAuthorize(OBRAS)
    public Detalhe editar(@PathVariable int id,@RequestBody EntradaObra entrada){return service.editar(id,entrada);}
    @PostMapping("/obras/{id}/orcamento") @PreAuthorize(OBRAS)
    public Detalhe gerar(@PathVariable int id,@RequestBody Gerar entrada){return service.gerar(id,entrada);}
    @PostMapping("/obras/{id}/cancelar") @PreAuthorize(OBRAS)
    public Detalhe cancelar(@PathVariable int id,@RequestBody Cancelar entrada){return service.cancelar(id,entrada);}
}
