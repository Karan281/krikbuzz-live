package com.krikbuzz.ai;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
public class AiModerationService {

    private static final List<Pattern> BLOCKED_PATTERNS = List.of(
            Pattern.compile("\\b(idiot|stupid|moron|loser|bastard|asshole|bitch|fuck|fucking|shit|cunt|slut|whore|dick|retard|kys|kill yourself|die|hate you)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(madarchod|bhenchod|chutiya|gaandu|harami|kutta|kamina|bc|mc)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(match\\s*fix|scam link|free money|click here to win|buy followers)\\b", Pattern.CASE_INSENSITIVE)
    );

    private final GeminiClient geminiClient;

    public AiModerationService(GeminiClient geminiClient) {
        this.geminiClient = geminiClient;
    }

    public record ModerationDecision(boolean allowed, String reason) {}

    public ModerationDecision moderate(String messageText) {
        String text = messageText == null ? "" : messageText.trim();
        if (text.isEmpty()) {
            return new ModerationDecision(false, "Message cannot be empty.");
        }

        // Fast deterministic filter (also guarantees moderation works reliably with or without Gemini key)
        String normalized = text.toLowerCase(Locale.ROOT);
        for (Pattern pattern : BLOCKED_PATTERNS) {
            if (pattern.matcher(normalized).find()) {
                return new ModerationDecision(false, "Message rejected by moderation: abusive or inappropriate language is not allowed.");
            }
        }

        // Reject excessive repeated-character spam
        if (text.matches(".*(.)\\1{9,}.*")) {
            return new ModerationDecision(false, "Message rejected by moderation: spam patterns are not allowed.");
        }

        // Secondary Gemini moderation when API key is configured
        if (geminiClient.isConfigured()) {
            String systemPrompt = "You are a strict live cricket fan chat moderator. Reply ONLY with 'ALLOW' if the message is respectful cricket banter or general sports chat. Reply with 'BLOCK: <short reason>' if it contains abuse, harassment, slurs, threats, profanity, or spam.";
            Optional<String> verdict = geminiClient.generateText(systemPrompt, "Message: " + text);
            if (verdict.isPresent()) {
                String v = verdict.get().trim();
                if (v.toUpperCase(Locale.ROOT).startsWith("BLOCK")) {
                    String reason = v.contains(":") ? v.substring(v.indexOf(':') + 1).trim() : "Inappropriate content detected.";
                    return new ModerationDecision(false, "Message rejected by AI moderation: " + reason);
                }
            }
        }

        return new ModerationDecision(true, null);
    }
}
