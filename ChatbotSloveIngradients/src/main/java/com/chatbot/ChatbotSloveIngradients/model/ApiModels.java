package com.chatbot.ChatbotSloveIngradients.model;

public class ApiModels {
	public static class EncryptedPayload {
        private String encrypted;
        public String getEncrypted() { return encrypted; }
        public void setEncrypted(String encrypted) { this.encrypted = encrypted; }
    }

    public static class ChatResponse {
        private boolean success;
        private String message;
        public ChatResponse() {}
        public ChatResponse(boolean success, String message) { this.success = success; this.message = message; }
        public boolean isSuccess() { return success; }
        public void setSuccess(boolean success) { this.success = success; }
        public String getMessage() { return message; }
        public void setMessage(String message) { this.message = message; }
    }
}
