package com.cognicx.ivx.service.impl;

import com.cognicx.ivx.Request.*;
import com.cognicx.ivx.dao.AIDao;
import com.cognicx.ivx.service.AIService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class AIServiceImpl implements AIService {

    @Autowired
    AIDao aiDao;
    @Override
    public boolean voiceInteraction(VoiceInteraction voiceInteraction) {
        return aiDao.voiceInteraction(voiceInteraction);
    }

    @Override
    public boolean transcriptOpenAPI(TranscriptOpenAPI transcriptOpenAPI) {
        return aiDao.transcriptOpenAPI(transcriptOpenAPI);
    }

    @Override
    public boolean sentimentAnalysis(SentimentAnalysis sentimentAnalysis) {
        return aiDao.sentimentAnalysis(sentimentAnalysis);
    }

    @Override
    public boolean conversationInsights(ConversationInsights conversationInsights) {
        return aiDao.conversationInsights(conversationInsights);
    }

    @Override
    public boolean conversationMetrics(ConversationMetrics conversationMetrics) {
        return aiDao.conversationMetrics(conversationMetrics);
    }

    @Override
    public boolean deleteById(String id, String conversationMetrics) {
        return aiDao.deleteById(id,conversationMetrics);
    }

    @Override
    public VoiceInteraction getVoiceInteraction(String id) {
        return aiDao.getVoiceInteraction(id);
    }

    @Override
    public TranscriptOpenAPI getTranscriptOpenAPI(String id) {
        return aiDao.getTranscriptOpenAPI(id);
    }

    @Override
    public SentimentAnalysis getSentimentAnalysis(String id) {
        return aiDao.getSentimentAnalysis(id);
    }

    @Override
    public ConversationInsights getConversationInsights(String id) {
        return aiDao.getConversationInsights(id);
    }

    @Override
    public ConversationMetrics getConversationMetrics(String id) {
        return aiDao.getConversationMetrics(id);
    }
}
