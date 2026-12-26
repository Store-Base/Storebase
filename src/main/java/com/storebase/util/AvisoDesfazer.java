package com.storebase.util;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Conta a tela, no cabecalho da resposta, que a mudanca que ela acabou de fazer pode ser desfeita. Se a chamada mudou
 * mais de um registro, nao oferece nada: desfazer so um deles deixaria o resto pela metade.
 */
public final class AvisoDesfazer {

    public static final String CABECALHO = "X-Desfazer";
    private static final String MARCA = AvisoDesfazer.class.getName();

    private AvisoDesfazer() {}

    /** @param id nulo quando a mudanca nao pode ser desfeita */
    public static void registrar(Long id) {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes pedido)) {
            return;
        }
        HttpServletResponse resposta = pedido.getResponse();
        if (resposta == null || resposta.isCommitted()) {
            return;
        }
        boolean primeiro = pedido.getAttribute(MARCA, RequestAttributes.SCOPE_REQUEST) == null;
        pedido.setAttribute(MARCA, Boolean.TRUE, RequestAttributes.SCOPE_REQUEST);
        resposta.setHeader(CABECALHO, primeiro && id != null ? id.toString() : "");
    }
}
