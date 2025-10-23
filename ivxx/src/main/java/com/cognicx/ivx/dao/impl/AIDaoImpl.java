package com.cognicx.ivx.dao.impl;

import com.cognicx.ivx.Request.*;
import com.cognicx.ivx.constant.ApplicationConstant;
import com.cognicx.ivx.dao.AIDao;
import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;



@Repository("AIDao")
@Transactional
public class AIDaoImpl implements AIDao {

    @PersistenceContext(unitName = ApplicationConstant.FIRST_PERSISTENCE_UNIT_NAME)
    public EntityManager firstEntityManager;
    private static final Logger logger = LogManager.getLogger(AIDaoImpl.class);

    @Override
    @Transactional
    public boolean voiceInteraction(VoiceInteraction voiceInteraction) {
        boolean isCreated = false;
        try {
            String sql = "INSERT INTO ivx.[AI_call_transcriptions] " +
                    "([call_uuid], [action_id], [interaction_id], [rec_add_date], [transcription]) " +
                    "VALUES (:callUuid, :actionId, :interactionId, GETDATE(), :transcription)";

            Query queryObj = firstEntityManager.createNativeQuery(sql);
            queryObj.setParameter("callUuid", checkNull(voiceInteraction.getCallUuid()));
            queryObj.setParameter("actionId", checkNull(voiceInteraction.getActionId()));
            queryObj.setParameter("interactionId", voiceInteraction.getInteractionId());
            queryObj.setParameter("transcription", checkNull(voiceInteraction.getConversation()));

            queryObj.executeUpdate();
            isCreated = true;
        } catch (Exception e) {
            e.printStackTrace(); // Log error properly in production
        }
        return isCreated;
    }

    @Override
    @Transactional
    public boolean transcriptOpenAPI(TranscriptOpenAPI transcriptOpenAPI) {
        boolean isCreated = false;
        try {
            String sql = "INSERT INTO ivx.[AI_transcriptOpenAPI] " +
                    "([action_id], [call_uuid], [interaction_id], [rec_add_date], [conversation]) " +
                    "VALUES (:actionId, :callUuid, :interactionId, GETDATE(), :conversation)";

            Query queryObj = firstEntityManager.createNativeQuery(sql);
            queryObj.setParameter("actionId", checkNull(transcriptOpenAPI.getActionId()));
            queryObj.setParameter("callUuid", checkNull(transcriptOpenAPI.getCallUuid()));
            queryObj.setParameter("interactionId", transcriptOpenAPI.getInteractionId());
            queryObj.setParameter("conversation", checkNull(transcriptOpenAPI.getTranscription()));

            queryObj.executeUpdate();
            isCreated = true;
        } catch (Exception e) {
            e.printStackTrace(); // Log error properly in production
        }
        return isCreated;
    }

    @Override
    @Transactional
    public boolean sentimentAnalysis(SentimentAnalysis sentimentAnalysis) {
        boolean isCreated = false;
        try {
            String sql = "INSERT INTO ivx.[AI_sentiment_analysis] " +
                    "([action_id], [call_uuid], [interaction_id], [rec_add_date], [sentiment], [sentiment_explanation]) " +
                    "VALUES (:actionId, :callUuid, :interactionId, GETDATE(), :sentiment, :sentimentExplanation)";

            Query queryObj = firstEntityManager.createNativeQuery(sql);
            queryObj.setParameter("actionId", checkNull(sentimentAnalysis.getActionId()));
            queryObj.setParameter("callUuid", checkNull(sentimentAnalysis.getCallUuid()));
            queryObj.setParameter("interactionId", sentimentAnalysis.getInteractionId());
            queryObj.setParameter("sentiment", checkNull(sentimentAnalysis.getSentiment()));
            queryObj.setParameter("sentimentExplanation", checkNull(sentimentAnalysis.getSentimentExplanation()));
            queryObj.executeUpdate();
            isCreated = true;
        } catch (Exception e) {
            e.printStackTrace(); // Log error properly in production
        }
        return isCreated;
    }

    @Override
    @Transactional
    public boolean conversationInsights(ConversationInsights conversationInsights) {
        boolean isCreated = false;
        try {
            String sql = "INSERT INTO ivx.[AI_conversation_insights] " +
                    "([action_id], [call_uuid], [interaction_id], [rec_add_date], [insight_score], [conversion_probability], [estimated_deal_size], [complete_content]) " +
                    "VALUES (:actionId, :callUuid, :interactionId, GETDATE(), :insightScore, :conversionProbability, :estimatedDealSize, :completeContent)";

            Query queryObj = firstEntityManager.createNativeQuery(sql);
            queryObj.setParameter("actionId", checkNull(conversationInsights.getActionId()));
            queryObj.setParameter("callUuid", checkNull(conversationInsights.getCallUuid()));
            queryObj.setParameter("interactionId", conversationInsights.getInteractionId());
            queryObj.setParameter("insightScore", checkNull(conversationInsights.getInsightScore()));
            queryObj.setParameter("conversionProbability", checkNull(conversationInsights.getConversionProbability()));
            queryObj.setParameter("estimatedDealSize", checkNull(conversationInsights.getEstimatedDealSize()));
            queryObj.setParameter("completeContent", checkNull(conversationInsights.getCompleteContent()));

            queryObj.executeUpdate();
            isCreated = true;
        } catch (Exception e) {
            e.printStackTrace(); // Log error properly in production
        }
        return isCreated;
    }

    @Override
    @Transactional
    public boolean conversationMetrics(ConversationMetrics conversationMetrics) {
        boolean isCreated = false;
        try {
            String sql = "INSERT INTO ivx.[AI_conversation_metrics] " +
                    "([action_id], [call_uuid], [interaction_id], [rec_add_date], [quality_score], " +
                    "[customer_effort_score], [problem_solving_score], [customer_sentiment_score], " +
                    "[customer_experience_score], [empathy_and_patience_score], [communication_clarity_score], " +
                    "[customer_satisfaction_score], [courtesy_and_professionalism_score], [complete_content]) " +
                    "VALUES (:actionId, :callUuid, :interactionId, GETDATE(), :qualityScore, " +
                    ":customerEffortScore, :problemSolvingScore, :customerSentimentScore, " +
                    ":customerExperienceScore, :empathyAndPatienceScore, :communicationClarityScore, " +
                    ":customerSatisfactionScore, :courtesyAndProfessionalismScore, :completeContent)";

            Query queryObj = firstEntityManager.createNativeQuery(sql);
            queryObj.setParameter("actionId", checkNull(conversationMetrics.getActionId()));
            queryObj.setParameter("callUuid", checkNull(conversationMetrics.getCallUuid()));
            queryObj.setParameter("interactionId", conversationMetrics.getInteractionId());
            queryObj.setParameter("qualityScore", checkNull(conversationMetrics.getQualityScore()));
            queryObj.setParameter("customerEffortScore", checkNull(conversationMetrics.getCustomerEffortScore()));
            queryObj.setParameter("problemSolvingScore", checkNull(conversationMetrics.getProblemSolvingScore()));
            queryObj.setParameter("customerSentimentScore", checkNull(conversationMetrics.getCustomerSentimentScore()));
            queryObj.setParameter("customerExperienceScore", checkNull(conversationMetrics.getCustomerExperienceScore()));
            queryObj.setParameter("empathyAndPatienceScore", checkNull(conversationMetrics.getEmpathyAndPatienceScore()));
            queryObj.setParameter("communicationClarityScore", checkNull(conversationMetrics.getCommunicationClarityScore()));
            queryObj.setParameter("customerSatisfactionScore", checkNull(conversationMetrics.getCustomerSatisfactionScore()));
            queryObj.setParameter("courtesyAndProfessionalismScore", checkNull(conversationMetrics.getCourtesyAndProfessionalismScore()));
            queryObj.setParameter("completeContent", checkNull(conversationMetrics.getCompleteContent()));

            queryObj.executeUpdate();
            logger.info("Update in agentInteraction as is Transcripted : " + updateIsTranscript(conversationMetrics.getInteractionId(), true));
            isCreated = true;
        } catch (Exception e) {
            e.printStackTrace(); // Log error properly in production
        }
        return isCreated;
    }


    private String checkNull(String value) {
        return (value == null || value.trim().isEmpty()) ? "N/A" : value;
    }


    @Transactional
    public boolean updateIsTranscript(String id, boolean isTranscript) {
        String val = "false";
        if (isTranscript) {
            val = "true";
        }

        String sql = "UPDATE ivx.[agent_interaction] SET [isTranscript] = :isTranscript WHERE id = :id";

        try {
            int updatedRows = firstEntityManager.createNativeQuery(sql)
                    .setParameter("isTranscript", val)
                    .setParameter("id", id)
                    .executeUpdate();

            if (updatedRows > 0) {
                logger.info("Update successful for ID: " + id);
                return true;
            } else {
                logger.info("No records updated. ID might not exist: " + id);
                return false;
            }
        } catch (Exception e) {
            logger.info("Error updating isTranscript for ID: " + id + " | Error: " + e.getMessage());
            return false;
        }
    }

    @Transactional
    public boolean deleteById(String id, String table) {

        try {
            String getTableName = getTableName(table);
            logger.info("Id to delete : " + id + " from table : " + table + " in db table : " + getTableName);
            String sql = "DELETE FROM ivx.[" + getTableName + "] WHERE interaction_id = :id";
            int val = firstEntityManager.createNativeQuery(sql)
                    .setParameter("id", id)
                    .executeUpdate();
            logger.info("Update in agentinteraction as not transcirpt : " + updateIsTranscript(id, false));
            if (val > 0) {
                return true;
            }
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
        return false;
    }

    @Override
    @Transactional
    public VoiceInteraction getVoiceInteraction(String id) {
        try {
            String sql = "SELECT TOP 1* FROM ivx.[AI_call_transcriptions] WHERE interaction_id = :id";

            Object[] result = (Object[]) firstEntityManager.createNativeQuery(sql)
                    .setParameter("id", id)
                    .getSingleResult();

            // Map retrieved values to VoiceInteraction object
            VoiceInteraction voiceInteraction = new VoiceInteraction();
            voiceInteraction.setId(String.valueOf(result[0]));
            voiceInteraction.setActionId((String) result[1]);
            voiceInteraction.setCallUuid((String) result[2]);
            voiceInteraction.setInteractionId((String) result[3]);
            voiceInteraction.setRecAddDate(String.valueOf(result[4]));
            voiceInteraction.setConversation((String) result[5]);

            return voiceInteraction;

        } catch (NoResultException e) {
            System.out.println("No record found for interaction_id: " + id);
            return null;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }

       

    }

    @Override
    @Transactional
    public TranscriptOpenAPI getTranscriptOpenAPI(String id) {
        try {
            String sql = "SELECT TOP 1* FROM ivx.[AI_transcriptOpenAPI] WHERE interaction_id = :id";
            Object[] result = (Object[]) firstEntityManager.createNativeQuery(sql)
                    .setParameter("id", id)
                    .getSingleResult();

            // Map retrieved values to TranscriptOpenAPI object
            TranscriptOpenAPI transcript = new TranscriptOpenAPI();
            transcript.setId(String.valueOf(result[0]));
            transcript.setActionId((String) result[1]);
            transcript.setCallUuid((String) result[2]);
            transcript.setInteractionId((String) result[3]);
            transcript.setRecAddDate(String.valueOf(result[4]));
            transcript.setTranscription((String) result[5]);

            return transcript;

        } catch (NoResultException e) {
            System.out.println("No transcript found for interaction_id: " + id);
            return null;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
       
    }

    @Override
    @Transactional
    public SentimentAnalysis getSentimentAnalysis(String id) {
        try {
            String sql = "SELECT TOP 1* FROM ivx.[AI_sentiment_analysis] WHERE interaction_id = :id";
            Object[] result = (Object[]) firstEntityManager.createNativeQuery(sql)
                    .setParameter("id", id)
                    .getSingleResult();

            SentimentAnalysis sentimentAnalysis = new SentimentAnalysis();
            sentimentAnalysis.setId(String.valueOf(result[0]));
            sentimentAnalysis.setActionId((String) result[1]);
            sentimentAnalysis.setCallUuid((String) result[2]);
            sentimentAnalysis.setInteractionId((String) result[3]);
            sentimentAnalysis.setRecAddDate(String.valueOf(result[4]));
            sentimentAnalysis.setSentiment((String) result[5]);
            sentimentAnalysis.setSentimentExplanation((String) result[6]);

            return sentimentAnalysis;

        } catch (NoResultException e) {
            logger.error("No record found for interaction_id: " + id);
            return null;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }finally {
            firstEntityManager.close();
        }
    }

    @Override
    @Transactional
    public ConversationInsights getConversationInsights(String id) {
        try {
            String sql = "SELECT TOP 1* FROM ivx.[AI_conversation_insights] WHERE interaction_id = :id";
            Object[] result = (Object[]) firstEntityManager.createNativeQuery(sql)
                    .setParameter("id", id)
                    .getSingleResult();

            // Map the retrieved values into a ConversationInsights object
            ConversationInsights insights = new ConversationInsights();
            insights.setId(String.valueOf(result[0]));
            insights.setActionId((String) result[1]);
            insights.setCallUuid((String) result[2]);
            insights.setInteractionId((String) result[3]);
            insights.setRecAddDate(String.valueOf(result[4]));
            insights.setInsightScore((String) result[5]);
            insights.setConversionProbability((String) result[6]);
            insights.setEstimatedDealSize((String) result[7]);
            insights.setCompleteContent((String) result[8]);

            return insights;

        } catch (NoResultException e) {
            logger.error("No record found for interaction_id: " + id);
            return null;
        } catch (Exception e) {
           logger.error("Error on : "+e.getMessage());
            return null;
        }
    }

    @Override
    @Transactional
    public ConversationMetrics getConversationMetrics(String id) {
        try {
            String sql = "SELECT TOP 1* FROM ivx.[AI_conversation_metrics] WHERE interaction_id = :id";

            Object[] result = (Object[]) firstEntityManager.createNativeQuery(sql)
                    .setParameter("id", id)
                    .getSingleResult();

            ConversationMetrics conversationMetrics = new ConversationMetrics();
            conversationMetrics.setId(String.valueOf(result[0]));
            conversationMetrics.setActionId((String) result[1]);
            conversationMetrics.setCallUuid((String) result[2]);
            conversationMetrics.setInteractionId((String) result[3]);
            conversationMetrics.setRecAddDate(String.valueOf(result[4]));
            conversationMetrics.setQualityScore((String) result[5]);
            conversationMetrics.setCustomerEffortScore((String) result[6]);
            conversationMetrics.setProblemSolvingScore((String) result[7]);
            conversationMetrics.setCustomerSentimentScore((String) result[8]);
            conversationMetrics.setCustomerExperienceScore((String) result[9]);
            conversationMetrics.setEmpathyAndPatienceScore((String) result[10]);
            conversationMetrics.setCommunicationClarityScore((String) result[11]);
            conversationMetrics.setCustomerSatisfactionScore((String) result[12]);
            conversationMetrics.setCourtesyAndProfessionalismScore((String) result[13]);
            conversationMetrics.setCompleteContent((String) result[14]);

            return conversationMetrics;

        } catch (Exception e) {
            logger.error("No record found for interaction_id: " + id + "error : " + e);
            return null;
        }
    }


    private String getTableName(String table) {
        switch (table) {
            case "voiceInteraction":
                return "AI_call_transcriptions";
            case "conversationInsights":
                return "AI_conversation_insights";
            case "conversationMetrics":
                return "AI_conversation_metrics";
            case "sentimentAnalysis":
                return "AI_sentiment_analysis";
            case "transcriptOpenAPI":
                return "AI_transcriptOpenAPI";
            default:
                throw new IllegalArgumentException("Invalid table name: " + table);
        }
    }
}
