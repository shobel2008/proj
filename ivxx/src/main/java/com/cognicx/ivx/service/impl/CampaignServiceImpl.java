package com.cognicx.ivx.service.impl;

import com.cognicx.ivx.Dto.*;
import com.cognicx.ivx.Request.*;
import com.cognicx.ivx.asterisk.customEvent.direct_inbound_call;
import com.cognicx.ivx.dao.CampaignDao;
import com.cognicx.ivx.model.VdnQueue;
import com.cognicx.ivx.response.*;
import com.cognicx.ivx.service.*;
import com.cognicx.ivx.util.CommonUtil;
import com.cognicx.ivx.util.ExcelUtil;
import com.cognicx.ivx.websocket.MyEventListener;
import com.itextpdf.text.*;
import com.itextpdf.text.Font;
import com.itextpdf.text.pdf.PdfPCell;
import com.itextpdf.text.pdf.PdfPTable;
import com.itextpdf.text.pdf.PdfWriter;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.json.simple.JSONArray;
import org.json.simple.JSONObject;
import org.json.simple.parser.JSONParser;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.*;
import java.math.BigInteger;
import java.sql.Time;
import java.sql.Timestamp;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;


@Service
public class CampaignServiceImpl implements CampaignService {

    @Autowired
    CampaignDao campaignDao;


    @Autowired
    SMSAPIIntegration smsAPIIntegration;

    @Autowired
    AgentService agentService;


    @Autowired
    RedisService redisService;

    @Autowired
    MyEventListener myEventListener;

    @Value("${sms.enabled}")
    private String isSmsEnabled;

    @Value("${cont.errorcodes}")
    private String errorcodes;

    @Value("${defaultCampaign}")
    private String defaultcampaign;

    @Value("${account}")
    private String account;
    @Value("${customerDetailname}")
    private String customerDetailname;

    @Value("${IVRaccount}")
    private String IVRaccount;
    

    @Value("${BATCH_SIZE}")
    private int batchSize;
    
    

    @Autowired @Lazy
    AsteriskService asteriskService;

    private CampaignDetRequest campaignDetRequest;
    
    private static final Logger logger = LogManager.getLogger(CampaignServiceImpl.class);

    public boolean isOnlySpecialCharacters(String str) {
        // Regular expression to check if the string contains only special characters
        return str.matches("[!@#$%^&*(),.?\\\"':;{}|<>~`+=\\-_]+");
    }

    @Override
    public ResponseEntity<GenericResponse> createCampaign(CampaignDetRequest campaignDetRequest) {
        GenericResponse genericResponse = new GenericResponse();
        try {

            if (campaignDao.isPresent(campaignDetRequest.getCampaignName(), "campaignDet")) {
                logger.error("Campaign Name is already present : " + campaignDetRequest.getCampaignName());
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Campaign Name is already present : " + campaignDetRequest.getCampaignName());
                return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
            }


            String queueID = campaignDetRequest.getQueueName();
            String SLAGoal = campaignDao.getSLAGOAL(campaignDetRequest.getSkillName());
            try {
                asteriskService.updateSLAGoal(queueID, SLAGoal);
            } catch (Exception e) {
                e.printStackTrace();
            }

            String campaignId = campaignDao.createCampaign(campaignDetRequest);
            String localDate = LocalDateTime.now().toString();
            if (campaignId.equalsIgnoreCase("Agent")) {
                genericResponse.setStatus(400);
                genericResponse.setError("On SkillSet Assigning");
                genericResponse.setTimestamp(localDate);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Error occurred while creating the Campaign");
            } else if (campaignId.equalsIgnoreCase("Queue")) {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setError("On Creating Queue");
                genericResponse.setTimestamp(localDate);
                genericResponse.setMessage("Error occurred while creating the Campaign");
            } else if (campaignId != null || campaignId.contains("C")) {
                genericResponse.setStatus(200);
                genericResponse.setValue("Success");
                genericResponse.setTimestamp(localDate);
                genericResponse.setError("");
                genericResponse.setMessage("Campaign created successfully, Campaign Id: " + campaignId);
            } else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setTimestamp(localDate);
                genericResponse.setError("");
                genericResponse.setMessage("Error occurred while creating Campaign");
            }
        } catch (Exception e) {
            String localDate = LocalDateTime.now().toString();
            logger.error("Error in CampaignServiceImpl::createCampaign " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setError(e.getMessage());
//            genericResponse.setPath();
            genericResponse.setTimestamp(localDate);
            genericResponse.setMessage("Error occured while creating Campaign");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }


    @Override
    public ResponseEntity<GenericResponse> getCampaignDetail(String userGroup) {
        GenericResponse genericResponse = new GenericResponse();
        List<CampaignDetRequest> campaignDetList = null;
        try {
            campaignDetList = getCampaignDetList(userGroup);
            genericResponse.setStatus(200);
            genericResponse.setValue(campaignDetList);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::createCampaign " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @Override
    public List<CampaignDetRequest> getCampaignDetList(String userGroup) {
        List<CampaignDetRequest> campaignDetList;
        campaignDetList = new ArrayList<>();
        List<Object[]> campainDetObjList = campaignDao.getCampaignDet(userGroup);
        Map<String, List<CampaignWeekDetRequest>> campainWeekDetList = campaignDao.getCampaignWeekDet();
        if (campainDetObjList != null && !campainDetObjList.isEmpty()) {
            for (Object[] obj : campainDetObjList) {
                CampaignDetRequest campaignDetRequest = new CampaignDetRequest();
                campaignDetRequest.setCampaignId(String.valueOf(obj[0]));
                campaignDetRequest.setCampaignName(String.valueOf(obj[1]));
                campaignDetRequest.setCampaignActive(String.valueOf(obj[3]));
                campaignDetRequest.setMaxAdvNotice(String.valueOf(obj[4]));
                campaignDetRequest.setRetryDelay(String.valueOf(obj[5]));
                campaignDetRequest.setRetryCount(String.valueOf(obj[6]));
                campaignDetRequest.setConcurrentCall(String.valueOf(obj[7]));
                campaignDetRequest.setStartDate(String.valueOf(obj[8]));
                campaignDetRequest.setStartTime(String.valueOf(obj[9]));
                campaignDetRequest.setEndDate(String.valueOf(obj[10]));
                campaignDetRequest.setEndTime(String.valueOf(obj[11]));
                campaignDetRequest.setFtpLocation(String.valueOf(obj[12]));
                if (obj[13] != null && !";".equalsIgnoreCase(String.valueOf(obj[13]))) {
                    String[] ftpCredendials = String.valueOf(obj[13]).split(";");
                    campaignDetRequest.setFtpUsername(ftpCredendials[0]);
                    campaignDetRequest.setFtpPassword(ftpCredendials[1]);
                }
                campaignDetRequest.setFileName(String.valueOf(obj[14]));
                //campaignDetRequest.setCallBefore(String.valueOf(obj[15]));
                campaignDetRequest.setDncId(String.valueOf(obj[15]));
                campaignDetRequest.setUserGroup(String.valueOf(obj[16]));
                campaignDetRequest.setDailingMode(String.valueOf(obj[17]));
                ;
                campaignDetRequest.setQueue(String.valueOf(obj[18]));
                campaignDetRequest.setDispositionID(String.valueOf(obj[19]));
                campaignDetRequest.setDailingoption(String.valueOf(obj[20]));
                campaignDetRequest.setQueueName(String.valueOf(obj[21]));
                campaignDetRequest.setCampaignType(String.valueOf(obj[22]));
                campaignDetRequest.setTenantId(String.valueOf(obj[31]));

                campaignDetRequest.setForceacw(CommonUtil.nullRemove(String.valueOf(obj[23])));
                campaignDetRequest.setAcwseconds(CommonUtil.nullRemove(String.valueOf(obj[24])));
                campaignDetRequest.setAutoanswer(CommonUtil.nullRemove(String.valueOf(obj[25])));
                campaignDetRequest.setAutoanswervalue(CommonUtil.nullRemove(String.valueOf(obj[26])));
                campaignDetRequest.setNoanswer(CommonUtil.nullRemove(String.valueOf(obj[27])));
                campaignDetRequest.setRoutingStrategy(CommonUtil.nullRemove(String.valueOf(obj[29])));
                campaignDetRequest.setSkillName(CommonUtil.nullRemove(String.valueOf(obj[28])));
                campaignDetRequest.setServiceLevelGoal(CommonUtil.nullRemove(String.valueOf(obj[30])));
                campaignDetRequest.setAgentList(null);

                if (campainWeekDetList != null && campainWeekDetList.containsKey(campaignDetRequest.getCampaignId()))
                    campaignDetRequest.setWeekDaysTime(campainWeekDetList.get(campaignDetRequest.getCampaignId()));
                campaignDetList.add(campaignDetRequest);
                campaignDetRequest.setSchedulerEnabled(campaignDao.getCampaignStatus(campaignDetRequest.getCampaignId()));
                campaignDetRequest.setFrontstatus(campaignDao.getFrontCampaignStatus(campaignDetRequest.getCampaignId()));
                logger.info("Campaign Details :" + campaignDetRequest.toString());
            }
        }
        return campaignDetList;
    }


    @Override
    public List<CampaignDetRequest> getCampaignDetList() {
        List<CampaignDetRequest> campaignDetList;
        campaignDetList = new ArrayList<>();

        List<Object[]> campainDetObjList = campaignDao.getCampaignDet();
        Map<String, List<CampaignWeekDetRequest>> campainWeekDetList = campaignDao.getCampaignWeekDet();
        if (campainDetObjList != null && !campainDetObjList.isEmpty()) {
            for (Object[] obj : campainDetObjList) {
                CampaignDetRequest campaignDetRequest = new CampaignDetRequest();
                campaignDetRequest.setCampaignId(String.valueOf(obj[0]));
                campaignDetRequest.setCampaignName(String.valueOf(obj[1]));
                campaignDetRequest.setCampaignActive(String.valueOf(obj[3]));
                campaignDetRequest.setMaxAdvNotice(String.valueOf(obj[4]));
                campaignDetRequest.setRetryDelay(String.valueOf(obj[5]));
                campaignDetRequest.setRetryCount(String.valueOf(obj[6]));
                campaignDetRequest.setConcurrentCall(String.valueOf(obj[7]));
                campaignDetRequest.setStartDate(String.valueOf(obj[8]));
                campaignDetRequest.setStartTime(String.valueOf(obj[9]));
                campaignDetRequest.setEndDate(String.valueOf(obj[10]));
                campaignDetRequest.setEndTime(String.valueOf(obj[11]));
                campaignDetRequest.setFtpLocation(String.valueOf(obj[12]));
                if (obj[13] != null && !";".equalsIgnoreCase(String.valueOf(obj[13]))) {
                    String[] ftpCredendials = String.valueOf(obj[13]).split(";");
                    campaignDetRequest.setFtpUsername(ftpCredendials[0]);
                    campaignDetRequest.setFtpPassword(ftpCredendials[1]);
                }
                campaignDetRequest.setFileName(String.valueOf(obj[14]));
                //campaignDetRequest.setCallBefore(String.valueOf(obj[15]));
                campaignDetRequest.setDncId(String.valueOf(obj[15]));
                campaignDetRequest.setUserGroup(String.valueOf(obj[16]));
                campaignDetRequest.setDailingMode(String.valueOf(obj[17]));
                campaignDetRequest.setQueue(String.valueOf(obj[18]));
                campaignDetRequest.setDispositionID(String.valueOf(obj[19]));
                campaignDetRequest.setDailingoption(String.valueOf(obj[20]));
                campaignDetRequest.setQueueName(String.valueOf(obj[21]));

                campaignDetRequest.setCampaignType(String.valueOf(obj[22]));
                //				campaignDetRequest.setForceacw(String.valueOf(obj[22]));
                //				campaignDetRequest.setAcwseconds(String.valueOf(obj[23]));
                //				campaignDetRequest.setAutoanswer(String.valueOf(obj[24]));
                //				campaignDetRequest.setAutoanswervalue(String.valueOf(obj[25]));
                //				campaignDetRequest.setNoanswer(String.valueOf(obj[26]));

                campaignDetRequest.setForceacw(CommonUtil.nullRemove(String.valueOf(obj[23])));
                campaignDetRequest.setAcwseconds(CommonUtil.nullRemove(String.valueOf(obj[24])));
                campaignDetRequest.setAutoanswer(CommonUtil.nullRemove(String.valueOf(obj[25])));
                campaignDetRequest.setAutoanswervalue(CommonUtil.nullRemove(String.valueOf(obj[26])));
                campaignDetRequest.setNoanswer(CommonUtil.nullRemove(String.valueOf(obj[27])));
                campaignDetRequest.setRoutingStrategy(CommonUtil.nullRemove(String.valueOf(obj[29])));
                campaignDetRequest.setSkillName(CommonUtil.nullRemove(String.valueOf(obj[28])));
                campaignDetRequest.setServiceLevelGoal(CommonUtil.nullRemove(String.valueOf(obj[30])));
                campaignDetRequest.setAgentList(null);
                if (campainWeekDetList != null && campainWeekDetList.containsKey(campaignDetRequest.getCampaignId()))
                    campaignDetRequest.setWeekDaysTime(campainWeekDetList.get(campaignDetRequest.getCampaignId()));
                campaignDetList.add(campaignDetRequest);
//                campaignStatus = new CampaignStatus();
//                campaignStatus.setCampaignId(campaignDetRequest.getCampaignId());
                campaignDetRequest.setSchedulerEnabled(campaignDao.getCampaignStatus(campaignDetRequest.getCampaignId()));
                campaignDetRequest.setFrontstatus(campaignDao.getFrontCampaignStatus(campaignDetRequest.getCampaignId()));
                logger.info("Campaign Details :" + campaignDetRequest.toString());
            }
        }
        return campaignDetList;
    }

    @Override
    public List<CampaignDetRequest> getCampaignDetActiveStatus() {
        List<CampaignDetRequest> campaignDetList;
        campaignDetList = new ArrayList<>();
        CampaignStatus campaignStatus = null;
        List<Object[]> campainDetObjList = campaignDao.getCampaignDetActiveStatus();
        Map<String, List<CampaignWeekDetRequest>> campainWeekDetList = campaignDao.getCampaignWeekDet();
        if (campainDetObjList != null && !campainDetObjList.isEmpty()) {
            for (Object[] obj : campainDetObjList) {
                CampaignDetRequest campaignDetRequest = new CampaignDetRequest();
                campaignDetRequest.setCampaignId(String.valueOf(obj[0]));
                campaignDetRequest.setCampaignName(String.valueOf(obj[1]));
                campaignDetRequest.setCampaignActive(String.valueOf(obj[3]));
                campaignDetRequest.setMaxAdvNotice(String.valueOf(obj[4]));
                campaignDetRequest.setRetryDelay(String.valueOf(obj[5]));
                campaignDetRequest.setRetryCount(String.valueOf(obj[6]));
                campaignDetRequest.setConcurrentCall(String.valueOf(obj[7]));
                campaignDetRequest.setStartDate(String.valueOf(obj[8]));
                campaignDetRequest.setStartTime(String.valueOf(obj[9]));
                campaignDetRequest.setEndDate(String.valueOf(obj[10]));
                campaignDetRequest.setEndTime(String.valueOf(obj[11]));
                campaignDetRequest.setFtpLocation(String.valueOf(obj[12]));
                if (obj[13] != null && !";".equalsIgnoreCase(String.valueOf(obj[13]))) {
                    String[] ftpCredendials = String.valueOf(obj[13]).split(";");
                    campaignDetRequest.setFtpUsername(ftpCredendials[0]);
                    campaignDetRequest.setFtpPassword(ftpCredendials[1]);
                }
                campaignDetRequest.setFileName(String.valueOf(obj[14]));
                //campaignDetRequest.setCallBefore(String.valueOf(obj[15]));
                campaignDetRequest.setDncId(String.valueOf(obj[15]));
                campaignDetRequest.setUserGroup(String.valueOf(obj[16]));
                campaignDetRequest.setDailingMode(String.valueOf(obj[17]));
                campaignDetRequest.setQueue(String.valueOf(obj[18]));
                campaignDetRequest.setDispositionID(String.valueOf(obj[19]));
                campaignDetRequest.setDailingoption(String.valueOf(obj[20]));
                campaignDetRequest.setQueueName(String.valueOf(obj[21]));
                campaignDetRequest.setSkillName(String.valueOf(obj[22]));
                campaignDetRequest.setRoutingStrategy(String.valueOf(obj[23]));
                campaignDetRequest.setTenantId(String.valueOf(obj[24]));

                //				campaignDetRequest.setForceacw(String.valueOf(obj[22]));
                //				campaignDetRequest.setAcwseconds(String.valueOf(obj[23]));
                //				campaignDetRequest.setAutoanswer(String.valueOf(obj[24]));
                //				campaignDetRequest.setAutoanswervalue(String.valueOf(obj[25]));
                //				campaignDetRequest.setNoanswer(String.valueOf(obj[26]));
                if (campainWeekDetList != null && campainWeekDetList.containsKey(campaignDetRequest.getCampaignId()))
                    campaignDetRequest.setWeekDaysTime(campainWeekDetList.get(campaignDetRequest.getCampaignId()));
                campaignDetList.add(campaignDetRequest);
                //                campaignStatus = new CampaignStatus();
//                campaignStatus.setCampaignId(campaignDetRequest.getCampaignId());
                campaignDetRequest.setSchedulerEnabled(campaignDao.getCampaignStatus(campaignDetRequest.getCampaignId()));
                campaignDetRequest.setFrontstatus(campaignDao.getFrontCampaignStatus(campaignDetRequest.getCampaignId()));
                logger.info("Campaign Details :" + campaignDetRequest.toString());
            }
        }
        return campaignDetList;
    }

    @Override
    public List<CampaignDetRequest> getCampaignDetActiveStatus_T() {
        List<CampaignDetRequest> campaignDetList;
        campaignDetList = new ArrayList<>();
        CampaignStatus campaignStatus = null;
        List<Object[]> campainDetObjList = campaignDao.getCampaignDetActiveStatus_T();
        Map<String, List<CampaignWeekDetRequest>> campainWeekDetList = campaignDao.getCampaignWeekDet_T();
        if (campainDetObjList != null && !campainDetObjList.isEmpty()) {
            for (Object[] obj : campainDetObjList) {
                CampaignDetRequest campaignDetRequest = new CampaignDetRequest();
                campaignDetRequest.setCampaignId(String.valueOf(obj[0]));
                campaignDetRequest.setCampaignName(String.valueOf(obj[1]));
                campaignDetRequest.setCampaignActive(String.valueOf(obj[3]));
                campaignDetRequest.setMaxAdvNotice(String.valueOf(obj[4]));
                campaignDetRequest.setRetryDelay(String.valueOf(obj[5]));
                campaignDetRequest.setRetryCount(String.valueOf(obj[6]));
                campaignDetRequest.setConcurrentCall(String.valueOf(obj[7]));
                campaignDetRequest.setStartDate(String.valueOf(obj[8]));
                campaignDetRequest.setStartTime(String.valueOf(obj[9]));
                campaignDetRequest.setEndDate(String.valueOf(obj[10]));
                campaignDetRequest.setEndTime(String.valueOf(obj[11]));
                campaignDetRequest.setFtpLocation(String.valueOf(obj[12]));
                if (obj[13] != null && !";".equalsIgnoreCase(String.valueOf(obj[13]))) {
                    String[] ftpCredendials = String.valueOf(obj[13]).split(";");
                    campaignDetRequest.setFtpUsername(ftpCredendials[0]);
                    campaignDetRequest.setFtpPassword(ftpCredendials[1]);
                }
                campaignDetRequest.setFileName(String.valueOf(obj[14]));
                //campaignDetRequest.setCallBefore(String.valueOf(obj[15]));
                campaignDetRequest.setDncId(String.valueOf(obj[15]));
                campaignDetRequest.setUserGroup(String.valueOf(obj[16]));
                campaignDetRequest.setDailingMode(String.valueOf(obj[17]));
                campaignDetRequest.setQueue(String.valueOf(obj[18]));
                campaignDetRequest.setDispositionID(String.valueOf(obj[19]));
                campaignDetRequest.setDailingoption(String.valueOf(obj[20]));
                campaignDetRequest.setQueueName(String.valueOf(obj[21]));
                campaignDetRequest.setSkillName(String.valueOf(obj[22]));
                campaignDetRequest.setRoutingStrategy(String.valueOf(obj[23]));
                campaignDetRequest.setTenantId(String.valueOf(obj[24]));

                //				campaignDetRequest.setForceacw(String.valueOf(obj[22]));
                //				campaignDetRequest.setAcwseconds(String.valueOf(obj[23]));
                //				campaignDetRequest.setAutoanswer(String.valueOf(obj[24]));
                //				campaignDetRequest.setAutoanswervalue(String.valueOf(obj[25]));
                //				campaignDetRequest.setNoanswer(String.valueOf(obj[26]));
                String key = campaignDetRequest.getCampaignId()+"_"+campaignDetRequest.getTenantId();
                if (campainWeekDetList != null && campainWeekDetList.containsKey(key))
                    campaignDetRequest.setWeekDaysTime(campainWeekDetList.get(key));
                campaignDetList.add(campaignDetRequest);
                //                campaignStatus = new CampaignStatus();
//                campaignStatus.setCampaignId(campaignDetRequest.getCampaignId());
                campaignDetRequest.setSchedulerEnabled(campaignDao.getCampaignStatus_T(campaignDetRequest.getCampaignId(),campaignDetRequest.getTenantId()));
                campaignDetRequest.setFrontstatus(campaignDao.getFrontCampaignStatus_T(campaignDetRequest.getCampaignId(),campaignDetRequest.getTenantId()));
                logger.info("Campaign Details :" + campaignDetRequest.toString());
            }
        }
        return campaignDetList;
    }

    
    @Override
    public List<CampaignRequest> getCampaignNameList() {
        List<CampaignRequest> campaignDetList;
        campaignDetList = new ArrayList<>();
        CampaignStatus campaignStatus = null;
        List<Object[]> campainDetObjList = campaignDao.getCampaignDet();
        Map<String, List<CampaignWeekDetRequest>> campainWeekDetList = campaignDao.getCampaignWeekDet();
        if (campainDetObjList != null && !campainDetObjList.isEmpty()) {
            for (Object[] obj : campainDetObjList) {
                CampaignRequest campaignDetRequest = new CampaignRequest();
                campaignDetRequest.setCampaignId(String.valueOf(obj[0]));
                campaignDetRequest.setCampaignName(String.valueOf(obj[1]));
                campaignDetRequest.setCampaignActive(String.valueOf(obj[3]));
                campaignDetRequest.setStartDate(String.valueOf(obj[8]));
                campaignDetRequest.setStartTime(String.valueOf(obj[9]));
                campaignDetRequest.setEndDate(String.valueOf(obj[10]));
                campaignDetRequest.setEndTime(String.valueOf(obj[11]));
                campaignDetList.add(campaignDetRequest);
            }
        }
        return campaignDetList;
    }

    @Override
    public String getSkillSetName(String queueId) {
        return campaignDao.getSkillSetName(queueId);
    }

    @Override
    public ResponseEntity<GenericResponse> updateCampaign(CampaignDetRequest campaignDetRequest) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            if (campaignDetRequest.getDailingMode() != null && campaignDetRequest.getDailingMode().equalsIgnoreCase("preview")) {
                List<CampaignLiveStatus> previewList = campaignDao.getCampaignisPreviewList();
                myEventListener.sendRunningcampaignList(previewList);
                logger.info("sending the campaign live status in webrtc ....for tenantId : ",TenantContext.getTenantId());
            } else {
                logger.info("Not sending the campaign live status in webrtc .... campaign is : " + campaignDetRequest.getDailingMode());
            }
            boolean isUpdated = campaignDao.updateCampaign(campaignDetRequest);
            if (isUpdated) {
                genericResponse.setStatus(200);
                genericResponse.setValue("Success");
                genericResponse.setMessage("Campaign updated successfully");
            } else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Error occured while updating Campaign");
            }
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::updateCampaign " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occured while updating Campaign");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @Override
    public ResponseEntity<GenericResponse> startResumeCampaignStatus(String campaginId, String frontStatus) {
        GenericResponse genericResponse = new GenericResponse();
        try {
//            if (getCampaignisPreview(campaginId)) {
//                CampaignStatus status = new CampaignStatus();
//                status.setCampaignStatus(frontStatus);
//                status.setCampaignId(campaginId);
//                myEventListener.sendCampaignFrontStatus(status);
//                logger.info("Sending the campaign status as " + frontStatus + ", Id : " + campaginId);
//            } else {
//                logger.info("Not a Preview, Sending the campaign status as " + frontStatus + ", Id : " + campaginId);
//            }
            boolean isTrue = getCampaignisPreview(campaginId);
            boolean isUpdated = campaignDao.startResumeCampaignStatus(campaginId, frontStatus);
            if (isTrue) {
                List<CampaignLiveStatus> previewList = campaignDao.getCampaignisPreviewList();

                myEventListener.sendRunningcampaignList(previewList);
                logger.info("sending the campaign live status in webrtc ....for tenantId : ",TenantContext.getTenantId());
            } else {
                logger.info("Not a Preview Campaign Id");
            }
            if (isUpdated) {
                genericResponse.setStatus(200);
                genericResponse.setValue("Success");
                genericResponse.setMessage("Campaign updated successfully");
            } else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Error occured while updating Campaign");
            }
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::updateCampaign " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occured while updating Campaign");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    private boolean getCampaignisPreview(String campaginId) {
        return campaignDao.getCampaignisPreview(campaginId);
    }

    @Override
    public ResponseEntity<GenericResponse> stopPauseCampaignStatus(String campaginId, String frontStatus) {
        GenericResponse genericResponse = new GenericResponse();
        try {

            boolean isTrue = getCampaignisPreview(campaginId);
//            if (getCampaignisPreview(campaginId)) {
//                CampaignStatus status = new CampaignStatus();
//                status.setCampaignStatus(frontStatus);
//                status.setCampaignId(campaginId);
//                myEventListener.sendCampaignFrontStatus(status);
//                logger.info("Sending the campaign status as " + frontStatus + ", Id : " + campaginId);
//            } else {
//                logger.info("Not a Preview, Sending the campaign status as " + frontStatus + ", Id : " + campaginId);
//            }
            boolean isUpdated = campaignDao.stopPauseCampaignStatus(campaginId, frontStatus);
            if (isTrue) {
                List<CampaignLiveStatus> previewList = campaignDao.getCampaignisPreviewList();
                myEventListener.sendRunningcampaignList(previewList);
                logger.info("sending the campaign live status in webrtc ....for tenantId : ",TenantContext.getTenantId());
            } else {
                logger.info("Not a Preview Campaign Id");
            }
            if (isUpdated) {
                genericResponse.setStatus(200);
                genericResponse.setValue("Success");
                genericResponse.setMessage("Campaign updated successfully");
            } else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Error occured while updating Campaign");
            }
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::updateCampaign " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occured while updating Campaign");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }


    public ResponseEntity<GenericResponse> getCampaignisPreviewList() {
        GenericResponse genericResponse = new GenericResponse();
        try {

            List<CampaignLiveStatus> previewList = campaignDao.getCampaignisPreviewList();
            if (previewList != null && !previewList.isEmpty()) {
                genericResponse.setStatus(200);
                genericResponse.setValue(previewList);
                genericResponse.setMessage("Preview Campaign List");
            } else {
                genericResponse.setStatus(200);
                genericResponse.setValue("No Data Found");
                genericResponse.setMessage("No Running Preview Campaign List");
            }
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::updateCampaign " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occured while updating Campaign");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @Override
    public String isIVRCampaign(String campaignId) {
        String campaignType = campaignDao.isIVRCampaign(campaignId);
        logger.info("Campaign Type : " + campaignType);
        return campaignType;
    }


    @Override
    public ResponseEntity<GenericResponse> updateCallDetail(UpdateCallDetRequest updateCallDetRequest) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            logger.info("From update call detail disposition: {}", updateCallDetRequest.getDisposition());

            String isAbandoned = campaignDao.IsCallQueueAbandoned(updateCallDetRequest.getActionid());
            logger.info("Result for action id {}: {}", updateCallDetRequest.getActionid(), isAbandoned);
            if ("Y".equalsIgnoreCase(isAbandoned)) {
                updateCallDetRequest.setDisposition("ABANDONED");
                logger.info("Abandoned is set to disposition for the action id {} based on queue event detail.", updateCallDetRequest.getActionid());
            }

            logger.info("**********UPDATE CALL DETAILS INPUT**********");
            logger.debug("Phone : " + updateCallDetRequest.getPhone());
            logger.debug("Call Unique Id : " + updateCallDetRequest.getUniqueid());
            logger.info("Call Duration: " + updateCallDetRequest.getCallduration());
            logger.info("Action Id: " + updateCallDetRequest.getActionid());
            logger.info("Survey Rating: " + updateCallDetRequest.getSurveyrating());
            logger.info("Call start time " + updateCallDetRequest.getCallStartTime());
            logger.info("Call end time " + updateCallDetRequest.getCallEndTime());
            logger.info("Dial Status " + updateCallDetRequest.getDialstatus());
            logger.info("Disposition : " + updateCallDetRequest.getDisposition()); //
            logger.info("HangUp Code : " + updateCallDetRequest.getHangupcode());
            logger.info("HangUp Reason : " + updateCallDetRequest.getHangupreason());
            logger.info("Call Answer: " + updateCallDetRequest.getCallanswer());
            logger.info("Call TalkTime: " + updateCallDetRequest.getCalltalktime());
            logger.info("Hangup Text : " + updateCallDetRequest.getHanguptext());
            logger.info("Survey Rating : " + updateCallDetRequest.getSurveyrating());
            //			logger.info("PbXExt : " + updateCallDetRequest.getPbxExt());

            //	logger.info("Hangupcode: " + updateCallDetRequest.getHangupcode());

            boolean isUpdated = campaignDao.updateCallDetail(updateCallDetRequest);
            if (isUpdated) {
                String campaignID = campaignDao.getCampIdbasedonactionId(updateCallDetRequest.getActionid());
                int campaignRetryCount = campaignDao.getCampRetryCount(campaignID,updateCallDetRequest.getTenantId()) + 1;
                logger.info("Campaign Retry Count + 1 : " + campaignRetryCount);
                //                if (updateCallDetRequest.getRetryCount() == campaignRetryCount || updateCallDetRequest.getDisposition().equalsIgnoreCase("ANSWERED")) {
                //                    campaignDao.updateNTCStatusbyActionId(updateCallDetRequest.getActionid());
                //                } else {
                //                    logger.info("Update NTC is not set for this action Id  : " + updateCallDetRequest.getActionid());
                //                }
                int retrycount = updateCallDetRequest.getRetryCount();
                try {
                    campaignDao.updatecdrdetail(updateCallDetRequest);
                } catch (Exception e) {
                    logger.error("updatecdrdetail response failure " + e.getMessage());
                }

                if (campaignID == null || campaignID.isEmpty()) {
                    logger.info("Not able to fetch Campaign ID based on Action ID :" + updateCallDetRequest.getActionid());
                    logger.info("Hence SMS is not triggered");
                } else {
                    logger.info("Campaign ID for the Action ID :" + updateCallDetRequest.getActionid() + " :: " + campaignID);
                    if (updateCallDetRequest.getDisposition() == null || !updateCallDetRequest.getDisposition().equalsIgnoreCase("ANSWERED")) {
                        logger.info("Campaign Retry Count :" + campaignRetryCount);
                        retrycount = retrycount + 1;
                        if (retrycount >= campaignRetryCount) {
                            if (isSmsEnabled != null && isSmsEnabled.equalsIgnoreCase("true")) {
                                String language = campaignDao.getLanguageBasedonActionId(updateCallDetRequest.getActionid());
                                logger.info("SMS Service class Lang received is :" + language);
                                String status = smsAPIIntegration.sendSMS(updateCallDetRequest.getPhone(), language, updateCallDetRequest.getActionid());
                                logger.info("SMS Service class Status received is :" + status);
                                if (status != null && status.equalsIgnoreCase("SUCCESS")) {
                                    logger.info("SMS trigerred successfully");
                                    campaignDao.updateSMSStatus(updateCallDetRequest.getActionid());
                                } else {
                                    logger.info("Failed to trigger SMS");
                                }
                            } else {
                                logger.info("SMS featured is disabled...");
                            }
                        } else {
                            logger.info("Retry count is :" + retrycount + "which is less than or equal to Campaign Max Count" + campaignRetryCount + "Hence not invoking SMS");
                        }
                    } else {
                        logger.info("Caller Status is Answered Hence not invoking SMS");
                    }
                }
                genericResponse.setStatus(200);
                genericResponse.setValue("Success");
                genericResponse.setMessage("Call Details updated successfully");
            } else {
                logger.info("Update Call Detail failed for the campaign ID " + updateCallDetRequest.getActionid());
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Error occured while updating Call Details");
            }
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::update Call Detail " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occured while updating Call Details");
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }


    @Override
    public ResponseEntity<GenericResponse> updateCallDetailbySP(UpdateCallDetRequest updateCallDetRequest) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            logger.info("From update call detail disposition: {}", updateCallDetRequest.getDisposition());

            logger.info("**********UPDATE CALL DETAILS INPUT**********");
            logger.debug("Phone : " + updateCallDetRequest.getPhone());
            logger.debug("Call Unique Id : " + updateCallDetRequest.getUniqueid());
            logger.info("Call Duration: " + updateCallDetRequest.getCallduration());
            logger.info("Action Id: " + updateCallDetRequest.getActionid());
            logger.info("Survey Rating: " + updateCallDetRequest.getSurveyrating());
            logger.info("Call start time " + updateCallDetRequest.getCallStartTime());
            logger.info("Call end time " + updateCallDetRequest.getCallEndTime());
            logger.info("Dial Status " + updateCallDetRequest.getDialstatus());
            logger.info("Disposition : " + updateCallDetRequest.getDisposition()); //
            logger.info("HangUp Code : " + updateCallDetRequest.getHangupcode());
            logger.info("HangUp Reason : " + updateCallDetRequest.getHangupreason());
            logger.info("Call Answer: " + updateCallDetRequest.getCallanswer());
            logger.info("Call TalkTime: " + updateCallDetRequest.getCalltalktime());
            logger.info("Hangup Text : " + updateCallDetRequest.getHanguptext());
            logger.info("Survey Rating : " + updateCallDetRequest.getSurveyrating());
            logger.info("TenantId : "+updateCallDetRequest.getTenantId());
            logger.info("WHich Party Dispostion : "+updateCallDetRequest.getDispositionSide());
            //			logger.info("PbXExt : " + updateCallDetRequest.getPbxExt());

            //	logger.info("Hangupcode: " + updateCallDetRequest.getHangupcode());

            boolean isUpdated = campaignDao.updateCallDetailbySP(updateCallDetRequest);
            if (isUpdated) {
                String campaignID = campaignDao.getCampIdbasedonactionId(updateCallDetRequest.getActionid());
                int campaignRetryCount = campaignDao.getCampRetryCount(campaignID,updateCallDetRequest.getTenantId()) + 1;
                logger.info("Campaign Retry Count + 1 : " + campaignRetryCount);
                //                if (updateCallDetRequest.getRetryCount() == campaignRetryCount || updateCallDetRequest.getDisposition().equalsIgnoreCase("ANSWERED")) {
                //                    campaignDao.updateNTCStatusbyActionId(updateCallDetRequest.getActionid());
                //                } else {
                //                    logger.info("Update NTC is not set for this action Id  : " + updateCallDetRequest.getActionid());
                //                }
                int retrycount = updateCallDetRequest.getRetryCount();
//                try {
//                    campaignDao.updatecdrdetail(updateCallDetRequest);
//                } catch (Exception e) {
//                    logger.error("updatecdrdetail response failure " + e.getMessage());
//                }

                if (campaignID == null || campaignID.isEmpty()) {
                    logger.info("Not able to fetch Campaign ID based on Action ID :" + updateCallDetRequest.getActionid());
                    logger.info("Hence SMS is not triggered");
                } else {
                    logger.info("Campaign ID for the Action ID :" + updateCallDetRequest.getActionid() + " :: " + campaignID);
                    if (updateCallDetRequest.getDisposition() == null || !updateCallDetRequest.getDisposition().equalsIgnoreCase("ANSWERED")) {
                        logger.info("Campaign Retry Count :" + campaignRetryCount);
                        retrycount = retrycount + 1;
                        if (retrycount >= campaignRetryCount) {
                            if (isSmsEnabled != null && isSmsEnabled.equalsIgnoreCase("true")) {
                                String language = campaignDao.getLanguageBasedonActionId(updateCallDetRequest.getActionid());
                                logger.info("SMS Service class Lang received is :" + language);
                                String status = smsAPIIntegration.sendSMS(updateCallDetRequest.getPhone(), language, updateCallDetRequest.getActionid());
                                logger.info("SMS Service class Status received is :" + status);
                                if (status != null && status.equalsIgnoreCase("SUCCESS")) {
                                    logger.info("SMS trigerred successfully");
                                    campaignDao.updateSMSStatus(updateCallDetRequest.getActionid());
                                } else {
                                    logger.info("Failed to trigger SMS");
                                }
                            } else {
                                logger.info("SMS featured is disabled...");
                            }
                        } else {
                            logger.info("Retry count is :" + retrycount + "which is less than or equal to Campaign Max Count" + campaignRetryCount + "Hence not invoking SMS");
                        }
                    } else {
                        logger.info("Caller Status is Answered Hence not invoking SMS");
                    }
                }
                genericResponse.setStatus(200);
                genericResponse.setValue("Success");
                genericResponse.setMessage("Call Details updated successfully");
            } else {
                logger.info("Update Call Detail failed for the campaign ID " + updateCallDetRequest.getActionid());
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Error occured while updating Call Details");
            }
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::update Call Detail " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occured while updating Call Details");
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @Override
    public QueueConfig getQueueName(String queueName) {
        return campaignDao.getQueueConfig(queueName);
    }

    @Override
    public String getStrategy(String campaignId) {
        return campaignDao.getStrategy(campaignId);
    }

    @Override
    public boolean updateCallStatus(String destinationChannel, String dialStatus, String actionId) {
        return campaignDao.updateCallStatus(destinationChannel, dialStatus, actionId);
    }

    @Override
    public String getAvailableAgent(String skillName, String routingStrategy, String campaignId
    ,String tenantId
    ) {

        List<AgentDetailDTO> agents = redisService.getAllUsers(tenantId);
        logger.info("🔍 Fetching available agents for Campaign Id {} and Skillset {} tenantId {} ", campaignId, skillName,tenantId);
        if (agents == null || agents.isEmpty()) {
            logger.info("No Agent is available");
            return null;
        }
        List<AgentDetailDTO> filteredAgents = agents.stream()
                .filter(agent -> agent != null &&
                        agent.getAgentRequest() != null &&
                        agent.getAgentRequest().getCampaignId() != null &&
                        campaignId != null &&
                        campaignId.equalsIgnoreCase(agent.getAgentRequest().getCampaignId()))
                .filter(agent -> agent != null &&
                        agent.getAgentRequest() != null &&
                        agent.getAgentRequest().getType() != null &&
                        "Outbound".equalsIgnoreCase(agent.getAgentRequest().getType()))
                .filter(agent -> agent.getSkillSetDetails() != null &&
                        skillName != null &&
                        agent.getSkillSetDetails().stream()
                                .anyMatch(skill -> skill != null &&
                                        skill.getSkillSetName() != null &&
                                        skillName.equalsIgnoreCase(skill.getSkillSetName())))
                .collect(Collectors.toList());


        logger.info("This Campaign Id {} is on Skillset {} ", campaignId, skillName);
        if (filteredAgents.isEmpty()) {
            logger.info("No Agent is available on this skillset");
            return null;
        }


        return filteredAgents.stream()
                .filter(agent -> {
                    String status = agent.getAgentRequest() != null
                            ? agent.getAgentRequest().getCurrStatus()
                            : null;
                    return status != null && !status.isEmpty() && status.equalsIgnoreCase("Ready");
                })
                .filter(agent -> {
                    String time = agent.getAgentCallData().getLast_call_end_time();
                    return time != null && !time.isEmpty();
                })
                .min(Comparator.comparing(agent -> parseTimeSafe(agent.getAgentCallData().getLast_call_end_time())))
                .map(AgentDetailDTO::getPbxExtn)
                .orElse(null);
    }
    public String getAvailableAgentforScheduled(String tenantId) {
        logger.info("🔍 Fetching available agents for Scheduled Call back agents ...");
        List<AgentDetailDTO> agents = redisService.getAllUsers(tenantId);

        if (agents == null || agents.isEmpty()) {
            logger.info("🔍 No agents found in Redis.");
            return null;
        }

        List<AgentDetailDTO> filteredAgents = agents.stream()
                .filter(Objects::nonNull)
                .filter(agent -> {
                    String status = agent.getAgentRequest() != null
                            ? agent.getAgentRequest().getCurrStatus()
                            : null;
                    return status != null && !status.isEmpty() && status.equalsIgnoreCase("Ready");
                })
                .filter(agent -> Boolean.TRUE.equals(agent.isAvailable()))
                .collect(Collectors.toList());

        if (filteredAgents.isEmpty()) {
            logger.info("🚫 No agents are currently marked as available.");
            return null;
        }

        Optional<AgentDetailDTO> selectedAgent = filteredAgents.stream()
                .filter(agent -> {
                    String status = agent.getAgentRequest() != null
                            ? agent.getAgentRequest().getCurrStatus()
                            : null;
                    return status != null && !status.isEmpty() && status.equalsIgnoreCase("Ready");
                })
                .filter(agent -> {
                    AgentCallData callData = agent.getAgentCallData();
                    if (callData == null) {
                        logger.warn("⚠️ Agent {} has null call data", agent.getUserId());
                        return false;
                    }
                    String lastCallEnd = callData.getLast_call_end_time();
                    return lastCallEnd != null && !lastCallEnd.trim().isEmpty();
                })

                .min(Comparator.comparing(agent ->
                        parseTimeSafe(agent.getAgentCallData().getLast_call_end_time(), agent.getUserId())));

        if (selectedAgent.isPresent()) {
            logger.info("✅ Selected agent based on earliest last call end time: {}", selectedAgent.get().getUserId());
            return selectedAgent.get().getPbxExtn();
        } else {
            logger.info("🟡 No valid last_call_end_time found. Returning first available agent: {}", filteredAgents.get(0).getUserId());
            return null;
        }
    }

    private LocalDateTime parseTimeSafe(String timeStr, String agentId) {
        try {
            // Adjust pattern to match your actual datetime format
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
            return LocalDateTime.parse(timeStr, formatter);
        } catch (Exception e) {
            logger.warn("❌ Failed to parse time '{}' for agent {}: {}", timeStr, agentId, e.getMessage());
            return LocalDateTime.MAX; // So this agent appears "last"
        }
    }


//    public String getAvailableAgentforScheduled() {
//
//        List<AgentDetailDTO> agents = redisService.getAllUsers();
//        if (agents == null || agents.isEmpty()) {
//            logger.info("No Agent is available");
//            return null;
//        }
//        List<AgentDetailDTO> filteredAgents = agents.stream()
//                .filter(agent -> agent != null &&
//                        agent.isAvailable()==true)
//                .collect(Collectors.toList());
//
//        if (filteredAgents.isEmpty()) {
//            logger.info("No Agent is available on this skillset");
//            return null;
//        }
//
//
//
//        return filteredAgents.stream()
//                .filter(agent -> {
//                    String time = agent.getAgentCallData().getLast_call_end_time();
//                    return time != null && !time.isEmpty();
//                })
//                .min(Comparator.comparing(agent -> parseTimeSafe(agent.getAgentCallData().getLast_call_end_time())))
//                .map(AgentDetailDTO::getPbxExtn)
//                .orElse(filteredAgents.get(0).getPbxExtn());
//    }

    @Override
    public InboundRouteConfig getInboundRouteConfig(String id) {
        return campaignDao.getInboundRouteConfig(id);
    }

    private LocalDateTime parseTimeSafe(String time) {
        try {
            return LocalDateTime.parse(time); // works if format is from LocalDateTime.toString()
        } catch (DateTimeParseException e) {
            try {
                // fallback: remove nanoseconds if present
                String trimmed = time.contains(".") ? time.split("\\.")[0] : time;
                return LocalDateTime.parse(trimmed);
            } catch (Exception ex) {
                // if still fails, use far-future fallback to deprioritize this agent
                return LocalDateTime.MAX;
            }
        }
    }


    @Override
    public boolean createContact(ContactDetDto contactDetDto) {
        boolean isCreated;
        try {
            isCreated = campaignDao.createContact(contactDetDto);
            logger.info("Is Created or not : " + isCreated);
        } catch (Exception e) {
            return false;
        }
        return isCreated;
    }

    @Override
    public Map<String, List<ContactDetDto>> getContactDet() {
        return campaignDao.getContactDet();
    }

    @Override
    public ResponseEntity<GenericResponse> validateCampaignName(CampaignDetRequest campaignDetRequest) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            boolean isValidated = campaignDao.validateCampaignName(campaignDetRequest);
            genericResponse.setStatus(200);
            genericResponse.setValue(isValidated);
            genericResponse.setMessage("Validation done");
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::updateCampaign " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue(true);
            genericResponse.setMessage("Error occured Validating Details");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }


    @Override
    public ResponseEntity<GenericResponseReport> summaryReport(ReportRequest reportRequest) {
        GenericResponseReport genericResponse = new GenericResponseReport();
        List<GenericHeaderResponse> headerlist = null;
        List<GenericHeaderResponse> subHeaderlist = null;
        List<Map<Object, Object>> valueList = null;
        try {
            List<Object[]> resultList = campaignDao.getSummaryReportDet(reportRequest);

            if (resultList != null && !resultList.isEmpty()) {
                headerlist = new ArrayList<GenericHeaderResponse>();
                subHeaderlist = new ArrayList<GenericHeaderResponse>();
                valueList = new ArrayList<Map<Object, Object>>();
                subHeaderlist.add(new GenericHeaderResponse("Campaign Name", "campaignName"));
                subHeaderlist.add(new GenericHeaderResponse("Campaign Date", "date"));
                subHeaderlist.add(new GenericHeaderResponse("List Length", "totalContact"));
                //				subHeaderlist.add(new GenericHeaderResponse("Contacts Called", "contactCalled"));
                subHeaderlist.add(new GenericHeaderResponse("Answered", "contactConnected"));
                subHeaderlist.add(new GenericHeaderResponse("Ringing No Answer", "answered"));
                subHeaderlist.add(new GenericHeaderResponse("Busy", "busy"));
                subHeaderlist.add(new GenericHeaderResponse("Not Reachable", "notreachable"));
                subHeaderlist.add(new GenericHeaderResponse("Voice Mail", "voicemail"));
                //				subHeaderlist.add(new GenericHeaderResponse("Invalid No", "invalidno"));
//                subHeaderlist.add(new GenericHeaderResponse("Abandoned", "Abandoned"));
                subHeaderlist.add(new GenericHeaderResponse("AbandonedInQueue", "AbandonedInQueue"));
                subHeaderlist.add(new GenericHeaderResponse("AbandonedBeforeQueue", "AbandonedBeforeQueue"));
                subHeaderlist.add(new GenericHeaderResponse("DNC", "dnc"));
                subHeaderlist.add(new GenericHeaderResponse("Others", "others"));
                /*
                 * subHeaderlist.add(new GenericHeaderResponse("Confirmed", "confirmed"));
                 * subHeaderlist.add(new GenericHeaderResponse("Cancelled", "canceleld"));
                 * subHeaderlist.add(new GenericHeaderResponse("Rescheduled", "rescheduled"));
                 * subHeaderlist.add(new GenericHeaderResponse("No Response", "noResponse"));
                 *
                 */

                headerlist.add(new GenericHeaderResponse("Campaign Summary Report", "", subHeaderlist));
                for (Object[] obj : resultList) {

                    Map<Object, Object> valueMap = new LinkedHashMap<>();
                    valueMap.put("campaignName", obj[0]);
                    valueMap.put("date", obj[1]);
                    valueMap.put("totalContact", obj[2]);
                    valueMap.put("contactCalled", obj[3]);
                    valueMap.put("contactConnected", obj[4]);
                    valueMap.put("answered", obj[5]);
                    valueMap.put("busy", obj[6]);
                    valueMap.put("notreachable", obj[7]);
                    valueMap.put("voicemail", obj[10]);
                    //					valueMap.put("invalidno", obj[8]);
//                    valueMap.put("Abandoned", obj[9]);
                    valueMap.put("AbandonedInQueue", obj[9]);
                    valueMap.put("AbandonedBeforeQueue", obj[10]);
                    valueMap.put("dnc", obj[8]);
                    valueMap.put("others", obj[16]);
                    /*
                     * valueMap.put("confirmed", obj[7]); valueMap.put("canceleld", obj[8]);
                     * valueMap.put("rescheduled", obj[9]); valueMap.put("noResponse", obj[10]);
                     */
                    valueList.add(valueMap);
                }
                genericResponse.setStatus(200);
                genericResponse.setHeader(headerlist);
                genericResponse.setValue(valueList);
                genericResponse.setMessage("Data fetched sucessfully");
            } else {
                genericResponse.setStatus(200);
                genericResponse.setValue(null);
                genericResponse.setMessage("No data found");
            }
        } catch (Exception e) {

            logger.error("Error in CampaignServiceImpl::summaryReport " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue(null);
            genericResponse.setMessage("Error occured generating report");
        }
        return new ResponseEntity<GenericResponseReport>(new GenericResponseReport(genericResponse), HttpStatus.OK);
    }


    @Override
    public ResponseEntity<InputStreamResource> downloadSummaryReport(ReportRequest reportRequest) {
        // String previousVal = null;
        Workbook workbook = new XSSFWorkbook();
        try {
            String currentDirectory = System.getProperty("user.dir");
            Sheet sheet1 = null;
            final String fileName = currentDirectory + "\\Summary_Report.xlsx";
            sheet1 = workbook.createSheet("Summary Report");
            sheet1.setDefaultColumnWidth(10);
            CellStyle style = ExcelUtil.getCellStyleForHeader(workbook);
            CellStyle styleContent = ExcelUtil.getCellStyleForContent(workbook);
            List<Object[]> contactSummaryList = campaignDao.getSummaryReportDet(reportRequest);

            int row = 0;
            // Summary View Sheet
            row++;
            Row searchHeaderRow = sheet1.createRow(row);
            ExcelUtil.setCellValue(style, searchHeaderRow, 2, "Report Input Criteria");
            ExcelUtil.frameMerged(new CellRangeAddress(row, row, 2, 3), sheet1, workbook);

            row++;
            searchHeaderRow = sheet1.createRow(row);
            ExcelUtil.setCellValue(style, searchHeaderRow, 2, "Campaign Name");
            ExcelUtil.setCellValue(styleContent, searchHeaderRow, 3, reportRequest.getCampaignName());

            row++;
            searchHeaderRow = sheet1.createRow(row);
            ExcelUtil.setCellValue(style, searchHeaderRow, 2, "Start Date");
            ExcelUtil.setCellValue(styleContent, searchHeaderRow, 3, reportRequest.getStartDate());

            row++;
            searchHeaderRow = sheet1.createRow(row);
            ExcelUtil.setCellValue(style, searchHeaderRow, 2, "End Date");
            ExcelUtil.setCellValue(styleContent, searchHeaderRow, 3, reportRequest.getEndDate());
            ExcelUtil.setRegionBorderWithMedium(new CellRangeAddress(2, row, 2, 3), sheet1, workbook);

            row++;
            row++;
            row++;
            Row headerRow = sheet1.createRow(row);
            int firstRow = row;
            ExcelUtil.setCellValue(style, headerRow, 0, "Call Summary Report");
            ExcelUtil.frameMerged(new CellRangeAddress(row, row, 0, 10), sheet1, workbook);
            row++;

            Row subHeaderRow = sheet1.createRow(row);
            ExcelUtil.setCellValue(style, subHeaderRow, 0, "Campaign Name");
            ExcelUtil.setCellValue(style, subHeaderRow, 1, "Campaign Date");
            ExcelUtil.setCellValue(style, subHeaderRow, 2, "List Length");
            //			ExcelUtil.setCellValue(style, subHeaderRow, 3, "Contacts Called");
            ExcelUtil.setCellValue(style, subHeaderRow, 3, "Answered");
            ExcelUtil.setCellValue(style, subHeaderRow, 4, "Ringing No Answer");
            ExcelUtil.setCellValue(style, subHeaderRow, 5, "Busy");
            ExcelUtil.setCellValue(style, subHeaderRow, 6, "Not Reachable");

            //			ExcelUtil.setCellValue(style, subHeaderRow, 7, "Invalid No");
//            ExcelUtil.setCellValue(style, subHeaderRow, 7, "Abandoned");
//            ExcelUtil.setCellValue(style, subHeaderRow, 8, "Voice Mail");
//            ExcelUtil.setCellValue(style, subHeaderRow, 9, "DNC");
//            ExcelUtil.setCellValue(style, subHeaderRow, 10, "Others");


            ExcelUtil.setCellValue(style, subHeaderRow, 7, "Abandoned In Queue");
            ExcelUtil.setCellValue(style, subHeaderRow, 8, "Abandoned Before Queue");

            ExcelUtil.setCellValue(style, subHeaderRow, 9, "Voice Mail");
            ExcelUtil.setCellValue(style, subHeaderRow, 10, "DNC");
            ExcelUtil.setCellValue(style, subHeaderRow, 11, "Others");
            //			ExcelUtil.setCellValue(style, subHeaderRow, 10, "Confirmed");
            //			ExcelUtil.setCellValue(style, subHeaderRow, 11, "Cancelled");
            //			ExcelUtil.setCellValue(style, subHeaderRow, 12, "Rescheduled");
            //			ExcelUtil.setCellValue(style, subHeaderRow, 13, "No Response");

            String campaignId = reportRequest.getCampaignId();
            int dncCount = getDNSDetList(getDNCIDusingCampaignID(campaignId)).size();

            try {
                row++;
                if (contactSummaryList != null && !contactSummaryList.isEmpty()) {
                    for (Object[] obj : contactSummaryList) {
                        Row subHeaderValue = sheet1.createRow(row);
                        ExcelUtil.setCellValue(styleContent, subHeaderValue, 0, String.valueOf(obj[0]));
                        ExcelUtil.setCellValue(styleContent, subHeaderValue, 1, String.valueOf(obj[1]));
                        ExcelUtil.setCellValue(styleContent, subHeaderValue, 2, String.valueOf(obj[2]));
                        ExcelUtil.setCellValue(styleContent, subHeaderValue, 3, String.valueOf(obj[4]));
                        ExcelUtil.setCellValue(styleContent, subHeaderValue, 4, String.valueOf(obj[5]));
                        ExcelUtil.setCellValue(styleContent, subHeaderValue, 5, String.valueOf(obj[6]));
                        ExcelUtil.setCellValue(styleContent, subHeaderValue, 6, String.valueOf(obj[7]));
                        //						ExcelUtil.setCellValue(styleContent, subHeaderValue, 7, String.valueOf(obj[8]));

//                        ExcelUtil.setCellValue(styleContent, subHeaderValue, 7, String.valueOf(obj[9]));
//                        ExcelUtil.setCellValue(styleContent, subHeaderValue, 8, String.valueOf(obj[10]));
//                        ExcelUtil.setCellValue(styleContent, subHeaderValue, 9, String.valueOf(obj[11]));
//
//                        ExcelUtil.setCellValue(styleContent, subHeaderValue, 10, String.valueOf(obj[15]));

                        ExcelUtil.setCellValue(styleContent, subHeaderValue, 7, String.valueOf(obj[9]));
                        ExcelUtil.setCellValue(styleContent, subHeaderValue, 8, String.valueOf(obj[10]));

                        ExcelUtil.setCellValue(styleContent, subHeaderValue, 9, String.valueOf(obj[11]));
                        ExcelUtil.setCellValue(styleContent, subHeaderValue, 10, String.valueOf(obj[8]));

                        ExcelUtil.setCellValue(styleContent, subHeaderValue, 11, String.valueOf(obj[16]));
                        //						ExcelUtil.setCellValue(styleContent, subHeaderValue, 10, String.valueOf(obj[7]));
                        //						ExcelUtil.setCellValue(styleContent, subHeaderValue, 11, String.valueOf(obj[8]));
                        //						ExcelUtil.setCellValue(styleContent, subHeaderValue, 12, String.valueOf(obj[9]));
                        //						ExcelUtil.setCellValue(styleContent, subHeaderValue, 13, String.valueOf(obj[10]));
                        row++;
                    }
                }
                ExcelUtil.setRegionBorderWithMedium(new CellRangeAddress(firstRow, row - 1, 0, 11), sheet1, workbook);
                sheet1.autoSizeColumn(2, false);
                sheet1.autoSizeColumn(3, false);
                sheet1.autoSizeColumn(6, false);
            } catch (Exception e) {
                e.printStackTrace();
            }

            try {
                FileOutputStream outputStream = new FileOutputStream(fileName);
                workbook.write(outputStream);
                workbook.close();
            } catch (FileNotFoundException e) {
                e.printStackTrace();
            } catch (IOException e) {
                e.printStackTrace();
            }
            File file = new File(fileName);
            InputStreamResource resource1 = null;
            try {
                resource1 = new InputStreamResource(new FileInputStream(file));
            } catch (FileNotFoundException e) {
                e.printStackTrace();
            }
            return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "attachment;filename=" + file.getName())
                    .contentType(MediaType.parseMediaType("application/octet-stream")).contentLength(file.length())
                    .body(resource1);

        } catch (Exception e) {
        }
        return null;
    }

    @Override
    public ResponseEntity<GenericResponse> getUploadHistory(ReportRequest reportRequest) {
        GenericResponse genericResponse = new GenericResponse();
        List<Object[]> resultList = null;
        List<UploadHistoryDto> uploadHistoryList = null;
        try {
            resultList = campaignDao.getUploadHistory(reportRequest);
            if (resultList != null && !resultList.isEmpty()) {
                uploadHistoryList = new ArrayList<>();
                for (Object[] obj : resultList) {
                    UploadHistoryDto uploadHistoryDto = new UploadHistoryDto();
                    uploadHistoryDto.setUploadHistoryId(String.valueOf(obj[0]));
                    uploadHistoryDto.setCampaignId(String.valueOf(obj[1]));
                    uploadHistoryDto.setCampaignName(String.valueOf(obj[2]));
                    uploadHistoryDto.setUploadedOn(String.valueOf(obj[3]));
                    uploadHistoryDto.setFilename(String.valueOf(obj[4]));
                    uploadHistoryDto
                            .setContactUploaded(campaignDao.getTotalContactNo(uploadHistoryDto.getUploadHistoryId()));
                    uploadHistoryList.add(uploadHistoryDto);
                }
            }
            genericResponse.setStatus(200);
            genericResponse.setValue(uploadHistoryList);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::createCampaign " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @Override
    public ResponseEntity<GenericResponse> deleteContactByHistory(UpdateCallDetRequest updateCallDetRequest) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            boolean isDeleted = campaignDao.deleteContactByHistory(updateCallDetRequest);
            if (isDeleted) {
                genericResponse.setStatus(200);
                genericResponse.setValue("Success");
                genericResponse.setMessage("Contact deleted successfully");
            } else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Error occured while deleting contact details");
            }
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::deleteContactByHistory " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occured deleting contact details");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @Override
    public BigInteger insertUploadHistory(UploadHistoryDto uploadHistoryDto) {
        BigInteger historyId = null;
        try {
            historyId = campaignDao.insertUploadHistory(uploadHistoryDto);
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::deleteContactByHistory " + e);
            return historyId;
        }
        return historyId;
    }

    @Override
    public List<CustomerDataDto> getCustomerData() {
        return campaignDao.getCustomerData();
    }

    @Override
    public ResponseEntity<GenericResponse> getRetryReport(ReportRequest reportRequest) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            RetryCountDto retryCountDto = campaignDao.getRetryReport(reportRequest);

            if (retryCountDto != null) {
                genericResponse.setStatus(200);
                genericResponse.setValue(retryCountDto);
                genericResponse.setMessage("Contact fetched successfully");
            }

        } catch (Exception e) {
            logger.error("Error occured in CampaignServiceImpl::getRetryReport" + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occured while fetching the report details");
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @Override
    public ResponseEntity<GenericResponse> getRetryReport(ReportRequest reportRequest, String userGroup) throws Exception {
        GenericResponse genericResponse = new GenericResponse();
        try {
            RetryCountDto retryCountDto = campaignDao.getRetryReport(reportRequest, userGroup);

            if (retryCountDto != null) {
                genericResponse.setStatus(200);
                genericResponse.setValue(retryCountDto);
                genericResponse.setMessage("Contact fetched successfully");
            }

        } catch (Exception e) {
            logger.error("Error occured in CampaignServiceImpl::getRetryReport" + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occured while fetching the report details");
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @Override
    public ResponseEntity<GenericResponseReport> getLeadWiseSummary(ReportRequest reportRequest) {
        GenericResponseReport genericResponse = new GenericResponseReport();
        List<GenericHeaderResponse> headerlist = null;
        List<GenericHeaderResponse> subHeaderlist = null;
        List<Map<Object, Object>> valueList = null;
        try {
            List<Object[]> resultList = campaignDao.getLeadWiseSummary(reportRequest);
            if (resultList != null && !resultList.isEmpty()) {
                headerlist = new ArrayList<GenericHeaderResponse>();
                subHeaderlist = new ArrayList<GenericHeaderResponse>();
                valueList = new ArrayList<Map<Object, Object>>();


                //				ANSWERED,RINGING,NO ANSWER,BUSY,NOT REACHABLE,DNC,OTHERS
                subHeaderlist.add(new GenericHeaderResponse("List Length", "contactsUpload"));
                subHeaderlist.add(new GenericHeaderResponse("Total Contact", "totalDialed"));
                subHeaderlist.add(new GenericHeaderResponse("Answered", "answered"));

                //subHeaderlist.add(new GenericHeaderResponse("Contacts Connected", "contactConnected"));
                subHeaderlist.add(new GenericHeaderResponse("Ringing No Answer", "notanswered"));
                subHeaderlist.add(new GenericHeaderResponse("Busy", "busy"));
                subHeaderlist.add(new GenericHeaderResponse("Not Reachable", "notreachable"));
                subHeaderlist.add(new GenericHeaderResponse("AbandonedInQueue", "AbandonedInQueue"));
                subHeaderlist.add(new GenericHeaderResponse("AbandonedBeforeQueue", "AbandonedBeforeQueue"));
                subHeaderlist.add(new GenericHeaderResponse("Voice Mail", "voicemail"));
                subHeaderlist.add(new GenericHeaderResponse("Dnc", "dnc"));
                subHeaderlist.add(new GenericHeaderResponse("Others", "others"));





                /*
                 * subHeaderlist.add(new GenericHeaderResponse("Confirmed", "confirmed"));
                 * subHeaderlist.add(new GenericHeaderResponse("Cancelled", "canceleld"));
                 * subHeaderlist.add(new GenericHeaderResponse("Rescheduled", "rescheduled"));
                 * subHeaderlist.add(new GenericHeaderResponse("No Response", "noResponse"));
                 */


                headerlist.add(new GenericHeaderResponse("Lead Wise Summary Report", "", subHeaderlist));
                for (Object[] obj : resultList) {
                    Map<Object, Object> valueMap = new LinkedHashMap<>();
//                    valueMap.clear();
//                    valueMap.put("totalContact", obj[0]);
//                    valueMap.put("answered", obj[3]);
                    //	valueMap.put("contactConnected", obj[2]);
//                    valueMap.put("notanswered", obj[4]);
//                    valueMap.put("busy", obj[5]);
//                    valueMap.put("notreachable", obj[6]);
//                    valueMap.put("dnc", obj[7]);
//                    valueMap.put("others", obj[12]);

                    valueMap.put("contactsUpload", getValueOrDefault(obj[0]));
                    valueMap.put("totalDialed", getValueOrDefault(obj[2]));
                    valueMap.put("answered", getValueOrDefault(obj[3]));
                    valueMap.put("notanswered", getValueOrDefault(obj[4]));
                    valueMap.put("busy", getValueOrDefault(obj[5]));
                    valueMap.put("notreachable", getValueOrDefault(obj[6]));
                    valueMap.put("dnc", getValueOrDefault(obj[7]));
                    valueMap.put("AbandonedInQueue", getValueOrDefault(obj[8]));
                    valueMap.put("AbandonedBeforeQueue", getValueOrDefault(obj[15]));
                    valueMap.put("voicemail", getValueOrDefault(obj[9]));
                    valueMap.put("others", getValueOrDefault(obj[14]));

                    /*
                     * valueMap.put("confirmed", obj[7]); valueMap.put("canceleld", obj[8]);
                     * valueMap.put("rescheduled", obj[9]); valueMap.put("noResponse", obj[10]);
                     */
                    valueList.add(valueMap);
                }
                genericResponse.setStatus(200);
                genericResponse.setHeader(headerlist);
                genericResponse.setValue(valueList);
                genericResponse.setMessage("Data fetched sucessfully");
            } else {
                genericResponse.setStatus(200);
                genericResponse.setValue(null);
                genericResponse.setMessage("No data found");
            }
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::summaryReport " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue(null);
            genericResponse.setMessage("Error occured generating report");
        }
        return new ResponseEntity<GenericResponseReport>(new GenericResponseReport(genericResponse), HttpStatus.OK);
    }

    public static Object getValueOrDefault(Object value) {
        return value != null ? value : 0;
    }

    @Override
    public ResponseEntity<GenericResponseReport> getLeadWiseSummary(ReportRequest reportRequest, String userGroup) {
        GenericResponseReport genericResponse = new GenericResponseReport();
        List<GenericHeaderResponse> headerlist = null;
        List<GenericHeaderResponse> subHeaderlist = null;
        List<Map<Object, Object>> valueList = null;
        try {
            List<Object[]> resultList = campaignDao.getLeadWiseSummary(reportRequest, userGroup);
            if (resultList != null && !resultList.isEmpty()) {
                headerlist = new ArrayList<GenericHeaderResponse>();
                subHeaderlist = new ArrayList<GenericHeaderResponse>();
                valueList = new ArrayList<Map<Object, Object>>();
                subHeaderlist.add(new GenericHeaderResponse("Total Contact", "totalContact"));
                subHeaderlist.add(new GenericHeaderResponse("Contacts Called", "contactCalled"));
                //subHeaderlist.add(new GenericHeaderResponse("Contacts Connected", "contactConnected"));
                subHeaderlist.add(new GenericHeaderResponse("Ring No Answered", "answered"));
                subHeaderlist.add(new GenericHeaderResponse("Busy", "busy"));
                subHeaderlist.add(new GenericHeaderResponse("Not Answered", "notanswered"));
                subHeaderlist.add(new GenericHeaderResponse("Others", "others"));
                /*
                 * subHeaderlist.add(new GenericHeaderResponse("Confirmed", "confirmed"));
                 * subHeaderlist.add(new GenericHeaderResponse("Cancelled", "canceleld"));
                 * subHeaderlist.add(new GenericHeaderResponse("Rescheduled", "rescheduled"));
                 * subHeaderlist.add(new GenericHeaderResponse("No Response", "noResponse"));
                 */
                headerlist.add(new GenericHeaderResponse("Lead Wise Summary Report", "", subHeaderlist));
                for (Object[] obj : resultList) {
//                    Map<Object, Object> valueMap = new LinkedHashMap<>();
                    Map<Object, Object> valueMap = new LinkedHashMap<>();
                    valueMap.put("totalContact", getValueOrDefault(obj[0]));
                    valueMap.put("answered", getValueOrDefault(obj[3]));
                    //  valueMap.put("contactConnected", getValueOrDefault(obj[2]));
                    valueMap.put("notanswered", getValueOrDefault(obj[4]));
                    valueMap.put("busy", getValueOrDefault(obj[5]));
                    valueMap.put("notreachable", getValueOrDefault(obj[6]));
                    valueMap.put("dnc", getValueOrDefault(obj[7]));
                    valueMap.put("others", getValueOrDefault(obj[12]));
                    /*
                     * valueMap.put("confirmed", obj[7]); valueMap.put("canceleld", obj[8]);
                     * valueMap.put("rescheduled", obj[9]); valueMap.put("noResponse", obj[10]);
                     */
                    valueList.add(valueMap);
                }
                genericResponse.setStatus(200);
                genericResponse.setHeader(headerlist);
                genericResponse.setValue(valueList);
                genericResponse.setMessage("Data fetched sucessfully");
            } else {
                genericResponse.setStatus(200);
                genericResponse.setValue(null);
                genericResponse.setMessage("No data found");
            }
        } catch (Exception e) {

            logger.error("Error in CampaignServiceImpl::summaryReport " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue(null);
            genericResponse.setMessage("Error occured generating report");
        }
        return new ResponseEntity<GenericResponseReport>(new GenericResponseReport(genericResponse), HttpStatus.OK);
    }


    @Override
    public ResponseEntity<GenericResponseReport> getCallVolumeReport(ReportRequest reportRequest) {
        GenericResponseReport genericResponse = new GenericResponseReport();
        List<GenericHeaderResponse> headerlist = null;
        List<GenericHeaderResponse> subHeaderlist = null;
        List<Map<Object, Object>> valueList = null;
        try {
            List<Object[]> resultList = campaignDao.getCallVolumeReport(reportRequest);
            if (resultList != null && !resultList.isEmpty()) {
                headerlist = new ArrayList<GenericHeaderResponse>();
                subHeaderlist = new ArrayList<GenericHeaderResponse>();
                valueList = new ArrayList<Map<Object, Object>>();


                subHeaderlist.add(new GenericHeaderResponse("Campaign Date", "date"));
                //				subHeaderlist.add(new GenericHeaderResponse("Total Contact", "totalContact"));
                //				subHeaderlist.add(new GenericHeaderResponse("Contacts Called", "contactCalled"));
                //				subHeaderlist.add(new GenericHeaderResponse("Contacts Connected", "contactConnected"));
                //				subHeaderlist.add(new GenericHeaderResponse("Ring No Answered", "answered"));
                //				subHeaderlist.add(new GenericHeaderResponse("Busy", "busy"));
                //				subHeaderlist.add(new GenericHeaderResponse("Not Answered", "notanswered"));
                //				subHeaderlist.add(new GenericHeaderResponse("Others", "others"));
                //
                subHeaderlist.add(new GenericHeaderResponse("List Length", "totalContact"));
                subHeaderlist.add(new GenericHeaderResponse("Answered", "answered"));
                //subHeaderlist.add(new GenericHeaderResponse("Contacts Connected", "contactConnected"));
                subHeaderlist.add(new GenericHeaderResponse("Ringing No Answer", "notanswered"));
                subHeaderlist.add(new GenericHeaderResponse("Busy", "busy"));
                subHeaderlist.add(new GenericHeaderResponse("Not Reachable", "notreachable"));
                subHeaderlist.add(new GenericHeaderResponse("Abandoned", "Abandoned"));
                subHeaderlist.add(new GenericHeaderResponse("Voice Mail", "voicemail"));
                subHeaderlist.add(new GenericHeaderResponse("Dnc", "dnc"));
                subHeaderlist.add(new GenericHeaderResponse("Others", "others"));
                /*
                 * subHeaderlist.add(new GenericHeaderResponse("Confirmed", "confirmed"));
                 * subHeaderlist.add(new GenericHeaderResponse("Cancelled", "canceleld"));
                 * subHeaderlist.add(new GenericHeaderResponse("Rescheduled", "rescheduled"));
                 * subHeaderlist.add(new GenericHeaderResponse("No Response", "noResponse"));
                 */
                headerlist.add(new GenericHeaderResponse("Lead Wise Summary Report", "", subHeaderlist));
                for (Object[] obj : resultList) {

                    Map<Object, Object> valueMap = new LinkedHashMap<>();
                    valueMap.put("date", obj[0]);
                    //					valueMap.put("totalContact", obj[1]);
                    //					valueMap.put("answered", obj[2]);
                    //					valueMap.put("notanswered No Anser", obj[3]);
                    //					valueMap.put("answered", obj[4]);
                    //					valueMap.put("busy", obj[5]);
                    //					valueMap.put("notanswered", obj[6]);
                    //					valueMap.put("others", obj[11]);
//
//                    Integer agentconnectedcalls = campaignDao.getagentconnectedcalls();
//
//                    Integer qdisconnectcalls = campaignDao.getbeforequeuedisconnectedcalls()
                    valueMap.put("totalContact", obj[1]);
                    valueMap.put("answered", obj[4]);
                    //	valueMap.put("contactConnected", obj[2]);
                    valueMap.put("notanswered", obj[5]);
                    valueMap.put("busy", obj[6]);
                    valueMap.put("notreachable", obj[7]);
                    valueMap.put("Abandoned", obj[8]);
                    valueMap.put("voicemail", obj[9]);
                    valueMap.put("dnc", obj[10]);
                    valueMap.put("others", obj[15]);
                    /*
                     * valueMap.put("confirmed", obj[7]); valueMap.put("canceleld", obj[8]);
                     * valueMap.put("rescheduled", obj[9]); valueMap.put("noResponse", obj[10]);
                     */
                    valueList.add(valueMap);
                }
                genericResponse.setStatus(200);
                genericResponse.setHeader(headerlist);
                genericResponse.setValue(valueList);
                genericResponse.setMessage("Data fetched sucessfully");
            } else {
                genericResponse.setStatus(200);
                genericResponse.setValue(null);
                genericResponse.setMessage("No data found");
            }
        } catch (Exception e) {

            logger.error("Error in CampaignServiceImpl::summaryReport " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue(null);
            genericResponse.setMessage("Error occured generating report");
        }
        return new ResponseEntity<GenericResponseReport>(new GenericResponseReport(genericResponse), HttpStatus.OK);
    }

    @Override
    public ResponseEntity<GenericResponseReport> getCallVolumeReport(ReportRequest reportRequest, String userGroup) {
        GenericResponseReport genericResponse = new GenericResponseReport();
        List<GenericHeaderResponse> headerlist = null;
        List<GenericHeaderResponse> subHeaderlist = null;
        List<Map<Object, Object>> valueList = null;
        try {
            List<Object[]> resultList = campaignDao.getCallVolumeReport(reportRequest, userGroup);
            if (resultList != null && !resultList.isEmpty()) {
                headerlist = new ArrayList<GenericHeaderResponse>();
                subHeaderlist = new ArrayList<GenericHeaderResponse>();
                valueList = new ArrayList<Map<Object, Object>>();
                subHeaderlist.add(new GenericHeaderResponse("Campaign Date", "date"));
                subHeaderlist.add(new GenericHeaderResponse("Total Contact", "totalContact"));
                subHeaderlist.add(new GenericHeaderResponse("Contacts Called", "contactCalled"));
                subHeaderlist.add(new GenericHeaderResponse("Contacts Connected", "contactConnected"));
                subHeaderlist.add(new GenericHeaderResponse("Ring No Answered", "answered"));
                subHeaderlist.add(new GenericHeaderResponse("Busy", "busy"));
                subHeaderlist.add(new GenericHeaderResponse("Not Answered", "notanswered"));
                subHeaderlist.add(new GenericHeaderResponse("Others", "others"));
                /*
                 * subHeaderlist.add(new GenericHeaderResponse("Confirmed", "confirmed"));
                 * subHeaderlist.add(new GenericHeaderResponse("Cancelled", "canceleld"));
                 * subHeaderlist.add(new GenericHeaderResponse("Rescheduled", "rescheduled"));
                 * subHeaderlist.add(new GenericHeaderResponse("No Response", "noResponse"));
                 */
                headerlist.add(new GenericHeaderResponse("Lead Wise Summary Report", "", subHeaderlist));
                for (Object[] obj : resultList) {
                    Map<Object, Object> valueMap = new LinkedHashMap<>();
                    valueMap.put("date", obj[0]);
                    valueMap.put("totalContact", obj[1]);
                    valueMap.put("contactCalled", obj[2]);
                    valueMap.put("contactConnected", obj[3]);
                    valueMap.put("answered", obj[4]);
                    valueMap.put("busy", obj[5]);
                    valueMap.put("notanswered", obj[6]);
                    valueMap.put("others", obj[11]);
                    /*
                     * valueMap.put("confirmed", obj[7]); valueMap.put("canceleld", obj[8]);
                     * valueMap.put("rescheduled", obj[9]); valueMap.put("noResponse", obj[10]);
                     */
                    valueList.add(valueMap);
                }
                genericResponse.setStatus(200);
                genericResponse.setHeader(headerlist);
                genericResponse.setValue(valueList);
                genericResponse.setMessage("Data fetched sucessfully");
            } else {
                genericResponse.setStatus(200);
                genericResponse.setValue(null);
                genericResponse.setMessage("No data found");
            }
        } catch (Exception e) {

            logger.error("Error in CampaignServiceImpl::summaryReport " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue(null);
            genericResponse.setMessage("Error occured generating report");
        }
        return new ResponseEntity<GenericResponseReport>(new GenericResponseReport(genericResponse), HttpStatus.OK);

    }


    @Override
    public boolean createDummyContact(ContactDetDto contactDetDto) {
        boolean isCreated;
        try {
            isCreated = campaignDao.createDummyContact(contactDetDto);
        } catch (Exception e) {
            return false;
        }
        return isCreated;
    }


    public boolean getCampaignStatuss(CampaignStatus campaignStatus) {
        boolean status = false;
        try {
            status = campaignDao.getCampaignStatus(campaignStatus.getCampaignId());
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::getCampaignStatus " + e);

        }
        return status;
    }

    @Override
    public boolean getCampaignStatus(String campaignId) {
        boolean status = false;
        try {
            status = campaignDao.getCampaignStatus(campaignId);
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::getCampaignStatus " + e);

        }
        return status;
    }
    
    @Override
    public boolean getCampaignStatus_T(String campaignId,String tenantId) {
        boolean status = false;
        try {
            status = campaignDao.getCampaignStatus_T(campaignId,tenantId);
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::getCampaignStatus " + e);

        }
        return status;
    }

    @Override
    public boolean getCampaignStatus(CampaignStatus CampaignStatus) {
        return false;
    }

    @Override
    public boolean getCampaignActiveStatus(CampaignDetRequest campaignActive) {
        boolean status = false;
        try {
            status = campaignDao.getCampaignActiveStatus(campaignActive);
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::getCampaignActiveStatus " + e);

        }
        return status;
    }


    @Override
    public ResponseEntity<GenericResponse> getRealTimeDashboard(PageRequest request, String userGroup) { //UG
        GenericResponse genericResponse = new GenericResponse();
        List<CampaignRealTimeDashboard> campaignRTList = null;
        try {
            campaignRTList = getRealTimeData(request, userGroup);
            genericResponse.setStatus(200);
            genericResponse.setValue(campaignRTList);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::createCampaign " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    //	@Override
    //	public List<CampaignRealTimeDashboard> getRealTimeData() throws Exception {
    //		List<CampaignRealTimeDashboard> campaignRTList=null;
    //		SimpleDateFormat sdf=new SimpleDateFormat("yyyy-MM-dd");
    //		SimpleDateFormat sdfTime=new SimpleDateFormat("HH:mm:ss");
    //		try {
    //			campaignRTList = new ArrayList<>();
    //			List<Object[]> campainDetObjList = campaignDao.getCampaignDetForRT();
    //			if (campainDetObjList != null && !campainDetObjList.isEmpty()) {
    //				for (Object[] obj : campainDetObjList) {
    //
    //					CampaignRealTimeDashboard campaignRT=new CampaignRealTimeDashboard();
    //					String campaignID=String.valueOf(obj[0]);
    //					campaignRT.setCampaignId(String.valueOf(obj[0]));
    //					campaignRT.setCampaignName(String.valueOf(obj[1]));
    //					campaignRT.setCampaignStatus(String.valueOf(obj[2]));
    //					String status=null;
    //					String startDate=String.valueOf(obj[3]);
    //					String EndDate=String.valueOf(obj[4]);
    //					String startTime=String.valueOf(obj[5]);
    //					String endTime=String.valueOf(obj[6]);
    //					String conCall=String.valueOf(obj[7]);
    //					String dncID=String.valueOf(obj[8]);
    //
    //					Integer intConcall=Integer.parseInt(conCall);
    //					String currDate=sdf.format(new Date());
    //					String currTime=sdfTime.format(new Date());
    //					logger.info("Start Date : "+startDate+ " :: End Date"+EndDate);
    //					logger.info("Start Time : "+startTime+ " :: End Time"+endTime);
    //					logger.info("Current Date : "+currDate+ " :: Current Time"+currTime);
    //					campaignRT.setStartDate(startDate+" "+startTime);
    //					campaignRT.setEndDate(EndDate+" "+endTime);
    //					Integer activeCall=campaignDao.getActiveContDetails(campaignID);
    //					campaignRT.setOncall(activeCall);
    //					campaignRT.setTotalline(intConcall-activeCall);
    //
    //					Date startDat=sdf.parse(startDate);
    //					Date endDat=sdf.parse(EndDate);
    //					Date currDat=sdf.parse(currDate);
    //					Date startTim=sdfTime.parse(startTime);
    //					Date endTim=sdfTime.parse(endTime);
    //					Date currTim=sdfTime.parse(currTime);
    //					if((currDat.after(startDat) || currDat.equals(startDat)) && (currDat.before(endDat) || currDat.equals(endDat))) {
    //						if((currTim.after(startTim)||currTim.equals(startTim)) && (currTim.before(endTim))){
    //							status="Running";
    //						}else {
    //							status="Paused";
    //						}
    //					}else if(currDat.before(startDat)){
    //						status="Ready";
    //					}else if(currDat.after(endDat)) {
    //						status="Completed";
    //					}
    //					campaignRT.setCampaignStatus(status);
    //					Integer contactLength=campaignDao.getCampaignBasedContactCount(campaignID);
    //					campaignRT.setListLength(String.valueOf(contactLength));
    //					Integer callpending=campaignDao.getCampaginBasedContactStatus(campaignID,"NEW");
    //					campaignRT.setPending(callpending);
    //					Integer callcompleted=contactLength-callpending;
    //					campaignRT.setCompleted(callcompleted);
    //					//
    //					Integer answeredCount=campaignDao.getCampaginBasedContactStatus(campaignID,"ANSWERED");
    //					campaignRT.setAnswered(answeredCount);
    //					Integer busyCount=campaignDao.getCampaginBasedContactStatus(campaignID,"BUSY");
    //					campaignRT.setLinebusy(busyCount);
    //					Integer NoAnswerCount=campaignDao.getCampaginBasedContactStatus(campaignID,"NOANSWER");
    //					campaignRT.setNoanswer(NoAnswerCount);
    //					String[] errorCodes=errorcodes.split(",");
    //					Integer errorCounts=campaignDao.getActiveContErrorDetails(campaignID, errorCodes);
    //					campaignRT.setError(errorCounts);
    //
    //					campaignRT.setETC(getETC(campaignID, startTim, currTim, endTim,contactLength, callcompleted, callpending,startDat,endDat,currDat));
    //
    //					campaignRT.setDND(campaignDao.getCampBasedDNCSize(dncID));
    //
    //
    //					campaignRTList.add(campaignRT);
    //
    //
    //
    //				}
    //			}
    //		}catch(Exception e) {
    //			logger.error("Error in CampaignServiceImpl::getRealTimeData " + e);
    //		}
    //		return campaignRTList;
    //	}

    //	@Override
    //	public List<CampaignRealTimeDashboard> getRealTimeData(String userGroup) throws Exception { //UG
    //		List<CampaignRealTimeDashboard> campaignRTList=null;
    //		SimpleDateFormat sdf=new SimpleDateFormat("yyyy-MM-dd");
    //		SimpleDateFormat sdfTime=new SimpleDateFormat("HH:mm:ss");
    //		try {
    //			campaignRTList = new ArrayList<>();
    //			List<Object[]> campainDetObjList = campaignDao.getCampaignDetForRT(userGroup);
    //			if (campainDetObjList != null && !campainDetObjList.isEmpty()) {
    //				for (Object[] obj : campainDetObjList) {
    //
    //					CampaignRealTimeDashboard campaignRT=new CampaignRealTimeDashboard();
    //					String campaignID=String.valueOf(obj[0]);
    //					campaignRT.setCampaignId(String.valueOf(obj[0]));
    //					CampaignStatus campaignRTStatus=new CampaignStatus();
    //					campaignRTStatus.setCampaignId(campaignID);
    //					String frontStatus=getFrontCampStatus(campaignRTStatus);
    //					if(frontStatus!=null && !(frontStatus.equalsIgnoreCase("notready")|| frontStatus.equalsIgnoreCase("start"))){
    //						campaignRT.setCampaignId(String.valueOf(obj[0]));
    //						campaignRT.setCampaignName(String.valueOf(obj[1]));
    //						campaignRT.setCampaignStatus(String.valueOf(obj[2]));
    //						String status=null;
    //						String startDate=String.valueOf(obj[3]);
    //						String EndDate=String.valueOf(obj[4]);
    //						String startTime=String.valueOf(obj[5]);
    //						String endTime=String.valueOf(obj[6]);
    //						String conCall=String.valueOf(obj[7]);
    //						String dncID=String.valueOf(obj[8]);
    //						Integer camRetryCount=Integer.parseInt(String.valueOf(obj[9]));
    //
    //						Integer intConcall=Integer.parseInt(conCall);
    //						String currDate=sdf.format(new Date());
    //						String currTime=sdfTime.format(new Date());
    //						logger.info("Start Date : "+startDate+ " :: End Date"+EndDate);
    //						logger.info("Start Time : "+startTime+ " :: End Time"+endTime);
    //						logger.info("Current Date : "+currDate+ " :: Current Time"+currTime);
    //						String campaignName=String.valueOf(obj[1]);
    //						logger.info("Campaign Name : "+campaignName);
    //						campaignRT.setStartDate(startDate+" "+startTime);
    //						//campaignRT.setEndDate(EndDate+" "+endTime);
    //						Integer activeCall=campaignDao.getActiveContDetails(campaignName);
    //						campaignRT.setOncall(activeCall);
    //						campaignRT.setTotalline(intConcall-activeCall);
    //
    //						Date startDat=sdf.parse(startDate);
    //						Date endDat=sdf.parse(EndDate);
    //						Date currDat=sdf.parse(currDate);
    //						Date startTim=sdfTime.parse(startTime);
    //						Date endTim=sdfTime.parse(endTime);
    //						Date currTim=sdfTime.parse(currTime);
    //						/*
    //						 * if((currDat.after(startDat) || currDat.equals(startDat)) &&
    //						 * (currDat.before(endDat) || currDat.equals(endDat))) {
    //						 * if((currTim.after(startTim)||currTim.equals(startTim)) &&
    //						 * (currTim.before(endTim))){ status="Running"; }else { status="Paused"; } }else
    //						 * if(currDat.before(startDat)){ status="Ready"; }else if(currDat.after(endDat))
    //						 * { status="Completed"; }
    //						 */
    //
    //						CampaignStatus campaignStatus=new CampaignStatus();
    //						campaignStatus.setCampaignId(campaignID);
    //						status=campaignDao.getFrontCampaignStatus(campaignStatus);
    //
    //						campaignRT.setCampaignStatus(status);
    //						Integer contactLength=campaignDao.getCampaignBasedContactCount(campaignName);
    //						campaignRT.setListLength(String.valueOf(contactLength));
    //						//Integer callpending=campaignDao.getCampaginBasedContactStatus(campaignName,"NEW");
    //						//Integer callcompleted=contactLength-callpending;
    //						Integer answeredCount=campaignDao.getCampaginBasedContactStatus(campaignName,"ANSWERED");
    //						campaignRT.setAnswered(answeredCount);
    //						Integer callcompletedNew=campaignDao.getCompletedCountDetails(campaignName,camRetryCount);
    //						callcompletedNew=callcompletedNew+answeredCount;
    //						logger.info("callcompletedNew :: "+callcompletedNew + "answeredCount :: "+answeredCount);
    //						campaignRT.setCompleted(callcompletedNew);
    //						Integer dncCount=campaignDao.getCampBasedDNCSize(dncID);
    //						campaignRT.setDND(campaignDao.getCampBasedDNCSize(dncID));
    //						logger.info("DNC count based on campaign :: "+dncCount);
    //						//Integer intPending = null;
    //						//Integer callpending=null;
    //						/*
    //						 * if(dncCount>0) { intPending =callcompletedNew-dncCount;
    //						 * callpending=contactLength-intPending;
    //						 * logger.info("Pending count excluding dnc count:: "+ callpending); } else {
    //						 * callpending=contactLength-callcompletedNew;
    //						 * logger.info("Pending count without DNC count :: "+ callpending); }
    //						 */
    //						Integer callpending=contactLength-callcompletedNew;
    //						logger.info("Pending count :: "+ callpending);
    //						campaignRT.setPending(callpending);
    //						Integer busyCount=campaignDao.getCampaginBasedContactStatus(campaignName,"BUSY");
    //						campaignRT.setLinebusy(busyCount);
    //						Integer NoAnswerCount=campaignDao.getCampaginBasedContactStatus(campaignName,"NO ANSWER");
    //						campaignRT.setNoanswer(NoAnswerCount);
    //						String[] errorCodes=errorcodes.split(",");
    //						Integer errorCounts=campaignDao.getActiveContErrorDetails(campaignName, errorCodes);
    //						campaignRT.setError(errorCounts);
    //						if(contactLength==callcompletedNew)
    //						{
    //							String campComTime=campaignDao.getCampaignCompletedTimeRT(campaignID);
    //							campaignRT.setEndDate(campComTime);
    //						}
    //						//	campaignRT.setETC(getETC(campaignID, startTim, currTim, endTim,contactLength, callcompletedNew, callpending,startDat,endDat,currDat));
    //						Map<String,Integer> etcMap=getETC(campaignID);
    //						if(etcMap!=null) {
    //							campaignRT.setExecutedCount(etcMap.get("TotalCount"));
    //							campaignRT.setExecutedDuration(etcMap.get("Totalduration"));
    //						}
    //
    //						campaignRTList.add(campaignRT);
    //						logger.info("Campaign RealTime List data :: "+campaignRTList);
    //					}
    //					}
    //				}
    //			}catch(Exception e) {
    //				logger.error("Error in CampaignServiceImpl::getRealTimeData " + e);
    //			}
    //			return campaignRTList;
    //		}
    //
    //
    //		@Override
    //		public List<CampaignRealTimeDashboard> getRealTimeDashboard() { //UG
    //			List<CampaignRealTimeDashboard> campaignRTList=null;
    //			SimpleDateFormat sdf=new SimpleDateFormat("yyyy-MM-dd");
    //			SimpleDateFormat sdfTime=new SimpleDateFormat("HH:mm:ss");
    //			try {
    //				campaignRTList = new ArrayList<>();
    //				List<Object[]> campainDetObjList = campaignDao.getCampaignDetForRT();
    //				if (campainDetObjList != null && !campainDetObjList.isEmpty()) {
    //					for (Object[] obj : campainDetObjList) {
    //						CampaignRealTimeDashboard campaignRT=new CampaignRealTimeDashboard();
    //						String campaignID=String.valueOf(obj[0]);
    //						CampaignStatus campaignRTStatus=new CampaignStatus();
    //						campaignRTStatus.setCampaignId(campaignID);
    //						String frontStatus=getFrontCampStatus(campaignRTStatus);
    //						if(frontStatus!=null && !(frontStatus.equalsIgnoreCase("notready")|| frontStatus.equalsIgnoreCase("start"))){
    //
    //							campaignRT.setCampaignId(String.valueOf(obj[0]));
    //							campaignRT.setCampaignName(String.valueOf(obj[1]));
    //							campaignRT.setCampaignStatus(String.valueOf(obj[2]));
    //							String status=null;
    //							String startDate=String.valueOf(obj[3]);
    //							String EndDate=String.valueOf(obj[4]);
    //							String startTime=String.valueOf(obj[5]);
    //							String endTime=String.valueOf(obj[6]);
    //							String conCall=String.valueOf(obj[7]);
    //							String dncID=String.valueOf(obj[8]);
    //							Integer camRetryCount=Integer.parseInt(String.valueOf(obj[9]));
    //							if(conCall==null) {
    //								conCall="0";
    //							}
    //							Integer intConcall=Integer.parseInt(conCall);
    //							String currDate=sdf.format(new Date());
    //							String currTime=sdfTime.format(new Date());
    //							logger.info("Start Date : "+startDate+ " :: End Date"+EndDate);
    //							logger.info("Start Time : "+startTime+ " :: End Time"+endTime);
    //							logger.info("Current Date : "+currDate+ " :: Current Time"+currTime);
    //							String campaignName=String.valueOf(obj[1]);
    //							logger.info("Campaign Name : "+campaignName);
    //							campaignRT.setStartDate(startDate+" "+startTime);
    //							//campaignRT.setEndDate(EndDate+" "+endTime);
    //							Integer activeCall=campaignDao.getActiveContDetails(campaignName);
    //							campaignRT.setOncall(activeCall);
    //							campaignRT.setTotalline(intConcall-activeCall);
    //
    //							Date startDat=sdf.parse(startDate);
    //							Date endDat=sdf.parse(EndDate);
    //							Date currDat=sdf.parse(currDate);
    //							Date startTim=sdfTime.parse(startTime);
    //							Date endTim=sdfTime.parse(endTime);
    //							Date currTim=sdfTime.parse(currTime);
    //							/*
    //							 * if((currDat.after(startDat) || currDat.equals(startDat)) &&
    //							 * (currDat.before(endDat) || currDat.equals(endDat))) {
    //							 * if((currTim.after(startTim)||currTim.equals(startTim)) &&
    //							 * (currTim.before(endTim))){ status="Running"; }else { status="Paused"; } }else
    //							 * if(currDat.before(startDat)){ status="Ready"; }else if(currDat.after(endDat))
    //							 * { status="Completed"; }
    //							 */
    //
    //							CampaignStatus campaignStatus=new CampaignStatus();
    //							campaignStatus.setCampaignId(campaignID);
    //							status=campaignDao.getFrontCampaignStatus(campaignStatus);
    //							campaignRT.setCampaignStatus(status);
    //							Integer contactLength=campaignDao.getCampaignBasedContactCount(campaignName);
    //							campaignRT.setListLength(String.valueOf(contactLength));
    //							Integer answeredCount=campaignDao.getCampaginBasedContactStatus(campaignName,"ANSWERED");
    //							campaignRT.setAnswered(answeredCount);
    //							Integer callcompletedNew=campaignDao.getCompletedCountDetails(campaignName,camRetryCount);
    //							callcompletedNew=callcompletedNew+answeredCount;
    //							campaignRT.setCompleted(callcompletedNew);
    //							logger.info("callcompletedNew :: "+callcompletedNew + "answeredCount :: "+answeredCount);
    //							Integer dncCount=campaignDao.getCampBasedDNCSize(dncID);
    //							campaignRT.setDND(campaignDao.getCampBasedDNCSize(dncID));
    //							logger.info("DNC count based on campaign :: "+dncCount);
    //							Integer callpending=contactLength-callcompletedNew;
    //							logger.info("Pending count :: "+ callpending);
    //							//	Integer callpending=contactLength-callcompletedNew;
    //							campaignRT.setPending(callpending);
    //							Integer busyCount=campaignDao.getCampaginBasedContactStatus(campaignName,"BUSY");
    //							campaignRT.setLinebusy(busyCount);
    //							Integer NoAnswerCount=campaignDao.getCampaginBasedContactStatus(campaignName,"NO ANSWER");
    //							campaignRT.setNoanswer(NoAnswerCount);
    //							String[] errorCodes=errorcodes.split(",");
    //							Integer errorCounts=campaignDao.getActiveContErrorDetails(campaignName, errorCodes);
    //							campaignRT.setError(errorCounts);
    //							if(contactLength==callcompletedNew)
    //							{
    //								String campComTime=campaignDao.getCampaignCompletedTimeRT(campaignID);
    //								campaignRT.setEndDate(campComTime);
    //							}
    //							//	campaignRT.setETC(getETC(campaignID, startTim, currTim, endTim,contactLength, callcompletedNew, callpending,startDat,endDat,currDat));
    //
    //							Map<String,Integer> etcMap=getETC(campaignID);
    //							if(etcMap!=null) {
    //								campaignRT.setExecutedCount(etcMap.get("TotalCount"));
    //								Integer intExeDur=etcMap.get("Totalduration");
    //								Integer intExeDurInMin;
    //								if(intExeDur==null) {
    //									intExeDur=0;
    //									intExeDurInMin=0;
    //								}else {
    //									intExeDurInMin=intExeDur/60;
    //								}
    //								campaignRT.setExecutedDuration(intExeDurInMin);
    //							}
    //							campaignRTList.add(campaignRT);
    //							logger.info("Campaign RealTime List data :: "+campaignRTList);
    //
    //						}
    //					}
    //				}
    //			}catch(Exception e) {
    //				StringWriter str=new StringWriter();
    //				e.printStackTrace(new PrintWriter(str));
    //				logger.error("Error in CampaignServiceImpl::getRealTimeData " + str.toString());
    //			}
    //			return campaignRTList;
    //		}

    @Override
    public List<CampaignRealTimeDashboard> getRealTimeData(PageRequest pageRequest, String userGroup) throws Exception { //UG
        List<CampaignRealTimeDashboard> campaignRTList = null;
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
        SimpleDateFormat sdfTime = new SimpleDateFormat("HH:mm:ss");
        try {
            campaignRTList = new ArrayList<>();
            List<Object[]> campainDetObjList = campaignDao.getCampaignDetForRT(pageRequest, userGroup);
            if (campainDetObjList != null && !campainDetObjList.isEmpty()) {
                for (Object[] obj : campainDetObjList) {

                    CampaignRealTimeDashboard campaignRT = new CampaignRealTimeDashboard();
                    String campaignID = String.valueOf(obj[0]);
                    campaignRT.setCampaignId(String.valueOf(obj[0]));
                    String TenantID = String.valueOf(obj[10]);
                    campaignRT.setTenantId(TenantID);

//                    CampaignStatus campaignRTStatus = new CampaignStatus();
//                    campaignRTStatus.setCampaignId(campaignID);
                    String frontStatus = getFrontCampaignStatus_T(campaignID,TenantID);
                    String campaignName = String.valueOf(obj[1]);
                    logger.info("Campaign Name : " + campaignName);
                    logger.info("default campaign from property :: " + defaultcampaign);
                    //Default campaign change

                    if (frontStatus != null && !(frontStatus.equalsIgnoreCase("notready") || frontStatus.equalsIgnoreCase("start"))) {
                        campaignRT.setCampaignId(String.valueOf(obj[0]));
                        String campaignId = String.valueOf(obj[0]);
                        campaignRT.setCampaignName(String.valueOf(obj[1]));
                        campaignRT.setCampaignStatus(String.valueOf(obj[2]));
                        String status;
                        // String startDate = String.valueOf(obj[3])
                        //                        Timestamp startTimeStamp=campaignDao.getRTCampaignStartDate(campaignID);
                        //                        SimpleDateFormat sdfTimeSt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
                        //                        String startDate = (startTimeStamp != null) ? sdfTimeSt.format(startTimeStamp) : "";

                        String startDate = String.valueOf(obj[3]);
                        //                        try {
                        //                            Timestamp startTimeStamp =  campaignDao.getRTCampaignStartDate(campaignID);
                        //                            SimpleDateFormat sdfTimeSt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
                        //                            startDate = (startTimeStamp != null) ? sdfTimeSt.format(startTimeStamp) : "";
                        //
                        //                        } catch (Exception e) {
                        //                            logger.error("Error on getting start time : " + e.getMessage());
                        //                        }

                        String EndDate = String.valueOf(obj[4]);
                        String startTime = String.valueOf(obj[5]);
                        String endTime = String.valueOf(obj[6]);
                        String conCall = String.valueOf(obj[7]);
                        String dncID = String.valueOf(obj[8]);
                        Integer camRetryCount = Integer.parseInt(String.valueOf(obj[9])) + 1;
                        String TenantId = String.valueOf(obj[10]);
                        //Plus 1 for first customer no answer call , then we need to give one more
                        Integer intConcall = 0;
                        try {
                            intConcall = Integer.parseInt(conCall);
                        } catch (Exception e) {
                            logger.info("concurrent call count 0");
                        }
                        String currDate = sdf.format(new Date());
                        String currTime = sdfTime.format(new Date());
                        logger.info("Start Date : " + startDate + " :: End Date" + EndDate);
                        logger.info("Start Time : " + startTime + " :: End Time" + endTime);
                        logger.info("Current Date : " + currDate + " :: Current Time" + currTime);
                        //String campaignId=String.valueOf(obj[0]);
                        campaignName = String.valueOf(obj[1]);
                        campaignRT.setStartDate(startDate + " " + startTime);

                        //Added on may13th
                        Timestamp campaignStartTime = campaignDao.getRTCampaignStartDate(campaignID,TenantID);
                        if (campaignStartTime != null) {
                            String formattedStartTime = sdf.format(campaignStartTime) + " " + sdfTime.format(campaignStartTime);
                            campaignRT.setStartDate(formattedStartTime);
                        } else {
                            campaignRT.setStartDate(startDate + " " + startTime);
                        }

                        //campaignRT.setEndDate(EndDate+" "+endTime);
                        Integer activeCall = campaignDao.getActiveContDetails(campaignName,TenantId);
                        Integer inprogressCount = campaignDao.getCampaginBasedContactStatus(campaignName,TenantId, "InProgress");
                        campaignRT.setOncall(activeCall);
                        campaignRT.setTotalline(intConcall - inprogressCount);
                        campaignRT.setInprogress(inprogressCount);

                        Date startDat = sdf.parse(startDate);
                        Date endDat = sdf.parse(EndDate);
                        Date currDat = sdf.parse(currDate);
                        Date startTim = sdfTime.parse(startTime);
                        Date endTim = sdfTime.parse(endTime);
                        Date currTim = sdfTime.parse(currTime);
                        /*
                         * if((currDat.after(startDat) || currDat.equals(startDat)) &&
                         * (currDat.before(endDat) || currDat.equals(endDat))) {
                         * if((currTim.after(startTim)||currTim.equals(startTim)) &&
                         * (currTim.before(endTim))){ status="Running"; }else { status="Paused"; } }else
                         * if(currDat.before(startDat)){ status="Ready"; }else if(currDat.after(endDat))
                         * { status="Completed"; }
                         */

//                        CampaignStatus campaignStatus = new CampaignStatus();
//                        campaignStatus.setCampaignId(campaignID);
                        status = campaignDao.getFrontCampaignStatus_T(campaignID,TenantID);

                        campaignRT.setCampaignStatus(status);
                        Integer contactLength = campaignDao.getCampaignBasedContactCount(campaignName,TenantId);
                        campaignRT.setListLength(String.valueOf(contactLength));
                        //Integer callpending=campaignDao.getCampaginBasedContactStatus(campaignName,"NEW");
                        //Integer callcompleted=contactLength-callpending;
                        Integer answeredCount = campaignDao.getCampaginBasedContactStatus(campaignName,TenantId, "ANSWERED");
                        if (answeredCount == null) {
                            answeredCount = 0;
                        }
                        Integer callcompletedNew = campaignDao.getCompletedCountDetails(campaignName,TenantId, camRetryCount);

                        Integer dncCount = campaignDao.getCampBasedDNCSize(campaignID,TenantID);
                        campaignRT.setDND(dncCount);
                        logger.info("DNC count based on campaign :: " + dncCount);

                        Integer callpending = contactLength - answeredCount - callcompletedNew - dncCount;
                        logger.info("Pending count :: " + callpending);
                        campaignRT.setPending(callpending);
                        Integer busyCount = campaignDao.getCampaginBasedContactStatus(campaignName,TenantId, "BUSY");
                        campaignRT.setLinebusy(busyCount);
                        Integer NoAnswerCount = campaignDao.getCampaginBasedContactStatus(campaignName,TenantId, "NO ANSWER");
                        campaignRT.setNoanswer(NoAnswerCount);
                        Integer notReachable = campaignDao.getCampaginBasedContactStatus(campaignName,TenantId, "FAILED");
                        campaignRT.setNotReachable(notReachable);
//                        Integer abandonedCount = campaignDao.getCampaginBasedContactStatus(campaignName,TenantId, "ABANDONED");
                        Integer abandonedCount = campaignDao.getCampaginBasedContactStatusabnd(campaignName,TenantId, "ABANDONED","True");
                        if (abandonedCount == null) {
                            abandonedCount = 0;
                        }
                        campaignRT.setAbandoned(abandonedCount);

                        callcompletedNew = callcompletedNew + answeredCount;
                        logger.info("callcompletedNew :: " + callcompletedNew + "answeredCount :: " + answeredCount + "Abandoned COunt : " + abandonedCount);

                        campaignRT.setCompleted(callcompletedNew);

                        Integer voiceMail = campaignDao.getCampaginBasedContactStatus(campaignName,TenantId, "VOICE MAIL");
                        if (voiceMail == null) {
                            voiceMail = 0;
                        }
                        campaignRT.setVoicemail(voiceMail);

                        Integer agentConnectedCalls = campaignDao.getagentconnectedcalls(campaignName,TenantId, "ANSWERED");
                        if (agentConnectedCalls == null) {
                            agentConnectedCalls = 0;
                        }
                        campaignRT.setAgentconnectedcalls(agentConnectedCalls);
                        logger.info("Agent connected call count :: " + agentConnectedCalls);

//                        Integer beforeQueueDisconnectedCalls = campaignDao.getbeforequeuedisconnectedcalls(campaignName,TenantId, "ANSWERED");
                        Integer beforeQueueDisconnectedCalls = campaignDao.getCampaginBasedContactStatusabnd(campaignName,TenantId,"ABANDONED", "false");
                        if (beforeQueueDisconnectedCalls == null) {
                            beforeQueueDisconnectedCalls = 0;
                        }
                        campaignRT.setQdisconnectcalls(beforeQueueDisconnectedCalls);
                        campaignRT.setAnswered(answeredCount + abandonedCount+beforeQueueDisconnectedCalls);
                        logger.info("before queue connectedcall count :: " + agentConnectedCalls);

                        String[] errorCodes = errorcodes.split(",");
                        Integer errorCounts = campaignDao.getActiveContErrorDetails(campaignName,TenantId, errorCodes);
                        campaignRT.setError(errorCounts);
                        if (contactLength == (callcompletedNew + dncCount)) {
                            String campComTime = campaignDao.getCampaignCompletedTimeRT(campaignID,TenantID);
                            campaignRT.setEndDate(campComTime);
                            campaignRT.setCampaignStatus("Completed");
                            if (defaultcampaign == null || !defaultcampaign.contains(campaignName)) {
                                campaignDao.updateCampaignstatusOnComplete(campaignID);
                            } else {
                                logger.info("Default Campaign, Hence not updating the completed status");
                            }
                        }
                        //	campaignRT.setETC(getETC(campaignID, startTim, currTim, endTim,contactLength, callcompletedNew, callpending,startDat,endDat,currDat));
                        Map<String, Integer> etcMap = getETC(campaignID,TenantID);
                        if (etcMap != null) {
                            campaignRT.setExecutedCount(etcMap.get("TotalCount"));
                            Integer intExeDur = etcMap.get("Totalduration");
                            Integer intExeDurInMin;
                            if (intExeDur == null) {
                                intExeDur = 0;
                                intExeDurInMin = 0;
                            } else {
                                intExeDurInMin = intExeDur / 60;
                            }
                            campaignRT.setExecutedDuration(intExeDurInMin);

                        }

                        campaignRTList.add(campaignRT);
//                        logger.info("Campaign RealTime List data :: " + campaignRTList);
                    }

                    if (defaultcampaign != null && defaultcampaign.contains(campaignName)) {
                        campaignRT.setEndDate("NA");
                        campaignRT.setCampaignStatus("Running");
                        campaignRT.setETC("NA");
                    }
                }
                myEventListener.sendRealTimeDashoard(campaignRTList);
            }
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception :" + str.toString());
        }
        return campaignRTList;
    }
//today
 @Scheduled(cron = "${scheduling.job.campaignRT}")
    public void getRealTimeDTWebSocket() {
        try {
            List<Object> listUserGroupNames = campaignDao.getUserGroupDetails();
            if (listUserGroupNames != null && !listUserGroupNames.isEmpty()) {
                for (Object obj : listUserGroupNames) {
                    String userGroupName = String.valueOf(obj);
                    List<CampaignRealTimeDashboard> listCampaignDetList = getRealTimeData(new PageRequest(100, 0), userGroupName);
                    myEventListener.sendRTDashonUserGroup(userGroupName, listCampaignDetList);
                }
            }
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::getRealTimeDTWebSocket " + e);
        }
    }

    @Override
    public List<CampaignRealTimeDashboard> getRealTimeDashboard(PageRequest pageRequest) { //UG
        List<CampaignRealTimeDashboard> campaignRTList = null;
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
        SimpleDateFormat sdfTime = new SimpleDateFormat("HH:mm:ss");

        try {
            logger.info("In campaign Realtime method::");
            campaignRTList = new ArrayList<>();
            List<Object[]> campainDetObjList = campaignDao.getCampaignDetForRT(pageRequest);
            if (campainDetObjList != null && !campainDetObjList.isEmpty()) {
                for (Object[] obj : campainDetObjList) {

                    CampaignRealTimeDashboard campaignRT = new CampaignRealTimeDashboard();
                    String campaignID = String.valueOf(obj[0]);
                    campaignRT.setCampaignId(String.valueOf(obj[0]));
                    String TenantID = String.valueOf(obj[10]);
                    campaignRT.setTenantId(TenantID);
//                    CampaignStatus campaignRTStatus = new CampaignStatus();
//                    campaignRTStatus.setCampaignId(campaignID);
                    String frontStatus = getFrontCampStatus(campaignID);
                    String campaignName = String.valueOf(obj[1]);
                    logger.info("Campaign Name : " + campaignName);
                    logger.info("default campaign from property :: " + defaultcampaign);
                    //Default campaign change

                    if (frontStatus != null && !(frontStatus.equalsIgnoreCase("notready") || frontStatus.equalsIgnoreCase("start"))) {
                        campaignRT.setCampaignId(String.valueOf(obj[0]));
                        String campaignId = String.valueOf(obj[0]);
                        campaignRT.setCampaignName(String.valueOf(obj[1]));
                        campaignRT.setCampaignStatus(String.valueOf(obj[2]));
                        String status;
                        // String startDate = String.valueOf(obj[3])
                        //                        Timestamp startTimeStamp=campaignDao.getRTCampaignStartDate(campaignID);
                        //                        SimpleDateFormat sdfTimeSt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
                        //                        String startDate = (startTimeStamp != null) ? sdfTimeSt.format(startTimeStamp) : "";

                        String startDate = String.valueOf(obj[3]);
                        //                        try {
                        //                            Timestamp startTimeStamp =  campaignDao.getRTCampaignStartDate(campaignID);
                        //                            SimpleDateFormat sdfTimeSt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
                        //                            startDate = (startTimeStamp != null) ? sdfTimeSt.format(startTimeStamp) : "";
                        //
                        //                        } catch (Exception e) {
                        //                            logger.error("Error on getting start time : " + e.getMessage());
                        //                        }

                        String EndDate = String.valueOf(obj[4]);
                        String startTime = String.valueOf(obj[5]);
                        String endTime = String.valueOf(obj[6]);
                        String conCall = String.valueOf(obj[7]);
                        String dncID = String.valueOf(obj[8]);
                        Integer camRetryCount = Integer.parseInt(String.valueOf(obj[9])) + 1;
                        String TenantId = String.valueOf(obj[10]);
                        //Plus 1 for first customer no answer call , then we need to give one more
                        Integer intConcall = 0;
                        try {
                            intConcall = Integer.parseInt(conCall);
                        } catch (Exception e) {
                            logger.info(e.getMessage());
                        }
                        String currDate = sdf.format(new Date());
                        String currTime = sdfTime.format(new Date());
                        logger.info("Start Date : " + startDate + " :: End Date" + EndDate);
                        logger.info("Start Time : " + startTime + " :: End Time" + endTime);
                        logger.info("Current Date : " + currDate + " :: Current Time" + currTime);
                        //String campaignId=String.valueOf(obj[0]);
                        campaignName = String.valueOf(obj[1]);
                        campaignRT.setStartDate(startDate + " " + startTime);

                        //Added on may13th
                        Timestamp campaignStartTime = campaignDao.getRTCampaignStartDate(campaignID,TenantID);
                        if (campaignStartTime != null) {
                            String formattedStartTime = sdf.format(campaignStartTime) + " " + sdfTime.format(campaignStartTime);
                            campaignRT.setStartDate(formattedStartTime);
                        } else {
                            campaignRT.setStartDate(startDate + " " + startTime);
                        }

                        //campaignRT.setEndDate(EndDate+" "+endTime);
                        Integer activeCall = campaignDao.getActiveContDetails(campaignName,TenantId);
                        Integer inprogressCount = campaignDao.getCampaginBasedContactStatus(campaignName,TenantId, "InProgress");
                        campaignRT.setOncall(activeCall);
                        campaignRT.setTotalline(intConcall - inprogressCount);
                        campaignRT.setInprogress(inprogressCount);

                        Date startDat = sdf.parse(startDate);
                        Date endDat = sdf.parse(EndDate);
                        Date currDat = sdf.parse(currDate);
                        Date startTim = sdfTime.parse(startTime);
                        Date endTim = sdfTime.parse(endTime);
                        Date currTim = sdfTime.parse(currTime);
                        /*
                         * if((currDat.after(startDat) || currDat.equals(startDat)) &&
                         * (currDat.before(endDat) || currDat.equals(endDat))) {
                         * if((currTim.after(startTim)||currTim.equals(startTim)) &&
                         * (currTim.before(endTim))){ status="Running"; }else { status="Paused"; } }else
                         * if(currDat.before(startDat)){ status="Ready"; }else if(currDat.after(endDat))
                         * { status="Completed"; }
                         */

//                        CampaignStatus campaignStatus = new CampaignStatus();
//                        campaignStatus.setCampaignId(campaignID);
                        status = campaignDao.getFrontCampaignStatus(campaignID);

                        campaignRT.setCampaignStatus(status);
                        Integer contactLength = campaignDao.getCampaignBasedContactCount(campaignName,TenantId);
                        campaignRT.setListLength(String.valueOf(contactLength));
                        //Integer callpending=campaignDao.getCampaginBasedContactStatus(campaignName,"NEW");
                        //Integer callcompleted=contactLength-callpending;


                        Integer answeredCount = campaignDao.getCampaginAnsweredBasedContactStatus(campaignName,TenantId, "ANSWERED");
//                        campaignRT.setAnswered(answeredCount);
                        if (answeredCount == null) {
                            answeredCount = 0;
                        }
                        Integer callcompletedNew = campaignDao.getCompletedCountDetails(campaignName,TenantId, camRetryCount);

                        Integer dncCount = campaignDao.getCampBasedDNCSize(campaignID,TenantID);
                        campaignRT.setDND(dncCount);
                        logger.info("DNC count based on campaign :: " + dncCount);

                        Integer callpending = contactLength - answeredCount - callcompletedNew - dncCount;
                        logger.info("Pending count :: " + callpending);
                        campaignRT.setPending(callpending);
                        Integer busyCount = campaignDao.getCampaginBasedContactStatus(campaignName,TenantId, "BUSY");
                        campaignRT.setLinebusy(busyCount);
                        Integer NoAnswerCount = campaignDao.getCampaginBasedContactStatus(campaignName,TenantId, "NO ANSWER");
                        campaignRT.setNoanswer(NoAnswerCount);
                        Integer notReachable = campaignDao.getCampaginBasedContactStatus(campaignName,TenantId, "FAILED");
                        campaignRT.setNotReachable(notReachable);

//                        Integer abandonedCount = campaignDao.getCampaginBasedContactStatus(campaignName,TenantId, "ABANDONED");
                        Integer abandonedCount = campaignDao.getCampaginBasedContactStatusabnd(campaignName,TenantId, "ABANDONED","True");
                        if (abandonedCount == null) {
                            abandonedCount = 0;
                        }
                        campaignRT.setAbandoned(abandonedCount);

                        callcompletedNew = callcompletedNew + answeredCount;

                        logger.info("callcompletedNew :: " + callcompletedNew + "answeredCount :: " + answeredCount + "Abandoned COunt : " + abandonedCount);

                        campaignRT.setCompleted(callcompletedNew);

                        Integer voiceMail = campaignDao.getCampaginBasedContactStatus(campaignName,TenantId, "VOICE MAIL");
                        if (voiceMail == null) {
                            voiceMail = 0;
                        }
                        campaignRT.setVoicemail(voiceMail);

                        Integer agentConnectedCalls = campaignDao.getagentconnectedcalls(campaignName,TenantId, "ANSWERED");
                        if (agentConnectedCalls == null) {
                            agentConnectedCalls = 0;
                        }
                        campaignRT.setAgentconnectedcalls(agentConnectedCalls);
                        logger.info("Agent connected call count :: " + agentConnectedCalls);

//                        Integer beforeQueueDisconnectedCalls = campaignDao.getbeforequeuedisconnectedcalls(campaignName,TenantId, "ANSWERED");
                        Integer beforeQueueDisconnectedCalls = campaignDao.getCampaginBasedContactStatusabnd(campaignName,TenantId,"ABANDONED", "False");
                        if (beforeQueueDisconnectedCalls == null) {
                            beforeQueueDisconnectedCalls = 0;
                        }
                        campaignRT.setQdisconnectcalls(beforeQueueDisconnectedCalls);
                        campaignRT.setAnswered(answeredCount + abandonedCount+beforeQueueDisconnectedCalls);
                        logger.info("before queue connectedcall count :: " + agentConnectedCalls);


//                        Integer voiceMail = campaignDao.getCampaginBasedContactStatus(campaignName,"VOICE MAIL");
//                        campaignRT.setVoicemail(voiceMail);
//                        Integer agentconnectedcalls=campaignDao.getagentconnectedcalls(campaignName, "ANSWERED");
//                        campaignRT.setAgentconnectedcalls(agentconnectedcalls);
//                        logger.info("agentconnectedcall count :: " + agentconnectedcalls );
//                        Integer beforequeuedisconnectedcalls=campaignDao.getbeforequeuedisconnectedcalls(campaignName, "ANSWERED");
//                        campaignRT.setQdisconnectcalls(beforequeuedisconnectedcalls);
                        String[] errorCodes = errorcodes.split(",");
                        Integer errorCounts = campaignDao.getActiveContErrorDetails(campaignName,TenantId, errorCodes);
                        campaignRT.setError(errorCounts);
                        if (contactLength == (callcompletedNew + dncCount)) {
                            String campComTime = campaignDao.getCampaignCompletedTimeRT(campaignID,TenantID);
                            campaignRT.setEndDate(campComTime);
                            campaignRT.setCampaignStatus("Completed");
                            if (defaultcampaign == null || !defaultcampaign.contains(campaignName)) {
                                campaignDao.updateCampaignstatusOnComplete(campaignID);
                            } else {
                                logger.info("Default Campaign, Hence not updating the completed status");
                            }
                        }
                        //	campaignRT.setETC(getETC(campaignID, startTim, currTim, endTim,contactLength, callcompletedNew, callpending,startDat,endDat,currDat));
                        Map<String, Integer> etcMap = getETC(campaignID,TenantID);
                        if (etcMap != null) {
                            campaignRT.setExecutedCount(etcMap.get("TotalCount"));
                            Integer intExeDur = etcMap.get("Totalduration");
                            Integer intExeDurInMin;
                            if (intExeDur == null) {
                                intExeDur = 0;
                                intExeDurInMin = 0;
                            } else {
                                intExeDurInMin = intExeDur / 60;
                            }
                            campaignRT.setExecutedDuration(intExeDurInMin);
                        }
                        campaignRTList.add(campaignRT);
                        logger.info("Campaign RealTime List data :: " + campaignRTList);
                    }
                    if (defaultcampaign != null && defaultcampaign.contains(campaignName)) {
                        campaignRT.setEndDate("NA");
                        campaignRT.setCampaignStatus("Running");
                        campaignRT.setETC("NA");
                    }
                }
                myEventListener.sendRealTimeDashoard(campaignRTList);
            }
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception :" + str.toString());
        }
        return campaignRTList;
    }

//    @Scheduled(cron = "${scheduling.job.campaignRT}")
//    public List<CampaignRealTimeDashboard> getRealTimeDashboardScheduled() { //UG
//        List<CampaignRealTimeDashboard> campaignRTList = null;
//        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
//        SimpleDateFormat sdfTime = new SimpleDateFormat("HH:mm:ss");
//
//        try {
//            logger.info("In campaign Realtime method::");
//            campaignRTList = new ArrayList<>();
//            List<Object[]> campainDetObjList = campaignDao.getCampaignDetForRT(new PageRequest(100, 0));
//            if (campainDetObjList != null && !campainDetObjList.isEmpty()) {
//                for (Object[] obj : campainDetObjList) {
//
//                    CampaignRealTimeDashboard campaignRT = new CampaignRealTimeDashboard();
//                    String campaignID = String.valueOf(obj[0]);
//                    campaignRT.setCampaignId(String.valueOf(obj[0]));
//                    String TenantID = String.valueOf(obj[10]);
//                    campaignRT.setTenantId(TenantID);
////                    CampaignStatus campaignRTStatus = new CampaignStatus();
////                    campaignRTStatus.setCampaignId(campaignID);
//                    String frontStatus = getFrontCampStatus(campaignID);
//                    String campaignName = String.valueOf(obj[1]);
//                    logger.info("Campaign Name : " + campaignName);
//                    logger.info("default campaign from property :: " + defaultcampaign);
//                    //Default campaign change
//
//                    if (frontStatus != null && !(frontStatus.equalsIgnoreCase("notready") || frontStatus.equalsIgnoreCase("start"))) {
//                        campaignRT.setCampaignId(String.valueOf(obj[0]));
//                        String campaignId = String.valueOf(obj[0]);
//                        campaignRT.setCampaignName(String.valueOf(obj[1]));
//                        campaignRT.setCampaignStatus(String.valueOf(obj[2]));
//                        String status;
//                        // String startDate = String.valueOf(obj[3])
//                        //                        Timestamp startTimeStamp=campaignDao.getRTCampaignStartDate(campaignID);
//                        //                        SimpleDateFormat sdfTimeSt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
//                        //                        String startDate = (startTimeStamp != null) ? sdfTimeSt.format(startTimeStamp) : "";
//
//                        String startDate = String.valueOf(obj[3]);
//                        //                        try {
//                        //                            Timestamp startTimeStamp =  campaignDao.getRTCampaignStartDate(campaignID);
//                        //                            SimpleDateFormat sdfTimeSt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
//                        //                            startDate = (startTimeStamp != null) ? sdfTimeSt.format(startTimeStamp) : "";
//                        //
//                        //                        } catch (Exception e) {
//                        //                            logger.error("Error on getting start time : " + e.getMessage());
//                        //                        }
//
//                        String EndDate = String.valueOf(obj[4]);
//                        String startTime = String.valueOf(obj[5]);
//                        String endTime = String.valueOf(obj[6]);
//                        String conCall = String.valueOf(obj[7]);
//                        String dncID = String.valueOf(obj[8]);
//                        Integer camRetryCount = Integer.parseInt(String.valueOf(obj[9])) + 1;
//                        String TenantId = String.valueOf(obj[10]);
//                        //Plus 1 for first customer no answer call , then we need to give one more
//                        Integer intConcall = 0;
//                        try {
//                            intConcall = Integer.parseInt(conCall);
//                        } catch (Exception e) {
//                            logger.info(e.getMessage());
//                        }
//                        String currDate = sdf.format(new Date());
//                        String currTime = sdfTime.format(new Date());
//                        logger.info("Start Date : " + startDate + " :: End Date" + EndDate);
//                        logger.info("Start Time : " + startTime + " :: End Time" + endTime);
//                        logger.info("Current Date : " + currDate + " :: Current Time" + currTime);
//                        //String campaignId=String.valueOf(obj[0]);
//                        campaignName = String.valueOf(obj[1]);
//                        campaignRT.setStartDate(startDate + " " + startTime);
//
//                        //Added on may13th
//                        Timestamp campaignStartTime = campaignDao.getRTCampaignStartDate(campaignID,TenantID);
//                        if (campaignStartTime != null) {
//                            String formattedStartTime = sdf.format(campaignStartTime) + " " + sdfTime.format(campaignStartTime);
//                            campaignRT.setStartDate(formattedStartTime);
//                        } else {
//                            campaignRT.setStartDate(startDate + " " + startTime);
//                        }
//
//                        //campaignRT.setEndDate(EndDate+" "+endTime);
//                        Integer activeCall = campaignDao.getActiveContDetails(campaignName,TenantId);
//                        Integer inprogressCount = campaignDao.getCampaginBasedContactStatus(campaignName,TenantId, "InProgress");
//                        campaignRT.setOncall(activeCall);
//                        campaignRT.setTotalline(intConcall - inprogressCount);
//                        campaignRT.setInprogress(inprogressCount);
//
//                        Date startDat = sdf.parse(startDate);
//                        Date endDat = sdf.parse(EndDate);
//                        Date currDat = sdf.parse(currDate);
//                        Date startTim = sdfTime.parse(startTime);
//                        Date endTim = sdfTime.parse(endTime);
//                        Date currTim = sdfTime.parse(currTime);
//                        /*
//                         * if((currDat.after(startDat) || currDat.equals(startDat)) &&
//                         * (currDat.before(endDat) || currDat.equals(endDat))) {
//                         * if((currTim.after(startTim)||currTim.equals(startTim)) &&
//                         * (currTim.before(endTim))){ status="Running"; }else { status="Paused"; } }else
//                         * if(currDat.before(startDat)){ status="Ready"; }else if(currDat.after(endDat))
//                         * { status="Completed"; }
//                         */
//
////                        CampaignStatus campaignStatus = new CampaignStatus();
////                        campaignStatus.setCampaignId(campaignID);
//                        status = campaignDao.getFrontCampaignStatus(campaignID);
//
//                        campaignRT.setCampaignStatus(status);
//                        Integer contactLength = campaignDao.getCampaignBasedContactCount(campaignName,TenantId);
//                        campaignRT.setListLength(String.valueOf(contactLength));
//                        //Integer callpending=campaignDao.getCampaginBasedContactStatus(campaignName,"NEW");
//                        //Integer callcompleted=contactLength-callpending;
//
//
//                        Integer answeredCount = campaignDao.getCampaginAnsweredBasedContactStatus(campaignName,TenantId, "ANSWERED");
////                        campaignRT.setAnswered(answeredCount);
//                        if (answeredCount == null) {
//                            answeredCount = 0;
//                        }
//                        Integer callcompletedNew = campaignDao.getCompletedCountDetails(campaignName,TenantId, camRetryCount);
//
//                        Integer dncCount = campaignDao.getCampBasedDNCSize(campaignID,TenantID);
//                        campaignRT.setDND(dncCount);
//                        logger.info("DNC count based on campaign :: " + dncCount);
//
//                        Integer callpending = contactLength - answeredCount - callcompletedNew - dncCount;
//                        logger.info("Pending count :: " + callpending);
//                        campaignRT.setPending(callpending);
//                        Integer busyCount = campaignDao.getCampaginBasedContactStatus(campaignName,TenantId, "BUSY");
//                        campaignRT.setLinebusy(busyCount);
//                        Integer NoAnswerCount = campaignDao.getCampaginBasedContactStatus(campaignName,TenantId, "NO ANSWER");
//                        campaignRT.setNoanswer(NoAnswerCount);
//                        Integer notReachable = campaignDao.getCampaginBasedContactStatus(campaignName,TenantId, "FAILED");
//                        campaignRT.setNotReachable(notReachable);
//
//                        Integer abandonedCount = campaignDao.getCampaginBasedContactStatus(campaignName,TenantId, "ABANDONED");
//                        if (abandonedCount == null) {
//                            abandonedCount = 0;
//                        }
//                        campaignRT.setAbandoned(abandonedCount);
//
//                        callcompletedNew = callcompletedNew + answeredCount;
//
//                        logger.info("callcompletedNew :: " + callcompletedNew + "answeredCount :: " + answeredCount + "Abandoned COunt : " + abandonedCount);
//
//                        campaignRT.setCompleted(callcompletedNew);
//                        campaignRT.setAnswered(answeredCount + abandonedCount);
//                        Integer voiceMail = campaignDao.getCampaginBasedContactStatus(campaignName,TenantId, "VOICE MAIL");
//                        if (voiceMail == null) {
//                            voiceMail = 0;
//                        }
//                        campaignRT.setVoicemail(voiceMail);
//
//                        Integer agentConnectedCalls = campaignDao.getagentconnectedcalls(campaignName,TenantId, "ANSWERED");
//                        if (agentConnectedCalls == null) {
//                            agentConnectedCalls = 0;
//                        }
//                        campaignRT.setAgentconnectedcalls(agentConnectedCalls);
//                        logger.info("Agent connected call count :: " + agentConnectedCalls);
//
//                        Integer beforeQueueDisconnectedCalls = campaignDao.getbeforequeuedisconnectedcalls(campaignName,TenantId, "ANSWERED");
//                        if (beforeQueueDisconnectedCalls == null) {
//                            beforeQueueDisconnectedCalls = 0;
//                        }
//                        campaignRT.setQdisconnectcalls(beforeQueueDisconnectedCalls);
//
//                        logger.info("before queue connectedcall count :: " + agentConnectedCalls);
//
//
////                        Integer voiceMail = campaignDao.getCampaginBasedContactStatus(campaignName,"VOICE MAIL");
////                        campaignRT.setVoicemail(voiceMail);
////                        Integer agentconnectedcalls=campaignDao.getagentconnectedcalls(campaignName, "ANSWERED");
////                        campaignRT.setAgentconnectedcalls(agentconnectedcalls);
////                        logger.info("agentconnectedcall count :: " + agentconnectedcalls );
////                        Integer beforequeuedisconnectedcalls=campaignDao.getbeforequeuedisconnectedcalls(campaignName, "ANSWERED");
////                        campaignRT.setQdisconnectcalls(beforequeuedisconnectedcalls);
//                        String[] errorCodes = errorcodes.split(",");
//                        Integer errorCounts = campaignDao.getActiveContErrorDetails(campaignName,TenantId, errorCodes);
//                        campaignRT.setError(errorCounts);
//                        if (contactLength == (callcompletedNew + dncCount)) {
//                            String campComTime = campaignDao.getCampaignCompletedTimeRT(campaignID,TenantID);
//                            campaignRT.setEndDate(campComTime);
//                            campaignRT.setCampaignStatus("Completed");
//                            if (defaultcampaign == null || !defaultcampaign.contains(campaignName)) {
//                                campaignDao.updateCampaignstatusOnComplete(campaignID);
//                            } else {
//                                logger.info("Default Campaign, Hence not updating the completed status");
//                            }
//                        }
//                        //	campaignRT.setETC(getETC(campaignID, startTim, currTim, endTim,contactLength, callcompletedNew, callpending,startDat,endDat,currDat));
//                        Map<String, Integer> etcMap = getETC(campaignID,TenantID);
//                        if (etcMap != null) {
//                            campaignRT.setExecutedCount(etcMap.get("TotalCount"));
//                            Integer intExeDur = etcMap.get("Totalduration");
//                            Integer intExeDurInMin;
//                            if (intExeDur == null) {
//                                intExeDur = 0;
//                                intExeDurInMin = 0;
//                            } else {
//                                intExeDurInMin = intExeDur / 60;
//                            }
//                            campaignRT.setExecutedDuration(intExeDurInMin);
//                        }
//                        campaignRTList.add(campaignRT);
//                        logger.info("Campaign RealTime List data :: " + campaignRTList);
//                    }
//                    if (defaultcampaign != null && defaultcampaign.contains(campaignName)) {
//                        campaignRT.setEndDate("NA");
//                        campaignRT.setCampaignStatus("Running");
//                        campaignRT.setETC("NA");
//                    }
//                }
//                myEventListener.sendRealTimeDashoard(campaignRTList);
//            }
//        } catch (Exception e) {
//            StringWriter str = new StringWriter();
//            e.printStackTrace(new PrintWriter(str));
//            logger.error("Exception :" + str.toString());
//        }
//        return campaignRTList;
//    }

//today
   @Scheduled(cron = "${scheduling.job.campaignRT}")
    public List<CampaignRealTimeDashboard> getRealTimeDashboardScheduled() {
        List<CampaignRealTimeDashboard> campaignRTList = null;
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
        SimpleDateFormat sdfTime = new SimpleDateFormat("HH:mm:ss");

        try {
            logger.info("In campaign Realtime method::");
            campaignRTList = new ArrayList<>();
            List<Object[]> campainDetObjList = campaignDao.getCampaignDetForRT(new PageRequest(20, 0));
            if (campainDetObjList != null && !campainDetObjList.isEmpty()) {
                for (Object[] obj : campainDetObjList) {

                    CampaignRealTimeDashboard campaignRT = new CampaignRealTimeDashboard();
                    String campaignID = String.valueOf(obj[0]);
                    campaignRT.setCampaignId(String.valueOf(obj[0]));
                    String TenantID = String.valueOf(obj[10]);
                    campaignRT.setTenantId(TenantID);
                    //                    CampaignStatus campaignRTStatus = new CampaignStatus();
//                    campaignRTStatus.setCampaignId(campaignID);
                    String frontStatus = getFrontCampaignStatus_T(campaignID,TenantID);
                    String campaignName = String.valueOf(obj[1]);
                    logger.info("Campaign Name : " + campaignName);
                    logger.info("default campaign from property :: " + defaultcampaign);
                    logger.info("tenant id :"+TenantID +"campaignname :"+campaignName +" frontstatus : "+frontStatus);
                    //Default campaign change

                    if (frontStatus != null && !(frontStatus.equalsIgnoreCase("notready") || frontStatus.equalsIgnoreCase("start"))) {

                        campaignRT.setCampaignId(String.valueOf(obj[0]));
                        String campaignId = String.valueOf(obj[0]);
                        campaignRT.setCampaignName(String.valueOf(obj[1]));
                        campaignRT.setCampaignStatus(String.valueOf(obj[2]));
                        String status;
                        // String startDate = String.valueOf(obj[3])
                        //                        Timestamp startTimeStamp=campaignDao.getRTCampaignStartDate(campaignID);
                        //                        SimpleDateFormat sdfTimeSt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
                        //                        String startDate = (startTimeStamp != null) ? sdfTimeSt.format(startTimeStamp) : "";

                        String startDate = String.valueOf(obj[3]);
                        //                        try {
                        //                            Timestamp startTimeStamp =  campaignDao.getRTCampaignStartDate(campaignID);
                        //                            SimpleDateFormat sdfTimeSt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
                        //                            startDate = (startTimeStamp != null) ? sdfTimeSt.format(startTimeStamp) : "";
                        //
                        //                        } catch (Exception e) {
                        //                            logger.error("Error on getting start time : " + e.getMessage());
                        //                        }

                        String EndDate = String.valueOf(obj[4]);
                        String startTime = String.valueOf(obj[5]);
                        String endTime = String.valueOf(obj[6]);
                        String conCall = String.valueOf(obj[7]);
                        String dncID = String.valueOf(obj[8]);
                        Integer camRetryCount = Integer.parseInt(String.valueOf(obj[9])) + 1;
                        String TenantId = String.valueOf(obj[10]);
                        //Plus 1 for first customer no answer call , then we need to give one more
                        Integer intConcall = 0;
                        try {
                            intConcall = Integer.parseInt(conCall);
                        } catch (Exception e) {
                            logger.info(e.getMessage());
                        }
                        String currDate = sdf.format(new Date());
                        String currTime = sdfTime.format(new Date());
                        logger.info("Start Date : " + startDate + " :: End Date" + EndDate);
                        logger.info("Start Time : " + startTime + " :: End Time" + endTime);
                        logger.info("Current Date : " + currDate + " :: Current Time" + currTime);
                        //String campaignId=String.valueOf(obj[0]);
                        campaignName = String.valueOf(obj[1]);
                        campaignRT.setStartDate(startDate + " " + startTime);

                        //Added on may13th
                        Timestamp campaignStartTime = campaignDao.getRTCampaignStartDate(campaignID,TenantID);
                        if (campaignStartTime != null) {
                            String formattedStartTime = sdf.format(campaignStartTime) + " " + sdfTime.format(campaignStartTime);
                            campaignRT.setStartDate(formattedStartTime);
                        } else {
                            campaignRT.setStartDate(startDate + " " + startTime);
                        }

                        //campaignRT.setEndDate(EndDate+" "+endTime);
                        Integer activeCall = campaignDao.getActiveContDetails(campaignName,TenantId);
                        Integer inprogressCount = campaignDao.getCampaginBasedContactStatus(campaignName,TenantId, "InProgress");
                        campaignRT.setOncall(activeCall);
                        campaignRT.setTotalline(intConcall - inprogressCount);
                        campaignRT.setInprogress(inprogressCount);

                        Date startDat = sdf.parse(startDate);
                        Date endDat = sdf.parse(EndDate);
                        Date currDat = sdf.parse(currDate);
                        Date startTim = sdfTime.parse(startTime);
                        Date endTim = sdfTime.parse(endTime);
                        Date currTim = sdfTime.parse(currTime);
                        /*
                         * if((currDat.after(startDat) || currDat.equals(startDat)) &&
                         * (currDat.before(endDat) || currDat.equals(endDat))) {
                         * if((currTim.after(startTim)||currTim.equals(startTim)) &&
                         * (currTim.before(endTim))){ status="Running"; }else { status="Paused"; } }else
                         * if(currDat.before(startDat)){ status="Ready"; }else if(currDat.after(endDat))
                         * { status="Completed"; }
                         */

//                        CampaignStatus campaignStatus = new CampaignStatus();
//                        campaignStatus.setCampaignId(campaignID);
                        status = campaignDao.getFrontCampaignStatus(campaignID);

                        campaignRT.setCampaignStatus(status);
                        Integer contactLength = campaignDao.getCampaignBasedContactCount(campaignName,TenantId);
                        campaignRT.setListLength(String.valueOf(contactLength));
                        //Integer callpending=campaignDao.getCampaginBasedContactStatus(campaignName,"NEW");
                        //Integer callcompleted=contactLength-callpending;


                        Integer answeredCount = campaignDao.getCampaginAnsweredBasedContactStatus(campaignName,TenantId, "ANSWERED");
//                        campaignRT.setAnswered(answeredCount);
                        if (answeredCount == null) {
                            answeredCount = 0;
                        }
                        Integer callcompletedNew = campaignDao.getCompletedCountDetails(campaignName,TenantId, camRetryCount);

                        Integer dncCount = campaignDao.getCampBasedDNCSize(campaignID,TenantID);
                        campaignRT.setDND(dncCount);
                        logger.info("DNC count based on campaign :: " + dncCount);

                        Integer callpending = contactLength - answeredCount - callcompletedNew - dncCount;
                        logger.info("Pending count :: " + callpending);
                        campaignRT.setPending(callpending);
                        Integer busyCount = campaignDao.getCampaginBasedContactStatus(campaignName,TenantId, "BUSY");
                        campaignRT.setLinebusy(busyCount);
                        Integer NoAnswerCount = campaignDao.getCampaginBasedContactStatus(campaignName,TenantId, "NO ANSWER");
                        campaignRT.setNoanswer(NoAnswerCount);
                        Integer notReachable = campaignDao.getCampaginBasedContactStatus(campaignName,TenantId, "FAILED");
                        campaignRT.setNotReachable(notReachable);

//                        Integer abandonedCount = campaignDao.getCampaginBasedContactStatus(campaignName,TenantId, "ABANDONED");
                        Integer abandonedCount = campaignDao.getCampaginBasedContactStatusabnd(campaignName,TenantId, "ABANDONED","True");
                        if (abandonedCount == null) {
                            abandonedCount = 0;
                        }
                        campaignRT.setAbandoned(abandonedCount);

                        callcompletedNew = callcompletedNew + answeredCount;

                        logger.info("callcompletedNew :: " + callcompletedNew + "answeredCount :: " + answeredCount + "Abandoned COunt : " + abandonedCount);

                        campaignRT.setCompleted(callcompletedNew);
//                        campaignRT.setAnswered(answeredCount + abandonedCount);
                        Integer voiceMail = campaignDao.getCampaginBasedContactStatus(campaignName,TenantId, "VOICE MAIL");
                        if (voiceMail == null) {
                            voiceMail = 0;
                        }
                        campaignRT.setVoicemail(voiceMail);

                        Integer agentConnectedCalls = campaignDao.getagentconnectedcalls(campaignName,TenantId, "ANSWERED");
                        if (agentConnectedCalls == null) {
                            agentConnectedCalls = 0;
                        }
                        campaignRT.setAgentconnectedcalls(agentConnectedCalls);
                        logger.info("Agent connected call count :: " + agentConnectedCalls);

//                        Integer beforeQueueDisconnectedCalls = campaignDao.getbeforequeuedisconnectedcalls(campaignName,TenantId, "ANSWERED");
                        Integer beforeQueueDisconnectedCalls = campaignDao.getCampaginBasedContactStatusabnd(campaignName,TenantId,"ABANDONED", "False");
                        if (beforeQueueDisconnectedCalls == null) {
                            beforeQueueDisconnectedCalls = 0;
                        }
                        campaignRT.setQdisconnectcalls(beforeQueueDisconnectedCalls);
                        campaignRT.setAnswered(answeredCount + abandonedCount+beforeQueueDisconnectedCalls);
                        logger.info("before queue connectedcall count :: " + agentConnectedCalls);


//                        Integer voiceMail = campaignDao.getCampaginBasedContactStatus(campaignName,"VOICE MAIL");
//                        campaignRT.setVoicemail(voiceMail);
//                        Integer agentconnectedcalls=campaignDao.getagentconnectedcalls(campaignName, "ANSWERED");
//                        campaignRT.setAgentconnectedcalls(agentconnectedcalls);
//                        logger.info("agentconnectedcall count :: " + agentconnectedcalls );
//                        Integer beforequeuedisconnectedcalls=campaignDao.getbeforequeuedisconnectedcalls(campaignName, "ANSWERED");
//                        campaignRT.setQdisconnectcalls(beforequeuedisconnectedcalls);
                        String[] errorCodes = errorcodes.split(",");
                        Integer errorCounts = campaignDao.getActiveContErrorDetails(campaignName,TenantId, errorCodes);
                        campaignRT.setError(errorCounts);
                        if (contactLength == (callcompletedNew + dncCount)) {
                            String campComTime = campaignDao.getCampaignCompletedTimeRT(campaignID,TenantID);
                            campaignRT.setEndDate(campComTime);
                            campaignRT.setCampaignStatus("Completed");
                            if (defaultcampaign == null || !defaultcampaign.contains(campaignName)) {
                                campaignDao.updateCampaignstatusOnComplete(campaignID);
                            } else {
                                logger.info("Default Campaign, Hence not updating the completed status");
                            }
                        }
                        //	campaignRT.setETC(getETC(campaignID, startTim, currTim, endTim,contactLength, callcompletedNew, callpending,startDat,endDat,currDat));
                        Map<String, Integer> etcMap = getETC(campaignID,TenantID);
                        if (etcMap != null) {
                            campaignRT.setExecutedCount(etcMap.get("TotalCount"));
                            Integer intExeDur = etcMap.get("Totalduration");
                            Integer intExeDurInMin;
                            if (intExeDur == null) {
                                intExeDur = 0;
                                intExeDurInMin = 0;
                            } else {
                                intExeDurInMin = intExeDur / 60;
                            }
                            campaignRT.setExecutedDuration(intExeDurInMin);
                            logger.info(" Execution Duration Updated");
                        }else {
                            logger.info(" etcMap is null");
                        }
                        logger.info("Total campaigns retrieved: " + campainDetObjList.size());

                        campaignRTList.add(campaignRT);
                        logger.info("Added campaignRT to list: ");

                    }
                    if (defaultcampaign != null && defaultcampaign.contains(campaignName)) {
                        campaignRT.setEndDate("NA");
                        campaignRT.setCampaignStatus("Running");
                        campaignRT.setETC("NA");
                    }
                }
                myEventListener.sendRealTimeDashoard(campaignRTList);
            }
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception :" + str.toString());
        }
        return campaignRTList;
    }
    //    @Override
    //    public List<CampaignRealTimeDashboard> getRealTimeDashboard() { //UG
    //        List<CampaignRealTimeDashboard> campaignRTList = null;
    //        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
    //        SimpleDateFormat sdfTime = new SimpleDateFormat("HH:mm:ss");
    //        try {
    //            campaignRTList = new ArrayList<>();
    //            List<Object[]> campainDetObjList = campaignDao.getCampaignDetForRT();
    //            if (campainDetObjList != null && !campainDetObjList.isEmpty()) {
    //                for (Object[] obj : campainDetObjList) {
    //
    //                    CampaignRealTimeDashboard campaignRT = new CampaignRealTimeDashboard();
    //                    String campaignID = String.valueOf(obj[0]);
    //                    campaignRT.setCampaignId(String.valueOf(obj[0]));
    //                    CampaignStatus campaignRTStatus = new CampaignStatus();
    //                    campaignRTStatus.setCampaignId(campaignID);
    //                    String frontStatus = getFrontCampStatus(campaignRTStatus);
    //                    String campaignName = String.valueOf(obj[1]);
    //                    logger.info("Campaign Name : " + campaignName);
    //                    logger.info("default campaign from property :: " + defaultcampaign);
    //                    //Default campaign change
    //
    //                    if (frontStatus != null && !(frontStatus.equalsIgnoreCase("notready") || frontStatus.equalsIgnoreCase("start"))) {
    //                        campaignRT.setCampaignId(String.valueOf(obj[0]));
    //                        String campaignId = String.valueOf(obj[0]);
    //                        campaignRT.setCampaignName(String.valueOf(obj[1]));
    //                        campaignRT.setCampaignStatus(String.valueOf(obj[2]));
    //                        String status;
    //                        // String startDate = String.valueOf(obj[3])
    //                        //                        Timestamp startTimeStamp=campaignDao.getRTCampaignStartDate(campaignID);
    //                        //                        SimpleDateFormat sdfTimeSt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
    //                        //                        String startDate = (startTimeStamp != null) ? sdfTimeSt.format(startTimeStamp) : "";
    //
    //                        String startDate = String.valueOf(obj[3]);
    //                        //                        try {
    //                        //                            Timestamp startTimeStamp =  campaignDao.getRTCampaignStartDate(campaignID);
    //                        //                            SimpleDateFormat sdfTimeSt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
    //                        //                            startDate = (startTimeStamp != null) ? sdfTimeSt.format(startTimeStamp) : "";
    //                        //
    //                        //                        } catch (Exception e) {
    //                        //                            logger.error("Error on getting start time : " + e.getMessage());
    //                        //                        }
    //
    //                        String EndDate = String.valueOf(obj[4]);
    //                        String startTime = String.valueOf(obj[5]);
    //                        String endTime = String.valueOf(obj[6]);
    //                        String conCall = String.valueOf(obj[7]);
    //                        String dncID = String.valueOf(obj[8]);
    //                        Integer camRetryCount = Integer.parseInt(String.valueOf(obj[9])) + 1;
    //                        //Plus 1 for first customer no answer call , then we need to give one more
    //
    //
    //                        Integer intConcall = Integer.parseInt(conCall);
    //                        String currDate = sdf.format(new Date());
    //                        String currTime = sdfTime.format(new Date());
    //                        logger.info("Start Date : " + startDate + " :: End Date" + EndDate);
    //                        logger.info("Start Time : " + startTime + " :: End Time" + endTime);
    //                        logger.info("Current Date : " + currDate + " :: Current Time" + currTime);
    //                        //String campaignId=String.valueOf(obj[0]);
    //                        campaignName = String.valueOf(obj[1]);
    //                        campaignRT.setStartDate(startDate + " " + startTime);
    //
    //                        //Added on may13th
    //                        Timestamp campaignStartTime = campaignDao.getRTCampaignStartDate(campaignID);
    //                        if (campaignStartTime != null) {
    //                            String formattedStartTime = sdf.format(campaignStartTime) + " " + sdfTime.format(campaignStartTime);
    //                            campaignRT.setStartDate(formattedStartTime);
    //                        } else {
    //                            campaignRT.setStartDate(startDate + " " + startTime);
    //                        }
    //
    //                        //campaignRT.setEndDate(EndDate+" "+endTime);
    //                        Integer activeCall = campaignDao.getActiveContDetails(campaignName);
    //                        Integer inprogressCount = campaignDao.getCampaginBasedContactStatus(campaignName, "InProgress");
    //                        campaignRT.setOncall(activeCall);
    //                        campaignRT.setTotalline(intConcall - inprogressCount);
    //                        campaignRT.setInprogress(inprogressCount);
    //
    //                        Date startDat = sdf.parse(startDate);
    //                        Date endDat = sdf.parse(EndDate);
    //                        Date currDat = sdf.parse(currDate);
    //                        Date startTim = sdfTime.parse(startTime);
    //                        Date endTim = sdfTime.parse(endTime);
    //                        Date currTim = sdfTime.parse(currTime);
    //                        /*
    //                         * if((currDat.after(startDat) || currDat.equals(startDat)) &&
    //                         * (currDat.before(endDat) || currDat.equals(endDat))) {
    //                         * if((currTim.after(startTim)||currTim.equals(startTim)) &&
    //                         * (currTim.before(endTim))){ status="Running"; }else { status="Paused"; } }else
    //                         * if(currDat.before(startDat)){ status="Ready"; }else if(currDat.after(endDat))
    //                         * { status="Completed"; }
    //                         */
    //
    //                        CampaignStatus campaignStatus = new CampaignStatus();
    //                        campaignStatus.setCampaignId(campaignID);
    //                        status = campaignDao.getFrontCampaignStatus(campaignStatus);
    //
    //                        campaignRT.setCampaignStatus(status);
    //                        Integer contactLength = campaignDao.getCampaignBasedContactCount(campaignName);
    //                        campaignRT.setListLength(String.valueOf(contactLength));
    //                        //Integer callpending=campaignDao.getCampaginBasedContactStatus(campaignName,"NEW");
    //                        //Integer callcompleted=contactLength-callpending;
    //                        Integer answeredCount = campaignDao.getCampaginBasedContactStatus(campaignName, "ANSWERED");
    //                        campaignRT.setAnswered(answeredCount);
    //                        Integer callcompletedNew = campaignDao.getCompletedCountDetails(campaignName, camRetryCount);
    //                        callcompletedNew = callcompletedNew + answeredCount;
    //                        logger.info("callcompletedNew :: " + callcompletedNew + "answeredCount :: " + answeredCount);
    //                        campaignRT.setCompleted(callcompletedNew);
    //                        Integer dncCount = campaignDao.getCampBasedDNCSize(campaignID);
    //                        campaignRT.setDND(dncCount);
    //                        logger.info("DNC count based on campaign :: " + dncCount);
    //
    //                        Integer callpending = contactLength - callcompletedNew - dncCount;
    //                        logger.info("Pending count :: " + callpending);
    //                        campaignRT.setPending(callpending);
    //                        Integer busyCount = campaignDao.getCampaginBasedContactStatus(campaignName, "BUSY");
    //                        campaignRT.setLinebusy(busyCount);
    //                        Integer NoAnswerCount = campaignDao.getCampaginBasedContactStatus(campaignName, "NO ANSWER");
    //                        campaignRT.setNoanswer(NoAnswerCount);
    //                        Integer notReachable = campaignDao.getCampaginBasedContactStatus(campaignName, "FAILED");
    //                        campaignRT.setNotReachable(notReachable);
    //                        String[] errorCodes = errorcodes.split(",");
    //                        Integer errorCounts = campaignDao.getActiveContErrorDetails(campaignName, errorCodes);
    //                        campaignRT.setError(errorCounts);
    //                        if (contactLength == (callcompletedNew + dncCount)) {
    //                            String campComTime = campaignDao.getCampaignCompletedTimeRT(campaignID);
    //                            campaignRT.setEndDate(campComTime);
    //                            campaignRT.setCampaignStatus("Completed");
    //                            if (defaultcampaign == null || !defaultcampaign.contains(campaignName)) {
    //                                campaignDao.updateCampaignstatusOnComplete(campaignID);
    //                            } else {
    //                                logger.info("Default Campaign, Hence not updating the completed status");
    //                            }
    //                        }
    //                        //	campaignRT.setETC(getETC(campaignID, startTim, currTim, endTim,contactLength, callcompletedNew, callpending,startDat,endDat,currDat));
    //                        Map<String, Integer> etcMap = getETC(campaignID);
    //                        if (etcMap != null) {
    //                            campaignRT.setExecutedCount(etcMap.get("TotalCount"));
    //                            Integer intExeDur = etcMap.get("Totalduration");
    //                            Integer intExeDurInMin;
    //                            if (intExeDur == null) {
    //                                intExeDur = 0;
    //                                intExeDurInMin = 0;
    //                            } else {
    //                                intExeDurInMin = intExeDur / 60;
    //                            }
    //                            campaignRT.setExecutedDuration(intExeDurInMin);
    //
    //                        }
    //
    //                        campaignRTList.add(campaignRT);
    //                        logger.info("Campaign RealTime List data :: " + campaignRTList);
    //                    }
    //
    //                    if (defaultcampaign != null && defaultcampaign.contains(campaignName)) {
    //                        campaignRT.setEndDate("NA");
    //                        campaignRT.setCampaignStatus("Running");
    //                        campaignRT.setETC("NA");
    //                    }
    //
    //                }
    //            }
    //        } catch (Exception e) {
    //            logger.error("Error in CampaignServiceImpl::getRealTimeData " + e);
    //        }
    //        return campaignRTList;
    //    }

    private String getETC(String campaignID, Date campaingStartTime, Date CurrTime, Date campaignEndTime, int TotalContacts, int completedCalls, int pendingCalls, Date camStartdate, Date camEndDate, Date currDate) {
        String remDuration = null;
        Date ectDate = null;
        try {

            long differenceMillis = Math.abs(camStartdate.getTime() - currDate.getTime());
            long differenceDays = TimeUnit.DAYS.convert(differenceMillis, TimeUnit.MILLISECONDS);
            logger.info("Diff in Days :" + differenceDays + "for the Campaign ID :" + campaignID);


            long campDurationinMillis = Math.abs(campaingStartTime.getTime() - campaignEndTime.getTime());
            long campRunDuration = TimeUnit.HOURS.convert(campDurationinMillis, TimeUnit.MILLISECONDS);
            logger.info("Daily Camp Running Time :" + campRunDuration);

            long TotalRunnintTime = differenceDays * campRunDuration;
            long totalRuntilyes = TotalRunnintTime * 60 * 60;
            logger.info("Total Running Duration in Hours :" + TotalRunnintTime);

            Calendar calCampStart = Calendar.getInstance();
            calCampStart.setTime(campaingStartTime);
            Calendar calcurrTime = Calendar.getInstance();
            calcurrTime.setTime(CurrTime);
            Calendar calcampEnd = Calendar.getInstance();
            calcampEnd.setTime(campaignEndTime);


            Calendar calEstTime = Calendar.getInstance();


            long longdiffinMIlls = 0;
            if (calcurrTime.getTimeInMillis() > calcampEnd.getTimeInMillis()) {
                longdiffinMIlls = calcampEnd.getTimeInMillis() - calCampStart.getTimeInMillis();
            } else {
                longdiffinMIlls = calcurrTime.getTimeInMillis() - calCampStart.getTimeInMillis();
            }

            long longdiffinSec = TimeUnit.MILLISECONDS.toSeconds(longdiffinMIlls);


            logger.info("Diff in Sec :" + longdiffinSec);

            double totalRunDuraininSec = totalRuntilyes + longdiffinSec;
            if (completedCalls > 0) {
                double avgCallDuratin = totalRunDuraininSec / completedCalls;
                double remainngDuration = pendingCalls * avgCallDuratin;
                logger.info("Average Call Duration :" + remainngDuration);
                int intRemDuration = (int) remainngDuration;
                int inthours = intRemDuration / 3600;
                int intminutes = (intRemDuration % 3600) / 60;
                int intseconds = intRemDuration % 60;
                remDuration = getWholeValue(inthours) + ":" + getWholeValue(intminutes) + ":" + getWholeValue(intseconds);
                logger.info("Rem Duration :" + remDuration);
                calEstTime.add(Calendar.SECOND, intRemDuration);
                ectDate = calEstTime.getTime();
                logger.info("ECT DATE :" + ectDate);
            } else {
                logger.info("Completed Call is less than 1, Hence setting it as 'NA'");
                remDuration = "NA";
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return remDuration;
    }


    private String getWholeValue(int data) {
        return data > 9 ? String.valueOf(data) : "0" + String.valueOf(data);
    }

    public static void main(String[] args) {
        SimpleDateFormat sdfTime = new SimpleDateFormat("HH:mm:ss");
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
        try {
            String startTime = "09:00:00";
            String currTime = "11:00:00";
            String EndTime = "17:00:00";
            String startDate = "2024-03-07";
            String EndDate = "2024-03-10";
            String CurrDate = "2024-03-08";
            Date startTim = sdfTime.parse(startTime);
            Date currTim = sdfTime.parse(currTime);
            Date EndTim = sdfTime.parse(EndTime);
            Date StartDat = sdf.parse(startDate);
            Date EndDat = sdf.parse(EndDate);
            Date CurrDat = sdf.parse(CurrDate);
            logger.info("Start Time :" + startTim);
            logger.info("Curr Time :" + currTim);
            //getETC("C_01", startTim, currTim, EndTim,13000, 1000, 300,StartDat,EndDat,CurrDat);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }


    /*
     * @Override public boolean insertSurveyContactDet(List<Map<String,Object>>
     * listSurveyContact) { boolean insertionStatus=false; try {
     * for(Map<String,Object> mapSurveyContact:listSurveyContact ) { insertionStatus
     * = campaignDao.insertSurveyContactDet(mapSurveyContact); } } catch (Exception
     * e) { logger.error("Error in ::insertSurveyContactDet " + e); } return
     * insertionStatus; }
     */
    @Override
    public boolean insertSurveyContactDet(List<Map<String, Object>> listSurveyContact) {
        boolean insertionStatus = false;
        try {
            logger.info("Retrieved Survey Contact Size :" + listSurveyContact.size());
            for (Map<String, Object> mapSurveyContact : listSurveyContact) {
                logger.debug("Inserting DAO for the contact :" + mapSurveyContact.get("phone"));
                try {
                    insertionStatus = campaignDao.insertSurveyContactDet(mapSurveyContact);
                } catch (Exception e) {
                    logger.error("Error in ::insertSurveyContactDet DAO Invoked " + e);
                }
                logger.debug("Insertion Status for the phone number :" + mapSurveyContact.get("phone") + " :: " + insertionStatus);
            }
        } catch (Exception e) {
            logger.error("Error in ::insertSurveyContactDet " + e);
        }
        return insertionStatus;
    }


	/*	@Override
	public boolean insertSurveyContactDet(List<Map<String,Object>> listSurveyContact) {
	    boolean overallInsertionStatus = true; // Initialize overallInsertionStatus to true
	    try {
	        for(Map<String,Object> mapSurveyContact : listSurveyContact) {
	            boolean insertionStatus = campaignDao.insertSurveyContactDet(mapSurveyContact);
	            // If any insertion fails, set overallInsertionStatus to false
	            if (!insertionStatus) {
	                overallInsertionStatus = false;
	            }
	        }
	    } catch (Exception e) {
	        logger.error("Error in ::insertSurveyContactDet " + e);
	        overallInsertionStatus = false; // Set overallInsertionStatus to false in case of exception
	    }
	    return overallInsertionStatus; // Return the overall insertion status
	}*/


    @Override
    public String getDummySurveyResponse() {
        String response = null;
        try {
            response = "{\"phone\":\"9876098987\",\"actionId\":\"123456789\",\"Survey_Lang\":\"EN\",\"MainSkillset\":\"NAS\",\"subSkillset\":\"NasMember\"}";

        } catch (Exception e) {
            logger.error("Error in :: Dummy Survey Response " + e);
        }
        return response;
    }

    @Override
    public ResponseEntity<GenericResponse> createDnc(DNCDetRequest DNCDetRequest) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            if (campaignDao.isPresent(DNCDetRequest.getDncName(), "dncdet")) {
                genericResponse.setStatus(200);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Dnc Name is already present : " + DNCDetRequest.getDncName());
                return new ResponseEntity<>(new GenericResponse(genericResponse), HttpStatus.OK);
            }

            boolean done = campaignDao.createDnc(DNCDetRequest);
            if (done) {
                genericResponse.setStatus(200);
                genericResponse.setValue("Success");
                genericResponse.setMessage("create Dnc successfully");
            } else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Error occured while createDnc details");
            }
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl:: createDnc " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occured createDnc details");
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @Override
    public ResponseEntity<GenericResponse> getDnsDetail() {
        GenericResponse genericResponse = new GenericResponse();
        List<DNCDetRequest> campaignDetList = null;
        try {
            campaignDetList = getDNSDetailList();
            genericResponse.setStatus(200);
            genericResponse.setValue(campaignDetList);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::getDnsDetail " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    public List<DNCDetRequest> getDNSDetailList() {
        List<DNCDetRequest> campaignDetList = new ArrayList<>();
        List<Object[]> campainDetObjList = campaignDao.getdnsDet();

        if (campainDetObjList != null && !campainDetObjList.isEmpty()) {
            for (Object[] obj : campainDetObjList) {
                DNCDetRequest DNCDetRequest = new DNCDetRequest();
                DNCDetRequest.setDNCID(String.valueOf(obj[0]));
                DNCDetRequest.setDncName(String.valueOf(obj[1]));
                DNCDetRequest.setDescription(String.valueOf(obj[2]));

                List<String> contactNumbers = campaignDao.getCampaignBasedDNClist(String.valueOf(obj[0]));
                DNCDetRequest.setContactNumbers(contactNumbers);

                campaignDetList.add(DNCDetRequest);
            }
        }

        return campaignDetList;
    }

    @Override
    public ResponseEntity<GenericResponse> updateDns(DNCDetRequest DNCDetRequest) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            boolean isUpdated = campaignDao.updateDns(DNCDetRequest);
            if (isUpdated) {
                genericResponse.setStatus(200);
                genericResponse.setValue("Success");
                genericResponse.setMessage("DNC details updated successfully");
            } else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Error occured while updating DNC details");
            }
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::updating DNC details " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occured while updating DNC details");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @Override
    public List<String> getDNSDetList(String dncID) {

        List<String> campaignDetList = new ArrayList<>();
        List<String> campainDetObjList = campaignDao.getCampaignBasedDNClist(dncID);
        if (campainDetObjList != null && !campainDetObjList.isEmpty()) {

            if (campainDetObjList.size() > 1) {
                for (String contact : campainDetObjList) {
                    campaignDetList.add(contact);
                    logger.debug("dnsDetails :" + campaignDetList.toString());
                }
            }
        }
        return campaignDetList;
    }


    @Override
    public Map<String, List<SurveyContactDetDto>> getSurveyContDet() {
        return campaignDao.getSurveyContactDet();
    }


    @Override
    public int getCountToCall(String productID) {
        GenericResponse genericResponse = new GenericResponse();
        int count = 0;
        try {
            count = campaignDao.getCountToCall(productID);
            genericResponse.setStatus(200);
            genericResponse.setValue(count);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::getCountToCall " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }

        return count;
    }

    @Override
    public ResponseEntity<GenericResponse> updateContact(DncContactDto contactDetDto) {
        GenericResponse genericResponse = new GenericResponse();
        try {

            boolean already = campaignDao.isContactthere(contactDetDto);
            logger.info("Already is there or not : " + already);
            if (already) {
                logger.debug("This number " + contactDetDto.getContactNumber() + " is already in the DNC list.");
                genericResponse.setStatus(200);
                genericResponse.setValue("Success");
                genericResponse.setMessage("This Number " + contactDetDto.getContactNumber() + " is already in the DNC list.");
                return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
            } else {
                boolean isUpdated = campaignDao.createContactone(contactDetDto);
                if (isUpdated) {
                    genericResponse.setStatus(200);
                    genericResponse.setValue("Success");
                    genericResponse.setMessage("Number updated successfully");
                } else {
                    genericResponse.setStatus(400);
                    genericResponse.setValue("Failure");
                    genericResponse.setMessage("Error occured while Inserting the number");
                }
            }
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::updateContact " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occured while updateContact");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @Override
    public boolean createContactone(DncContactDto contactDetDto) {
        boolean isCreated;
        try {
            isCreated = campaignDao.createContactone(contactDetDto);
        } catch (Exception e) {
            return false;
        }
        return isCreated;
    }

    public ResponseEntity<GenericResponse> DeleteContact(DncContactDto contactDetDto) {
        GenericResponse genericResponse = new GenericResponse();
        try {

            boolean already = campaignDao.isContactthere(contactDetDto);

            logger.info("Already is there or not : " + already);
            if (already == false) {
                genericResponse.setStatus(200);
                genericResponse.setValue("Success");
                genericResponse.setMessage("This Number " + contactDetDto.getContactNumber() + " is not available in the DNC list.");
                return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
            } else {
                boolean isUpdated = campaignDao.DeleteContact(contactDetDto);
                if (isUpdated) {
                    genericResponse.setStatus(200);
                    genericResponse.setValue("Success");
                    genericResponse.setMessage("Deleted the number successfully");
                } else {
                    genericResponse.setStatus(400);
                    genericResponse.setValue("Failure");
                    genericResponse.setMessage("Error occured while Deleted the number ");
                }
            }
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::DeleteContact " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occured while DeleteContact");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @Override
    public boolean updateCampaignStatusUploadContact(String campaignId) throws Exception {
        boolean isUploaded = false;
        try {
            isUploaded = campaignDao.updateCampaignStatusUploadContact(campaignId);
        } catch (Exception e) {
            logger.error("Error occured while updateCampaignStatusUploadContact");
        }
        return isUploaded;
    }

    @Override
    public String getFrontCampStatus(CampaignStatus campaignStatus) throws Exception {
        return null;
    }

//    @Override
//    public String getFrontCampStatus(CampaignStatus campaignStatus) throws Exception {
//        String frontCampStatus = null;
//        try {
//            frontCampStatus = campaignDao.getFrontCampaignStatus(campaignStatus);
//        } catch (Exception e) {
//            logger.error("Error occured while getFrontCampStatus");
//        }
//        return frontCampStatus;
//    }

    @Override
    public String getFrontCampStatus(String campaignStatus) throws Exception {
        String frontCampStatus = null;
        try {
            frontCampStatus = campaignDao.getFrontCampaignStatus(campaignStatus);
        } catch (Exception e) {
            logger.error("Error occured while getFrontCampStatus");
        }
        return frontCampStatus;
    }
    
    @Override
    public String getFrontCampStatus_T(String campaignStatus,String tenantId) throws Exception {
        String frontCampStatus = null;
        try {
            frontCampStatus = campaignDao.getFrontCampaignStatus_T(campaignStatus,tenantId);
        } catch (Exception e) {
            logger.error("Error occured while getFrontCampStatus");
        }
        return frontCampStatus;
    }

    @Override
    public Map<String, Integer> getETC(String campaignId) throws Exception {
        return null;
    }



    public Map<String, Integer> getETC(String campaignId,String tenantID) throws Exception {
        Map<String, Integer> map = null;
        Map<String, Integer> mapETCDuration = new HashMap<>();
        try {
            map = campaignDao.getETC(campaignId,tenantID);
            Integer busyCount = map.get("busycount");
            Integer answerCount = map.get("answerCount");
            Integer noAnswerCount = map.get("noanswerCount");
            Integer answerduration = map.get("answeredDuration");
            Integer failedCount = map.get("failedCount");
            Integer abandonedCount = map.get("abandonedCount");

            if (answerduration == null) {
                answerduration = 0;
            }
            Integer Totalcount = busyCount + answerCount + noAnswerCount + failedCount + abandonedCount;
            Integer Totalduration = (busyCount * 7) + (noAnswerCount * 15) + answerduration + (failedCount * 10);
            mapETCDuration.put("TotalCount", Totalcount);
            mapETCDuration.put("Totalduration", Totalduration);
        } catch (Exception e) {
            map = null;
            mapETCDuration = null;
            logger.error("Error occured while getETC serviceImpl");
        }
        return mapETCDuration;
    }

    @Override
    public String getDNCIDusingCampaignID(String campaignID) {
        String dncID = null;
        try {
            dncID = campaignDao.getDNCIDusingCampaignID(campaignID);
        } catch (Exception e) {
            logger.error("Error occured while get DNC ID " + e);
        }
        return dncID;
    }

    @Override
    public synchronized boolean updateContactDetail(String campaignId, String phone, String actionId, String inProgress) {
        return campaignDao.updateContactDetail(campaignId, phone, actionId, inProgress);
    }

    @Override
    public synchronized boolean updateDynContactDetail(String campaignId, String phone, String actionId, String inProgress, String uniqueID) {
        return campaignDao.updateDynContactDetail(campaignId, phone, actionId, inProgress, uniqueID);
    }

    @Override
    public synchronized boolean updateDynContactDetail_T(String campaignId,String tenantId, String phone, String actionId, String inProgress, String uniqueID) {
        return campaignDao.updateDynContactDetail_T(campaignId,tenantId, phone, actionId, inProgress, uniqueID);
    }
    
    @Override
    public int getinProgressCallCount(String campaignId) {
        return campaignDao.getinProgressCallCount(campaignId);
    }
    
    @Override
    public int getinProgressCallCount_T(String campaignId,String tenantId) {
        return campaignDao.getinProgressCallCount_T(campaignId,tenantId);
    }

    @Override
    public boolean checkContactIsHangUp(String actionId, String phone) {
        return campaignDao.checkContactIsHangUp(actionId, phone);
    }

    @Override
    public List<SurveyContactDetDto> getContactDetRetry(String campaignName, String retryCount) {
        return campaignDao.getContactDetRetry(campaignName, retryCount);
    }


    @Override
    public List<DynamicContactDetDto> getDynContactDetRetry(String campaignId, String retryCount) {
        Map<String, String> mapDynamicMapField = getContMappDetail(campaignId);
        return campaignDao.getDynContactDetRetry(mapDynamicMapField, campaignId, retryCount);

    }
    
    @Override
    public List<DynamicContactDetDto> getDynContactDetRetry_T(String campaignId,String tenantId, String retryCount) {
        Map<String, String> mapDynamicMapField = getContMappDetail(campaignId,tenantId);
        return campaignDao.getDynContactDetRetry_T(mapDynamicMapField, campaignId,tenantId, retryCount);

    }

    @Override
    public List<DynamicContactDetDto> getDynContactscheduledList(String campaignId, String retryCount) {
        Map<String, String> mapDynamicMapField = getContMappDetail(campaignId);
        return campaignDao.getDynContactscheduledList(mapDynamicMapField, campaignId, retryCount);

    }
    
    @Override
    public List<DynamicContactDetDto> getDynContactscheduledList_T(String campaignId,String tenantId, String retryCount) {
        Map<String, String> mapDynamicMapField = getContMappDetail(campaignId,tenantId);
        return campaignDao.getDynContactscheduledList_T(mapDynamicMapField, campaignId,tenantId, retryCount);

    }

    public boolean updateNTCStatus(String campaignId) {
        boolean callretryUpdate = campaignDao.updateNTCStatusinRetryDet(campaignId);
        if (callretryUpdate) {
            logger.info("✅ NTC Updated Successfully in call retry table");
        } else {
            logger.warn("❌ NTC NOT Updated in call retry table");
        }

        boolean cdrUpdate = campaignDao.updateNTCStatusinCDR(campaignId);
        if (cdrUpdate) {
            logger.info("✅ NTC Updated Successfully in call detail table");
        } else {
            logger.warn("❌ NTC NOT Updated in call detail table");
        }

        boolean contactUpdate = campaignDao.updateNTCStatus(campaignId);
        if (contactUpdate) {
            logger.info("✅ NTC Updated Successfully in the contact table");
        } else {
            logger.warn("❌ NTC NOT Updated in the contact table");
        }

        // Final result: true only if all updates succeeded
        return callretryUpdate && cdrUpdate && contactUpdate;
    }


//    public boolean updateNTCStatus(String campaignId) {
//        if (campaignDao.updateNTCStatusinRetryDet(campaignId)) {
//            logger.info("NTC Updated Successfully in call retry table");
//        } else {
//            logger.info("NTC NOT Updated");
//        }
//        return campaignDao.updateNTCStatus(campaignId);
//    }

    @Override
    public boolean makeInprogressintoNoAnswer(String campaignId) {
        boolean isUpdated = false;
        List<Object[]> updatedRecords = campaignDao.makeInprogressintoNoAnswer(campaignId);
        logger.info("Still InProgress in Contact det : " + updatedRecords.size());
        if (updatedRecords != null && !updatedRecords.isEmpty()) {
            try {
                for (Object[] record : updatedRecords) {
                    RetryDetailsDet retryDetailsDet = new RetryDetailsDet();
                    retryDetailsDet.setContactId(String.valueOf(record[0]));
                    retryDetailsDet.setPhoneno(String.valueOf(record[1]));
                    retryDetailsDet.setRetryCount(String.valueOf(record[2]));
                    retryDetailsDet.setCallDuration("0");

                    String actionID = String.valueOf(record[3]);
                    if (campaignDao.saveRetryDetails(retryDetailsDet, campaignId, actionID)) {
                        logger.info("Updated in Call Retry Detail table and In Contact Det");
                    } else {
                        logger.info("Record Not Updated in Call Retry Detail table and In Contact Det : " + updatedRecords.size());
                    }

                }
                isUpdated = true;
            } catch (Exception e) {
                logger.error("Error processing the updated records", e);
            }
        }
        return isUpdated;
    }
    
    @Override
    public boolean makeInprogressintoNoAnswer_T(String campaignId,String tenantId) {
        boolean isUpdated = false;
        List<Object[]> updatedRecords = campaignDao.makeInprogressintoNoAnswer_T(campaignId,tenantId);
        logger.info("Still InProgress in Contact det : " + updatedRecords.size());
        if (updatedRecords != null && !updatedRecords.isEmpty()) {
            try {
                for (Object[] record : updatedRecords) {
                    RetryDetailsDet retryDetailsDet = new RetryDetailsDet();
                    retryDetailsDet.setContactId(String.valueOf(record[0]));
                    retryDetailsDet.setPhoneno(String.valueOf(record[1]));
                    retryDetailsDet.setRetryCount(String.valueOf(record[2]));
                    retryDetailsDet.setCallDuration("0");
                    retryDetailsDet.setTenantId(tenantId);
                    retryDetailsDet.setUniqueId(String.valueOf(record[4]));
                    String actionID = String.valueOf(record[3]);
                    if (campaignDao.saveRetryDetails(retryDetailsDet, campaignId, actionID)) {
                        logger.info("Updated in Call Retry Detail table and In Contact Det");
                    } else {
                        logger.info("Record Not Updated in Call Retry Detail table and In Contact Det : " + updatedRecords.size());
                    }

                }
                isUpdated = true;
            } catch (Exception e) {
                logger.error("Error processing the updated records", e);
            }
        }
        return isUpdated;
    }


    @Override
    public ResponseEntity<GenericResponse> stopCampaignStatus(String campaginId, String frontStatus) {
        GenericResponse genericResponse = new GenericResponse();
        try {
//            if (getCampaignisPreview(campaginId)) {
//                CampaignStatus status = new CampaignStatus();
//                status.setCampaignStatus(frontStatus);
//                status.setCampaignId(campaginId);
//                myEventListener.sendCampaignFrontStatus(status);
//                logger.info("Sending the campaign status as " + frontStatus + ", Id : " + campaginId);
//            } else {
//                logger.info("Not a Preview, Sending the campaign status as " + frontStatus + ", Id : " + campaginId);
//            }
            boolean isTrue = getCampaignisPreview(campaginId);
            boolean isUpdated = campaignDao.stopPauseCampaignStatus(campaginId, frontStatus);
            if (isTrue) {
                List<CampaignLiveStatus> previewList = campaignDao.getCampaignisPreviewList();
                myEventListener.sendRunningcampaignList(previewList);
                logger.info("sending the campaign live status in webrtc ....for tenantId : ",TenantContext.getTenantId());
            } else {
                logger.info("Not a Preview Campaign Id");
            }
            if (isUpdated) {
                campaignDao.updateNTCStatus(campaginId);
                genericResponse.setStatus(200);
                genericResponse.setValue("Success");
                genericResponse.setMessage("Campaign updated successfully");
            } else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Error occured while updating Campaign");
            }
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::updateCampaign " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occured while updating Campaign");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    public ResponseEntity<GenericResponseReport> smsReport(ReportRequest reportRequest) {
        GenericResponseReport genericResponse = new GenericResponseReport();
        List<GenericHeaderResponse> headerlist = null;
        List<GenericHeaderResponse> subHeaderlist = null;
        List<Map<Object, Object>> valueList = null;

        try {
            List<Object[]> resultList = campaignDao.getSmsReportDet(reportRequest);

            if (resultList != null && !resultList.isEmpty()) {
                headerlist = new ArrayList<GenericHeaderResponse>();
                subHeaderlist = new ArrayList<GenericHeaderResponse>();
                valueList = new ArrayList<Map<Object, Object>>();
                subHeaderlist.add(new GenericHeaderResponse("Campaign ID", "campaignID"));
                subHeaderlist.add(new GenericHeaderResponse("Agent ID", "agentID"));
                subHeaderlist.add(new GenericHeaderResponse("Customer No", "customerNum"));
                // subHeaderlist.add(new GenericHeaderResponse("Contacts Called",
                // "contactCalled"));
                subHeaderlist.add(new GenericHeaderResponse("Contacted", "contactConnected"));
                subHeaderlist.add(new GenericHeaderResponse("Survey", "survey"));
                subHeaderlist.add(new GenericHeaderResponse("Channel", "channel"));
                subHeaderlist.add(new GenericHeaderResponse("Q1 Response", "surveyResponse"));
                subHeaderlist.add(new GenericHeaderResponse("Start Time", "startTime"));
                subHeaderlist.add(new GenericHeaderResponse("End Time", "endTime"));
                subHeaderlist.add(new GenericHeaderResponse("Retries Count", "retriesCount"));
                subHeaderlist.add(new GenericHeaderResponse("SMS Triggered", "smstriggered"));
                subHeaderlist.add(new GenericHeaderResponse("SMS Triggered Date Time", "smstriggeredDate"));
                subHeaderlist.add(new GenericHeaderResponse("Web Q Response 1", "QResponse3"));
                subHeaderlist.add(new GenericHeaderResponse("Web Q Response 2", "QResponse4"));
                /*
                 * subHeaderlist.add(new GenericHeaderResponse("Confirmed", "confirmed"));
                 * subHeaderlist.add(new GenericHeaderResponse("Cancelled", "canceleld"));
                 * subHeaderlist.add(new GenericHeaderResponse("Rescheduled", "rescheduled"));
                 * subHeaderlist.add(new GenericHeaderResponse("No Response", "noResponse"));
                 */

                headerlist.add(new GenericHeaderResponse("Campaign sms Report", "", subHeaderlist));
                for (Object[] obj : resultList) {
                    logger.info("sms report obj length :" + obj.length);

                    Map<Object, Object> valueMap = new LinkedHashMap<>();
                    valueMap.put("campaignID", obj[0]);
                    valueMap.put("agentID", obj[1]);
                    valueMap.put("customerNum", obj[2]);

                    String callStatus = (String) obj[3];
                    if (callStatus != null && !callStatus.equalsIgnoreCase("NEW")) {
                        callStatus = "YES";
                        obj[3] = callStatus;
                        valueMap.put("contactConnected", obj[3]);
                    } else {
                        callStatus = "NO";
                        obj[3] = callStatus;
                        valueMap.put("contactConnected", obj[3]);
                    }
                    String surveyRating = (String) obj[4];
                    if (surveyRating != null && !surveyRating.isEmpty()) {
                        obj[4] = surveyRating;
                        valueMap.put("surveyResponse", obj[4]);
                        String repondedStatus = "RESPONDED";
                        // obj[5]=repondedStatus;
                        String strchannel = "IVR";
                        valueMap.put("survey", repondedStatus);
                        valueMap.put("channel", strchannel);
                        if (repondedStatus != null && repondedStatus.equalsIgnoreCase("RESPONDED")) {
                            if (obj[5] == null) {
                                logger.info("Start Time is NULL, Hence setting empty");
                                valueMap.put("startTime", "");
                            } else {
                                Timestamp startTimeStamp = (Timestamp) obj[5];
                                SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
                                String formattedStartTime = (startTimeStamp != null) ? sdf.format(startTimeStamp) : "";
                                valueMap.put("startTime", formattedStartTime);
                            }

                            if (obj[6] == null) {
                                logger.info("End Time is NULL, Hence setting empty");
                                valueMap.put("endTime", "");
                            } else {
                                Timestamp endTimeStamp = (Timestamp) obj[6];
                                SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
                                String formattedEndTime = (endTimeStamp != null) ? sdf.format(endTimeStamp) : "";
                                valueMap.put("endTime", formattedEndTime);
                            }
                            /*
                             *
                             * Timestamp startTimeStamp = (Timestamp) obj[5]; Timestamp endTimeStamp =
                             * (Timestamp) obj[6]; SimpleDateFormat sdf = new
                             * SimpleDateFormat("yyyy-MM-dd HH:mm:ss"); String formattedStartTime =
                             * (startTimeStamp != null) ? sdf.format(startTimeStamp) : ""; String
                             * formattedEndTime = (endTimeStamp != null) ? sdf.format(endTimeStamp) : "";
                             * valueMap.put("startTime", formattedStartTime); valueMap.put("endTime",
                             * formattedEndTime);
                             */
                        } else {
                            valueMap.put("startTime", "");
                            valueMap.put("endTime", "");
                        }
                    } else {
                        obj[4] = surveyRating;
                        valueMap.put("surveyResponse", obj[4]);
                        String repondedStatus = "NOT RESPONDED";
                        valueMap.put("survey", repondedStatus);
                        valueMap.put("startTime", "");
                        valueMap.put("endTime", "");

                    }
                    /*
                     * if (callStatus == null || callStatus.equalsIgnoreCase("null") ||
                     * callStatus.equalsIgnoreCase("NEW")) { valueMap.put("startTime", "");
                     * valueMap.put("endTime", ""); }else { //String startTime= (String)obj[5];
                     * if(callStatus.equalsIgnoreCase("ANSWERED")) { Timestamp startTimeStamp =
                     * (Timestamp) obj[5]; SimpleDateFormat sdf = new
                     * SimpleDateFormat("yyyy-MM-dd HH:mm:ss"); String formattedStartTime =
                     * sdf.format(startTimeStamp); valueMap.put("startTime", formattedStartTime);
                     * Timestamp endTimeStamp = (Timestamp) obj[6]; SimpleDateFormat sdfe = new
                     * SimpleDateFormat("yyyy-MM-dd HH:mm:ss"); String formattedEndTime =
                     * sdfe.format(endTimeStamp); valueMap.put("endTime", formattedEndTime); } else
                     * { valueMap.put("startTime", ""); valueMap.put("endTime", "");
                     *
                     * } if(obj[5]==null) { logger.info("Start Time is NULL, Hence setting empty");
                     * valueMap.put("startTime", ""); }else {
                     *
                     * Timestamp startTimeStamp = (Timestamp) obj[5]; SimpleDateFormat sdf = new
                     * SimpleDateFormat("yyyy-MM-dd HH:mm:ss"); String formattedStartTime =
                     * sdf.format(startTimeStamp); valueMap.put("startTime", formattedStartTime);
                     *
                     * valueMap.put("startTime", ""); }
                     *
                     * if(obj[6]==null) { logger.info("End Time is NULL, Hence setting empty");
                     * valueMap.put("endTime", ""); }else {
                     *
                     * Timestamp endTimeStamp = (Timestamp) obj[6]; SimpleDateFormat sdf = new
                     * SimpleDateFormat("yyyy-MM-dd HH:mm:ss"); String formattedEndTime =
                     * sdf.format(endTimeStamp); valueMap.put("endTime", formattedEndTime);
                     *
                     * valueMap.put("endTime", ""); } }
                     */
                    /*
                     * if ("ANSWERED".equalsIgnoreCase(callStatus)) { Timestamp startTimeStamp =
                     * (Timestamp) obj[5]; Timestamp endTimeStamp = (Timestamp) obj[6];
                     * SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss"); String
                     * formattedStartTime = (startTimeStamp != null) ? sdf.format(startTimeStamp) :
                     * ""; String formattedEndTime = (endTimeStamp != null) ?
                     * sdf.format(endTimeStamp) : ""; valueMap.put("startTime", formattedStartTime);
                     * valueMap.put("endTime", formattedEndTime); } else { valueMap.put("startTime",
                     * ""); valueMap.put("endTime", ""); }
                     */

                    // Set empty string if startTime or endTime is null
                    /*
                     * if (obj[5] == null) { logger.info("Start Time is NULL, Hence setting empty");
                     * valueMap.put("startTime", ""); }
                     *
                     * if (obj[6] == null) { logger.info("End Time is NULL, Hence setting empty");
                     * valueMap.put("endTime", ""); }
                     */


                    valueMap.put("retriesCount", obj[7]);
                    valueMap.put("smstriggered", obj[8]);
                    // Timestamp SMSstartTimeStamp = (Timestamp) obj[9];
                    // SimpleDateFormat ssdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
                    // String formattedsmssentime = sdf.format(SMSstartTimeStamp);
                    // Timestamp SMSstartTimeStamp = (Timestamp) obj[9];
                    if (obj[9] != null) {
                        Timestamp smsTriggeredTimestamp = (Timestamp) obj[9];
                        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
                        String formattedSmsTriggeredDate = sdf.format(smsTriggeredTimestamp);
                        valueMap.put("smstriggeredDate", formattedSmsTriggeredDate);
                        // valueMap.put("smstriggeredDate", obj[9]);
                    } else {
                        valueMap.put("smstriggeredDate", "");
                    }

                    String smsTriggered = (String) obj[8];
                    if (smsTriggered != null && smsTriggered.equalsIgnoreCase("YES")) {
                        logger.info("SMS Triggered is coming as YES");
                        List<Object> listWebResponse = getWebResponse((String) obj[10]);
                        if (listWebResponse != null && !listWebResponse.isEmpty()) {
                            logger.info("List Web Response Size :" + listWebResponse.size());
                            String smsTriggeredTime = (String) listWebResponse.get(0);
                            String smsresponeTime = (String) listWebResponse.get(1);
                            valueMap.put("startTime", smsTriggeredTime);
                            valueMap.put("endTime", smsresponeTime);
                            String strchannel = "Web";
                            valueMap.put("channel", strchannel);
                            String repondedStatus = "RESPONDED";
                            valueMap.put("survey", repondedStatus);
                            for (int i = 2; i < listWebResponse.size(); i++) {
                                valueMap.put("QResponse" + (i + 1), listWebResponse.get(i));

                            }
                        } else {
                            logger.info("List Response NULL");
                        }
                    }

                    // valueMap.put("q1reponse", obj[9]);
                    // valueMap.put("q2reponse", obj[10]);
                    /*
                     * valueMap.put("confirmed", obj[7]); valueMap.put("canceleld", obj[8]);
                     * valueMap.put("rescheduled", obj[9]); valueMap.put("noResponse", obj[10]);
                     */

                    logger.info("Value Map :" + valueMap);
                    valueList.add(valueMap);
                }
                genericResponse.setStatus(200);
                genericResponse.setHeader(headerlist);
                genericResponse.setValue(valueList);
                genericResponse.setMessage("Data fetched sucessfully");
            } else {
                genericResponse.setStatus(200);
                genericResponse.setValue(null);
                genericResponse.setMessage("No data found");
            }
        } catch (Exception e) {

            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception :" + str.toString());
            logger.error("Error in CampaignServiceImpl::smsReport " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue(null);
            genericResponse.setMessage("Error occured generating sms report");
        }
        return new ResponseEntity<GenericResponseReport>(new GenericResponseReport(genericResponse), HttpStatus.OK);
    }

    private List<Object> getWebResponse(String actionID) {
        List<Object> listResponse = new ArrayList<>();
        try {
            logger.info("invoking  action ID  " + actionID);
            List<Object[]> responselist = campaignDao.getSmswebReportDet(actionID);
            String smsresponseTime = null;
            String smsresponseEndTime = null;
            String response = null;

            if (responselist == null || responselist.isEmpty()) {
                logger.error("Web Response is null.");
                return listResponse; // Return empty list
            }

            for (Object[] obj : responselist) {
                smsresponseTime = (String) obj[0];
                smsresponseEndTime = (String) obj[1];
                response = (String) obj[2];
            }

            listResponse.add(smsresponseTime);
            listResponse.add(smsresponseEndTime);

            JSONParser parser = new JSONParser();
            JSONArray jsonArray = null;
            if (response != null) {
                jsonArray = (JSONArray) parser.parse(response);
            } else {
                logger.error("Web Response is null.");
                // You might want to return an empty list or handle it differently based on your requirements
            }
            //JSONArray jsonArray = (JSONArray) parser.parse(response);

            for (Object dbResponse : jsonArray) {
                JSONObject jsonResponse = (JSONObject) dbResponse;
                Long questionID = null;
                String rating = null;
                if (jsonResponse.containsKey("question_id")) {
                    logger.info("Question ID Available");
                    questionID = (Long) jsonResponse.get("question_id");
                }
                if (jsonResponse.containsKey("answers")) {
                    JSONArray arrAnswer = (JSONArray) jsonResponse.get("answers");
                    for (Object obj2 : arrAnswer) {
                        JSONObject jsonarrObj = (JSONObject) obj2;
                        if (jsonarrObj.containsKey("chosen_rating")) {
                            logger.info("Choosen Rating Available");
                            rating = (String) jsonarrObj.get("chosen_rating");
                            listResponse.add(rating);
                        }
                    }
                }
            }
            logger.info("List Response Size :" + listResponse.size());

        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception :" + str.toString());
        }
        return listResponse;
    }

    @Override
    public ResponseEntity<InputStreamResource> downloadsmsReport(ReportRequest reportRequest) {
        // String previousVal = null;
        Workbook workbook = new XSSFWorkbook();
        try {
            String currentDirectory = System.getProperty("user.dir");
            Sheet sheet1 = null;
            final String fileName = currentDirectory + "\\SMS_Report.xlsx";
            sheet1 = workbook.createSheet("SMS Report");
            sheet1.setDefaultColumnWidth(12);
            CellStyle style = ExcelUtil.getCellStyleForHeader(workbook);
            CellStyle styleContent = ExcelUtil.getCellStyleForContent(workbook);
            List<Object[]> contactSummaryList = campaignDao.getSmsReportDet(reportRequest);

            int row = 0;
            // Summary View Sheet
            row++;
            Row searchHeaderRow = sheet1.createRow(row);
            ExcelUtil.setCellValue(style, searchHeaderRow, 2, "Report Input Criteria");
            ExcelUtil.frameMerged(new CellRangeAddress(row, row, 2, 3), sheet1, workbook);

            row++;
            searchHeaderRow = sheet1.createRow(row);
            ExcelUtil.setCellValue(style, searchHeaderRow, 2, "Campaign Name");
            ExcelUtil.setCellValue(styleContent, searchHeaderRow, 3, reportRequest.getCampaignName());

            row++;
            searchHeaderRow = sheet1.createRow(row);
            ExcelUtil.setCellValue(style, searchHeaderRow, 2, "Start Date");
            ExcelUtil.setCellValue(styleContent, searchHeaderRow, 3, reportRequest.getStartDate());

            row++;
            searchHeaderRow = sheet1.createRow(row);
            ExcelUtil.setCellValue(style, searchHeaderRow, 2, "End Date");
            ExcelUtil.setCellValue(styleContent, searchHeaderRow, 3, reportRequest.getEndDate());
            ExcelUtil.setRegionBorderWithMedium(new CellRangeAddress(2, row, 2, 3), sheet1, workbook);

            sheet1.autoSizeColumn(2, true);
            sheet1.autoSizeColumn(3, true);

            row++;
            row++;
            row++;
            Row headerRow = sheet1.createRow(row);
            int firstRow = row;
            ExcelUtil.setCellValue(style, headerRow, 0, "SMS Summary Report");
            ExcelUtil.frameMerged(new CellRangeAddress(row, row, 0, 13), sheet1, workbook);
            row++;

            Row subHeaderRow = sheet1.createRow(row);
            ExcelUtil.setCellValue(style, subHeaderRow, 0, "Campaign Name");
            ExcelUtil.setCellValue(style, subHeaderRow, 1, "Agent ID");
            ExcelUtil.setCellValue(style, subHeaderRow, 2, "Customer No");
            ExcelUtil.setCellValue(style, subHeaderRow, 3, "Contacts Called");
            ExcelUtil.setCellValue(style, subHeaderRow, 4, "Survey");
            ExcelUtil.setCellValue(style, subHeaderRow, 5, "Channel");
            ExcelUtil.setCellValue(style, subHeaderRow, 6, "Q1 Response");
            ExcelUtil.setCellValue(style, subHeaderRow, 7, "Start Time");
            ExcelUtil.setCellValue(style, subHeaderRow, 8, "End Time");
            ExcelUtil.setCellValue(style, subHeaderRow, 9, "Retries Count");
            ExcelUtil.setCellValue(style, subHeaderRow, 10, "SMS Triggered");
            ExcelUtil.setCellValue(style, subHeaderRow, 11, "SMS Triggered DateTime");
            ExcelUtil.setCellValue(style, subHeaderRow, 12, "Web Q Response 1");
            ExcelUtil.setCellValue(style, subHeaderRow, 13, "Web Q Response 2");

            // ExcelUtil.setCellValue(style, subHeaderRow, 11, "No Response");

            try {
                row++;
                if (contactSummaryList != null && !contactSummaryList.isEmpty()) {
                    for (Object[] obj : contactSummaryList) {

                        //
                        Row subHeaderValue = sheet1.createRow(row);
                        ExcelUtil.setCellValue(styleContent, subHeaderValue, 0,
                                returnEmptyForNULL(String.valueOf(obj[0])));
                        ExcelUtil.setCellValue(styleContent, subHeaderValue, 1,
                                returnEmptyForNULL(String.valueOf(obj[1])));
                        ExcelUtil.setCellValue(styleContent, subHeaderValue, 2,
                                returnEmptyForNULL(String.valueOf(obj[2])));

                        String callStatus = (String) obj[3];
                        if (callStatus != null && !callStatus.equalsIgnoreCase("NEW")) {
                            callStatus = "YES";
                        } else {
                            callStatus = "NO";
                        }
                        String surveyRating = (String) obj[4];
                        String repondedStatus = null;
                        String channel = null;
                        if (surveyRating != null && !surveyRating.isEmpty()) {
                            repondedStatus = "RESPONDED";
                            channel = "IVR";
                            ExcelUtil.setCellValue(styleContent, subHeaderValue, 5, channel);
                            String startTime = returnEmptyForNULL(String.valueOf(obj[5]));
                            String endTime = returnEmptyForNULL(String.valueOf(obj[6]));
                            ExcelUtil.setCellValue(styleContent, subHeaderValue, 7, startTime);
                            ExcelUtil.setCellValue(styleContent, subHeaderValue, 8, endTime);

                        } else {
                            repondedStatus = "NOT RESPONDED";

                        }
                        ExcelUtil.setCellValue(styleContent, subHeaderValue, 3, callStatus);
                        ExcelUtil.setCellValue(styleContent, subHeaderValue, 4, repondedStatus);
                        ExcelUtil.setCellValue(styleContent, subHeaderValue, 5, channel);
                        ExcelUtil.setCellValue(styleContent, subHeaderValue, 6,
                                returnEmptyForNULL(String.valueOf(obj[4])));
                        ExcelUtil.setCellValue(styleContent, subHeaderValue, 7,
                                returnEmptyForNULL(String.valueOf(obj[5])));
                        ExcelUtil.setCellValue(styleContent, subHeaderValue, 8,
                                returnEmptyForNULL(String.valueOf(obj[6])));
                        ExcelUtil.setCellValue(styleContent, subHeaderValue, 9,
                                returnEmptyForNULL(String.valueOf(obj[7])));
                        ExcelUtil.setCellValue(styleContent, subHeaderValue, 10,
                                returnEmptyForNULL(String.valueOf(obj[8])));

                        String smsTriggered = String.valueOf(obj[8]);
                        if (smsTriggered != null && smsTriggered.equalsIgnoreCase("YES")) {
                            //channel = "WEB";
                            ExcelUtil.setCellValue(styleContent, subHeaderValue, 11, String.valueOf(obj[9]));
                            int j = 12;

                            List<Object> listWebResponse = getWebResponse((String) obj[10]);

                            if (listWebResponse != null && !listWebResponse.isEmpty()) {
                                logger.debug("download sms report :: " + listWebResponse.toString());
                                String smsTriggeredTime = (String) listWebResponse.get(0);
                                String smsresponeTime = (String) listWebResponse.get(1);
                                String webResponse1 = returnEmptyForNULL((String) listWebResponse.get(2));
                                String webResponse2 = returnEmptyForNULL((String) listWebResponse.get(3));
                                channel = "WEB";
                                repondedStatus = "RESPONDED";
                                ExcelUtil.setCellValue(styleContent, subHeaderValue, 7, smsTriggeredTime);
                                ExcelUtil.setCellValue(styleContent, subHeaderValue, 8, smsresponeTime);
                                ExcelUtil.setCellValue(styleContent, subHeaderValue, 12, webResponse1);
                                ExcelUtil.setCellValue(styleContent, subHeaderValue, 13, webResponse2);
                            } else {
                                logger.info("List Response NULL");
                                ExcelUtil.setCellValue(styleContent, subHeaderValue, 7,
                                        returnEmptyForNULL(String.valueOf(obj[5])));
                                ExcelUtil.setCellValue(styleContent, subHeaderValue, 8,
                                        returnEmptyForNULL(String.valueOf(obj[6])));
                                ExcelUtil.setCellValue(styleContent, subHeaderValue, 12, "");
                                ExcelUtil.setCellValue(styleContent, subHeaderValue, 13, "");
                            }

                            /*
                             * for (int i = 0; i < listWebResponse.size(); i++) {
                             *
                             * // if (listWebResponse.get(i) instanceof Timestamp) { // Timestamp
                             * startTimeStamp = (Timestamp) obj[5]; // SimpleDateFormat sdf = new
                             * SimpleDateFormat("yyyy-MM-dd HH:mm:ss"); // String formattedStartTime =
                             * sdf.format(startTimeStamp); // ExcelUtil.setCellValue(styleContent,
                             * subHeaderValue, j, formattedStartTime); // } else {
                             * ExcelUtil.setCellValue(styleContent, subHeaderValue, j, (String)
                             * listWebResponse.get(i)); // } j++; }
                             */


                            ExcelUtil.setCellValue(styleContent, subHeaderValue, 5, channel);
                            ExcelUtil.setCellValue(styleContent, subHeaderValue, 4, repondedStatus);
                        } else {
                            logger.info("List Response NULL");
                        }

                        // ExcelUtil.setCellValue(styleContent, subHeaderValue, 10,
                        // String.valueOf(obj[10]));
                        // ExcelUtil.setCellValue(styleContent, subHeaderValue, 11,
                        // String.valueOf(obj[10]));
                        row++;
                    }
                }
                ExcelUtil.setRegionBorderWithMedium(new CellRangeAddress(firstRow, row - 1, 0, 13), sheet1, workbook);
                sheet1.autoSizeColumn(10, true);
                sheet1.autoSizeColumn(11, true);
                sheet1.autoSizeColumn(12, true);
                sheet1.autoSizeColumn(6, true);
                sheet1.autoSizeColumn(7, true);
                sheet1.autoSizeColumn(8, true);
                sheet1.autoSizeColumn(9, true);
                sheet1.autoSizeColumn(6, false);
            } catch (Exception e) {
                e.printStackTrace();
            }

            try {
                FileOutputStream outputStream = new FileOutputStream(fileName);
                workbook.write(outputStream);
                workbook.close();
            } catch (FileNotFoundException e) {
                e.printStackTrace();
            } catch (IOException e) {
                e.printStackTrace();
            }
            File file = new File(fileName);
            InputStreamResource resource1 = null;
            try {
                resource1 = new InputStreamResource(new FileInputStream(file));
            } catch (FileNotFoundException e) {
                e.printStackTrace();
            }
            return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "attachment;filename=" + file.getName())
                    .contentType(MediaType.parseMediaType("application/octet-stream")).contentLength(file.length())
                    .body(resource1);

        } catch (Exception e) {
        }
        return null;
    }

    public String returnEmptyForNULL(String data) {
        return data != null && !data.equalsIgnoreCase("null") ? data : "";
    }


    public Map<String, String> getContMappDetail(String campaignId) {
        Map<String, String> mapDynamicCont = null;
        List<Object[]> resultList = new ArrayList<>();
        try {
            mapDynamicCont = new LinkedHashMap<>();
            if (isIVRCampaign(campaignId).equalsIgnoreCase("IVR based CBM")) {
                resultList = campaignDao.getContMappingDet(IVRaccount);
            } else {
                resultList = campaignDao.getContMappingDet(account);
            }
            if (resultList != null && !resultList.isEmpty()) {
                for (Object[] obj : resultList) {
                    int numberofColumns = Integer.parseInt((String) obj[0]);
                    for (int i = 1; i <= numberofColumns; i++) {
                        String value = String.valueOf(obj[i]);
                        mapDynamicCont.put("reserve_" + i, value);
                    }
                }
            }
            logger.info("Get Contact Mapping Data :" + mapDynamicCont);
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception :" + str.toString());
        }
        return mapDynamicCont;
    }

    public Map<String, String> getContMappDetail(String campaignId,String tenantId) {
        Map<String, String> mapDynamicCont = null;
        List<Object[]> resultList = new ArrayList<>();
        try {
            mapDynamicCont = new LinkedHashMap<>();
            if (isIVRCampaign(campaignId).equalsIgnoreCase("IVR based CBM")) {
                resultList = campaignDao.getContMappingDet(IVRaccount);
            } else {
                resultList = campaignDao.getContMappingDet(account);
            }
            if (resultList != null && !resultList.isEmpty()) {
                for (Object[] obj : resultList) {
                    int numberofColumns = Integer.parseInt((String) obj[0]);
                    for (int i = 1; i <= numberofColumns; i++) {
                        String value = String.valueOf(obj[i]);
                        mapDynamicCont.put("reserve_" + i, value);
                    }
                }
            }
            logger.info("Get Contact Mapping Data :" + mapDynamicCont);
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception :" + str.toString());
        }
        return mapDynamicCont;
    }

    @Override
    public Map<String, String> getContMappDetail() {
        Map<String, String> mapDynamicCont = null;
        try {
            mapDynamicCont = new LinkedHashMap<>();
            List<Object[]> resultList = campaignDao.getContMappingDet(account);
            if (resultList != null && !resultList.isEmpty()) {
                for (Object[] obj : resultList) {
                    int numberofColumns = Integer.parseInt((String) obj[0]);
                    for (int i = 1; i <= numberofColumns; i++) {
                        String value = String.valueOf(obj[i]);
                        mapDynamicCont.put("reserve_" + i, value);
                    }
                }
            }
            logger.info("Get Contact Mapping Data :" + mapDynamicCont);
        } catch (Exception e) {
            mapDynamicCont = null;
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception :" + str.toString());
        }
        return mapDynamicCont;
    }

    @Override
    public boolean createDynamicContact(DynamicContactDetDto dynContactDetDto) {
        boolean isCreated;
        try {
            Map<String, String> mapDynamicMapField = getContMappDetail(dynContactDetDto.getCampaignId());
            isCreated = campaignDao.createDynamicContact(dynContactDetDto, mapDynamicMapField);
            logger.info("Is Created or not : " + isCreated);
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception :" + str.toString());
            return false;
        }
        return isCreated;
    }

    public List<DynamicContactDetDto> getDynamicContactDet(String campaign_id) {
        List<DynamicContactDetDto> dynamicContList = null;
        try {
            Map<String, String> mapDynamicMapField = getContMappDetail(campaign_id);
            dynamicContList = campaignDao.getDynamicContactDet(mapDynamicMapField, campaign_id);
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception :" + str.toString());
        }
        return dynamicContList;
    }
    
    public List<DynamicContactDetDto> getDynamicContactDet_T(String campaign_id,String tenantId) {
        List<DynamicContactDetDto> dynamicContList = null;
        try {
            Map<String, String> mapDynamicMapField = getContMappDetail(campaign_id,tenantId);
            dynamicContList = campaignDao.getDynamicContactDet_T(mapDynamicMapField, campaign_id,tenantId);
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception :" + str.toString());
        }
        return dynamicContList;
    }

    private static final Map<String, Map<String, CampaignCount>> agentCampaignNotificationMap = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, ConcurrentHashMap<String, Integer>> initialContactCountsMap = new ConcurrentHashMap<>();

    @Override
    public ResponseEntity<GenericResponse> updateAgentDynamicContact(List<DynamicContactDetDto> dynamicContactDetList) {
        GenericResponse response = new GenericResponse();
        boolean isUpdated = false;


        try {
            Map<String, AgentCampaignData> agentCampaignDataMap = new HashMap<>();
            Set<String> processedAgents = new HashSet<>();
            Map<String, Map<String, Integer>> initialContactCounts = getInitialContactCounts(dynamicContactDetList);

            for (DynamicContactDetDto contact : dynamicContactDetList) {
                String actionId = contact.getActionId();
                String agentUserId = contact.getAgent_userid();
                String campaignId = contact.getCampaignId();
                String mobileNumber = contact.getCustomerMobileNumber();

                isUpdated |= campaignDao.updateAgentDynamicContact(actionId, agentUserId, campaignId, mobileNumber);
                processedAgents.add(agentUserId + "-" + campaignId);

                agentCampaignDataMap.computeIfAbsent(agentUserId, k -> new AgentCampaignData(agentUserId, new HashMap<>()))
                        .updateCampaignData(campaignId, mobileNumber, isUpdated);
            }

            agentCampaignDataMap.values().forEach(data -> {
                try {
                    data.sendNotifications(agentService, initialContactCounts,TenantContext.getTenantId());
                } catch (Exception e) {
                    logger.error("sendNotifications :  " + e.getMessage());
                }
            });

            handleUnassignAgents(processedAgents, initialContactCounts, getCurrentAgents(dynamicContactDetList),TenantContext.getTenantId());

            response.setStatus(isUpdated ? 200 : 400);
            response.setValue(isUpdated ? "Success" : "Failure");
            response.setMessage(isUpdated ? "Updating Agent - contact details successfully" : "Error occurred while updating Agent - contact details");
        } catch (Exception e) {
            logger.error("Error in updateAgentDynamicContact: " + e.getMessage(), e);
            response.setStatus(400);
            response.setValue("Failure");
            response.setMessage("Exception occurred while updating Agent - contact details");
        }
        return ResponseEntity.ok(response);
    }

    private Map<String, Set<String>> getCurrentAgents(List<DynamicContactDetDto> contactList) {
        return contactList.stream().collect(Collectors.groupingBy(
                DynamicContactDetDto::getCampaignId,
                Collectors.mapping(DynamicContactDetDto::getAgent_userid, Collectors.toSet())
        ));
    }

    private Map<String, Map<String, Integer>> getInitialContactCounts(List<DynamicContactDetDto> contactList) {
        synchronized (initialContactCountsMap) {
            if (initialContactCountsMap.isEmpty()) {
                populateInitialContactCounts(contactList);
            }
        }

        return contactList.stream().collect(Collectors.toMap(
                DynamicContactDetDto::getAgent_userid,
                contact -> {
                    String campaignId = contact.getCampaignId();
                    int count = initialContactCountsMap.getOrDefault(contact.getAgent_userid(), new ConcurrentHashMap<>())
                            .getOrDefault(campaignId, 0);
                    Map<String, Integer> campaignCountMap = new HashMap<>();
                    campaignCountMap.put(campaignId, count);
                    return campaignCountMap;  // Return a new instance instead of modifying the existing one
                },
                (m1, m2) -> {
                    Map<String, Integer> merged = new HashMap<>(m1); // Create a new map
                    merged.putAll(m2);
                    return merged;
                }
        ));
    }


    private void populateInitialContactCounts(List<DynamicContactDetDto> contactList) {
        for (DynamicContactDetDto contact : contactList) {
            initialContactCountsMap.computeIfAbsent(contact.getAgent_userid(), k -> new ConcurrentHashMap<>())
                    .merge(contact.getCampaignId(), 1, Integer::sum);
        }
    }

    private void updateInitialContactCounts(String agentUserId, String campaignId, int newCount) {
        initialContactCountsMap.computeIfAbsent(agentUserId, k -> new ConcurrentHashMap<>()).put(campaignId, newCount);
    }


    private void handleUnassignAgents(Set<String> processedAgents, Map<String, Map<String, Integer>> initialCounts, Map<String, Set<String>> currentAgents,String tenantId) {
        logger.info("Handling Unassigned Agents: " + processedAgents);

        for (Map.Entry<String, Map<String, Integer>> entry : initialCounts.entrySet()) {
            String agentUserId = entry.getKey();
            for (var campaignEntry : entry.getValue().entrySet()) {
                String campaignId = campaignEntry.getKey();
                int initialCount = campaignEntry.getValue();
                String agentCampaignKey = agentUserId + "-" + campaignId;

                if (processedAgents.contains(agentCampaignKey) && (!currentAgents.containsKey(campaignId) || !currentAgents.get(campaignId).contains(agentUserId))) {
                    String message = "Hi there! contacts have been unassigned from the preview campaign. Campaign ID: " + campaignId + ".";
                    agentService.userNotificationListener(agentUserId, message,tenantId);

                    logger.info("Agent {} removed from Campaign {}. Total contacts: {} → 0", agentUserId, campaignId, initialCount);
                    updateInitialContactCounts(agentUserId, campaignId, 0);
                }
            }
        }
    }

//    @Override
//    public ResponseEntity<GenericResponse> updateAgentDynamicContact(List<DynamicContactDetDto> dynamiccontactDetList) {
//        GenericResponse genericResponse = new GenericResponse();
//        Map<String, Map<String, Integer>> agentCampaignAssignmentCount = new HashMap<>();
//        boolean isUpdated = false;
//        try {
//            Map<String, AgentCampaignData> agentCampaignDataMap = new HashMap<>();
//            Set<String> processedAgents = new HashSet<>();
//            Map<String, Map<String, Integer>> initialContactCounts = getInitialContactCounts(dynamiccontactDetList);
//
//            for (DynamicContactDetDto dynamicContact : dynamiccontactDetList) {
//                String actionId = dynamicContact.getActionId();
//                String agentUserId = dynamicContact.getAgent_userid();
//                String campaignId = dynamicContact.getCampaignId();
//                String mobileNumber = dynamicContact.getCustomerMobileNumber();
//
//                isUpdated = campaignDao.updateAgentDynamicContact(actionId, agentUserId, campaignId, mobileNumber);
//                processedAgents.add(agentUserId + "-" + campaignId);
//
//                AgentCampaignData agentCampaignData = agentCampaignDataMap.get(agentUserId);
//                if (agentCampaignData != null) {
//                    agentCampaignData.updateCampaignData(campaignId, mobileNumber, isUpdated);
//                } else {
//                    agentCampaignData = new AgentCampaignData(agentUserId, new HashMap<>());
//                    agentCampaignData.updateCampaignData(campaignId, mobileNumber, isUpdated);
//                    agentCampaignDataMap.put(agentUserId, agentCampaignData);
//                }
//
//            }
//
//            for (AgentCampaignData data : agentCampaignDataMap.values()) {
//                data.sendNotifications(agentService, initialContactCounts);
//            }
//
//
//            Map<String, Set<String>> currentAgents = getCurrentAgents(dynamiccontactDetList);
//            handleUnassignAgents(processedAgents, initialContactCounts, currentAgents);
//
//
//            if (isUpdated) {
//                genericResponse.setStatus(200);
//                genericResponse.setValue("Success");
//                genericResponse.setMessage("Updating Agent - contact details successfully");
//            } else {
//                genericResponse.setStatus(400);
//                genericResponse.setValue("Failure");
//                genericResponse.setMessage("Error occurred while updating Agent- contact details");
//            }
//        } catch (Exception e) {
//            logger.error("Error in CampaignServiceImpl::updating Agent- contact details " + e);
//            genericResponse.setStatus(400);
//            genericResponse.setValue("Failure");
//            genericResponse.setMessage("Error occured while updating Agent- contact details");
//        }
//
//        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
//    }
//
//
//    private Map<String, Set<String>> getCurrentAgents(List<DynamicContactDetDto> dynamicContactDetList) {
//        Map<String, Set<String>> currentAgents = new HashMap<>();
//        for (DynamicContactDetDto dynamicContact : dynamicContactDetList) {
//            String agentUserId = dynamicContact.getAgent_userid();
//            String campaignId = dynamicContact.getCampaignId();
//            currentAgents.computeIfAbsent(campaignId, k -> new HashSet<>()).add(agentUserId);
//        }
//        return currentAgents;
//    }
//
//    private Map<String, Map<String, Integer>> getInitialContactCounts(List<DynamicContactDetDto> dynamiccontactDetList) {
//        if (initialContactCountsMap.isEmpty()) {
//            populateInitialContactCounts(dynamiccontactDetList);
//        }
//
//        Map<String, Map<String, Integer>> initialCounts = new HashMap<>();
//        for (DynamicContactDetDto dynamicContact : dynamiccontactDetList) {
//            String agentUserId = dynamicContact.getAgent_userid();
//            String campaignId = dynamicContact.getCampaignId();
//
//
//            Map<String, Integer> campaignCounts = initialContactCountsMap.get(agentUserId);
//
//
//            Integer contactCount = (campaignCounts != null) ? campaignCounts.getOrDefault(campaignId, 0) : 0;
//
//            if (!initialCounts.containsKey(agentUserId)) {
//                initialCounts.put(agentUserId, new HashMap<>());
//            }
//            initialCounts.get(agentUserId).put(campaignId, contactCount);
//        }
//
//        return initialCounts;
//    }
//
//
////    private void populateInitialContactCounts(List<DynamicContactDetDto> dynamiccontactDetList) {
////        for (DynamicContactDetDto dynamicContact : dynamiccontactDetList) {
////            String agentUserId = dynamicContact.getAgent_userid();
////            String campaignId = dynamicContact.getCampaignId();
////
////            initialContactCountsMap
////                    .computeIfAbsent(agentUserId, k -> new ConcurrentHashMap<>())
////                    .merge(campaignId, 1, Integer::sum);
////        }
////    }
//
//    private void populateInitialContactCounts(List<DynamicContactDetDto> dynamiccontactDetList) {
//        for (DynamicContactDetDto dynamicContact : dynamiccontactDetList) {
//            String agentUserId = dynamicContact.getAgent_userid();
//            String campaignId = dynamicContact.getCampaignId();
//
//            Map<String, Integer> campaignCounts = initialContactCountsMap.get(agentUserId);
//
//            if (campaignCounts != null) {
//                campaignCounts.merge(campaignId, 1, Integer::sum);
//            }
//        }
//    }
//
//    private void updateInitialContactCounts(String agentUserId, String campaignId, int newCount) {
//        Map<String, Integer> campaignCounts = initialContactCountsMap.get(agentUserId);
//
//        // If the map exists, update the campaign count
//        if (campaignCounts != null) {
//            campaignCounts.put(campaignId, newCount);
//        }
////        initialContactCountsMap.computeIfAbsent(agentUserId, k -> new ConcurrentHashMap<>())
////                .put(campaignId, newCount);
//    }
//
//    private void handleUnassignAgents(Set<String> processedAgents, Map<String, Map<String, Integer>> initialContactCounts, Map<String, Set<String>> currentAgents) {
//        logger.info("Handle All UnassignAgents : " + processedAgents.toString());
//        for (Map.Entry<String, Map<String, Integer>> entry : initialContactCounts.entrySet()) {
//            String agentUserId = entry.getKey();
//            Map<String, Integer> campaignCounts = entry.getValue();
//            for (Map.Entry<String, Integer> campaignEntry : campaignCounts.entrySet()) {
//                String campaignId = campaignEntry.getKey();
//                int initialCount = campaignEntry.getValue();
//                String agentCampaignKey = agentUserId + "-" + campaignId;
//
//                if (processedAgents.contains(agentCampaignKey)) {
//                    // Check if the agent is not in the current agents for the campaign
//                    if (!currentAgents.containsKey(campaignId) || !currentAgents.get(campaignId).contains(agentUserId)) {
//                        String unassignMessage = "Hi there! All your contacts have been unassigned from the preview campaign. The campaign ID was " + campaignId + ".";
//                        agentService.userNotificationListener(agentUserId, unassignMessage);
//
//                        logger.info("Agent ID: " + agentUserId + " has been removed from campaign ID: " + campaignId +
//                                ". Total number of contacts was " + initialCount + ". Total contacts: 0");
//
//                        updateInitialContactCounts(agentUserId, campaignId, 0);
//                        processedAgents.add(agentCampaignKey);
//                    }
//                }
//            }
//        }
//    }

    public void clearMap() {
        agentCampaignNotificationMap.clear();
        logger.info("Agent agentCampaignNotificationMap is cleared : " + agentCampaignNotificationMap);
        initialContactCountsMap.clear();
        logger.info("Initial Contact Counts Map is cleared : " + initialContactCountsMap);
    }


    @Override
    public Map<String, String> tablePurge() {
        return campaignDao.tablePurging();
    }

    @Override
    public List<Map<String, Object>> deleteOldRecords() {
        return campaignDao.deleteOldRecords();
    }

    @Override
    public boolean updateLastExecutionTimeInDB(long currentTime) {
        return campaignDao.updateLastExecutionTimeInDB(currentTime);
    }

    @Override
    public long getLastExecutionTimeFromDB() {
        return campaignDao.getLastExecutionTimeFromDB();
    }

    @Override
    public ResponseEntity<GenericResponse> getRealTimeDataCount(String reportRequest) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            String count = campaignDao.getRealTimeDataCount(reportRequest).toString();
            genericResponse.setStatus(200);
            genericResponse.setValue(count);
            genericResponse.setMessage("RealTime Data Count : " + count + " sucessfully");
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::getRealTimeDataCount " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue(null);
            genericResponse.setMessage("Error occured get RealTime Count");
        }
        return new ResponseEntity<>(genericResponse, HttpStatus.OK);
    }

    @Override
    public ResponseEntity<GenericResponse> getRealTimeAllCount() {
        GenericResponse genericResponse = new GenericResponse();
        try {
            String count = campaignDao.getRealTimeDataCountALL().toString();
            genericResponse.setStatus(200);
            genericResponse.setValue(count);
            genericResponse.setMessage("RealTime All Data Count : " + count + " sucessfully");
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::getRealTimeAllCount " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue(null);
            genericResponse.setMessage("Error occured get RealTime All Count");
        }
        return new ResponseEntity<>(genericResponse, HttpStatus.OK);
    }

    @Override
    public ResponseEntity<GenericResponseReport> detailReportCount(ReportRequest userGroup) {
        GenericResponseReport genericResponse = new GenericResponseReport();
        try {
            String count = campaignDao.getContactDetailReportCount(userGroup).toString();
            genericResponse.setStatus(200);
            genericResponse.setHeader("");
            genericResponse.setValue(count);
            genericResponse.setCount(Integer.parseInt(count));
            genericResponse.setMessage("Detail Report Count : " + count + " sucessfully");
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::detailReportCount " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue(null);
            genericResponse.setMessage("Error occured generating report");
        }
        return new ResponseEntity<>(new GenericResponseReport(genericResponse), HttpStatus.OK);
    }

    @Override
    public ResponseEntity<GenericResponseReport> summaryReportCount(ReportRequest userGroup) {
        GenericResponseReport genericResponse = new GenericResponseReport();
        try {
            String count = campaignDao.getSummaryReportDetCount(userGroup).toString();
            genericResponse.setStatus(200);
            genericResponse.setHeader("");
            genericResponse.setValue(count);
            genericResponse.setCount(Integer.parseInt(count));
            genericResponse.setMessage("Summary Report Count : " + count + " sucessfully");
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::summaryReportCount " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue(null);
            genericResponse.setMessage("Error occured generating report");
        }
        return new ResponseEntity<>(new GenericResponseReport(genericResponse), HttpStatus.OK);
    }

    class AgentCampaignData {
        private final String agentUserId;
        private final Map<String, CampaignCount> campaignCountMap;
        private final List<String> notifications = new ArrayList<>();

        public AgentCampaignData(String agentUserId, Map<String, CampaignCount> campaignCountMap) {
            this.agentUserId = agentUserId;
            this.campaignCountMap = campaignCountMap;
        }

        public void updateCampaignData(String campaignId, String mobileNumber, boolean isUpdated) {
            if (isUpdated) {
                CampaignCount campaignCount = campaignCountMap.computeIfAbsent(campaignId, k -> new CampaignCount());
                campaignCount.addContact(mobileNumber);
                campaignCount.setAgentId(agentUserId);
            } else {
                CampaignCount campaignCount = campaignCountMap.get(campaignId);
                if (campaignCount != null) {
                    campaignCount.removeContact(mobileNumber);
                    if (campaignCount.isContactCountZero()) {
                        campaignCountMap.remove(campaignId);
                    }
                }
            }
        }

        public void sendNotifications(AgentService agentService, Map<String, Map<String, Integer>> initialContactCounts,String tenantId) throws Exception {
            String campaignId = null;
            for (Map.Entry<String, CampaignCount> entry : campaignCountMap.entrySet()) {
                campaignId = entry.getKey();
                CampaignCount campaignCount = entry.getValue();

                int initialCount = initialContactCounts.getOrDefault(agentUserId, Collections.emptyMap()).getOrDefault(campaignId, 0);
                int currentCount = campaignCount.getContactCount();
                int totalContacts = getTotalContactCount(agentUserId);
                List<String> applicableCampaigns = getApplicableCampaigns(agentUserId);

                boolean isCreated = true;
                logger.info("Agent : " + agentUserId + ", Current Count : " + currentCount + ", Initial Count : " + initialCount + ", Total : " + totalContacts);

                // If the current count is less than the initial count, notify unassigned contacts

                if (currentCount == initialCount) {
                    String Message = "Hi there! You have been assigned few contacts from the preview campaign. The campaign ID is " + campaignId + ".";
//                    if (agentUserId != null && !agentUserId.equalsIgnoreCase("null")) {
                    agentService.userNotificationListener(agentUserId, Message,tenantId);
                }

                if (currentCount < initialCount) {
                    isCreated = false;
                    int unassignedCount = initialCount - currentCount;
                    String unassignMessage = "Hi there! You have been unassigned " + unassignedCount +
                            " contacts from the preview campaign. The campaign ID is " + campaignId + ".";
//                    if (agentUserId != null && !agentUserId.equalsIgnoreCase("null")) {
                    agentService.userNotificationListener(agentUserId, unassignMessage,tenantId);
//                    }
                    notifications.add("Agent ID: " + agentUserId + " has been unassigned " + unassignedCount +
                            " contacts for campaign ID: " + campaignId + ". Total contacts: " + totalContacts);
                }


                // If the current count is greater than the initial count, notify assigned contacts
                else if (currentCount > initialCount) {
                    isCreated = false;
                    int assignedCount = currentCount - initialCount;
                    String assignMessage = "Hi there! You have been assigned " + assignedCount +
                            " contacts from the preview campaign. The campaign ID is " + campaignId + ".";
//                    if (agentUserId != null && !agentUserId.equalsIgnoreCase("null")) {
                    agentService.userNotificationListener(agentUserId, assignMessage,tenantId);
//                    }
                    notifications.add("Agent ID: " + agentUserId + " has been assigned " + assignedCount +
                            " contacts for campaign ID: " + campaignId + ". Total contacts: " + totalContacts);
                }

                // If counts are equal but no changes have been notified, check applicability and notify
                if (isCreated && currentCount != initialCount) {
//                    CampaignStatus status = new CampaignStatus();
//                    status.setCampaignId(campaignId);
                    String campaignStatus = getFrontCampStatus(campaignId);
                    if (applicableCampaigns.contains(campaignId)) {
                        String message = "Hi there! You have been assigned " + currentCount +
                                " contacts for the preview campaign. The campaign ID is " + campaignId + "and campaign is " + campaignStatus + " now.";
//                        if (agentUserId != null && !agentUserId.equalsIgnoreCase("null")) {
                        agentService.userNotificationListener(agentUserId, message,tenantId);
//                        }
                        notifications.add("Agent ID: " + agentUserId + " has been assigned " + currentCount +
                                " contacts for campaign ID: " + campaignId + ". Total contacts: " + totalContacts);
                    } else {
                        notifications.add("Agent ID: " + agentUserId + " has been assigned " + currentCount +
                                " contacts for campaign ID: " + campaignId + " but the campaign is not applicable currently. Total contacts: " + totalContacts);
                    }
                }

                updateInitialContactCounts(agentUserId, campaignId, currentCount);
            }

            for (String notification : notifications) {
                logger.info(notification);
            }

        }
    }


    private int getTotalContactCount(String agentUserId) {
        return agentCampaignNotificationMap.getOrDefault(agentUserId, Collections.emptyMap())
                .values()
                .stream()
                .mapToInt(CampaignCount::getContactCount)
                .sum();
    }


    public List<String> getApplicableCampaigns(String agent_userid) {
        List<String> listApplicableCamp = new ArrayList<>();
        try {
//            Map<String, String> mapDynamicMapField = getContMappDetail();
            List<Object> listCampaignIDObject = campaignDao.getAgentBasedCampaginIDs(agent_userid);
            SimpleDateFormat sdfDay = new SimpleDateFormat("EEEEE");
            SimpleDateFormat sdfTime = new SimpleDateFormat("HH:mm:ss");
            SimpleDateFormat sdfDateTime = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            Date datestartDateTime = null;
            Date dateEndDateTime = null;
            Date datecurrentDateTime = null;
            String currentDay = sdfDay.format(new Date());
            logger.info("currentDay : " + currentDay);

            if (listCampaignIDObject != null && !listCampaignIDObject.isEmpty()) {
                Map<String, List<CampaignWeekDetRequest>> campWeekDetMap = campaignDao.getCampaignWeekDet();

                for (Object obj : listCampaignIDObject) {
                    String campaignIDs = (String) obj;
                    boolean campaignStatus = campaignDao.getCampaignStatus(campaignIDs);

                    if (campaignStatus) {
                        List<Object[]> listStartEndTime = campaignDao.getCampaignStartEndDate(campaignIDs);

                        if (listStartEndTime != null && !listStartEndTime.isEmpty()) {
                            for (Object[] objTime : listStartEndTime) {
                                java.sql.Date startDate = (java.sql.Date) objTime[0];
                                java.sql.Date endDate = (java.sql.Date) objTime[1];
                                Time startTime = (Time) objTime[2];
                                Time endTime = (Time) objTime[3];

                                Calendar startcalendar = Calendar.getInstance();
                                startcalendar.setTime(new Date(startDate.getTime()));
                                startcalendar.set(Calendar.HOUR_OF_DAY, startTime.toLocalTime().getHour());
                                startcalendar.set(Calendar.MINUTE, startTime.toLocalTime().getMinute());
                                startcalendar.set(Calendar.SECOND, startTime.toLocalTime().getSecond());

                                Calendar endcalendar = Calendar.getInstance();
                                endcalendar.setTime(new Date(endDate.getTime()));
                                endcalendar.set(Calendar.HOUR_OF_DAY, endTime.toLocalTime().getHour());
                                endcalendar.set(Calendar.MINUTE, endTime.toLocalTime().getMinute());
                                endcalendar.set(Calendar.SECOND, endTime.toLocalTime().getSecond());

                                datestartDateTime = startcalendar.getTime();
                                dateEndDateTime = endcalendar.getTime();
                                datecurrentDateTime = new Date();
                            }
                        }

                        logger.info("datestartDateTime: " + datestartDateTime + " dateEndDateTime: " + dateEndDateTime);
                        logger.info("datecurrentDateTime: " + datecurrentDateTime + " for the campaignIDs: " + campaignIDs);

                        if (datestartDateTime != null && dateEndDateTime != null && datecurrentDateTime != null
                                && datestartDateTime.before(datecurrentDateTime) && dateEndDateTime.after(datecurrentDateTime)) {
                            logger.info("falls under date and time condition");

                            if (campWeekDetMap != null && campWeekDetMap.containsKey(campaignIDs)) {
                                logger.info("falls under weekday setting for the campaign id: " + campaignIDs);
                                List<CampaignWeekDetRequest> listCampaignWeek = campWeekDetMap.get(campaignIDs);
                                logger.info("getting campaign weekday list: " + listCampaignWeek);

                                for (CampaignWeekDetRequest campWeekDetReq : listCampaignWeek) {
                                    String req = campWeekDetReq.getDay();
                                    logger.info("Current day: " + req);

                                    if (req != null && req.equalsIgnoreCase(currentDay)) {
                                        String startTime = campWeekDetReq.getStartTime();
                                        String endTime = campWeekDetReq.getEndTime();
                                        String currentTime = sdfTime.format(new Date());

                                        Date datestartTime = sdfTime.parse(startTime);
                                        Date dateEndTime = sdfTime.parse(endTime);
                                        Date datecurrentTime = sdfTime.parse(currentTime);

                                        logger.info("Inside loop for the campaign: " + campaignIDs);
                                        logger.info("datestartDateTime: " + datestartDateTime + " dateEndDateTime: " + dateEndDateTime);
                                        logger.info("datecurrentDateTime: " + datecurrentDateTime);

                                        if ((datecurrentTime.after(datestartTime) || datecurrentTime.equals(datestartTime))
                                                && datecurrentTime.before(dateEndTime)) {
                                            listApplicableCamp.add(campaignIDs);

                                            // Trigger notification

                                        }
                                        break;
                                    }
                                    logger.info("Current day is not matching");
                                }
                            } else {
                                logger.info("Current date Time not falls under Campaign Start And End Date Time for the campaign ID: " + campaignIDs);
                            }
                        }
                    } else {
                        logger.info("Campaign status is not 1 ");
                    }
                }

                if (!listApplicableCamp.isEmpty()) {
                    logger.info("Applicable Campaign IDs for the Agent: " + agent_userid + " :: " + listApplicableCamp);
                } else {
                    logger.info("No Applicable Campaign ID for the Preview list");
                }
            } else {
                logger.info("No Campaign ID available for the agent " + agent_userid);
            }
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception: " + str.toString());
        }
        return listApplicableCamp;
    }


    @Override
    public ResponseEntity<GenericResponse> updateAssignedAgentDynamicContact
            (List<DynamicContactDetDto> dynamiccontactDetList) {
        GenericResponse genericResponse = new GenericResponse();
        boolean isUpdated = false;
        try {
            for (DynamicContactDetDto dynamicContact : dynamiccontactDetList) {

                String ActionId = dynamicContact.getActionId();
                String Agent_userid = dynamicContact.getAgent_userid();
                String campaignId = dynamicContact.getCampaignId();
                String mobileNumber = dynamicContact.getCustomerMobileNumber();
                isUpdated = campaignDao.updateAgentDynamicContact(ActionId, Agent_userid, campaignId, mobileNumber);
                logger.info("Assigned agent and contact : " + isUpdated);
                isUpdated = true;
            }

            if (isUpdated) {
                genericResponse.setStatus(200);
                genericResponse.setValue("Success");
                genericResponse.setMessage("Updating Agent- contact details successfully");
            } else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Error occured while updating Agent- contact details");
            }
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::updating Agent- contact details " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occured while updating Agent- contact details");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    //Map<String,List<DynamicContactDetDto>>
    @Override
    public Map<String, List<DynamicContactDetDto>> getAgentBasedContactDetail(String campaign_id) {
        Map<String, List<DynamicContactDetDto>> dynamicContListMap = null;
        try {
            Map<String, String> mapDynamicMapField = getContMappDetail(campaign_id);
            dynamicContListMap = campaignDao.getcampBasedAssignedContactDetail(mapDynamicMapField, campaign_id);
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception :" + str.toString());
        }
        return dynamicContListMap;
    }


    /*
     * @Override public List<DynamicContactDetDto>
     * getPreviewAgentBasedContactDetail(String agent_userid) {
     * List<DynamicContactDetDto> dynamicContList = null; try { Map<String, String>
     * mapDynamicMapField = getContMappDetail(); dynamicContList =
     * campaignDao.getPreviewAgentBasedContactDetail(mapDynamicMapField,
     * agent_userid); } catch (Exception e) { StringWriter str = new StringWriter();
     * e.printStackTrace(new PrintWriter(str)); logger.error("Exception :" +
     * str.toString()); } return dynamicContList; }
     */

    @Override
    public List<DynamicContactDetDto> getPreviewAgentBasedContactDetail(String agent_userid) {
        List<DynamicContactDetDto> dynamicContList = null;
        try {
            Map<String, String> mapDynamicMapField = getContMappDetail();
            List<Object> listCampaignIDObject = campaignDao.getAgentBasedCampaginIDs(agent_userid);
            List<String> listCampaignIDs = new ArrayList<>();
            List<String> listApplicableCamp = new ArrayList<>();
            SimpleDateFormat sdfDay = new SimpleDateFormat("EEEEE");
            SimpleDateFormat sdfTime = new SimpleDateFormat("HH:mm:ss");
            SimpleDateFormat sdfDateTime = new SimpleDateFormat("yyyy-MM-dd HH:m:ss");
            Date datestartDateTime = null;
            Date dateEndDateTime = null;
            Date datecurrentDateTime = null;
            String currentDay = sdfDay.format(new Date());
            logger.info("currentDay : " + currentDay);
            if (listCampaignIDObject != null && listCampaignIDObject.size() > 0) {
                Map<String, List<CampaignWeekDetRequest>> campWeekDetMap = campaignDao.getCampaignWeekDet();
                for (Object obj : listCampaignIDObject) {
                    String campaignIDs = (String) obj;
                    // Get the Campaign Status based on Campaign ID
                    boolean campaignStatus = campaignDao.getCampaignStatus(campaignIDs);
//                    CampaignStatus status = new CampaignStatus();
//                    status.setCampaignId(campaignIDs);
                    if (campaignStatus && getFrontCampStatus(campaignIDs).equalsIgnoreCase("running")) {
                        listCampaignIDs.add(campaignIDs);
                    } else {
                        logger.info("Campaign status is not 1 or campaign is not running : " + getFrontCampStatus(campaignIDs));
                    }
                    List<Object[]> listStartEndTime = campaignDao.getCampaignStartEndDate(campaignIDs);
                    if (listStartEndTime != null && listStartEndTime.size() > 0) {
                        for (Object[] objTime : listStartEndTime) {
                            java.sql.Date startDate = (java.sql.Date) objTime[0];
                            java.sql.Date endDate = (java.sql.Date) objTime[1];
                            Time startTime = (Time) objTime[2];
                            Time endTime = (Time) objTime[3];
                            Date utilStartDate = new Date(startDate.getTime());
                            Date utilStartTime = new Date(startTime.getTime());
                            Date utilEndDate = new Date(endDate.getTime());
                            Date utilEndTime = new Date(endTime.getTime());
                            Calendar startcalendar = Calendar.getInstance();
                            startcalendar.setTime(utilStartDate); // Set the date part
                            startcalendar.set(Calendar.HOUR_OF_DAY, utilStartTime.getHours()); // Set the hours
                            startcalendar.set(Calendar.MINUTE, utilStartTime.getMinutes());   // Set the minutes
                            startcalendar.set(Calendar.SECOND, utilStartTime.getSeconds());   // Set the seconds
                            startcalendar.set(Calendar.MILLISECOND, utilStartTime.getSeconds()); // Set the milliseconds

                            Calendar endcalendar = Calendar.getInstance();
                            endcalendar.setTime(utilEndDate); // Set the date part
                            endcalendar.set(Calendar.HOUR_OF_DAY, utilEndTime.getHours()); // Set the hours
                            endcalendar.set(Calendar.MINUTE, utilEndTime.getMinutes());   // Set the minutes
                            endcalendar.set(Calendar.SECOND, utilEndTime.getSeconds());   // Set the seconds
                            endcalendar.set(Calendar.MILLISECOND, utilEndTime.getSeconds()); // Set the milliseconds
                            datestartDateTime = startcalendar.getTime();
                            dateEndDateTime = endcalendar.getTime();
                            datecurrentDateTime = sdfDateTime.parse(sdfDateTime.format(new Date()));
                        }
                    }
                    logger.info("datestartDateTime: " + datestartDateTime + " dateEndDateTime : " + dateEndDateTime);
                    logger.info("datecurrentDateTime: " + datecurrentDateTime + " for the campaignIDs : " + campaignIDs);
                    if (datestartDateTime != null && dateEndDateTime != null && datecurrentDateTime != null && datestartDateTime.before(datecurrentDateTime) && dateEndDateTime.after(datecurrentDateTime)) {
                        logger.info("falls under date and time condidtion");
                        if (campWeekDetMap != null && campWeekDetMap.containsKey(campaignIDs)) {
                            logger.info("falls under weekday setting for the campaign id : " + campaignIDs);
                            List<CampaignWeekDetRequest> listCampaignWeek = campWeekDetMap.get(campaignIDs);
                            logger.info("getting campaign weekday list :" + listCampaignWeek);
                            for (CampaignWeekDetRequest campWeekDetReq : listCampaignWeek) {
                                String req = campWeekDetReq.getDay();
                                logger.info("Current day : " + req);
                                if (req != null && req.equalsIgnoreCase(currentDay)) {
                                    String startTime = campWeekDetReq.getStartTime();
                                    String endTime = campWeekDetReq.getEndTime();
                                    String currentTime = sdfTime.format(new Date());
                                    Date datestartTime = sdfTime.parse(startTime);
                                    Date dateEndTime = sdfTime.parse(endTime);
                                    Date datecurrentTime = sdfTime.parse(currentTime);
                                    logger.info("Inside loop for the campaign : " + campaignIDs);
                                    logger.info("datestartDateTime: " + datestartDateTime + " dateEndDateTime : " + dateEndDateTime);
                                    logger.info("datecurrentDateTime: " + datecurrentDateTime);
                                    if ((datecurrentTime.after(datestartTime) || datecurrentTime.equals(datestartTime)) && datecurrentTime.before(dateEndTime)) {
                                        listApplicableCamp.add(campaignIDs);
                                    }
                                    break;
                                }
                                logger.info("Current day is not matching");
                            }
                        } else {
                            logger.info("Current date Time not falls under Campaign Start And End Date Time for the campaign ID:" + campaignIDs);
                        }
                    }
                }

                if (listApplicableCamp != null && listApplicableCamp.size() > 0) {
                    logger.info("Applicable Campaign IDs for the Agent :" + agent_userid + " :: " + listApplicableCamp.toString());
                    dynamicContList = campaignDao.getPreviewAgentBasedContactDetail(mapDynamicMapField, agent_userid, listApplicableCamp);
                    List<CampaignLiveStatus> previewList = campaignDao.getCampaignisPreviewList();
                    myEventListener.sendRunningcampaignList(previewList);
                    logger.info("sending the campaign live status in webrtc ....for tenantId : ",TenantContext.getTenantId());
                } else {
                    logger.info("No Applicable Campaign ID for the Preview list");
                }
            } else {
                logger.info("No Campaign ID available for the agent" + agent_userid);
            }
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception :" + str.toString());
        }
        return dynamicContList;
    }



    /*
     * @Override public List<DynamicContactDetDto>
     * getPreviewAgentBasedContactDetail(String agent_userid) {
     * List<DynamicContactDetDto> dynamicContList = null; try { Map<String, String>
     * mapDynamicMapField = getContMappDetail(); dynamicContList =
     * campaignDao.getPreviewAgentBasedContactDetail(mapDynamicMapField,
     * agent_userid); } catch (Exception e) { StringWriter str = new StringWriter();
     * e.printStackTrace(new PrintWriter(str)); logger.error("Exception :" +
     * str.toString()); } return dynamicContList; }
     */


    //	@Override
    //	public  List<DynamicContactDetDto> getSupervisorAgentContactDet(String Supervisor) {
    //		List<DynamicContactDetDto> dynamicContListMap=null;
    //		try {
    //			Map<String,String> mapDynamicMapField=getContMappDetail();
    //			dynamicContListMap=campaignDao.getSupervisorAgentContactDet(mapDynamicMapField,Supervisor);
    //		}catch(Exception e) {
    //			StringWriter str = new StringWriter();
    //			e.printStackTrace(new PrintWriter(str));
    //			logger.error("Exception :" + str.toString());
    //		}
    //		return dynamicContListMap;
    //	}

    @Override
    public String getExtn() {
        try {
            return campaignDao.getExtn();
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception :" + str.toString());
        }
        return null;
    }

    @Override
    public String getAvailAgentFromQueueProgressive(String Queue) {
        try {
            return campaignDao.getAvailAgentFromQueueProgressive(Queue);
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception :" + str.toString());
        }
        return null;
    }

    @Override
    public String getAvailAgentFromQueueProgressiveScheduled(String Queue) {
        try {
            return campaignDao.getAvailAgentFromQueueProgressiveScheduled(Queue);
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception :" + str.toString());
        }
        return null;
    }

    @Override
    public String getAvailAgentFromQueue(String Queue) {
        try {

            return "4070";
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception :" + str.toString());
        }
        return null;
    }

    public String getQueueName(String channel, String routingType, String queueSubName, String tenantId) {
//        return "TenantId_" + tenantId + "_CBM_" + channel + "_" + routingType + "_" + queueSubName + "_durable";
        if (routingType.equalsIgnoreCase("Inbound")) {
            routingType = "InBound";
        } else if (routingType.equalsIgnoreCase("OutBound")) {
            routingType = "OutBound";
        } else {
            routingType = "Blend";
        }
//        return "CBM_" + channel + "_" + routingType + "_" + queueSubName + "_durable";
        return "TenantId_" + tenantId + "_CBM_" + channel + "_" + routingType + "_" + queueSubName + "_durable";
    }


    @Override
    public Integer getAgentAvailableCount(CampaignDetRequest campaignDetRequest) {
        try {
            logger.info("Campaign Det : " + campaignDetRequest.toString());
            String id = campaignDetRequest.getCampaignId();
            String queueName;
            if (id.charAt(0) == 'C') {
                queueName = getQueueName("Voice_" + id, "Outbound", campaignDetRequest.getSkillName(), campaignDetRequest.getTenantId());
            } else {
                queueName = getQueueName("Voice", "Outbound", campaignDetRequest.getSkillName(), campaignDetRequest.getTenantId());
            }
            logger.info("Queue : " + queueName);
            return redisService.getAgentAvailableCount(queueName);
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception :" + str.toString());
        }
        return null;
    }
    
    @Override
    public Integer getAgentAvailableCount_T(CampaignDetRequest campaignDetRequest) {
        try {
            logger.info("Campaign Det : " + campaignDetRequest.toString());
            String id = campaignDetRequest.getCampaignId();
            String tenantId=campaignDetRequest.getTenantId();

            String queueName;
            if (id.charAt(0) == 'C') {
                queueName = getQueueName("Voice_" + id, "Outbound", campaignDetRequest.getSkillName(), tenantId);
            } else {
                queueName = getQueueName("Voice", "Outbound", campaignDetRequest.getSkillName(), tenantId);
            }
            logger.info("Queue : " + queueName);
            return redisService.getAgentAvailableCount_T(queueName);
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception :" + str.toString());
        }
        return null;
    }

    @Override
    public ResponseEntity<GenericResponse> getCustomerDetail(String customerNumber) {
        GenericResponse genericResponse = new GenericResponse();
        Map<String, String> getCustomerDetail = null;
        try {
            getCustomerDetail = getCustomerDetailbyDynamic(customerNumber);
            if (getCustomerDetail.equals("null") || getCustomerDetail == null) {
                genericResponse.setStatus(200); // Use 404 for Not Found errors
                genericResponse.setValue(getCustomerDetail);
                genericResponse.setMessage("No Customer details found for customer: " + customerNumber);
            } else {
                genericResponse.setStatus(200);
                genericResponse.setValue(getCustomerDetail);
                genericResponse.setMessage("Success");
            }
        } catch (Exception e) { // Catch a more specific exception
            logger.error("Error in Campaign ServiceImpl::getCustomerDetail - Data not found for customerNumber: " + customerNumber, e);
            genericResponse.setStatus(404); // Use 404 for Not Found errors
            genericResponse.setValue(null);
            genericResponse.setMessage("No Customer details found for customer: " + customerNumber);
        }
        return new ResponseEntity<>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @Override
    public ResponseEntity<GenericResponse> getLeadDelinquentDetail(String actionId) {
        GenericResponse genericResponse = new GenericResponse();
        List<LeadResponse> leadDelinquentDetail;
        try {
            leadDelinquentDetail = getDynamicContactDetails(actionId);
            genericResponse.setStatus(200);
            genericResponse.setValue(leadDelinquentDetail);
            genericResponse.setMessage("Success");
        } catch (Exception e) { // Catch a more specific exception
            logger.error("Error in AgentServiceImpl::getLeadDelinquentDetail - Data not found for actionId: " + actionId, e);
            genericResponse.setStatus(404); // Use 404 for Not Found errors
            genericResponse.setValue(null);
            genericResponse.setMessage("No lead delinquent details found for actionId: " + actionId);
        }
        return new ResponseEntity<>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    public Map<String, String> getCustomerDetailbyDynamic(String customerNumber) {
        Map<String, String> dynamicContList = null;
        try {
            Map<String, String> mapDynamicMapField = getContMappDetail();
            logger.debug("Value of  mapDynamicMapField" + mapDynamicMapField.toString());
            dynamicContList = campaignDao.getCustomerDetailbyDynamic(mapDynamicMapField, customerNumber);
            logger.debug("dynamicContList" + dynamicContList);
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception :" + str.toString());
        }
        return dynamicContList;
    }

    @Override
    public boolean originateActionFailed(String actionId) {
        return campaignDao.originateActionFailed(actionId);
    }

    public List<LeadResponse> getDynamicContactDetails(String actionId) {
        List<LeadResponse> dynamicContList = null;
        try {
            Map<String, String> mapDynamicMapField = getContMappDetail();
            logger.debug("Value of  mapDynamicMapField" + mapDynamicMapField.toString());
            dynamicContList = campaignDao.getLeadDelinquentDetails(mapDynamicMapField, actionId);
            logger.debug("dynamicContList" + dynamicContList);
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception :" + str.toString());
        }
        return dynamicContList;
    }


    @Override
    public ResponseEntity<GenericResponse> updateLeadDelinquentDetail(DynamicContactDetDto dynamicContactDetDto) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            logger.debug("Dynamic Contact Det Dto : " + dynamicContactDetDto.toString());
            if (campaignDao.updateLeadDelinquentDetail(dynamicContactDetDto)) {
                genericResponse.setStatus(200);
                genericResponse.setValue(dynamicContactDetDto);
                genericResponse.setMessage("Success");
            } else {
                genericResponse.setValue(dynamicContactDetDto);
                genericResponse.setStatus(400);
                genericResponse.setMessage("Error occurred while updating LeadDelinquentDetail ");
            }
        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::updateLeadDelinquentDetail " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error in AgentServiceImpl::updateLeadDelinquentDetail " + e.getMessage());
        }
        return new ResponseEntity<>(new GenericResponse(genericResponse), HttpStatus.OK);
    }


    @Override
    public ResponseEntity<GenericResponse> getVdnQueueIdList() {
        GenericResponse genericResponse = new GenericResponse();
        List<VdnQueue> vdnQueueIdlist;
        try {
            vdnQueueIdlist = campaignDao.getVdnQueueIdList();
            genericResponse.setStatus(200);
            genericResponse.setValue(vdnQueueIdlist);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::getVdnQueueIdList " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }
        return new ResponseEntity<>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @Override
    public ResponseEntity<GenericResponse> statusCampaign(String campaignId, String status, String tenantId) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            boolean isUpdated = campaignDao.statusCampaign(campaignId, status, tenantId);
            boolean isScheduler = campaignDao.schedulerStatus(campaignId, status, tenantId);
            if (isUpdated && isScheduler) {
                genericResponse.setStatus(200);
                genericResponse.setValue("Success");
                genericResponse.setMessage("Campaign status updated successfully");
            } else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Error occured while status Campaign");
            }
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::statusCampaign " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occured while status Campaign");
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @Override
    public ResponseEntity<GenericResponse> noOflinesUsed(String tenantId) {
        GenericResponse genericResponse = new GenericResponse();
        String noOflinesUsed = "0";
        try {
            noOflinesUsed = campaignDao.noOflinesUsed(tenantId);
            genericResponse.setStatus(200);
            genericResponse.setValue(noOflinesUsed);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::noOflinesUsed " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }
        return new ResponseEntity<>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @Override
    public ResponseEntity<GenericResponse> getBestAgent() {
        GenericResponse genericResponse = new GenericResponse();
        Map<String, String> mapagentPerformance = new HashMap<>();
        try {
            List<Object[]> topRankedAgentList = campaignDao.getTopRankedAgentId();
            if (topRankedAgentList != null && !topRankedAgentList.isEmpty()) {
                for (Object[] obj : topRankedAgentList) {
                    String agentId = String.valueOf(obj[0]);
                    Integer rank = Integer.parseInt(String.valueOf(obj[1]));
                    mapagentPerformance.put("agentId", agentId);
                    mapagentPerformance.put("rank", String.valueOf(rank));
                }
                genericResponse.setValue(mapagentPerformance);
                genericResponse.setStatus(200);
                genericResponse.setMessage("Success");
            } else {
                genericResponse.setStatus(401);
                genericResponse.setMessage("No record available");
            }
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::getBestAgent", e);
            genericResponse.setStatus(400);
            genericResponse.setMessage("Error occurred while fetching best agent");
        }

        return new ResponseEntity<>(genericResponse, HttpStatus.OK);
    }

    @Override
    public ResponseEntity<GenericResponse> getACDCallsOfferedCount() {
        GenericResponse genericResponse = new GenericResponse();
        Integer offeredcount = 0;
        {
            try {
                offeredcount = getinboundCallsOfferedCount();
                genericResponse.setValue(offeredcount);
                genericResponse.setStatus(200);
                genericResponse.setMessage("Success");
            } catch (Exception e) {
                genericResponse.setStatus(400);
                genericResponse.setMessage("Failed");
                logger.info("error in getting ACD call count");
            }
            return new ResponseEntity<>(genericResponse, HttpStatus.OK);
        }
    }


    public Integer getinboundCallsOfferedCount() {
        Integer callCount = null;
        Integer offeredCalls = 0;
        try {
            Calendar cal = Calendar.getInstance();
            cal.set(Calendar.MONTH, cal.get(Calendar.MONTH) - 1);
            cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH));
            cal.set(Calendar.HOUR_OF_DAY, cal.getActualMinimum(Calendar.HOUR_OF_DAY));
            cal.set(Calendar.MINUTE, cal.getActualMinimum(Calendar.MINUTE));
            cal.set(Calendar.SECOND, cal.getActualMinimum(Calendar.SECOND));
//            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");

                        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            Date endDate = cal.getTime();
            cal.set(Calendar.DAY_OF_MONTH, cal.getActualMinimum(Calendar.DAY_OF_MONTH));
            Date startDate = cal.getTime();
            String acdStartdate = sdf.format(startDate);
            String acdEndDate = sdf.format(endDate);
            /*
             * startDate=sdf.parse(acdStartdate); endDate=sdf.parse(acdEndDate);
             */
            logger.info("startdate before : " + acdStartdate);
            logger.info("endDate before: " + acdEndDate);
            offeredCalls = campaignDao.getACDOfferedCalls(acdStartdate, acdEndDate);

            logger.info("startdate : " + startDate);
            logger.info("endDate : " + endDate);
            logger.info("offeredCalls : " + offeredCalls);
            //callCount=offeredCalls;
            logger.info("callCount : " + callCount);
        } catch (Exception e) {
            logger.error("error in get AC call count" + e);
        }
        return offeredCalls;
    }


    @Override
    public boolean insertCDR(CampaignDetRequest campaigDetRequest, DynamicContactDetDto dynamicContactDetDto, String uniqueId) {
        boolean insertionStatus = false;
        try {
            insertionStatus = campaignDao.insertCDR(campaigDetRequest, dynamicContactDetDto, uniqueId);
        } catch (Exception e) {
            logger.error("Error in ::insertCDR " + e);
        }
        return insertionStatus;
    }

    public boolean getAgentStatus(String agentExtn) {
        return campaignDao.getAgentStatus(agentExtn);
    }

    @Override
    public ResponseEntity<GenericResponse> getDNCdetail(String dncId) {
        GenericResponse genericResponse = new GenericResponse();
        List<DncContactDto> dncContactList;
        try {
            dncContactList = campaignDao.getDNCdetail(dncId);
            genericResponse.setStatus(200);
            genericResponse.setValue(dncContactList);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            logger.error("Error in getDNCdetail - Data contact found for dnc id: " + dncId);
            genericResponse.setStatus(404);
            genericResponse.setValue(null);
            genericResponse.setMessage("No DNC contact found for DNC ID: " + dncId);
        }
        return new ResponseEntity<>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    private boolean isAHTandSLACalculated;

    @Override
    public void calculateAHTandSLA() {
        try {
            LocalDate today = LocalDate.now();
            boolean isFirstDay = today.getDayOfMonth() == 1;
            if (isFirstDay) {
                if (isAHTandSLACalculated) {
                    Calendar calendar = Calendar.getInstance();
                    calendar.set(Calendar.DAY_OF_MONTH, 1);
                    calendar.add(Calendar.MONTH, -1);
                    int lastDay = calendar.getActualMaximum(Calendar.DAY_OF_MONTH);
                    calendar.set(Calendar.DAY_OF_MONTH, lastDay);
                    calendar.set(Calendar.HOUR_OF_DAY, 23);
                    calendar.set(Calendar.MINUTE, 59);
                    calendar.set(Calendar.SECOND, 59);
                    calendar.set(Calendar.MILLISECOND, 0);
                    Date endDate = calendar.getTime();
                    calendar.set(Calendar.DAY_OF_MONTH, 1);
                    calendar.set(Calendar.HOUR_OF_DAY, 0);
                    calendar.set(Calendar.MINUTE, 0);
                    calendar.set(Calendar.SECOND, 1);
                    calendar.set(Calendar.MILLISECOND, 0);
                    Date startDate = calendar.getTime();
                    if (campaignDao.executeFetchAndIterateAgents(startDate, endDate)) {
                        if (campaignDao.executeFetchAndIterateAgentsSLA(startDate, endDate)) {
                            if (campaignDao.deleteAgentMetricsOldMonthRecords(startDate, endDate)) {
                                isAHTandSLACalculated = true;
                                logger.info("AHT calculation succesful for period Month " + startDate + " :: " + endDate);
                            }
                        }
                    }
                } else {
                    logger.info("AHT Already Calculated, Hence skiping the procedure execution");
                }
            } else {
                isAHTandSLACalculated = false;
            }
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception :" + str.toString());
        }
    }


    @Override
    public List<DynamicContactDetDto> getSupervisorAgentContactDetail(String supervisor) {
        List<DynamicContactDetDto> dynamicContList = new ArrayList<>();
        try {
            Map<String, String> mapDynamicMapField = getContMappDetail();
            List<Object> resultList = campaignDao.getSupervisorBasedAgents(supervisor);

            List<DynamicContactDetDto> supervisorContDetails = getPreviewAgentBasedContactDetail(supervisor);
            if (supervisorContDetails != null && supervisorContDetails.size() > 0) {
                dynamicContList.addAll(supervisorContDetails);
            }

            if (resultList != null && resultList.size() > 0) {
                for (Object obj : resultList) {
                    String agent_userid = (String) obj;
                    List<DynamicContactDetDto> agentContactDetails = getPreviewAgentBasedContactDetail(agent_userid);
                    if (agentContactDetails != null && !agentContactDetails.isEmpty()) {
                        dynamicContList.addAll(agentContactDetails);
                    }
                }
            }

			/* Map<String, List<DynamicContactDetDto>> agentContactDetailsMap = campaignDao.getSupervisorAgentContactDet(mapDynamicMapField, supervisor);
            for (List<DynamicContactDetDto> agentContactDetails : agentContactDetailsMap.values()) {
                if (agentContactDetails != null && !agentContactDetails.isEmpty()) {
                    dynamicContList.addAll(agentContactDetails);
                } else {
                    logger.info("empty list");
                }
            }*/
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception :" + str.toString());
        }
        return dynamicContList;
    }


    //@Scheduled(cron = "0 0/1 * * * *")
    // @Scheduled(cron = "*/15 * * * * *")
   /* public void queuedata()
	{
    	String actionid = "777778101233";
        String result = campaignDao.IsCallQueueAbandoned(actionid);
        logger.info("action "+actionid);
        logger.info(" result : "+ result);
        System.out.println("result in queue : "+result);
        System.out.println("action id "+actionid);
    }*/


    @Override
    public ResponseEntity<GenericResponseReport> detailReport(ReportRequest reportRequest) {
        GenericResponseReport genericResponse = new GenericResponseReport();
        List<GenericHeaderResponse> headerlist = null;
        List<GenericHeaderResponse> subHeaderlist = null;
        List<Map<Object, Object>> valueList = null;
        List<String> contactIdList = null;
        Map<String, List<Map<Object, Object>>> callRetryDetMap = null;
        Map<String, String> callerChoice = new LinkedHashMap<>();
        callerChoice.put("1", "Confirmed");
        callerChoice.put("2", "Cancelled");
        callerChoice.put("3", "Reschedule");
        callerChoice.put("0", "No Response");
        try {
            List<Object[]> resultList = campaignDao.getContactDetailReport(reportRequest);
            if (resultList != null && !resultList.isEmpty()) {
                contactIdList = new ArrayList<String>();
                for (Object[] obj : resultList) {
                    contactIdList.add(String.valueOf(obj[0]));
                }
                boolean isIVR = "IVR based CBM".equalsIgnoreCase(isIVRCampaign(reportRequest.getCampaignId()));

                logger.info("Is Ivr : " + isIVR);

                callRetryDetMap = campaignDao.getCallRetryDetail(contactIdList);
                headerlist = new ArrayList<GenericHeaderResponse>();
                subHeaderlist = new ArrayList<GenericHeaderResponse>();
                valueList = new ArrayList<Map<Object, Object>>();

                //SELECT contact_id,campaign_id,campaign_name,customer_mobile_number,format(call_start_time,'dd-MMM-yyyy hh:mm:ss tt'),caller_response ,call_status ,call_duration ,call_retry_count

                if (isIVR) {
                    subHeaderlist.add(new GenericHeaderResponse("Contact Id", "Contact Id"));

                    subHeaderlist.add(new GenericHeaderResponse("Customer Mobile Number", "Customer Mobile Number"));


                    subHeaderlist.add(new GenericHeaderResponse("Campaign name", "campaignName"));
                    /*
                     * subHeaderlist.add(new GenericHeaderResponse("Last 4 digits",
                     * "Last 4 digits")); subHeaderlist.add(new GenericHeaderResponse("Total Due",
                     * "Total Due")); subHeaderlist.add(new GenericHeaderResponse("Minimum Payment",
                     * "Minimum Payment"));
                     */
//                subHeaderlist.add(new GenericHeaderResponse("Due Date", "Due Date"));
                    subHeaderlist.add(new GenericHeaderResponse("Due Date", "Due Date"));
                    subHeaderlist.add(new GenericHeaderResponse("Call Status", "callStatus"));


                    //	subHeaderlist.add(new GenericHeaderResponse("Caller Choice", "callerChoice"));
                    headerlist.add(new GenericHeaderResponse("Call Detail Report", "", subHeaderlist));
                    logger.info("This Campaign is IVR Based Type: " + reportRequest.getCampaignId());
                    for (Object[] obj : resultList) {
                        Map<Object, Object> valueMap = new LinkedHashMap<>();
                        valueMap.put("Contact Id", obj[0]);
                        valueMap.put("Customer Mobile Number", obj[4]);
                        String campaignName = String.valueOf(obj[2]);
                        valueMap.put("campaignName", campaignName);

                        /*
                         * valueMap.put("Last 4 digits", obj[3]); valueMap.put("Total Due", obj[5]);
                         * valueMap.put("Minimum Payment", obj[6]);
                         */


                        if (campaignName != null && !defaultcampaign.contains(campaignName)) {
                            valueMap.put("Due Date", obj[13]);
                        } else {
                            valueMap.put("Due Date", "");
                        }
                        valueMap.put("callStatus", obj[9]);


                        //	valueMap.put("callerChoice", obj[8] != null ? callerChoice.get(obj[7]) : null);
                        Map<Object, Object> callRetryDetail = new LinkedHashMap<>();
                        callRetryDetail.put("lastRetryStatus", obj[11]);
                        callRetryDetail.put("retryCount", obj[8]);
                        if (callRetryDetMap != null && callRetryDetMap.containsKey(String.valueOf(obj[0])))
                            callRetryDetail.put("retryHistory", callRetryDetMap.get(String.valueOf(obj[0])));
                        else
                            callRetryDetail.put("retryHistory", null);
                        valueMap.put("callRetryDetail", callRetryDetail);
                        valueList.add(valueMap);
                    }
                } else {
                    subHeaderlist.add(new GenericHeaderResponse("Contact Id", "Contact Id"));
                    subHeaderlist.add(new GenericHeaderResponse(customerDetailname, customerDetailname));
                    subHeaderlist.add(new GenericHeaderResponse("Customer Mobile Number", "Customer Mobile Number"));

                    ;

                    subHeaderlist.add(new GenericHeaderResponse("Campaign name", "campaignName"));

                    subHeaderlist.add(new GenericHeaderResponse("Call Status", "callStatus"));

                    subHeaderlist.add(new GenericHeaderResponse("Answered By Customer", "Answered By Customer"));
                    headerlist.add(new GenericHeaderResponse("Call Detail Report", "", subHeaderlist));
                    for (Object[] obj : resultList) {
                        Map<Object, Object> valueMap = new LinkedHashMap<>();
                        valueMap.put("Contact Id", obj[0]);
                        valueMap.put("Customer Mobile Number", obj[3]);
                        String campaignName = String.valueOf(obj[2]);
                        valueMap.put("campaignName", campaignName);

                        valueMap.put("callStatus", obj[6]);

                        String cdrCallStatus = obj[10] != null ? obj[10].toString() : "-";
                        if (cdrCallStatus.isEmpty()) {
                            cdrCallStatus = "-";
                        }
                        valueMap.put("Answered By Customer", cdrCallStatus);

                        String cifNumber = obj[9].toString();
                        if (cifNumber.isEmpty() || cifNumber.equalsIgnoreCase("null") || cifNumber == null) {
                            valueMap.put(customerDetailname, "-");
                        } else {
                            valueMap.put(customerDetailname, cifNumber);
                        }

                        Map<Object, Object> callRetryDetail = new LinkedHashMap<>();
                        callRetryDetail.put("lastRetryStatus", obj[6]);
                        callRetryDetail.put("retryCount", obj[8]);
                        if (callRetryDetMap != null && callRetryDetMap.containsKey(String.valueOf(obj[0])))
                            callRetryDetail.put("retryHistory", callRetryDetMap.get(String.valueOf(obj[0])));
                        else
                            callRetryDetail.put("retryHistory", null);
                        valueMap.put("callRetryDetail", callRetryDetail);


                        boolean isValuePresent = valueList.stream()
                                .anyMatch(map -> map.containsKey("Contact Id") && map.get("Contact Id").toString().equals(obj[0].toString()));

                        if (isValuePresent) {
                            logger.warn("Duplicate detected: Contact Id " + obj[0] + " is already in valueList.");
                        } else {
                            valueList.add(valueMap);
                        }
                    }
                }
                genericResponse.setStatus(200);
                genericResponse.setHeader(headerlist);
                genericResponse.setValue(valueList);
                genericResponse.setMessage("Data fetched sucessfully");
            } else {
                genericResponse.setStatus(200);
                genericResponse.setValue(null);
                genericResponse.setMessage("No data found");
            }
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::detailReport " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue(null);
            genericResponse.setMessage("Error occured generating report");
        }
        return new ResponseEntity<GenericResponseReport>(new GenericResponseReport(genericResponse), HttpStatus.OK);
    }

    public ResponseEntity<InputStreamResource> downloadDetailReport(ReportRequest reportRequest) {
        // String previousVal = null;
        Map<String, List<Map<Object, Object>>> callRetryDetMap = null;
        List<String> contactIdList = null;
        int maxHistoryCount = 0;
        Workbook workbook = new XSSFWorkbook();


        try {
            String currentDirectory = System.getProperty("user.dir");
            Sheet sheet1 = null;
            final String fileName = currentDirectory + "\\Detail_Report.xlsx";
            sheet1 = workbook.createSheet("Detail Report");
            sheet1.setDefaultColumnWidth(12);
            CellStyle style = ExcelUtil.getCellStyleForHeader(workbook);
            CellStyle styleContent = ExcelUtil.getCellStyleForContent(workbook);
            List<Object[]> contactDetList = campaignDao.getContactDetailReport(reportRequest);
            if (contactDetList != null && !contactDetList.isEmpty()) {
                contactIdList = new ArrayList<>();
                for (Object[] obj : contactDetList) {
                    contactIdList.add(String.valueOf(obj[0]));
                }
            }
            callRetryDetMap = campaignDao.getCallRetryDetail(contactIdList);
            for (Map.Entry<String, List<Map<Object, Object>>> entry : callRetryDetMap.entrySet()) {
                if (maxHistoryCount < entry.getValue().size())
                    maxHistoryCount = entry.getValue().size();
            }

            boolean isIVR = "IVR based CBM".equalsIgnoreCase(isIVRCampaign(reportRequest.getCampaignId()));
            int row = 0;
            // Summary View Sheet

            row++;
            Row searchHeaderRow = sheet1.createRow(row);
            ExcelUtil.setCellValue(style, searchHeaderRow, 2, "Report Input Criteria");
            ExcelUtil.frameMerged(new CellRangeAddress(row, row, 2, 3), sheet1, workbook);


            row++;
            searchHeaderRow = sheet1.createRow(row);
            ExcelUtil.setCellValue(style, searchHeaderRow, 2, "Campaign Name");
            ExcelUtil.setCellValue(styleContent, searchHeaderRow, 3, reportRequest.getCampaignName());

            row++;
            searchHeaderRow = sheet1.createRow(row);
            ExcelUtil.setCellValue(style, searchHeaderRow, 2, "Start Date");
            ExcelUtil.setCellValue(styleContent, searchHeaderRow, 3, reportRequest.getStartDate());

            row++;
            searchHeaderRow = sheet1.createRow(row);
            ExcelUtil.setCellValue(style, searchHeaderRow, 2, "End Date");
            ExcelUtil.setCellValue(styleContent, searchHeaderRow, 3, reportRequest.getEndDate());

            /*
             * row++; searchHeaderRow = sheet1.createRow(row); ExcelUtil.setCellValue(style,
             * searchHeaderRow, 2, "Customer Name"); ExcelUtil.setCellValue(styleContent,
             * searchHeaderRow, 3, reportRequest.getDoctorName() == null ? "" : "");
             */

//logger.info("762");
            row++;
            searchHeaderRow = sheet1.createRow(row);
            ExcelUtil.setCellValue(style, searchHeaderRow, 2, "Contact No.");
            ExcelUtil.setCellValue(styleContent, searchHeaderRow, 3,
                    reportRequest.getContactNo() == null ? "" : reportRequest.getContactNo());
            ExcelUtil.setRegionBorderWithMedium(new CellRangeAddress(2, row, 2, 3), sheet1, workbook);


            row = row + 3;
            int firstRow = row;
            Row headerRow = sheet1.createRow(row);
            ExcelUtil.setCellValue(style, headerRow, 0, "Call Detail Report");
            ExcelUtil.frameMerged(new CellRangeAddress(row, row, 0, 4), sheet1, workbook);
            int reportCell = 5;
            for (int i = 1; i <= maxHistoryCount; i++) {
                ExcelUtil.setCellValue(style, headerRow, reportCell, "Retry-" + i);
                ExcelUtil.frameMerged(new CellRangeAddress(row, row, reportCell, reportCell + 1), sheet1, workbook);
                reportCell = reportCell + 2;
            }
//            logger.info("781");
            row++;

            //			SELECT contact_id,campaign_id,campaign_name,customer_mobile_number,format(call_start_time,'dd-MMM-yyyy hh:mm:ss tt'),caller_response ,call_status ,call_duration ,call_retry_count

            if (isIVR) {
                Row subHeaderRow = sheet1.createRow(row);
                //ExcelUtil.setCellValue(style, subHeaderRow, 0, "Customer Name");
                ExcelUtil.setCellValue(style, subHeaderRow, 0, "Campaign name");
//                ExcelUtil.setCellValue(style, subHeaderRow, 1, customerDetailname);

                ExcelUtil.setCellValue(style, subHeaderRow, 1, "Customer Mobile Number");
                ExcelUtil.setCellValue(style, subHeaderRow, 2, "Last 4 digits");
//                ExcelUtil.setCellValue(style, subHeaderRow, 3, "Answered by Customer");
//            ExcelUtil.setCellValue(style, subHeaderRow, 2, "Call Status");
                //ExcelUtil.setCellValue(style, subHeaderRow, 3, "Caller Choice");
                ExcelUtil.setCellValue(style, subHeaderRow, 3, "Due Date");
                ExcelUtil.setCellValue(style, subHeaderRow, 4, "Retry Count");
                int column = 4;
                for (int i = 1; i <= maxHistoryCount; i++) {
                    ExcelUtil.setCellValue(style, subHeaderRow, column + 1, "Called On");
                    ExcelUtil.setCellValue(style, subHeaderRow, column + 2, "Call Status");
                    column = column + 2;
                }
//            logger.info("802");
                try {
                    row++;
                    if (contactDetList != null && !contactDetList.isEmpty()) {
                        for (Object[] obj : contactDetList) {
                            Row subHeaderValue = sheet1.createRow(row);
                            //ExcelUtil.setCellValue(styleContent, subHeaderValue, 0, "");

                            String campaignName = String.valueOf(obj[2]);
                            ExcelUtil.setCellValue(styleContent, subHeaderValue, 0, String.valueOf(obj[2]));
                            ExcelUtil.setCellValue(styleContent, subHeaderValue, 1, String.valueOf(obj[4]));
                            ExcelUtil.setCellValue(styleContent, subHeaderValue, 2, String.valueOf(obj[12]));
//                            String cdrCallStatus = obj[10] != null ? obj[10].toString() : "-";
//                            if (cdrCallStatus.isEmpty()) {
//                                cdrCallStatus = "-";
//                            }
                            ExcelUtil.setCellValue(styleContent, subHeaderValue, 3, String.valueOf(obj[13]));
                            ExcelUtil.setCellValue(styleContent, subHeaderValue, 4, String.valueOf(obj[11]));

//                        String cdrCallStatus = obj[10].toString();
//                        String agentId = obj[11].toString();
//                        String status = "-";
//                        if (cdrCallStatus.equalsIgnoreCase("ANSWERED") && (agentId == null || agentId.equalsIgnoreCase("NULL") || agentId.isEmpty())) {
//                            status = "Disconnected Before entering into Queue.";
//                        } else if (cdrCallStatus.equalsIgnoreCase("ANSWERED") && agentId != null && !agentId.equalsIgnoreCase("NULL") && !agentId.isEmpty()) {
//                            status = "Connected With Agent: " + agentId;
//                        } else if (cdrCallStatus.equalsIgnoreCase("ABANDONED") && (agentId == null || agentId.equalsIgnoreCase("NULL") || agentId.isEmpty())) {
//                            status = "Disconnect In Queue";
//                        } else if (cdrCallStatus.equalsIgnoreCase("ABANDONED") && agentId != null && !agentId.equalsIgnoreCase("NULL") && !agentId.isEmpty()) {
//                            status = "Disconnect In Queue: " + agentId;
//                        } else {
//                            status = "-";
//                        }
//
//                        logger.info("Customer Number : "+ obj[3].toString() + "Status : "+status);
                            //						ExcelUtil.setCellValue(styleContent, subHeaderValue, 5, String.valueOf(obj[9]));
                            /*
                             * ExcelUtil.setCellValue(styleContent, subHeaderValue, 3, obj[7] != null ?
                             * AppointmentReminderUtil.getCallerChoice(String.valueOf(obj[8])) : null);
                             */
//
//                        if (campaignName != null && !defaultcampaign.contains(campaignName)) {
//                            ExcelUtil.setCellValue(styleContent, subHeaderValue, 3, String.valueOf(obj[4]));
//                        } else {
//                            ExcelUtil.setCellValue(styleContent, subHeaderValue, 3, "");
//                        }
//
//                        ExcelUtil.setCellValue(styleContent, subHeaderValue, 4, String.valueOf(obj[8]));
//                        logger.info("828");
                            column = 4;
                            if (callRetryDetMap != null && callRetryDetMap.containsKey(String.valueOf(obj[0]))) {
                                for (Map<Object, Object> retryHistory : callRetryDetMap.get(String.valueOf(obj[0]))) {
                                    ExcelUtil.setCellValue(styleContent, subHeaderValue, column + 1,
                                            String.valueOf(retryHistory.get("date")));
                                    ExcelUtil.setCellValue(styleContent, subHeaderValue, column + 2,
                                            (String) retryHistory.get("callStatus"));
                                    column = column + 2;
                                }
                            }
                            row++;
                        }
                    }
//                logger.info("762");
                    ExcelUtil.setRegionBorderWithMedium(
                            new CellRangeAddress(firstRow, row - 1, 0, 4 + (maxHistoryCount * 2)), sheet1, workbook);
                    sheet1.autoSizeColumn(0, true);
                    sheet1.autoSizeColumn(2, true);
                    sheet1.autoSizeColumn(1, true);
                    sheet1.autoSizeColumn(3, true);
                    sheet1.autoSizeColumn(5, true);
                    sheet1.autoSizeColumn(7, true);
                    sheet1.autoSizeColumn(9, true);
                    sheet1.autoSizeColumn(11, true);
                    //sheet1.autoSizeColumn(5, false);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            } else {

                Row subHeaderRow = sheet1.createRow(row);
                //ExcelUtil.setCellValue(style, subHeaderRow, 0, "Customer Name");
                ExcelUtil.setCellValue(style, subHeaderRow, 0, "Campaign name");
                ExcelUtil.setCellValue(style, subHeaderRow, 1, customerDetailname);
                //			ExcelUtil.setCellValue(style, subHeaderRow, 2, "Last 4 digits");
                ExcelUtil.setCellValue(style, subHeaderRow, 2, "Customer Mobile Number");
                ExcelUtil.setCellValue(style, subHeaderRow, 3, "Answered by Customer");
//            ExcelUtil.setCellValue(style, subHeaderRow, 2, "Call Status");
                //ExcelUtil.setCellValue(style, subHeaderRow, 3, "Caller Choice");
//            ExcelUtil.setCellValue(style, subHeaderRow, 3, "Due Date");
                ExcelUtil.setCellValue(style, subHeaderRow, 4, "Retry Count");
                int column = 4;
                for (int i = 1; i <= maxHistoryCount; i++) {
                    ExcelUtil.setCellValue(style, subHeaderRow, column + 1, "Called On");
                    ExcelUtil.setCellValue(style, subHeaderRow, column + 2, "Call Status");
                    column = column + 2;
                }
//            logger.info("802");
                try {
                    row++;
                    if (contactDetList != null && !contactDetList.isEmpty()) {
                        for (Object[] obj : contactDetList) {
                            Row subHeaderValue = sheet1.createRow(row);
                            //ExcelUtil.setCellValue(styleContent, subHeaderValue, 0, "");

                            String campaignName = String.valueOf(obj[2]);
                            ExcelUtil.setCellValue(styleContent, subHeaderValue, 0, String.valueOf(obj[2]));
                            ExcelUtil.setCellValue(styleContent, subHeaderValue, 1, String.valueOf(obj[9]));
                            ExcelUtil.setCellValue(styleContent, subHeaderValue, 2, String.valueOf(obj[3]));
                            String cdrCallStatus = obj[10] != null ? obj[10].toString() : "-";
                            if (cdrCallStatus.isEmpty()) {
                                cdrCallStatus = "-";
                            }
                            ExcelUtil.setCellValue(styleContent, subHeaderValue, 3, cdrCallStatus);
                            ExcelUtil.setCellValue(styleContent, subHeaderValue, 4, String.valueOf(obj[8]));

//                        String cdrCallStatus = obj[10].toString();
//                        String agentId = obj[11].toString();
//                        String status = "-";
//                        if (cdrCallStatus.equalsIgnoreCase("ANSWERED") && (agentId == null || agentId.equalsIgnoreCase("NULL") || agentId.isEmpty())) {
//                            status = "Disconnected Before entering into Queue.";
//                        } else if (cdrCallStatus.equalsIgnoreCase("ANSWERED") && agentId != null && !agentId.equalsIgnoreCase("NULL") && !agentId.isEmpty()) {
//                            status = "Connected With Agent: " + agentId;
//                        } else if (cdrCallStatus.equalsIgnoreCase("ABANDONED") && (agentId == null || agentId.equalsIgnoreCase("NULL") || agentId.isEmpty())) {
//                            status = "Disconnect In Queue";
//                        } else if (cdrCallStatus.equalsIgnoreCase("ABANDONED") && agentId != null && !agentId.equalsIgnoreCase("NULL") && !agentId.isEmpty()) {
//                            status = "Disconnect In Queue: " + agentId;
//                        } else {
//                            status = "-";
//                        }
//
//                        logger.info("Customer Number : "+ obj[3].toString() + "Status : "+status);
                            //						ExcelUtil.setCellValue(styleContent, subHeaderValue, 5, String.valueOf(obj[9]));
                            /*
                             * ExcelUtil.setCellValue(styleContent, subHeaderValue, 3, obj[7] != null ?
                             * AppointmentReminderUtil.getCallerChoice(String.valueOf(obj[8])) : null);
                             */
//
//                        if (campaignName != null && !defaultcampaign.contains(campaignName)) {
//                            ExcelUtil.setCellValue(styleContent, subHeaderValue, 3, String.valueOf(obj[4]));
//                        } else {
//                            ExcelUtil.setCellValue(styleContent, subHeaderValue, 3, "");
//                        }
//
//                        ExcelUtil.setCellValue(styleContent, subHeaderValue, 4, String.valueOf(obj[8]));
//                        logger.info("828");
                            column = 4;
                            if (callRetryDetMap != null && callRetryDetMap.containsKey(String.valueOf(obj[0]))) {
                                for (Map<Object, Object> retryHistory : callRetryDetMap.get(String.valueOf(obj[0]))) {
                                    ExcelUtil.setCellValue(styleContent, subHeaderValue, column + 1,
                                            String.valueOf(retryHistory.get("date")));
                                    ExcelUtil.setCellValue(styleContent, subHeaderValue, column + 2,
                                            (String) retryHistory.get("callStatus"));
                                    column = column + 2;
                                }
                            }
                            row++;
                        }
                    }
//                logger.info("762");
                    ExcelUtil.setRegionBorderWithMedium(
                            new CellRangeAddress(firstRow, row - 1, 0, 4 + (maxHistoryCount * 2)), sheet1, workbook);
                    sheet1.autoSizeColumn(0, true);
                    sheet1.autoSizeColumn(2, true);
                    sheet1.autoSizeColumn(1, true);
                    sheet1.autoSizeColumn(3, true);
                    sheet1.autoSizeColumn(5, true);
                    sheet1.autoSizeColumn(7, true);
                    sheet1.autoSizeColumn(9, true);
                    sheet1.autoSizeColumn(11, true);
                    //sheet1.autoSizeColumn(5, false);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }

            try {
                FileOutputStream outputStream = new FileOutputStream(fileName);
                workbook.write(outputStream);
                workbook.close();
            } catch (FileNotFoundException e) {
                e.printStackTrace();
            } catch (IOException e) {
                e.printStackTrace();
            }
            File file = new File(fileName);
            InputStreamResource resource1 = null;
            try {
                resource1 = new InputStreamResource(new FileInputStream(file));
            } catch (FileNotFoundException e) {
                e.printStackTrace();
            }
            return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "attachment;filename=" + file.getName())
                    .contentType(MediaType.parseMediaType("application/octet-stream")).contentLength(file.length())
                    .body(resource1);

        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    @Override
    public ResponseEntity<GenericResponse> validateDncName(DNCDetRequest request) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            boolean isValidated = campaignDao.isPresent(request.getDncName(), "dncdet");
            if (isValidated) {
                isValidated = false;
            } else {
                isValidated = true;
            }
            genericResponse.setStatus(200);
            genericResponse.setValue(isValidated);
            genericResponse.setMessage("Validation done");
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::validateDncName " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue(true);
            genericResponse.setMessage("Error occured Validating Details");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    
    @Override
    public String inboundCRMInsertorUpdate(direct_inbound_call callDial) {
        return campaignDao.inboundCRMInsertorUpdate(callDial);
    }
    
    @Override
    public List<String> getMobileNumbers(String campaignId) {
        return campaignDao.getMobileNumbers(campaignId);
    }



    @Override
    public List<QueueEvent> getQueueDetails(QueueDetailRequest request) {
        logger.info("getQueueDetails for {} ",request.toString());
        return campaignDao.getQueueEventsWithFilter(request);
    }

    @Override
    public String getFrontCampaignStatus_T(String campaignId, String tenantId) {
        return campaignDao.getFrontCampaignStatus_T(campaignId,tenantId);
    }

    @Override
    public List<TenantDTO> getTenantIdDetail() {
        return campaignDao.getTenantIdDetail();
    }

    @Override
    public String getTenantIdbyActionId(String actionID) {
        return campaignDao.getTenantIdbyActionId(actionID);
    }

    @Override
    public String getQueueDetailsCount(QueueDetailRequest request) {
        logger.info("getQueueDetailsCount for {} ",request.toString());
        return campaignDao.getQueueDetailsCount(request);
    }

    public ResponseEntity<InputStreamResource> downloadAbandonedReport(QueueDetailRequest request) {

        logger.info("On Service layer to downloadAbandonedReport {} ", request);

        List<QueueEvent> queueEvents = campaignDao.getQueueEventsWithFilter(request);

        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Abandoned Report");
            sheet.setDefaultColumnWidth(20);

            // Header style (bold, center-aligned, no background color)
            CellStyle headerStyle = workbook.createCellStyle();
            org.apache.poi.ss.usermodel.Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);
            headerStyle.setAlignment(HorizontalAlignment.CENTER);
            headerStyle.setVerticalAlignment(VerticalAlignment.CENTER);

            // Content style (center-aligned, wrap text)
            CellStyle contentStyle = workbook.createCellStyle();
            contentStyle.setWrapText(true);
            contentStyle.setAlignment(HorizontalAlignment.CENTER);
            contentStyle.setVerticalAlignment(VerticalAlignment.CENTER);

            // Title style (bold, larger, center-aligned)
            CellStyle titleStyle = workbook.createCellStyle();
            org.apache.poi.ss.usermodel.Font titleFont = workbook.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 14);
            titleStyle.setFont(titleFont);
            titleStyle.setAlignment(HorizontalAlignment.CENTER);
            titleStyle.setVerticalAlignment(VerticalAlignment.CENTER);

            int rowIdx = 0;

            // 📄 Title Row
            Row titleRow = sheet.createRow(rowIdx++);
            Cell titleCell = titleRow.createCell(0);
            titleCell.setCellValue("Abandoned Queue Report");
            titleCell.setCellStyle(titleStyle);
            sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, 4)); // Merge across 5 columns

            // 📋 Info table: Date Range, Skillset Names, Total Count
            Row dateRow = sheet.createRow(rowIdx++);
            dateRow.createCell(0).setCellValue("Date Range:");
            dateRow.createCell(1).setCellValue(request.getStartDate() + " to " + request.getEndDate());

            Set<String> skillsets = queueEvents.stream()
                    .map(QueueEvent::getSkillset)
                    .filter(s -> s != null && !s.trim().isEmpty())
                    .collect(Collectors.toCollection(LinkedHashSet::new));

            logger.info(" Skillsets on {} ",skillsets);
            String skillsetNames = skillsets.isEmpty() ? "N/A" : String.join(", ", skillsets);
            Row skillRow = sheet.createRow(rowIdx++);
            skillRow.createCell(0).setCellValue("Skill Set Names:");
            skillRow.createCell(1).setCellValue(skillsetNames);

            Row countRow = sheet.createRow(rowIdx++);
            countRow.createCell(0).setCellValue("Total Count:");
            countRow.createCell(1).setCellValue(String.valueOf(queueEvents.size()));

            // 📊 Table headers
            Row headerRow = sheet.createRow(rowIdx++);
            String[] headers = {"Skillset", "Queue Enter Time", "Call Disconnect Time", "Duration in Queue", "Customer No"};
            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            // Date formatter
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss");

            // 📦 Table content
            for (QueueEvent event : queueEvents) {
                Row row = sheet.createRow(rowIdx++);

                Cell skillCell = row.createCell(0);
                skillCell.setCellValue(event.getSkillset());
                skillCell.setCellStyle(contentStyle);

                Cell enterTimeCell = row.createCell(1);
                enterTimeCell.setCellValue(event.getQueueEnterTime() != null ? event.getQueueEnterTime().format(formatter) : "");
                enterTimeCell.setCellStyle(contentStyle);

                Cell disconnectTimeCell = row.createCell(2);
                disconnectTimeCell.setCellValue(event.getCallDisconnect() != null ? event.getCallDisconnect().format(formatter) : "");
                disconnectTimeCell.setCellStyle(contentStyle);

                Cell durationCell = row.createCell(3);
                durationCell.setCellValue(event.getDurationSeconds() != null ? event.getDurationSeconds().toString() : "");
                durationCell.setCellStyle(contentStyle);

                Cell phoneCell = row.createCell(4);
                phoneCell.setCellValue(event.getCustomerPhone());
                phoneCell.setCellStyle(contentStyle);
            }

            // Auto-size columns
            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
            }

            // Stream output
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);

            InputStreamResource resource = new InputStreamResource(new ByteArrayInputStream(out.toByteArray()));

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=Abandoned_Queue_Report.xlsx")
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .body(resource);

        } catch (Exception e) {
            logger.error("❌ Error generating abandoned report: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().build();
        }
    }







    public ResponseEntity<InputStreamResource> downloadAbandonedReportPdf(QueueDetailRequest request) {
        logger.info(
                "On downloadAbandonedReportPdf {} ",request.toString()
        );
        try {
            // Fetch the list of QueueEvents from your DAO
            List<QueueEvent> queueEvents = campaignDao.getQueueEventsWithFilter(request);

            // Create PDF document
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            com.itextpdf.text.Document document = new Document(PageSize.A4.rotate(), 30, 30, 50, 30);
            PdfWriter.getInstance(document, out);
            document.open();

            // Add logo (optional)
//            try {
//                Image logo = Image.getInstance(logoUrl);
//                logo.scaleAbsolute(80, 40);
//                logo.setAlignment(Element.ALIGN_LEFT);
//                document.add(logo);
//            } catch (Exception ex) {
//                logger.error("Logo not found or skipped."+logoUrl);
//            }

            // Fonts
            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18);
            Font metaFont = FontFactory.getFont(FontFactory.HELVETICA, 11);
            Font headerFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, BaseColor.WHITE);
            Font dataFont = FontFactory.getFont(FontFactory.HELVETICA, 9);

            // Add Report Title
            Paragraph title = new Paragraph("Abandoned Queue Report", titleFont);
            title.setAlignment(Element.ALIGN_CENTER); // Corrected this line
            document.add(title);
            document.add(new Paragraph(" "));

            // Add Metadata
            if (request.getStartDate() != null && request.getEndDate() != null) {
                document.add(new Paragraph("Date Range: " + request.getStartDate() + " to " + request.getEndDate(), metaFont));
            }

            Set<String> skillsets = queueEvents.stream()
                    .map(QueueEvent::getSkillset)
                    .filter(s -> s != null && !s.trim().isEmpty())
                    .collect(Collectors.toCollection(LinkedHashSet::new));

            logger.info(" Skillsets on {} ",skillsets);
            String skillsetNames = skillsets.isEmpty() ? "N/A" : String.join(", ", skillsets);
            document.add(new Paragraph("Skill Set Names: "+skillsetNames, metaFont));
            document.add(new Paragraph("Total Count: " + queueEvents.size(), metaFont));
            document.add(new Paragraph(" "));

            // Table setup
            PdfPTable table = new PdfPTable(5); // 5 columns
            table.setWidthPercentage(100);
            table.setSpacingBefore(10f);
            table.setSpacingAfter(10f);

            // Set table headers
            BaseColor headerBgColor = new BaseColor(0, 102, 204); // light blue
            String[] headers = {"Skillset", "Queue Enter Time", "Call Disconnect Time", "Duration in Queue", "Customer No"};
            for (String header : headers) {
                PdfPCell headerCell = new PdfPCell(new Phrase(header, headerFont));
                headerCell.setBackgroundColor(headerBgColor);
                headerCell.setHorizontalAlignment(Element.ALIGN_CENTER);
                headerCell.setPadding(5);
                table.addCell(headerCell);
            }

            // Add data rows
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss");
//            for (QueueEvent event : queueEvents) {
//                table.addCell(new PdfPCell(new Phrase(event.getSkillset(), dataFont)));
//                table.addCell(new PdfPCell(new Phrase(
//                        event.getQueueEnterTime() != null ? event.getQueueEnterTime().format(formatter) : "", dataFont)));
//                table.addCell(new PdfPCell(new Phrase(
//                        event.getCallDisconnect() != null ? event.getCallDisconnect().format(formatter) : "", dataFont)));
//                table.addCell(new PdfPCell(new Phrase(String.valueOf(event.getDurationSeconds()), dataFont)));
//                table.addCell(new PdfPCell(new Phrase(event.getCustomerPhone(), dataFont)));
//            }

            for (QueueEvent event : queueEvents) {
                PdfPCell cell1 = new PdfPCell(new Phrase(event.getSkillset(), dataFont));
                cell1.setHorizontalAlignment(Element.ALIGN_CENTER);
                table.addCell(cell1);

                PdfPCell cell2 = new PdfPCell(new Phrase(
                        event.getQueueEnterTime() != null ? event.getQueueEnterTime().format(formatter) : "", dataFont));
                cell2.setHorizontalAlignment(Element.ALIGN_CENTER);
                table.addCell(cell2);

                PdfPCell cell3 = new PdfPCell(new Phrase(
                        event.getCallDisconnect() != null ? event.getCallDisconnect().format(formatter) : "", dataFont));
                cell3.setHorizontalAlignment(Element.ALIGN_CENTER);
                table.addCell(cell3);

                PdfPCell cell4 = new PdfPCell(new Phrase(String.valueOf(event.getDurationSeconds()), dataFont));
                cell4.setHorizontalAlignment(Element.ALIGN_CENTER);
                table.addCell(cell4);

                PdfPCell cell5 = new PdfPCell(new Phrase(event.getCustomerPhone(), dataFont));
                cell5.setHorizontalAlignment(Element.ALIGN_CENTER);
                table.addCell(cell5);
            }


            document.add(table);
            document.close();

            // Return response
            ByteArrayInputStream bis = new ByteArrayInputStream(out.toByteArray());
            InputStreamResource resource = new InputStreamResource(bis);

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=Abandoned_Queue_Report.pdf")
                    .contentType(MediaType.APPLICATION_PDF)
                    .body(resource);

        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.internalServerError().build();
        }
    }
    @Override
    public ResponseEntity<GenericResponse> assignContactsToAgent(String agentUserId, int count, String campaignid) {
        GenericResponse response = new GenericResponse();
        boolean isAssigned = false;

        try {
            // Fetch new contacts from DAO
            List<DynamicContactDetDto> newContacts = campaignDao.getNewContactsForPreview(count, campaignid);

            // If no contacts available at all
            if (newContacts.isEmpty()) {
                response.setStatus(200);
                response.setValue("Success");
                response.setMessage("No new contacts available to assign.");
                return ResponseEntity.ok(response);
            }

            // If fewer contacts available than requested count
            if (newContacts.size() < count) {
                isAssigned = campaignDao.assignContactsToAgent(agentUserId, newContacts, campaignid);
                if (isAssigned) {
                    response.setStatus(200);
                    response.setValue("Success");
                    response.setMessage("Only " + newContacts.size() + " contacts are available and have been assigned to Agent " + agentUserId);
                } else {
                    response.setStatus(400);
                    response.setValue("Failure");
                    response.setMessage("Error occurred while assigning contacts to Agent " + agentUserId);
                }
                return ResponseEntity.ok(response);
            }

            // If enough contacts available
            isAssigned = campaignDao.assignContactsToAgent(agentUserId, newContacts, campaignid);
            if (isAssigned) {
                response.setStatus(200);
                response.setValue("Success");
                response.setMessage(count + " contacts successfully assigned to Agent " + agentUserId);
            } else {
                response.setStatus(400);
                response.setValue("Failure");
                response.setMessage("Error occurred while assigning contacts to Agent " + agentUserId);
            }
        } catch (Exception e) {
            logger.error("Error occurred while assigning contacts to Agent: " + e.getMessage(), e);
            response.setStatus(400);
            response.setValue("Failure");
            response.setMessage("Exception occurred while assigning contacts to Agent");
        }

        return ResponseEntity.ok(response);
    }
    @Override
    public ResponseEntity<GenericResponse> getAgentsDetailwithContact(String campaignId) {
        GenericResponse response = new GenericResponse();
        try {
            String tenantId = TenantContext.getTenantId();
            logger.info("Getting agent details for tenantId: {} and campaignId: {}", tenantId, campaignId);

            List<String> agentUserIds = campaignDao.getAgentsWithNewContacts(tenantId, campaignId);

            List<AgentUserIdDto> dtoList = agentUserIds.stream()
                .map(AgentUserIdDto::new)
                .collect(Collectors.toList());

            logger.debug("Agent DTOs: {}", dtoList);

            response.setStatus(200);
            response.setValue(dtoList);
            response.setMessage("Successfully fetched agent details.");
        } catch (Exception e) {
            logger.error("Error fetching agents with new contacts", e);
            response.setStatus(500);
            response.setValue("Failure");
            response.setMessage("An error occurred while fetching agent details.");
        }
        return ResponseEntity.ok(response);
    }


    public List<DynamicContactDetDto> createDynamicContactsBatchbkp(List<DynamicContactDetDto> contacts) {
        if (contacts == null || contacts.isEmpty()) return Collections.emptyList();

        String campaignId = contacts.get(0).getCampaignId();
        boolean isIVR = isIVRCampaign(campaignId).equalsIgnoreCase("IVR based CBM");
        Map<String, String> mappingDetails = getContMappDetail(campaignId);

        List<DynamicContactDetDto> failedList = new ArrayList<>();
        List<DynamicContactDetDto> batch = new ArrayList<>();

        for (int i = 0; i < contacts.size(); i++) {
            batch.add(contacts.get(i));
           
        }
      
            try {
            	logger.info("inside bulk batch opertaion and size : "+batch.size());
                campaignDao.bulkInsertDynamicContacts(batch, mappingDetails);
            } catch (Exception e) {
                logger.error("Batch insert failed ({}): {}", batch.size(), e.getMessage());
                failedList.addAll(batch);
            }
            batch.clear();
        
        
        return failedList;
    }
    
    @Override
    public List<DynamicContactDetDto> createDynamicContactsBatch(List<DynamicContactDetDto> contacts) {
        if (contacts == null || contacts.isEmpty()) return Collections.emptyList();

        String campaignId = contacts.get(0).getCampaignId();
        Map<String, String> mappingDetails = getContMappDetail(campaignId);
        List<DynamicContactDetDto> failedList = new ArrayList<>();

        int BATCH_SIZE = 500;
        List<DynamicContactDetDto> batch = new ArrayList<>(BATCH_SIZE);

        for (int i = 0; i < contacts.size(); i++) {
            batch.add(contacts.get(i));
            if (batch.size() == BATCH_SIZE || i == contacts.size() - 1) {
                try {
                    campaignDao.bulkInsertDynamicContacts(batch, mappingDetails);
                } catch (Exception e) {
                    logger.error("Batch insert failed ({}): {}", batch.size(), e.getMessage());
                    failedList.addAll(batch);
                }
                batch.clear();
            }
        }

        return failedList;
    }



    @Override
    public ResponseEntity<GenericResponse> unassignContactPreview(String agentId, String campaignId) {
        GenericResponse response = new GenericResponse();

        try {
            boolean isUnassigned = campaignDao.unassignContactsByAgentAndCampaign(agentId, campaignId);

            if (isUnassigned) {
                response.setStatus(200);
                response.setValue("Success");
                response.setMessage("Contacts successfully unassigned for Agent: " + agentId);
            } else {
                response.setStatus(404);
                response.setValue("Failure");
                response.setMessage("No contacts found to unassign for Agent: " + agentId + " and Campaign: " + campaignId);
            }
        } catch (Exception e) {
            logger.error("Error while unassigning contacts: " + e.getMessage(), e);
            response.setStatus(500);
            response.setValue("Failure");
            response.setMessage("Exception occurred while unassigning contacts.");
        }

        return ResponseEntity.ok(response);
    }
    
    @Override
    public ResponseEntity<GenericResponse> updateAgentDynamicContactBatch(List<DynamicContactDetDto> dynamicContactDetList) {
        GenericResponse response = new GenericResponse();

        if (dynamicContactDetList == null || dynamicContactDetList.isEmpty()) {
            response.setStatus(400);
            response.setValue("Failure");
            response.setMessage("Empty contact list.");
            return ResponseEntity.ok(response);
        }

        try {
            Map<String, Map<String, Integer>> initialContactCounts = getInitialContactCounts(dynamicContactDetList);

            boolean isUpdated = campaignDao.updateAgentDynamicContactsBatch(dynamicContactDetList);

            Set<String> processedAgents = new HashSet<>();
            Map<String, AgentCampaignData> agentCampaignDataMap = new HashMap<>();
            if (isUpdated) {
                for (DynamicContactDetDto contact : dynamicContactDetList) {
                    String agentUserId = contact.getAgent_userid();
                    String campaignId = contact.getCampaignId();

                    processedAgents.add(agentUserId + "-" + campaignId);

                    agentCampaignDataMap.computeIfAbsent(agentUserId, k -> new AgentCampaignData(agentUserId, new HashMap<>()))
                            .updateCampaignData(campaignId, contact.getCustomerMobileNumber(), true);
                }

                agentCampaignDataMap.values().forEach(data -> {
                    try {
                        data.sendNotifications(agentService, initialContactCounts, TenantContext.getTenantId());
                    } catch (Exception e) {
                        logger.error("sendNotifications error: {}", e.getMessage(), e);
                    }
                });

                handleUnassignAgents(processedAgents, initialContactCounts, getCurrentAgents(dynamicContactDetList), TenantContext.getTenantId());
            }

            response.setStatus(isUpdated ? 200 : 400);
            response.setValue(isUpdated ? "Success" : "Failure");
            response.setMessage(isUpdated ? "Updating Agent - contact details successfully" : "Error occurred while updating Agent - contact details");

        } catch (Exception e) {
            logger.error("Error in updateAgentDynamicContact: ", e);
            response.setStatus(400);
            response.setValue("Failure");
            response.setMessage("Exception occurred while updating Agent - contact details");
        }

        return ResponseEntity.ok(response);
    }


}

