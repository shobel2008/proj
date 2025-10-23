package com.cognicx.ivx.service.impl;

import java.util.ArrayList;

import java.util.List;

import com.cognicx.ivx.dao.CampaignDao;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import com.cognicx.ivx.Request.SkillsetRequest;
import com.cognicx.ivx.dao.SkillsetDao;
import com.cognicx.ivx.response.GenericResponse;
import com.cognicx.ivx.service.AsteriskService;
import com.cognicx.ivx.service.SkillSetService;

@Service
public class SkillSetServiceImpl implements SkillSetService {

    @Autowired
    SkillsetDao skillSetDao;

    AsteriskService asteriskService;

    @Autowired
    CampaignDao campaignDao;
    private static final Logger logger = LogManager.getLogger(SkillSetServiceImpl.class);

    @Override
    public ResponseEntity<GenericResponse> createSkillset(SkillsetRequest skillSetRequest) {

        if (skillSetRequest.getChannelType().equalsIgnoreCase("InBound")) {
            String queueID = skillSetRequest.getVdnQueueId();
            String SLAGoal = skillSetRequest.getServiceLevelGoal();
            try {
                asteriskService.updateSLAGoal(queueID, SLAGoal);
            } catch (Exception e) {
                logger.error("Error in SkillSetServiceImpl::createSkillset while updating updateSLAGoal" + e.getMessage());
            }
        }


        GenericResponse genericResponse = new GenericResponse();
        try {
            if (campaignDao.isPresent(skillSetRequest.getSkillName(), "skillset")) {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("SkillSet Name is already present : " + skillSetRequest.getSkillName());
                return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
            }

            String skillSetId = skillSetDao.createSkillset(skillSetRequest);
            if (skillSetId != null) {
                genericResponse.setStatus(200);
                genericResponse.setValue("Success");
                genericResponse.setMessage("skill set created successfully, skillset Id: " + skillSetId);
            } else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Error occured while creating skillSet");
            }
        } catch (Exception e) {
            logger.error("Error in SkillSetServiceImpl::createskillSetId " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occured while creating Skill Set");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);

    }


    @Override
    public ResponseEntity<GenericResponse> getSkillsetDetail() {
        GenericResponse genericResponse = new GenericResponse();
        List<SkillsetRequest> skillSetList = null;
        try {
            skillSetList = getSkillsetDetList();
            genericResponse.setStatus(200);
            genericResponse.setValue(skillSetList);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            logger.error("Error in SkillSetServiceImpl::getSkillsetDetail " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @Override
    public ResponseEntity<GenericResponse> updateSkillset(SkillsetRequest skillSetRequest) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            boolean isUpdated = skillSetDao.updateSkillset(skillSetRequest);
            if (isUpdated) {
                genericResponse.setStatus(200);
                genericResponse.setValue("Success");
                genericResponse.setMessage("Skill set updated successfully");
            } else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Error occured while updating Skill set");
            }
        } catch (Exception e) {
            logger.error("Error in SkillSetServiceImpl::updateSkillset " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occured while updating Skill set");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @Override
    public List<SkillsetRequest> getSkillsetDetList() {

        List<SkillsetRequest> skillSetDetList;
        skillSetDetList = new ArrayList<>();
        List<Object[]> skillSetDetObjList = skillSetDao.getSkillsetDetail();
        if (skillSetDetObjList != null && !skillSetDetObjList.isEmpty()) {
            for (Object[] obj : skillSetDetObjList) {
                SkillsetRequest skillsetRequest = new SkillsetRequest();

                skillsetRequest.setSkillsetId(getSafe(obj, 0));
                skillsetRequest.setSkillName(getSafe(obj, 1));
                skillsetRequest.setLanguage(getSafe(obj, 2));
                skillsetRequest.setTimeZone(getSafe(obj, 3));
                skillsetRequest.setChannelType(getSafe(obj, 4));
                skillsetRequest.setServiceLevelThreshold(getSafe(obj, 5));
                skillsetRequest.setServiceLevelGoal(getSafe(obj, 6));
                skillsetRequest.setFirstCallResolution(getSafe(obj, 7));
                skillsetRequest.setAbandonedRateThreshold(getSafe(obj, 8));
                skillsetRequest.setShortCallThreshold(getSafe(obj, 9));
                skillsetRequest.setShortAbandonedThreshold(getSafe(obj, 10));
                skillsetRequest.setCountAbandonedSLA(getSafe(obj, 11));
                skillsetRequest.setDisposition(getSafe(obj, 12));

                // Safe access for optional columns (13 - 19)
                skillsetRequest.setForceAcw(getSafe(obj, 13));
                skillsetRequest.setForceACWSec(getSafe(obj, 14));
                skillsetRequest.setAutoanswer(getSafe(obj, 15));
                skillsetRequest.setAutoanswersec(getSafe(obj, 16));
                skillsetRequest.setVdnQueueId(getSafe(obj, 17));
                skillsetRequest.setRoutingStrategy(getSafe(obj, 18));
                skillsetRequest.setNoAnswer(getSafe(obj, 19));

                skillSetDetList.add(skillsetRequest);
                logger.info("Skill set Details: {}", skillsetRequest);
            }

// Utility method




//            for (Object[] obj : skillSetDetObjList) {
//                SkillsetRequest skillsetRequest = new SkillsetRequest();
//                skillsetRequest.setSkillsetId(String.valueOf(obj[0]));
//                skillsetRequest.setSkillName(String.valueOf(obj[1]));
//                skillsetRequest.setLanguage(String.valueOf(obj[2]));
//                skillsetRequest.setTimeZone(String.valueOf(obj[3]));
//                skillsetRequest.setChannelType(String.valueOf(obj[4]));
//                skillsetRequest.setServiceLevelThreshold(String.valueOf(obj[5]));
//                skillsetRequest.setServiceLevelGoal(String.valueOf(obj[6]));
//                skillsetRequest.setFirstCallResolution(String.valueOf(obj[7]));
//                skillsetRequest.setAbandonedRateThreshold(String.valueOf(obj[8]));
//                skillsetRequest.setShortCallThreshold(String.valueOf(obj[9]));
//                skillsetRequest.setShortAbandonedThreshold(String.valueOf(obj[10]));
//                skillsetRequest.setCountAbandonedSLA(String.valueOf(obj[11]));
//                skillsetRequest.setDisposition(String.valueOf(obj[12]));
////				Disposition,[ForceACW],[ForceACWSec],[AutoAnswer] ,[AutoAnswerValue],[VDNQueueId] ,[RoutingStrategy],[NoAnswer]
////
//        /*        Aafaq client request change on 04/11/2024 */
//
//				skillsetRequest.setForceAcw(String.valueOf(obj[13]));
//				skillsetRequest.setForceACWSec(String.valueOf(obj[14]));
//				skillsetRequest.setAutoanswer(String.valueOf(obj[15]));
//				skillsetRequest.setAutoanswersec(String.valueOf(obj[16]));
//				skillsetRequest.setVdnQueueId(String.valueOf(obj[17]));
//				skillsetRequest.setRoutingStrategy(String.valueOf(obj[18]));
//				skillsetRequest.setNoAnswer(String.valueOf(obj[19]));
//
//
//
//                skillSetDetList.add(skillsetRequest);
//                logger.info("Skill set Details :" + skillsetRequest.toString());
//            }
        }
        return skillSetDetList;
    }

    private String getSafe(Object[] array, int index) {
        return (array != null && index < array.length && array[index] != null)
                ? String.valueOf(array[index])
                : null;
    }

    @Override
    public ResponseEntity<GenericResponse> getSkillsetName() {
        GenericResponse genericResponse = new GenericResponse();
        List<SkillsetRequest> skillSetList = null;
        try {
            skillSetList = getSkillsetNameList();
            genericResponse.setStatus(200);
            genericResponse.setValue(skillSetList);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            logger.error("Error in SkillSetServiceImpl::getSkillsetDetail " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @Override
    public ResponseEntity<GenericResponse> validateSkillsetName(SkillsetRequest skillsetRequest) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            boolean isValidated = skillSetDao.validateSkillsetName(skillsetRequest);
            genericResponse.setStatus(200);
            genericResponse.setValue(isValidated);
            genericResponse.setMessage("Validation done");
        } catch (Exception e) {
            logger.error("Error in SkillsetDetServiceImpl::validateSkillsetName " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue(true);
            genericResponse.setMessage("Error occured Validating Details");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }


    public List<SkillsetRequest> getSkillsetNameList() {

        List<SkillsetRequest> skillSetDetList;
        skillSetDetList = new ArrayList<>();
        List<Object[]> skillSetDetObjList = skillSetDao.getSkillsetNameList();
        if (skillSetDetObjList != null && !skillSetDetObjList.isEmpty()) {
            for (Object[] obj : skillSetDetObjList) {
                SkillsetRequest skillsetRequest = new SkillsetRequest();
                skillsetRequest.setSkillsetId(String.valueOf(obj[0]));
                skillsetRequest.setSkillName(String.valueOf(obj[1]));

                skillsetRequest.setDisposition(String.valueOf(obj[2]));
//				Disposition,[ForceACW],[ForceACWSec],[AutoAnswer] ,[AutoAnswerValue],[VDNQueueId] ,[RoutingStrategy],[NoAnswer]
//
				/* Aafaq client request change on 04/11/2024

				skillsetRequest.setForceAcw(String.valueOf(obj[13]));
				skillsetRequest.setForceACWSec(String.valueOf(obj[14]));
				skillsetRequest.setAutoanswer(String.valueOf(obj[15]));
				skillsetRequest.setAutoanswersec(String.valueOf(obj[16]));
				skillsetRequest.setVdnQueueId(String.valueOf(obj[17]));
				skillsetRequest.setRoutingStrategy(String.valueOf(obj[18]));
				skillsetRequest.setNoAnswer(String.valueOf(obj[19]));


				 */
                skillSetDetList.add(skillsetRequest);
                logger.info("Skill set Details :" + skillsetRequest.toString());
            }
        }
        return skillSetDetList;

    }

    @Override
    public ResponseEntity<GenericResponse> validateVDNQueueId(SkillsetRequest skillsetRequest) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            boolean isValidated = skillSetDao.validateVDNQueueId(skillsetRequest);
            genericResponse.setStatus(200);
            genericResponse.setValue(isValidated);
            genericResponse.setMessage("Validation done");
        } catch (Exception e) {
            logger.error("Error in SkillSetServiceImpl::updateSkillset " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occured while updating Skill set");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

}
