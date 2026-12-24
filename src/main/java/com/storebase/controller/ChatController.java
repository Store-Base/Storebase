package com.storebase.controller;

import com.storebase.model.Chat;
import com.storebase.security.Acesso;
import com.storebase.service.ChatService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Nenhuma rota aceita dizer quem pergunta: e sempre o dono do token. */
@RestController
@RequestMapping("/chat")
@PreAuthorize(Acesso.CHAT)
public class ChatController {

    @Autowired
    private ChatService service;

    @GetMapping("/conversas")
    public List<Chat.Conversa> conversas(Authentication usuario) {
        return service.conversas(eu(usuario));
    }

    @GetMapping("/conversas/{outro}")
    public Chat.Pagina mensagens(@PathVariable int outro, @RequestParam(required = false) Long antesDe,
                                 Authentication usuario) {
        return service.mensagens(eu(usuario), outro, antesDe);
    }

    @PostMapping("/conversas/{outro}")
    public ResponseEntity<Void> enviar(@PathVariable int outro, @RequestBody Chat.Envio envio,
                                       Authentication usuario) {
        service.enviar(eu(usuario), outro, envio.texto());
        return ResponseEntity.status(201).build();
    }

    @PostMapping("/conversas/{outro}/lidas")
    public ResponseEntity<Void> marcarLidas(@PathVariable int outro, @RequestParam long ate, Authentication usuario) {
        service.marcarLidas(eu(usuario), outro, ate);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/nao-lidas")
    public Chat.NaoLidas naoLidas(Authentication usuario) {
        return service.naoLidas(eu(usuario));
    }

    private static int eu(Authentication usuario) {
        return Integer.parseInt(usuario.getName());
    }
}
