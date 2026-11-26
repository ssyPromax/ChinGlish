package com.ciwen.app;

/** One message in the DeepSeek conversation. */
public class ChatMessage {
    public static final String ROLE_USER = "user";
    public static final String ROLE_ASSISTANT = "assistant";

    public final String role;
    public final String content;

    public ChatMessage(String role, String content) {
        this.role = role;
        this.content = content == null ? "" : content;
    }
}
