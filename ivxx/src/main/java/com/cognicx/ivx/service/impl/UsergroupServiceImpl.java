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

import com.cognicx.ivx.Request.UsergroupDetRequest;
import com.cognicx.ivx.dao.UsergroupDao;
import com.cognicx.ivx.response.GenericResponse;
import com.cognicx.ivx.service.UsergroupService;


@Service
public class UsergroupServiceImpl implements UsergroupService {
    private static final Logger logger = LogManager.getLogger(DispositionServiceImpl.class);
    @Autowired
    UsergroupDao usergroupDao;

    @Autowired
    CampaignDao campaignDao;

    @Override
    public ResponseEntity<GenericResponse> getUsergroupDetail() {
        GenericResponse genericResponse = new GenericResponse();
        List<UsergroupDetRequest> usergroupDetList = null;
        try {
            usergroupDetList = getusergroupDetList();
            genericResponse.setStatus(200);
            genericResponse.setValue(usergroupDetList);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            logger.error("Error in UsergroupServiceImpl::getUsergroupDetail " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    //@Override
    public List<UsergroupDetRequest> getusergroupDetList() {
        List<UsergroupDetRequest> usergroupDetList;
        usergroupDetList = new ArrayList<>();
        List<Object[]> usergroupDetObjList = usergroupDao.getUsergroupDet();
        if (usergroupDetObjList != null && !usergroupDetObjList.isEmpty()) {
            for (Object[] obj : usergroupDetObjList) {
                UsergroupDetRequest usergroupDetRequest = new UsergroupDetRequest();
                usergroupDetRequest.setUsergroupId(String.valueOf(obj[0]));
                usergroupDetRequest.setUsergroupName(String.valueOf(obj[1]));
                usergroupDetRequest.setUsergroupDesc(String.valueOf(obj[2]));
                usergroupDetRequest.setUsergroupType(String.valueOf(obj[3]));
                usergroupDetList.add(usergroupDetRequest);
                logger.info("Usergroup Details :" + usergroupDetRequest.toString());
            }
        }
        return usergroupDetList;
    }

    @Override
    public ResponseEntity<GenericResponse> updateUsergroup(UsergroupDetRequest usergroupDetRequest) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            boolean isUpdated = usergroupDao.updateUsergroup(usergroupDetRequest);
            if (isUpdated) {
                genericResponse.setStatus(200);
                genericResponse.setValue("Success");
                genericResponse.setMessage("Usergroup updated successfully");
            } else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Error occured while updating Usergroup");
            }
        } catch (Exception e) {
            logger.error("Error in UsergroupServiceImpl::updateUsergroup " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occured while updating Usergroup");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @Override
    public ResponseEntity<GenericResponse> createUsergroup(UsergroupDetRequest usergroupDetRequest) {

        GenericResponse genericResponse = new GenericResponse();
        try {
            if (campaignDao.isPresent(usergroupDetRequest.getUsergroupName(), "UsergroupDet")) {
                genericResponse.setStatus(200);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("UserGroup Name is already present : " + usergroupDetRequest.getUsergroupName());
                return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
            }

            String usergroupId = usergroupDao.createUsergroup(usergroupDetRequest);
            if (usergroupId != null) {
                genericResponse.setStatus(200);
                genericResponse.setValue("Success");
                genericResponse.setMessage("Usergroup created successfully, usergroup ID: " + usergroupId);
            } else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Error occured while creating Usergroup");
            }
        } catch (Exception e) {
            logger.error("Error in UsergroupServiceImpl::createCampaign " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occured while creating Usergroup");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);

    }

    @Override
    public ResponseEntity<GenericResponse> getUserGroupbyType(String type) {
        GenericResponse genericResponse = new GenericResponse();
        List<UsergroupDetRequest> usergroupDetList = null;
        try {
            usergroupDetList = getusergroupDetListbyType(type);
            genericResponse.setStatus(200);
            genericResponse.setValue(usergroupDetList);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            logger.error("Error in UsergroupServiceImpl::getUsergroupDetail " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @Override
    public ResponseEntity<GenericResponse> validateUserGroup(UsergroupDetRequest usergroupDetRequest) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            boolean isValidated = usergroupDao.validateUserGroup(usergroupDetRequest);
            genericResponse.setStatus(200);
            genericResponse.setValue(isValidated);
            genericResponse.setMessage("Validation done");
        } catch (Exception e) {
            logger.error("Error in UserGroupServiceImpl::validateUserGroup " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue(true);
            genericResponse.setMessage("Error occured Validating Details");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }


    private List<UsergroupDetRequest> getusergroupDetListbyType(String type) {
        List<UsergroupDetRequest> usergroupDetList;
        usergroupDetList = new ArrayList<>();
        List<Object[]> usergroupDetObjList = usergroupDao.getUsergroupDetbyType(type);
        if (usergroupDetObjList != null && !usergroupDetObjList.isEmpty()) {
            for (Object[] obj : usergroupDetObjList) {
                UsergroupDetRequest usergroupDetRequest = new UsergroupDetRequest();
                usergroupDetRequest.setUsergroupId(String.valueOf(obj[0]));
                usergroupDetRequest.setUsergroupName(String.valueOf(obj[1]));
                usergroupDetRequest.setUsergroupDesc(String.valueOf(obj[2]));
                usergroupDetRequest.setUsergroupType(String.valueOf(obj[3]));
                usergroupDetList.add(usergroupDetRequest);
                logger.info("Usergroup Details :" + usergroupDetRequest.toString());
            }
        }
        return usergroupDetList;
    }
}
