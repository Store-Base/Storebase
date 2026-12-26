package com.storebase.controller;

import com.storebase.model.Negocio.Consumo;
import com.storebase.model.Negocio.ContaLivre;
import com.storebase.model.Negocio.DataComercial;
import com.storebase.model.Negocio.Marco;
import com.storebase.model.Negocio.NovaLeitura;
import com.storebase.security.Acesso;
import com.storebase.service.NegocioService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** Contas de consumo, marcos do negocio e datas comerciais, cada um com a sua tela no acesso. */
@RestController
public class NegocioController {

    @Autowired
    private NegocioService negocio;

    @GetMapping("/consumo")
    @PreAuthorize(Acesso.CONTAS_CONSUMO)
    public List<Consumo> consumos() {
        return negocio.consumos();
    }

    @GetMapping("/consumo/contas-livres")
    @PreAuthorize(Acesso.CONTAS_CONSUMO)
    public List<ContaLivre> contasLivres() {
        return negocio.contasLivres();
    }

    @PostMapping("/consumo")
    @PreAuthorize(Acesso.CONTAS_CONSUMO)
    public ResponseEntity<Map<String, Integer>> cadastrarConsumo(@RequestBody Consumo consumo) {
        return criado(negocio.cadastrarConsumo(consumo));
    }

    @PutMapping("/consumo/{id}")
    @PreAuthorize(Acesso.CONTAS_CONSUMO)
    public void atualizarConsumo(@PathVariable int id, @RequestBody Consumo consumo) {
        negocio.atualizarConsumo(id, consumo);
    }

    @PostMapping("/consumo/{id}/leituras")
    @PreAuthorize(Acesso.CONTAS_CONSUMO)
    public ResponseEntity<Map<String, Integer>> lancar(@PathVariable int id, @RequestBody NovaLeitura leitura) {
        return criado(negocio.lancar(id, leitura));
    }

    @DeleteMapping("/consumo/leituras/{id}")
    @PreAuthorize(Acesso.CONTAS_CONSUMO)
    public void excluirLeitura(@PathVariable int id) {
        negocio.excluirLeitura(id);
    }

    @GetMapping("/marcos")
    @PreAuthorize(Acesso.MARCOS)
    public List<Marco> marcos() {
        return negocio.marcos();
    }

    @PostMapping("/marcos")
    @PreAuthorize(Acesso.MARCOS)
    public ResponseEntity<Map<String, Integer>> cadastrarMarco(@RequestBody Marco marco) {
        return criado(negocio.cadastrarMarco(marco));
    }

    @DeleteMapping("/marcos/{id}")
    @PreAuthorize(Acesso.MARCOS)
    public void excluirMarco(@PathVariable int id) {
        negocio.excluirMarco(id);
    }

    @GetMapping("/datas-comerciais")
    @PreAuthorize(Acesso.DATAS_COMERCIAIS)
    public List<DataComercial> datas() {
        return negocio.datas();
    }

    @PostMapping("/datas-comerciais")
    @PreAuthorize(Acesso.DATAS_COMERCIAIS)
    public ResponseEntity<Map<String, Integer>> cadastrarData(@RequestBody DataComercial data) {
        return criado(negocio.cadastrarData(data));
    }

    @PutMapping("/datas-comerciais/{id}")
    @PreAuthorize(Acesso.DATAS_COMERCIAIS)
    public void atualizarData(@PathVariable int id, @RequestBody DataComercial data) {
        negocio.atualizarData(id, data);
    }

    @DeleteMapping("/datas-comerciais/{id}")
    @PreAuthorize(Acesso.DATAS_COMERCIAIS)
    public void excluirData(@PathVariable int id) {
        negocio.excluirData(id);
    }

    @PostMapping("/datas-comerciais/{id}/preparar")
    @PreAuthorize(Acesso.DATAS_COMERCIAIS)
    public Map<String, Integer> preparar(@PathVariable int id) {
        return Map.of("tarefa", negocio.preparar(id));
    }

    private static ResponseEntity<Map<String, Integer>> criado(int id) {
        return ResponseEntity.status(201).body(Map.of("id", id));
    }
}
