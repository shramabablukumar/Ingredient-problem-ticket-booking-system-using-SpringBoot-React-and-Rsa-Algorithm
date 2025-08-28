package com.chatbo;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.*;

import com.chatbot.ChatbotSloveIngradients.Controller.RSAUtil;
import com.chatbot.ChatbotSloveIngradients.model.ApiModels;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class ChatbotControllerTests {

    @LocalServerPort
    private int port;

    @Autowired
    private RSAUtil rsaUtil;

    @Autowired
    private TestRestTemplate rest;

    @Test
    public void testPublicKeyEndpoint() {
        String pk = rest.getForObject("http://localhost:" + port + "/chatbot/publicKey", String.class);
        Assertions.assertNotNull(pk);
        Assertions.assertTrue(pk.contains("BEGIN PUBLIC KEY"));
    }

    @Test
    public void testBookFlowEncrypted() throws Exception {
        // craft a JSON message and encrypt it using the rsaUtil public key? rsaUtil only has private; we use its PEM for client-side encryption logic simulation
        String pub = rsaUtil.getPublicKeyPem();
        // Build a test payload: {"text":"book 12345 seat 1 coach A1 for TestUser 2025-09-10"}
        String msgJson = "{\"text\":\"book 12345 seat 1 coach A1 for TestUser 2025-09-10\"}";

        // Use Java's public key reconstruction and RSA encrypt (simulate client)
        String encrypted = encryptWithPublicKeyPem(pub, msgJson);

        ApiModels.EncryptedPayload p = new ApiModels.EncryptedPayload();
        p.setEncrypted(encrypted);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<ApiModels.EncryptedPayload> request = new HttpEntity<>(p, headers);

        ResponseEntity<ApiModels.ChatResponse> resp = rest.postForEntity("http://localhost:" + port + "/chatbot/message", request, ApiModels.ChatResponse.class);
        Assertions.assertEquals(HttpStatus.OK, resp.getStatusCode());
        Assertions.assertTrue(resp.getBody().isSuccess());
        Assertions.assertTrue(resp.getBody().getMessage().toLowerCase().contains("pnr"));
    }

    // Helper: encrypt using public key PEM
    private String encryptWithPublicKeyPem(String pem, String plain) throws Exception {
        // remove headers
        String b64 = pem.replaceAll("-----BEGIN PUBLIC KEY-----", "")
                .replaceAll("-----END PUBLIC KEY-----", "")
                .replaceAll("\\s+","");
        byte[] keyBytes = java.util.Base64.getDecoder().decode(b64);
        java.security.spec.X509EncodedKeySpec spec = new java.security.spec.X509EncodedKeySpec(keyBytes);
        java.security.KeyFactory kf = java.security.KeyFactory.getInstance("RSA");
        java.security.PublicKey pub = kf.generatePublic(spec);

        javax.crypto.Cipher cipher = javax.crypto.Cipher.getInstance("RSA/ECB/PKCS1Padding");
        cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, pub);
        byte[] enc = cipher.doFinal(plain.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return java.util.Base64.getEncoder().encodeToString(enc);
    }
}

