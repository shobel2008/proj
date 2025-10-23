package com.cognicx.ivx.dao;

import java.math.BigInteger;

import java.util.List;
import java.util.Optional;

import com.cognicx.ivx.model.Roles;

public interface RolesDAO {
	
	Optional<Roles> findByName(String roleName);
	
	public List<Object[]> getUserRoles(int userId);
	
	public String getRoleById(BigInteger roleId) throws Exception;
	
	public List<Object[]> getRoles() throws Exception;
	public List<Object[]> getGroupRoles() throws Exception;

}
