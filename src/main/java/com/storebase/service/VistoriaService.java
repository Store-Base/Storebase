package com.storebase.service;

import com.storebase.model.Vistoria;
import com.storebase.repository.OrdemServicoRepository;
import com.storebase.repository.VistoriaRepository;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.regex.Pattern;

/** Vistorias da ordem de servico. A tela reduz as fotos antes de enviar. */
@Service
public class VistoriaService {

    static final String ORDEM = "ORDEM";

    private static final Pattern IMAGEM = Pattern.compile("data:image/(png|jpeg);base64,[A-Za-z0-9+/]+={0,2}");
    private static final int TAMANHO_FOTO = 700_000;
    private static final int TAMANHO_ASSINATURA = 200_000;
    private static final int MAXIMO_FOTOS = 12;
    private static final int MAXIMO_ITENS = 60;

    @Autowired
    private VistoriaRepository repository;

    @Autowired
    private OrdemServicoRepository ordemRepository;

    @Autowired
    private OrdemServicoService ordemService;

    public List<Vistoria> daOrdem(int ordemId) {
        ordemService.buscar(ordemId);
        return repository.listar(ORDEM, ordemId);
    }

    @Transactional
    public int criar(int ordemId, Vistoria.Entrada entrada, int usuario) {
        travar(ordemId);
        Vistoria.Entrada vistoria = preparar(entrada);
        int id = repository.inserir(ORDEM, ordemId, vistoria, usuario);
        repository.gravarItens(id, vistoria.itens());
        ordemRepository.anotar(ordemId, usuario, "Vistoria de " + nome(vistoria.momento()) + " feita");
        return id;
    }

    @Transactional
    public void atualizar(int ordemId, int id, Vistoria.Entrada entrada) {
        travar(ordemId);
        semAssinatura(ordemId, id);
        Vistoria.Entrada vistoria = preparar(entrada);
        repository.atualizar(id, vistoria);
        repository.gravarItens(id, vistoria.itens());
    }

    @Transactional
    public void incluirFoto(int ordemId, int id, Vistoria.NovaFoto foto) {
        travar(ordemId);
        if (semAssinatura(ordemId, id).fotos().size() >= MAXIMO_FOTOS) {
            throw new IllegalArgumentException("Cada vistoria aceita até " + MAXIMO_FOTOS + " fotos.");
        }
        if (!imagem(foto.imagem(), TAMANHO_FOTO)) {
            throw new IllegalArgumentException("A foto precisa ser uma imagem PNG ou JPEG de até 500 KB.");
        }
        repository.incluirFoto(id, foto.imagem(), TextoUtil.limitar(foto.legenda(), 120));
    }

    @Transactional
    public void removerFoto(int ordemId, int id, int fotoId) {
        travar(ordemId);
        semAssinatura(ordemId, id);
        if (repository.removerFoto(id, fotoId) == 0) {
            throw new IllegalArgumentException("Foto não encontrada.");
        }
    }

    @Transactional
    public void assinar(int ordemId, int id, Vistoria.Assinatura assinatura, int usuario) {
        travar(ordemId);
        Vistoria vistoria = semAssinatura(ordemId, id);
        String assinante = TextoUtil.limitar(assinatura.assinante(), 80);
        if (assinante == null || !imagem(assinatura.assinatura(), TAMANHO_ASSINATURA)) {
            throw new IllegalArgumentException("Informe quem assina e assine no quadro.");
        }
        repository.assinar(id, assinante, assinatura.assinatura());
        ordemRepository.anotar(ordemId, usuario, TextoUtil.limitar(
                "Vistoria de " + nome(vistoria.momento()) + " assinada por " + assinante, 200));
    }

    @Transactional
    public void excluir(int ordemId, int id, int usuario) {
        travar(ordemId);
        Vistoria vistoria = semAssinatura(ordemId, id);
        repository.excluir(id);
        ordemRepository.anotar(ordemId, usuario, "Vistoria de " + nome(vistoria.momento()) + " excluída");
    }

    private void travar(int ordemId) {
        ordemRepository.travar(ordemId);
        ordemService.buscarAberta(ordemId);
    }

    /** A vistoria assinada e o que o cliente viu: nao muda nem some. */
    private Vistoria semAssinatura(int ordemId, int id) {
        Vistoria vistoria = repository.listar(ORDEM, ordemId).stream().filter(v -> v.id() == id).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Vistoria não encontrada."));
        if (vistoria.assinadaEm() != null) {
            throw new IllegalArgumentException("A vistoria assinada não muda mais.");
        }
        return vistoria;
    }

    private static boolean imagem(String dados, int maximo) {
        return dados != null && dados.length() <= maximo && IMAGEM.matcher(dados).matches();
    }

    private static String nome(Vistoria.Momento momento) {
        return momento == Vistoria.Momento.ENTRADA ? "entrada" : "saída";
    }

    private Vistoria.Entrada preparar(Vistoria.Entrada entrada) {
        if (entrada.momento() == null) {
            throw new IllegalArgumentException("Diga se é a vistoria de entrada ou de saída.");
        }
        List<Vistoria.Item> itens = entrada.itens() == null ? List.of() : entrada.itens().stream()
                .filter(i -> TextoUtil.limitar(i.texto(), 120) != null)
                .map(i -> new Vistoria.Item(TextoUtil.limitar(i.texto(), 120),
                        i.situacao() == null ? Vistoria.Situacao.NAO_VISTO : i.situacao(),
                        TextoUtil.limitar(i.observacao(), 200))).toList();
        if (itens.size() > MAXIMO_ITENS) {
            throw new IllegalArgumentException("A vistoria aceita até " + MAXIMO_ITENS + " itens.");
        }
        return new Vistoria.Entrada(entrada.momento(), TextoUtil.limitar(entrada.observacoes(), 1000), itens);
    }
}
