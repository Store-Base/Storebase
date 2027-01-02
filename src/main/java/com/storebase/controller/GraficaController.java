package com.storebase.controller;
import com.storebase.model.Grafica.*;
import com.storebase.security.Acesso;
import com.storebase.service.GraficaService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@Tag(name="Gráfica e personalizados")
@RestController @RequestMapping("/grafica")
public class GraficaController {
    private static final String PEDIDOS=Acesso.GRAFICA_PEDIDOS+" and "+Acesso.ORCAMENTOS;
    private final GraficaService service;
    public GraficaController(GraficaService service){this.service=service;}
    @GetMapping("/pedidos") @PreAuthorize(PEDIDOS)
    public List<Pedido> pedidos(){return service.pedidos();}
    @GetMapping("/opcoes") @PreAuthorize(PEDIDOS)
    public List<Opcao> opcoes(){return service.opcoes();}
    @GetMapping("/pedidos/{id}") @PreAuthorize(PEDIDOS)
    public Detalhe detalhe(@PathVariable int id){return service.detalhe(id);}
    @PostMapping("/pedidos") @PreAuthorize(PEDIDOS) @ResponseStatus(HttpStatus.CREATED)
    public Detalhe criar(@RequestBody Entrada e){return service.criar(e);}
    @PutMapping("/pedidos/{id}") @PreAuthorize(PEDIDOS)
    public Detalhe editar(@PathVariable int id,@RequestBody Entrada e){return service.editar(id,e);}
    @PutMapping("/pedidos/{id}/prazo") @PreAuthorize(PEDIDOS)
    public Detalhe prazo(@PathVariable int id,@RequestBody Prazo e){return service.reagendar(id,e);}
    @PostMapping("/pedidos/{id}/artes") @PreAuthorize(PEDIDOS) @ResponseStatus(HttpStatus.CREATED)
    public Detalhe arte(@PathVariable int id,@RequestBody NovaArte e){return service.submeter(id,e);}
    @PutMapping("/pedidos/{id}/artes/{arteId}/decisao") @PreAuthorize(PEDIDOS)
    public Detalhe decidir(@PathVariable int id,@PathVariable int arteId,@RequestBody Decisao e){return service.decidir(id,arteId,e);}
    @PostMapping("/pedidos/{id}/entregar") @PreAuthorize(PEDIDOS)
    public Detalhe entregar(@PathVariable int id,@RequestBody Acao e){return service.entregar(id,e);}
    @PostMapping("/pedidos/{id}/cancelar") @PreAuthorize(PEDIDOS)
    public Detalhe cancelar(@PathVariable int id,@RequestBody Acao e){return service.cancelar(id,e);}
    @GetMapping("/fila") @PreAuthorize(Acesso.GRAFICA_PRODUCAO)
    public List<Fila> fila(){return service.fila();}
    @PutMapping("/fila/{id}/status") @PreAuthorize(Acesso.GRAFICA_PRODUCAO)
    public Fila produzir(@PathVariable int id,@RequestBody Producao e){return service.produzir(id,e);}
}
