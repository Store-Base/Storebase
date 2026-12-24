package com.storebase.service;

import com.storebase.model.Emitente;
import com.storebase.model.Empresa;
import com.storebase.model.ModeloDocumento;
import com.storebase.model.ModeloDocumento.Textos;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.EmitenteRepository;
import com.storebase.repository.EmpresaRepository;
import com.storebase.repository.ModeloDocumentoRepository;
import com.storebase.util.Contexto;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** Personalizacao do comprovante e do orcamento. O PDF e desenhado na tela, com estas escolhas. */
@Service
public class ModeloDocumentoService {

    private static final Pattern COR = Pattern.compile("#[0-9a-fA-F]{6}");
    private static final Pattern IMAGEM = Pattern.compile("data:image/(png|jpeg);base64,([A-Za-z0-9+/]+={0,2})");
    private static final int MAXIMO_DO_LOGO = 400 * 1024;

    @Autowired
    private ModeloDocumentoRepository repository;

    @Autowired
    private EmitenteRepository emitenteRepository;

    @Autowired
    private EmpresaRepository empresaRepository;

    @Autowired
    private AuditoriaService auditoria;

    public ModeloDocumento.Situacao buscar() {
        String nomeEmpresa = emitenteRepository.buscar().map(Emitente::razaoSocial)
                .or(() -> empresaRepository.buscar(Contexto.empresa()).map(Empresa::nome))
                .orElse("StoreBase");
        return new ModeloDocumento.Situacao(repository.buscar().orElse(ModeloDocumento.PADRAO),
                ModeloDocumento.PADRAO, nomeEmpresa);
    }

    @Transactional
    public void salvar(ModeloDocumento modelo) {
        ModeloDocumento conferido = conferir(modelo);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.MODELO_DOCUMENTO, 1);
        repository.salvar(conferido);
        auditoria.registrar(antes);
    }

    private static ModeloDocumento conferir(ModeloDocumento m) {
        if (m == null) {
            throw new IllegalArgumentException("Informe o modelo.");
        }
        int altura = m.alturaLogo() == null ? ModeloDocumento.PADRAO.alturaLogo() : m.alturaLogo();
        if (altura < 8 || altura > 40) {
            throw new IllegalArgumentException("A altura do logo vai de 8 a 40 mm.");
        }
        return new ModeloDocumento(texto(m.nome(), 80, "O nome"), texto(m.dados(), 300, "Os dados do cabeçalho"),
                conferirLogo(m.logo()), umDe(m.posicaoLogo(), "posição do logo", "ESQUERDA", "CENTRO"), altura,
                cor(m.corPrincipal()), cor(m.corTexto()),
                umDe(m.fonte(), "fonte", "helvetica", "times", "courier"),
                umDe(m.letra(), "tamanho da letra", "PEQUENA", "NORMAL", "GRANDE"),
                umDe(m.papel(), "papel", "A4", "A5", "BOBINA_80", "BOBINA_58"),
                umDe(m.estiloTabela(), "estilo da tabela", "LISTRADA", "GRADE", "SIMPLES"),
                ordem(m.blocos()), ocultos(m.ocultos()), textos(m.comprovante()), textos(m.orcamento()));
    }

    private static Textos textos(Textos textos) {
        if (textos == null) {
            return new Textos("", "", "");
        }
        return new Textos(texto(textos.titulo(), 60, "O título"), texto(textos.mensagem(), 500, "A mensagem"),
                texto(textos.rodape(), 200, "O rodapé"));
    }

    private static String texto(String texto, int maximo, String qual) {
        String limpo = texto == null ? "" : texto.strip();
        if (limpo.length() > maximo) {
            throw new IllegalArgumentException(qual + " passa de " + maximo + " caracteres.");
        }
        return limpo;
    }

    private static String cor(String cor) {
        if (cor == null || !COR.matcher(cor).matches()) {
            throw new IllegalArgumentException("Cor inválida.");
        }
        return cor.toLowerCase();
    }

    private static String umDe(String escolha, String qual, String... validos) {
        if (escolha == null || !List.of(validos).contains(escolha)) {
            throw new IllegalArgumentException("Escolha inválida: " + qual + ".");
        }
        return escolha;
    }

    /** Todo bloco aparece uma vez: os que faltarem vao para o fim. */
    private static List<String> ordem(List<String> blocos) {
        Set<String> ordem = new LinkedHashSet<>(blocos == null ? List.of() : blocos);
        ordem.retainAll(ModeloDocumento.BLOCOS);
        ordem.addAll(ModeloDocumento.BLOCOS);
        return new ArrayList<>(ordem);
    }

    private static List<String> ocultos(List<String> ocultos) {
        if (ocultos == null) {
            return List.of();
        }
        return ModeloDocumento.OCULTAVEIS.stream().filter(ocultos::contains).toList();
    }

    private static String conferirLogo(String logo) {
        if (logo == null || logo.isBlank()) {
            return null;
        }
        String invalido = "O logo precisa ser uma imagem PNG ou JPEG.";
        var partes = IMAGEM.matcher(logo);
        if (!partes.matches()) {
            throw new IllegalArgumentException(invalido);
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(partes.group(2));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(invalido);
        }
        if (bytes.length > MAXIMO_DO_LOGO) {
            throw new IllegalArgumentException("O logo é grande demais. Use uma imagem menor.");
        }
        boolean png = bytes.length > 8 && bytes[0] == (byte) 0x89 && bytes[1] == 'P' && bytes[2] == 'N';
        boolean jpeg = bytes.length > 3 && bytes[0] == (byte) 0xFF && bytes[1] == (byte) 0xD8;
        if (!png && !jpeg) {
            throw new IllegalArgumentException(invalido);
        }
        return logo;
    }
}
