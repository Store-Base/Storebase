package com.storebase.config;

import com.storebase.model.Funcionario;
import com.storebase.repository.DadosExemploRepository;
import com.storebase.service.EmpresaService;
import com.storebase.service.FuncionarioService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Roda ao subir o servidor, depois do schema.sql. Cria o primeiro administrador a
 * partir das variaveis ADMIN_LOGIN e ADMIN_SENHA, porque nenhuma senha fica no
 * repositorio, e carrega os dados de exemplo quando DADOS_EXEMPLO=true.
 */
@Component
public class PreparacaoInicial implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PreparacaoInicial.class);

    @Autowired
    private FuncionarioService funcionarioService;

    @Autowired
    private EmpresaService empresaService;

    @Autowired
    private DadosExemploRepository dadosExemploRepository;

    @Value("${storebase.admin.nome}")
    private String nome;

    @Value("${storebase.admin.login}")
    private String login;

    @Value("${storebase.admin.senha}")
    private String senha;

    @Value("${storebase.dados-exemplo}")
    private boolean dadosExemplo;

    @Override
    public void run(ApplicationArguments args) {
        empresaService.atualizarEsquemas(); // antes de qualquer outra coisa que leia os dados delas
        funcionarioService.protegerSenhasEmTextoPuro();
        criarPrimeiroAdministrador();
        if (dadosExemplo) {
            dadosExemploRepository.carregar();
        }
    }

    /** Com um administrador ativo no banco, as variaveis sao ignoradas: elas nunca trocam uma senha. */
    private void criarPrimeiroAdministrador() {
        if (funcionarioService.existeAdministrador()) {
            return;
        }
        if (login.isBlank() || senha.isBlank()) {
            log.warn("Nenhum administrador cadastrado: ninguém consegue entrar. "
                    + "Defina ADMIN_LOGIN e ADMIN_SENHA e suba o servidor de novo.");
            return;
        }
        funcionarioService.cadastrar(new Funcionario(nome, "ADMINISTRADOR", login.trim(), senha));
        log.info("Administrador \"{}\" criado. Já pode remover a variável ADMIN_SENHA.", login.trim());
    }
}
