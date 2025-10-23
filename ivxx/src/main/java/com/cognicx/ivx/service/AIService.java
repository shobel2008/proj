package com.cognicx.ivx.service;

import com.cognicx.ivx.Request.*;

public interface AIService {
    boolean voiceInteraction(VoiceInteraction voiceInteraction);

    boolean transcriptOpenAPI(TranscriptOpenAPI transcriptOpenAPI);

    boolean sentimentAnalysis(SentimentAnalysis sentimentAnalysis);

    boolean conversationInsights(ConversationInsights conversationInsights);

    boolean conversationMetrics(ConversationMetrics conversationMetrics);

    boolean deleteById(String id, String conversationMetrics);

    VoiceInteraction getVoiceInteraction(String id);

    TranscriptOpenAPI getTranscriptOpenAPI(String id);

    SentimentAnalysis getSentimentAnalysis(String id);

    ConversationInsights getConversationInsights(String id);

    ConversationMetrics getConversationMetrics(String id);
}
