package com.chatbot.ChatbotSloveIngradients.Controller;


import org.springframework.web.bind.annotation.*;

import com.chatbot.ChatbotSloveIngradients.Service.ChatbotService;
import com.chatbot.ChatbotSloveIngradients.model.ApiModels;

@CrossOrigin(origins = {"http://localhost:5173","http://localhost:3000"}) // allow Vite/CRA dev
@RestController
@RequestMapping("/chatbot")
public class ChatbotController {

    private final RSAUtil rsaUtil;
    private final ChatbotService chatbotService;

    public ChatbotController(RSAUtil rsaUtil, ChatbotService chatbotService) {
        this.rsaUtil = rsaUtil;
        this.chatbotService = chatbotService;
    }

    @GetMapping("/publicKey")
    public String publicKey() {
        return rsaUtil.getPublicKeyPem();
    }

    @PostMapping("/message")
    public ApiModels.ChatResponse message(@RequestBody ApiModels.EncryptedPayload payload) {
        return chatbotService.handleEncrypted(payload.getEncrypted());
    }
}
