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

import com.cognicx.ivx.Request.DispositionCodeDet;
import com.cognicx.ivx.Request.DispositionDetRequest;
import com.cognicx.ivx.dao.DispositionDao;
import com.cognicx.ivx.response.GenericResponse;
import com.cognicx.ivx.service.DispositionService;

@Service
public class DispositionServiceImpl implements DispositionService{
	@Autowired
	DispositionDao dispositionDao;

	@Autowired
	CampaignDao campaignDao;
	
	private static final Logger logger = LogManager.getLogger(DispositionServiceImpl.class);

	@Override
	public ResponseEntity<GenericResponse> updateDisposition(DispositionDetRequest dispostionDetRequest) {
		GenericResponse genericResponse = new GenericResponse();
		try {
			String isUpdated = dispositionDao.updateDispositionDetail(dispostionDetRequest);
			if (isUpdated!=null && isUpdated.equalsIgnoreCase("updated")) {
				genericResponse.setStatus(200);
				genericResponse.setValue("Success");
				genericResponse.setMessage("Disposition updated successfully");
			} 
//			else {
//				genericResponse.setStatus(400);
//				genericResponse.setValue("Failure");
//				genericResponse.setMessage("Error occured while updating Disposition");
//			}
		} catch (Exception e) {
			logger.error("Error in DispositionServiceImpl::updateDisposition " + e);
			genericResponse.setStatus(400);
			genericResponse.setValue("Failure");
			genericResponse.setMessage("Error occured while updating Disposition");
		}
		return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
	}


	
	@Override
	public ResponseEntity<GenericResponse> getDispositionDetail() {
		GenericResponse genericResponse = new GenericResponse();
		List<DispositionDetRequest> dispositionDetList = null;
		try {
			dispositionDetList = getDispostionDetList();
			genericResponse.setStatus(200);
			genericResponse.setValue(dispositionDetList);
			genericResponse.setMessage("Success");
		} catch (Exception e) {
			logger.error("Error in DispositionServiceImpl::getDispositionDetail " + e);
			genericResponse.setStatus(400);
			genericResponse.setValue("Failure");
			genericResponse.setMessage("No data Found");
		}

		return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
	}
	
	//@Override
	public List<DispositionDetRequest> getDispostionDetList() {
		List<DispositionDetRequest> dispositionDetList;
		dispositionDetList = new ArrayList<>();
		List<Object[]> dispositionDetObjList = dispositionDao.getDispositionDetail();
		if (dispositionDetObjList != null && !dispositionDetObjList.isEmpty()) {
			for (Object[] obj : dispositionDetObjList) {
				DispositionDetRequest dispositionDetRequest = new DispositionDetRequest();
				String dispId=String.valueOf(obj[0]);
				dispositionDetRequest.setDispId(dispId);
				 dispositionDetRequest.setDispositionName(String.valueOf(obj[1]));
				 dispositionDetRequest.setDescription(String.valueOf(obj[2]));
				
				dispositionDetRequest.setDispCodeDetailsList(getDispositionCodeDetails(dispId));
				logger.info("Disposition Details :"+dispositionDetRequest.toString());
				logger.info("Disposition Details :"+dispositionDetRequest.toString());
				dispositionDetList.add(dispositionDetRequest);
			}
		}
		return dispositionDetList;
	}
	
	public List<DispositionCodeDet> getDispositionCodeDetails(String dispId){
		List<DispositionCodeDet> dispCodeDetailsList=new ArrayList<>();
		List<Object[]> dispositionCodeDetObjList = dispositionDao.getDispositionCodeDetail(dispId);
		if (dispositionCodeDetObjList != null && !dispositionCodeDetObjList.isEmpty()) {
			for (Object[] obj : dispositionCodeDetObjList) {
				DispositionCodeDet codeRequest = new DispositionCodeDet();
				codeRequest.setDispId(dispId);
				codeRequest.setCode(String.valueOf(obj[0]));
				codeRequest.setItemName(String.valueOf(obj[1]));
				codeRequest.setDispCodeId(String.valueOf(obj[2]));
				dispCodeDetailsList.add(codeRequest);
			}
		}
		return dispCodeDetailsList;
	}

	@Override
	public ResponseEntity<GenericResponse> createDisposition(DispositionDetRequest dispostionDetRequest) {
		GenericResponse genericResponse = new GenericResponse();
		try {
			if (campaignDao.isPresent(dispostionDetRequest.getDispositionName(),"DispositionDet")){
				logger.error("Disposition Name is already present : "+dispostionDetRequest.getDispositionName());
				genericResponse.setStatus(400);
				genericResponse.setValue("Failure");
				genericResponse.setMessage("Disposition Name is already present : "+dispostionDetRequest.getDispositionName());
				return new ResponseEntity<>(new GenericResponse(genericResponse), HttpStatus.OK);
			}

			String DispositionId =  dispositionDao.creatDispositionDetail(dispostionDetRequest);
			if (DispositionId != null) {
				genericResponse.setStatus(200);
				genericResponse.setValue("Success");
				genericResponse.setMessage("Disposition created successfully, Disposition Id: " + DispositionId);
			} else {
				genericResponse.setStatus(400);
				genericResponse.setValue("Failure");
				genericResponse.setMessage("Error occured while creating DispositionId");
			}
		} catch (Exception e) {
			logger.error("Error in DispositionServiceImpl::DispositionId " + e);
			genericResponse.setStatus(400);
			genericResponse.setValue("Failure");
			genericResponse.setMessage("Error occured while creating DispositionId");
		}

		return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
	}


	@Override
	public ResponseEntity<GenericResponse> validateDisposition(DispositionDetRequest campaignDetRequest) {
		GenericResponse genericResponse = new GenericResponse();
		try {
			boolean isValidated = dispositionDao.validateDisposition(campaignDetRequest);
			genericResponse.setStatus(200);
			genericResponse.setValue(isValidated);
			genericResponse.setMessage("Validation done");
		} catch (Exception e) {
			logger.error("Error in dispositionServiceImpl::validateDisposition " + e);
			genericResponse.setStatus(400);
			genericResponse.setValue(true);
			genericResponse.setMessage("Error occured Validating Details");
		}

		return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
	}

}
