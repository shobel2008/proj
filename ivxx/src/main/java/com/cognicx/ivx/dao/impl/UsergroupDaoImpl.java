package com.cognicx.ivx.dao.impl;


import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.*;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.cognicx.ivx.Request.TenantContext;
import com.cognicx.ivx.Request.UsergroupDetRequest;
import com.cognicx.ivx.constant.ApplicationConstant;
import com.cognicx.ivx.constant.UsergroupQueryConstant;
import com.cognicx.ivx.dao.UsergroupDao;


@Repository("UsergroupDao")
@Transactional
public class UsergroupDaoImpl implements UsergroupDao {
    private static final Logger logger = LogManager.getLogger(UsergroupDaoImpl.class);

    @PersistenceContext(unitName = ApplicationConstant.FIRST_PERSISTENCE_UNIT_NAME)
    public EntityManager firstEntityManager;


    @Override
    @Transactional
    public List<Object[]> getUsergroupDet() {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId();
        try {
            Query queryObj = firstEntityManager.createNativeQuery(UsergroupQueryConstant.GET_USERGROUP_DET);
            queryObj.setParameter("tenantId", tenantId);
            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occured in UsergroupDaoImpl::getUsergroupDet" + e);
            return resultList;
        }

        return resultList;
    }


    @Override
    @Transactional
    public boolean updateUsergroup(UsergroupDetRequest usergroupDetRequest) throws Exception {
        boolean isupdated;
        int insertVal;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(UsergroupQueryConstant.UPDATE_USERGROUP_DET);
            queryObj.setParameter("groupId", usergroupDetRequest.getUsergroupId());
            queryObj.setParameter("usergroupName", usergroupDetRequest.getUsergroupName());
            queryObj.setParameter("usergroupDesc", usergroupDetRequest.getUsergroupDesc());
            queryObj.setParameter("usergroupType", usergroupDetRequest.getUsergroupType());
            queryObj.setParameter("tenantId", tenantId);


            insertVal = queryObj.executeUpdate();
            if (insertVal > 0) {
                //	isupdated = updateCampaignWeek(usergroupDetRequest);
                //	if (isupdated)
                return true;
            }
        } catch (Exception e) {
            logger.error("Error occured in UsergroupDaoImpl::updateUsergroup" + e);
            return false;
        }

        return false;

    }


    @Override
    @Transactional
    public String createUsergroup(UsergroupDetRequest usergroupDetRequest) throws Exception {
        int insertVal;
        String usergroupId = null;
        String tenantId = TenantContext.getTenantId();

        try {
            int idValue = usergroupId();
            if (idValue > 9)
                usergroupId = "U_" + String.valueOf(idValue);
            else
                usergroupId = "U_0" + String.valueOf(idValue);
            Query queryObj = firstEntityManager.createNativeQuery(UsergroupQueryConstant.INSERT_USERGROUP_DET);
            queryObj.setParameter("groupId", usergroupId);
            queryObj.setParameter("usergroupName", usergroupDetRequest.getUsergroupName());
            queryObj.setParameter("usergroupDesc", usergroupDetRequest.getUsergroupDesc());
            queryObj.setParameter("usergroupType", usergroupDetRequest.getUsergroupType());
            queryObj.setParameter("tenantId", tenantId);

            insertVal = queryObj.executeUpdate();
            if (insertVal > 0) {
                usergroupDetRequest.setUsergroupId(usergroupId);
                return usergroupId;
            }
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in UsergroupDaoImpl::createUsergroup" + str.toString());
            return null;
        }

        return null;
    }

    @Override
    @Transactional
    public List<Object[]> getUsergroupDetbyType(String type) {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(UsergroupQueryConstant.GET_USERGROUP_DET_BY_TYPE);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("usergroupType", type);
            resultList = queryObj.getResultList();
            if (resultList.isEmpty()) {
                return new ArrayList<>();
            }
        } catch (Exception e) {
            logger.error("Error occured in UsergroupDaoImpl::getUsergroupDetbyType" + e);
            return resultList;
        }

        return resultList;
    }

    @Override
    @Transactional
    public boolean validateUserGroup(UsergroupDetRequest usergroupDetRequest) {
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(UsergroupQueryConstant.VALIDATE_GROUP_NAME);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("name", usergroupDetRequest.getUsergroupName());
            int result = (int) queryObj.getSingleResult();
            if (result > 0)
                return false;
            else
                return true;
        } catch (Exception e) {
            logger.error("Error occured in usergroupDaoImpl::validateUserGroup" + e);
            return true;
        }
    }

    private Integer usergroupId() {
        String maxVal;
        
        try {
            Query queryObj = firstEntityManager.createNativeQuery(UsergroupQueryConstant.GET_USERGROUP_ID);
            maxVal = (String) queryObj.getSingleResult();
            if (maxVal == null || maxVal.isEmpty()) {
                maxVal = "0";
            }
        } catch (Exception e) {
            logger.error("Error occured in UsergroupDaoImpl::usergroupId" + e);
            return 1;
        }

        return Integer.valueOf(maxVal) + 1;
    }

}
