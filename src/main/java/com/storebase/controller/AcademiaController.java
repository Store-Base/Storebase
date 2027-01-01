package com.storebase.controller;

import com.storebase.model.Academia.*;
import com.storebase.security.Acesso;
import com.storebase.service.AcademiaService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;

@Tag(name="Academia")
@RestController
@RequestMapping("/academia")
public class AcademiaController {
    private final AcademiaService service;
    private static final String ALUNOS=Acesso.ASSINATURAS+" and "+Acesso.ACADEMIA_ALUNOS;
    private static final String AULAS=Acesso.ASSINATURAS+" and "+Acesso.ACADEMIA_AULAS;
    public AcademiaController(AcademiaService service){this.service=service;}
    @GetMapping("/alunos") @PreAuthorize(ALUNOS)
    public List<Aluno> alunos(){return service.alunos();}
    @GetMapping("/assinaturas") @PreAuthorize(ALUNOS)
    public List<AssinaturaOpcao> opcoes(){return service.opcoes();}
    @PostMapping("/alunos") @PreAuthorize(ALUNOS) @ResponseStatus(HttpStatus.CREATED)
    public Aluno matricular(@RequestBody EntradaAluno e){return service.matricular(e);}
    @PutMapping("/alunos/{id}") @PreAuthorize(ALUNOS)
    public Aluno editar(@PathVariable int id,@RequestBody EditarAluno e){return service.editar(id,e);}
    @PostMapping("/alunos/{id}/entrada") @PreAuthorize(ALUNOS) @ResponseStatus(HttpStatus.CREATED)
    public Presenca entrar(@PathVariable int id){return service.entrar(id);}
    @GetMapping("/frequencia") @PreAuthorize(ALUNOS)
    public List<Presenca> frequencia(@RequestParam LocalDate inicio,@RequestParam LocalDate fim,@RequestParam(required=false) Integer alunoId){return service.frequencia(inicio,fim,alunoId);}
    @PostMapping("/frequencia/{id}/estorno") @PreAuthorize(ALUNOS)
    public Presenca estornar(@PathVariable int id,@RequestBody Motivo e){return service.estornar(id,e);}
    @GetMapping("/aulas/opcoes") @PreAuthorize(AULAS)
    public OpcoesAulas opcoesAulas(){return service.opcoesAulas();}
    @GetMapping("/aulas") @PreAuthorize(AULAS)
    public List<Turma> aulas(@RequestParam LocalDate inicio,@RequestParam LocalDate fim){return service.aulas(inicio,fim);}
    @PostMapping("/aulas") @PreAuthorize(AULAS) @ResponseStatus(HttpStatus.CREATED)
    public Turma aula(@RequestBody EntradaAula e){return service.criarAula(e);}
    @PutMapping("/aulas/{id}") @PreAuthorize(AULAS)
    public Turma editarAula(@PathVariable int id,@RequestBody EditarAula e){return service.editarAula(id,e);}
    @PutMapping("/aulas/{id}/status") @PreAuthorize(AULAS)
    public Turma moverAula(@PathVariable int id,@RequestBody AlterarAula e){return service.moverAula(id,e);}
    @PostMapping("/aulas/{id}/reservas") @PreAuthorize(AULAS) @ResponseStatus(HttpStatus.CREATED)
    public Turma reservar(@PathVariable int id,@RequestBody EntradaReserva e){return service.reservar(id,e);}
    @PutMapping("/aulas/{id}/reservas/{reservaId}") @PreAuthorize(AULAS)
    public Turma moverReserva(@PathVariable int id,@PathVariable int reservaId,@RequestBody AlterarReserva e){return service.moverReserva(id,reservaId,e);}
}
