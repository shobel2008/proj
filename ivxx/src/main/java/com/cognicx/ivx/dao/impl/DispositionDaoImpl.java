package com.cognicx.ivx.dao.impl;

import com.cognicx.ivx.Request.DispositionCodeDet;


import com.cognicx.ivx.Request.DispositionDetRequest;
import com.cognicx.ivx.Request.TenantContext;
import com.cognicx.ivx.constant.ApplicationConstant;
import com.cognicx.ivx.constant.DispositionQueryConstant;
import com.cognicx.ivx.dao.DispositionDao;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;



@Repository("DisposistionDao")
@Transactional
public class DispositionDaoImpl implements DispositionDao {
	
	@Autowired
    @Qualifier("firstJdbcTemplate")  // Only if you're using multiple datasources
    private JdbcTemplate jdbcTemplate;
	
    private static final Logger logger = LogManager.getLogger(DispositionDaoImpl.class);
    @PersistenceContext(unitName = ApplicationConstant.FIRST_PERSISTENCE_UNIT_NAME)
    public EntityManager firstEntityManager;


    @Override
    @Transactional
    public List<Object[]> getDispositionDetail() {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId();
        try {
            Query queryObj = firstEntityManager.createNativeQuery(DispositionQueryConstant.GET_DISPOSITION_DET);
            queryObj.setParameter("tenantId", tenantId); 
            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occured in DispositionDaoImpl::getDispositionDetail" + e);
            return resultList;
        }

        return resultList;
    }


    @Override
    @Transactional
    public List<Object[]> getDispositionCodeDetail(String DispId) {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(DispositionQueryConstant.GET_DISPOSITION_CODE_DET);
            queryObj.setParameter("tenantId", tenantId); 

            queryObj.setParameter("dispId", DispId);
            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occured in DispositionDaoImpl::getDispositionDetail" + e);
            return resultList;
        }

        return resultList;
    }
    
    public int getNextDispositionIdForTenant(String tenantId) {
        Integer sequence;

        try {
            String sql = "SELECT last_number FROM ivx.tenant_disposition_sequence WHERE tenant_id = ?";
            sequence = jdbcTemplate.queryForObject(sql, new Object[]{tenantId}, Integer.class);
            sequence = (sequence != null) ? sequence + 1 : 1;

            int rows = jdbcTemplate.update(
                "UPDATE ivx.tenant_disposition_sequence SET last_number = ? WHERE tenant_id = ?",
                sequence, tenantId
            );

            if (rows == 0) {
                jdbcTemplate.update(
                    "INSERT INTO ivx.tenant_disposition_sequence (tenant_id, last_number) VALUES (?, ?)",
                    tenantId, sequence
                );
            }
        } catch (EmptyResultDataAccessException e) {
            sequence = 1;
            jdbcTemplate.update(
                "INSERT INTO ivx.tenant_disposition_sequence (tenant_id, last_number) VALUES (?, ?)",
                tenantId, sequence
            );
        }

        return  sequence;
    }


    @Override
    @Transactional
    public String creatDispositionDetail(DispositionDetRequest dispositionDetRequest) {
        String status = null;
        String dispositionId = null;
        String dispCodeId = null;
        boolean isInserted;
        int insertVal;
        String tenantId = TenantContext.getTenantId();
        int idValue= getNextDispositionIdForTenant(tenantId);
        try {
//            int idValue = getDispositionId();
//            if (idValue > 9)
//                dispositionId = "D_" + String.valueOf(idValue);
//            else
//                dispositionId = "D_0" + String.valueOf(idValue);
        	dispositionId = String.format("D_%02d", idValue);

            Query queryObj = firstEntityManager.createNativeQuery(DispositionQueryConstant.INSERT_DISPOSITION_DET);
            queryObj.setParameter("tenantId", tenantId); 

            queryObj.setParameter("dispId", dispositionId);
            queryObj.setParameter("dispositionName", dispositionDetRequest.getDispositionName());
            queryObj.setParameter("description", dispositionDetRequest.getDescription());
            logger.info("DispositionCodeDet :: " + queryObj);
            Query queryDispCodeObj = null;
            int executeResult = queryObj.executeUpdate();
            if (executeResult > 0) {
                status = "created";
                List<DispositionCodeDet> dispCodelist = dispositionDetRequest.getDispCodeDetailsList();
                if (dispCodelist != null && dispCodelist.size() > 0) {
                    for (DispositionCodeDet dispCodDet : dispCodelist) {
                        int idCodeValue = getDispCodeId();
                        if (idCodeValue > 9)
                            dispCodeId = "C_" + String.valueOf(idCodeValue);
                        else
                            dispCodeId = "C_0" + String.valueOf(idCodeValue);

                        queryDispCodeObj = firstEntityManager.createNativeQuery(DispositionQueryConstant.INSERT_DISPOSITION_CODE_DET);
                        queryDispCodeObj.setParameter("dispCode", dispCodDet.getCode());
                        queryDispCodeObj.setParameter("tenantId", tenantId); 

                        queryDispCodeObj.setParameter("dispItem", dispCodDet.getItemName());
                        queryDispCodeObj.setParameter("dispId", dispositionId);
                        queryDispCodeObj.setParameter("dispCodeId", dispCodeId);
//                        queryDispCodeObj.setParameter("tenantId", tenantId);

                        queryDispCodeObj.executeUpdate();
//						logger.info("DispositionCodeDet :: "+queryDispCodeObj);
                    }
                }
                return dispositionId;
            }
        } catch (Exception e) {
            logger.error("Error occured in DispositionDaoImpl::createDispositionDetail" + e);
            return null;
        }

        return status;
    }


    @Override
    @Transactional
    public String updateDispositionDetail(DispositionDetRequest dispositionDetRequest) {
        String status = null;
        String tenantId = TenantContext.getTenantId();
        logger.info("TenantId used for update: " + tenantId);

        try {
            String dispID = dispositionDetRequest.getDispId();
            Query queryObj = firstEntityManager.createNativeQuery(DispositionQueryConstant.UPDATE_DISPOSITION_DET);
            queryObj.setParameter("tenantId", tenantId);
            queryObj.setParameter("dispId", dispID);
            queryObj.setParameter("description", dispositionDetRequest.getDescription());
            logger.info("DispositionCodeDet :: " + queryObj);

            int executeResult = queryObj.executeUpdate();
            if (executeResult > 0) {
                status = "Updated";

                List<DispositionCodeDet> dispCodelist = dispositionDetRequest.getDispCodeDetailsList();

                Query existingIdsQuery = firstEntityManager.createNativeQuery(DispositionQueryConstant.GET_DISPOSITIONID_CODE_DET);
                existingIdsQuery.setParameter("dispId", dispID);
                existingIdsQuery.setParameter("tenantId", tenantId);
                List<String> existingIds = existingIdsQuery.getResultList();

                List<String> incomingIds = new ArrayList<>();

                if (dispCodelist != null && !dispCodelist.isEmpty()) {
                    Query queryDispCodeObj = firstEntityManager.createNativeQuery(DispositionQueryConstant.UPDATE_DISPOSITION_CODE_DET);

                    for (DispositionCodeDet dispCodDet : dispCodelist) {
                        String dispCodeID = dispCodDet.getDispCodeId();

                        if (dispCodeID != null && !dispCodeID.isEmpty()) {
                            incomingIds.add(dispCodeID);
                            queryDispCodeObj.setParameter("dispCode", dispCodDet.getCode());
                            queryDispCodeObj.setParameter("dispItem", dispCodDet.getItemName());
                            queryDispCodeObj.setParameter("dispId", dispID);
                            queryDispCodeObj.setParameter("dispCodeId", dispCodeID);
                            queryDispCodeObj.setParameter("tenantId", tenantId);
                            int executeUpdateResult = queryDispCodeObj.executeUpdate();
                            logger.info("Update DispositionCodeDet :: " + executeUpdateResult);
                        } else {
                            int idCodeValue = getDispCodeId();
                            if (idCodeValue > 9)
                                dispCodeID = "C_" + String.valueOf(idCodeValue);
                            else
                                dispCodeID = "C_0" + String.valueOf(idCodeValue);
                            Query updatequeryDispCodeObj = firstEntityManager.createNativeQuery(DispositionQueryConstant.INSERT_DISPOSITION_CODE_DET);
                            updatequeryDispCodeObj.setParameter("dispCode", dispCodDet.getCode());
                            updatequeryDispCodeObj.setParameter("dispItem", dispCodDet.getItemName());
                            updatequeryDispCodeObj.setParameter("dispId", dispID);
                            updatequeryDispCodeObj.setParameter("dispCodeId", dispCodeID);
                            updatequeryDispCodeObj.setParameter("tenantId", tenantId);
                            updatequeryDispCodeObj.executeUpdate();
                            logger.info("Inserted DispositionCodeDet :: " + updatequeryDispCodeObj);
                        }



                    }
                }

                for (String existingId : existingIds) {
                    if (!incomingIds.contains(existingId)) {
                        Query deleteQuery = firstEntityManager.createNativeQuery(DispositionQueryConstant.DELETE_DISPOSITIONID_CODE_DET);
                        deleteQuery.setParameter("dispCodeId", existingId);
                        deleteQuery.setParameter("dispId", dispID);
                        deleteQuery.setParameter("tenantId", tenantId);
                        deleteQuery.executeUpdate();
                        logger.info("Deleted DispositionCodeDet: " + existingId);
                    }
                }

                return status;
            }
        } catch (Exception e) {
            logger.error("Error occurred while updating disposition details: " + e.getMessage(), e);
        }
        return status;
    }
    @Override
    public boolean validateDisposition(DispositionDetRequest dispositionDetRequest) {
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(DispositionQueryConstant.VALIDATE_DISPOSITION_NAME);
            queryObj.setParameter("tenantId", tenantId); 
            queryObj.setParameter("name", dispositionDetRequest.getDispositionName());
            int result = (int) queryObj.getSingleResult();
            if (result > 0)
                return false;
            else
                return true;
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::validateCampaignName" + e);
            return true;
        }
    }


    @Transactional
    public Integer getDispositionId() {
    	Integer countVal = 0;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(DispositionQueryConstant.GET_DISPOSITION_ID);
            queryObj.setParameter("tenantId", tenantId); 
            Object result = queryObj.getSingleResult();
//            maxVal = (String) queryObj.getSingleResult();
            if (result != null) {
                countVal = ((Number) result).intValue();  // ✅ safe casting
            }
        } catch (Exception e) {
            logger.error("Error occured in DispositionDaoImpl::getDispositionId" + e);
            return 1;
        }
        return countVal + 1;
    }


    @Transactional
    public Integer getDispCodeId() {
        String maxVal;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(DispositionQueryConstant.GET_DISP_CODE_ID);
            queryObj.setParameter("tenantId", tenantId); 
//            maxVal = (String) queryObj.getSingleResult();
            Object result = queryObj.getSingleResult();
             maxVal = (result == null) ? "0" : result.toString();
//            if (maxVal == null || maxVal.isEmpty()) {
//                maxVal = "0";
//            }
        } catch (Exception e) {
            logger.error("Error occured in DispositionDaoImpl::getDispositionId" + e);
            return 1;
        }

        return Integer.valueOf(maxVal) + 1;
    }

}
