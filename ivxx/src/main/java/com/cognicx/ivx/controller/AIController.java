package com.cognicx.ivx.controller;

import com.cognicx.ivx.Request.*;
import com.cognicx.ivx.response.GenericResponse;
import com.cognicx.ivx.service.AIService;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@CrossOrigin
@RequestMapping("/ai")
public class AIController {

    private static final Logger logger = LogManager.getLogger(AIController.class);


    @Autowired
    AIService aiService;
    @PostMapping("/voiceInteraction")

    public ResponseEntity<?> voiceInteraction(@RequestBody VoiceInteraction voiceInteraction) {
        GenericResponse genericResponse = new GenericResponse();
        boolean response = false;
        try {
            response = aiService.voiceInteraction(voiceInteraction);
            if (response) {
                genericResponse.setStatus(200);
                genericResponse.setValue(voiceInteraction);
                genericResponse.setMessage("Success");
            }else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Fail to Created");
            }
        } catch (Exception e) {
            logger.error("Error in AIController::voiceInteraction " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Fail to Created");
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @PostMapping("/transcriptOpenAPI")
    public ResponseEntity<?> transcriptOpenAPI(@RequestBody TranscriptOpenAPI transcriptOpenAPI) {
        GenericResponse genericResponse = new GenericResponse();
        boolean response = false;
        try {
            response = aiService.transcriptOpenAPI(transcriptOpenAPI);
            if (response) {
                genericResponse.setStatus(200);
                genericResponse.setValue(transcriptOpenAPI);
                genericResponse.setMessage("Success");
            }else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Fail to Created");
            }
        } catch (Exception e) {
            logger.error("Error in AIController::transcriptOpenAPI " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Fail to Created");
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }


    @PostMapping("/sentimentAnalysis")
    public ResponseEntity<?> sentimentAnalysis(@RequestBody SentimentAnalysis sentimentAnalysis) {
        GenericResponse genericResponse = new GenericResponse();
        boolean response = false;
        try {
            response = aiService.sentimentAnalysis(sentimentAnalysis);
            if (response) {
                genericResponse.setStatus(200);
                genericResponse.setValue(sentimentAnalysis);
                genericResponse.setMessage("Success");
            }else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Fail to Created");
            }
        } catch (Exception e) {
            logger.error("Error in AIController::sentimentAnalysis " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Fail to Created");
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @PostMapping("/conversationInsights")
    public ResponseEntity<?> conversationInsights(@RequestBody ConversationInsights conversationInsights) {
        GenericResponse genericResponse = new GenericResponse();
        boolean response = false;
        try {
            response = aiService.conversationInsights(conversationInsights);
            if (response) {
                genericResponse.setStatus(200);
                genericResponse.setValue(conversationInsights);
                genericResponse.setMessage("Success");
            }else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Fail to Created");
            }
        } catch (Exception e) {
            logger.error("Error in AIController::conversationInsights " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Fail to Created");
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @PostMapping("/conversationMetrics")
    public ResponseEntity<?> conversationMetrics(@RequestBody ConversationMetrics conversationMetrics) {
        GenericResponse genericResponse = new GenericResponse();
        boolean response = false;
        try {
            response = aiService.conversationMetrics(conversationMetrics);
            if (response) {
                genericResponse.setStatus(200);
                genericResponse.setValue(conversationMetrics);
                genericResponse.setMessage("Success");
            }else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Fail to Created");
            }
        } catch (Exception e) {
            logger.error("Error in AIController::conversationMetrics " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Fail to Created");
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @PostMapping("/deleteconversationInsights")
    public ResponseEntity<?> deleteconversationInsights(@RequestParam String id) {
        GenericResponse genericResponse = new GenericResponse();
        boolean response = false;
        try {
            response = aiService.deleteById(id,"conversationInsights");
            if (response) {
                genericResponse.setStatus(200);
                genericResponse.setValue(id);
                genericResponse.setMessage("Success");
            }else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Fail to deleteconversationInsights");
            }
        } catch (Exception e) {
            logger.error("Error in AIController::deleteconversationInsights " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Fail to deleteconversationInsights");
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }


    @PostMapping("/deletesentimentAnalysis")
    public ResponseEntity<?> deletesentimentAnalysis(@RequestParam String id) {
        GenericResponse genericResponse = new GenericResponse();
        boolean response = false;
        try {
            response = aiService.deleteById(id,"sentimentAnalysis");
            if (response) {
                genericResponse.setStatus(200);
                genericResponse.setValue(id);
                genericResponse.setMessage("Success");
            }else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Fail to deletesentimentAnalysis");
            }
        } catch (Exception e) {
            logger.error("Error in AIController::deletesentimentAnalysis " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Fail to sentimentAnalysis");
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @PostMapping("/deleteconversationMetrics")
    public ResponseEntity<?> deleteconversationMetrics(@RequestParam String id) {
        GenericResponse genericResponse = new GenericResponse();
        boolean response = false;
        try {
            response = aiService.deleteById(id,"conversationMetrics");
            if (response) {
                genericResponse.setStatus(200);
                genericResponse.setValue(id);
                genericResponse.setMessage("Success");
            }else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Fail to deleteconversationMetrics");
            }
        } catch (Exception e) {
            logger.error("Error in AIController::deleteconversationMetrics " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Fail to deleteconversationMetrics");
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }
    @PostMapping("/deletetranscriptOpenAPI")
    public ResponseEntity<?> deletetranscriptOpenAPI(@RequestParam String id) {
        GenericResponse genericResponse = new GenericResponse();
        boolean response = false;
        try {
            response = aiService.deleteById(id,"transcriptOpenAPI");
            if (response) {
                genericResponse.setStatus(200);
                genericResponse.setValue(id);
                genericResponse.setMessage("Success");
            }else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Fail to deletetranscriptOpenAPI");
            }
        } catch (Exception e) {
            logger.error("Error in AIController::deletetranscriptOpenAPI " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Fail to transcriptOpenAPI");
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }
    @PostMapping("/deletevoiceInteraction")
    public ResponseEntity<?> deletevoiceInteraction(@RequestParam String id) {
        GenericResponse genericResponse = new GenericResponse();
        boolean response = false;
        try {
            response = aiService.deleteById(id,"voiceInteraction");
            if (response) {
                genericResponse.setStatus(200);
                genericResponse.setValue(id);
                genericResponse.setMessage("Success");
            }else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Fail to deletevoiceInteraction");
            }
        } catch (Exception e) {
            logger.error("Error in AIController::deletevoiceInteraction " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Fail to voiceInteraction");
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @GetMapping("/getVoiceInteraction")
    public ResponseEntity<?> getVoiceInteraction(@RequestParam String id) {


        GenericResponse genericResponse = new GenericResponse();
        try {
            VoiceInteraction transcription = aiService.getVoiceInteraction(id);
            if (transcription!=null) {
                genericResponse.setStatus(200);
                genericResponse.setValue(transcription);
                genericResponse.setMessage("Success");
            }else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Fail to getVoiceInteraction "+id);
            }
        } catch (Exception e) {
            logger.error("Error in AIController::getVoiceInteraction " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Fail to getVoiceInteraction "+id);
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }
    @GetMapping("/getTranscriptOpenAPI")
    public ResponseEntity<?> getTranscriptOpenAPI(@RequestParam String id) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            TranscriptOpenAPI transcription = aiService.getTranscriptOpenAPI(id);
            if (transcription!=null) {
                genericResponse.setStatus(200);
                genericResponse.setValue(transcription);
                genericResponse.setMessage("Success");
            }else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Fail to getTranscriptOpenAPI "+id);
            }
        } catch (Exception e) {
            logger.error("Error in AIController::getTranscriptOpenAPI " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Fail to getTranscriptOpenAPI "+id);
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }
    @GetMapping("/getSentimentAnalysis")
    public ResponseEntity<?> getSentimentAnalysis(@RequestParam String id) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            SentimentAnalysis transcription = aiService.getSentimentAnalysis(id);
            if (transcription!=null) {
                genericResponse.setStatus(200);
                genericResponse.setValue(transcription);
                genericResponse.setMessage("Success");
            }else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Fail to getSentimentAnalysis "+id);
            }
        } catch (Exception e) {
            logger.error("Error in AIController::getSentimentAnalysis " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Fail to getSentimentAnalysis "+id);
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);

    }
    @GetMapping("/getConversationInsights")
    public ResponseEntity<?> getConversationInsights(@RequestParam String id) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            ConversationInsights transcription = aiService.getConversationInsights(id);
            if (transcription!=null) {
                genericResponse.setStatus(200);
                genericResponse.setValue(transcription);
                genericResponse.setMessage("Success");
            }else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Fail to getConversationInsights "+id);
            }
        } catch (Exception e) {
            logger.error("Error in AIController::getConversationInsights " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Fail to getConversationInsights "+id);
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }
    @GetMapping("/getConversationMetrics")
    public ResponseEntity<?> getConversationMetrics(@RequestParam String id) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            ConversationMetrics transcription = aiService.getConversationMetrics(id);
            if (transcription!=null) {
                genericResponse.setStatus(200);
                genericResponse.setValue(transcription);
                genericResponse.setMessage("Success");
            }else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Fail to getConversationMetrics "+id);
            }
        } catch (Exception e) {
            logger.error("Error in AIController::getConversationMetrics " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Fail to getConversationMetrics "+id);
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);

    }


}
