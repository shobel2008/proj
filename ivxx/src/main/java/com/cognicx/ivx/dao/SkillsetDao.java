package com.cognicx.ivx.dao;

import java.util.List;

import com.cognicx.ivx.Request.SkillsetRequest;

public interface SkillsetDao {
	String createSkillset(SkillsetRequest skillSetRequest) throws Exception;

	List<Object[]> getSkillsetDetail();

	boolean updateSkillset(SkillsetRequest skillSetRequest) throws Exception;

    boolean validateVDNQueueId(SkillsetRequest skillsetRequest);

    boolean createQueuebySkillSet(SkillsetRequest skillsetRequest, String campaignId);

	boolean updateQueuebySkillSet(SkillsetRequest skillsetRequest);

	List<Object[]> getSkillsetNameList();

    boolean validateSkillsetName(SkillsetRequest skillsetRequest);
    //boolean validateCampaignName(SkillsetRequest skillSetRequest);
}
