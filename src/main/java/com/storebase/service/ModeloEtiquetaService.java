package com.storebase.service;

import com.storebase.model.ModeloEtiqueta;
import com.storebase.model.ModeloEtiqueta.Folha;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.ModeloEtiquetaRepository;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
public class ModeloEtiquetaService {

    private static final BigDecimal LARGURA_A4 = new BigDecimal("210");
    private static final BigDecimal ALTURA_A4 = new BigDecimal("297");

    @Autowired
    private LixeiraService lixeira;

    @Autowired
    private ModeloEtiquetaRepository modeloRepository;

    @Autowired
    private AuditoriaService auditoria;

    public List<ModeloEtiqueta> listar() {
        return modeloRepository.listar();
    }

    @Transactional
    public int cadastrar(ModeloEtiqueta modelo) {
        int id = modeloRepository.inserir(conferir(modelo));
        auditoria.registrarCadastro(Entidade.MODELO_ETIQUETA, id);
        return id;
    }

    @Transactional
    public void atualizar(int id, ModeloEtiqueta modelo) {
        buscar(id);
        ModeloEtiqueta conferido = conferir(modelo);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.MODELO_ETIQUETA, id);
        modeloRepository.atualizar(id, conferido);
        auditoria.registrar(antes);
    }

    @Transactional
    public void excluir(int id) {
        buscar(id);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.MODELO_ETIQUETA, id);
        lixeira.guardar(Entidade.MODELO_ETIQUETA, id);
        modeloRepository.excluir(id);
        auditoria.registrar(antes);
    }

    private void buscar(int id) {
        modeloRepository.buscarPorId(id)
                .orElseThrow(() -> new IllegalArgumentException("Modelo de etiqueta não encontrado com id: " + id));
    }

    private static ModeloEtiqueta conferir(ModeloEtiqueta m) {
        String nome = TextoUtil.limitar(m.nome(), 60);
        if (nome == null) {
            throw new IllegalArgumentException("Informe o nome do modelo.");
        }
        if (m.folha() == null) {
            throw new IllegalArgumentException("Escolha o tipo de papel.");
        }
        BigDecimal largura = medida(m.largura(), "A largura", 20, 210);
        BigDecimal altura = medida(m.altura(), "A altura", 10, 297);
        int colunas = inteiro(m.colunas(), "O número de colunas", 1, 10);
        int linhas = m.folha() == Folha.ROLO ? 1 : inteiro(m.linhas(), "O número de linhas", 1, 30);
        BigDecimal superior = medida(m.margemSuperior(), "A margem de cima", 0, 50);
        BigDecimal esquerda = medida(m.margemEsquerda(), "A margem da esquerda", 0, 50);
        BigDecimal horizontal = medida(m.espacoHorizontal(), "O espaço entre colunas", 0, 20);
        BigDecimal vertical = medida(m.espacoVertical(), "O espaço entre linhas", 0, 20);
        if (m.folha() == Folha.A4 && (total(largura, colunas, horizontal, esquerda).compareTo(LARGURA_A4) > 0
                || total(altura, linhas, vertical, superior).compareTo(ALTURA_A4) > 0)) {
            throw new IllegalArgumentException("As etiquetas não cabem na folha A4 (210 x 297 mm). "
                    + "Diminua o tamanho, as margens ou a quantidade.");
        }
        if (!m.mostrarNome() && !m.mostrarPreco() && !m.mostrarBarras() && !m.mostrarCodigo()) {
            throw new IllegalArgumentException("Deixe ao menos o nome, o preço, o código ou as barras na etiqueta.");
        }
        return new ModeloEtiqueta(m.id(), nome, m.folha(), largura, altura, colunas, linhas, superior, esquerda,
                horizontal, vertical, inteiro(m.fonte(), "O tamanho da letra", 5, 24), m.mostrarLoja(),
                m.mostrarNome(), m.mostrarMarca(), m.mostrarPreco(), m.mostrarBarras(), m.mostrarCodigo(),
                TextoUtil.limitar(m.texto(), 60), m.mostrarLocalizacao());
    }

    private static BigDecimal total(BigDecimal tamanho, int quantidade, BigDecimal espaco, BigDecimal margem) {
        return tamanho.multiply(BigDecimal.valueOf(quantidade))
                .add(espaco.multiply(BigDecimal.valueOf(quantidade - 1L))).add(margem);
    }

    private static BigDecimal medida(BigDecimal valor, String nome, int minimo, int maximo) {
        BigDecimal medida = valor == null ? BigDecimal.ZERO : valor;
        if (medida.compareTo(BigDecimal.valueOf(minimo)) < 0 || medida.compareTo(BigDecimal.valueOf(maximo)) > 0) {
            throw new IllegalArgumentException(nome + " deve ficar entre " + minimo + " e " + maximo + " mm.");
        }
        return medida.setScale(1, RoundingMode.HALF_UP);
    }

    private static int inteiro(Integer valor, String nome, int minimo, int maximo) {
        if (valor == null || valor < minimo || valor > maximo) {
            throw new IllegalArgumentException(nome + " deve ficar entre " + minimo + " e " + maximo + ".");
        }
        return valor;
    }
}
