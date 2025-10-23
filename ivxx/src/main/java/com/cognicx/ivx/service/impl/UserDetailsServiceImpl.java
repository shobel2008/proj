package com.cognicx.ivx.service.impl;

import java.util.ArrayList;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.cognicx.ivx.constant.ApplicationConstant;
import com.cognicx.ivx.dao.RolesDAO;
import com.cognicx.ivx.dao.UserDAO;
import com.cognicx.ivx.dao.UserManagementDao;
import com.cognicx.ivx.model.Roles;
import com.cognicx.ivx.Dto.UserDto;

@Service
public class UserDetailsServiceImpl implements UserDetailsService {

	@Autowired
	UserDAO userDAO;

	@Autowired
	UserManagementDao userManageDAO;
	
	@Autowired
	RolesDAO rolesDAO;

	private static final Logger logger = LogManager.getLogger(UserDetailsServiceImpl.class);

	@Override
	public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
		UserDto userDto = null;
		try {
			logger.info("Invoking User Name Password DAO");
			userDto = userManageDAO.findByUsername(username)
					.orElseThrow(() -> new UsernameNotFoundException(ApplicationConstant.USERNAMENOTFOUNDEXCEPTION));
		} catch (Exception e) {
			logger.error("Exception::UserDetailsServiceImpl.Class:loadUserByUsername()", e);
		}

		if (userDto == null || userDto.getAutogenUsersId() == null) {
			throw new UsernameNotFoundException(ApplicationConstant.USERNAMENOTFOUNDEXCEPTION);
		}
		if ("BLOCKED".equalsIgnoreCase(userDto.getStatus())) {
			throw new LockedException("Your account is blocked. Please contact the system administrator.");
		} else if ("INACTIVE".equalsIgnoreCase(userDto.getStatus())) {
			throw new DisabledException("Your account is inactive. Please contact the system administrator.");
		} else if ("NEW".equalsIgnoreCase(userDto.getStatus())) {
			UserDto userDtoUpdate = new UserDto();
			userDtoUpdate.setAutogenUsersId(userDto.getAutogenUsersId());
			userDtoUpdate.setStatus("ACTIVE");
			userDtoUpdate.setUpdatedBy(userDto.getEmployeeId());
			try {
				userDAO.UpdateUserStatus(userDtoUpdate);
			} catch (Exception e) {
				logger.error("Exception::UserDetailsServiceImpl.Class:loadUserByUsername-1()", e);
			}
		}
		
		logger.debug("User DTO Object :"+userDto.toString());

		userDto.setAuthorities(getAuthorities(userDto.getRoles()));
		return UserPrinciple.build(new UserDto(userDto));
	}

	public UserPrinciple loadUserDetailByUsername(String username) throws UsernameNotFoundException {
		UserDto userDto = null;
		try {
			userDto = userDAO.findByUsername(username)
					.orElseThrow(() -> new UsernameNotFoundException(ApplicationConstant.USERNAMENOTFOUNDEXCEPTION));
		} catch (Exception e) {
			logger.error("Exception::UserDetailsServiceImpl.Class:loadUserDetailByUsername()", e);
		}
		if (userDto == null || userDto.getAutogenUsersId() == null) {
			throw new UsernameNotFoundException(ApplicationConstant.USERNAMENOTFOUNDEXCEPTION);
		} else if ("INACTIVE".equalsIgnoreCase(userDto.getStatus())) {
			throw new DisabledException("Your account is inactive. Please contact the system administrator.");
		} else if ("ACTIVE".equalsIgnoreCase(userDto.getStatus())) {
			UserDto userDtoUpdate = new UserDto();
			userDtoUpdate.setAutogenUsersId(userDto.getAutogenUsersId());
			try {
//				userDAO.UpdateUserStatus(userDtoUpdate);
			} catch (Exception e) {
				logger.error("Exception::UserDetailsServiceImpl.Class:loadUserDetailByUsername1()", e);
			}
		}

		logger.debug("Returned UserDTO for the username :"+username+" :: "+userDto);
		userDto.setAuthorities(getAuthorities(userDto.getRoles()));
		return UserPrinciple.build(new UserDto(userDto));
	}

	public Boolean existsByUsername(String username) throws Exception {
		return userDAO.isUserIdExists(username);
	}

	public Boolean existsByApprovedUsername(String username) throws Exception {
		return userDAO.existsByUsername(username);
	}

	public Boolean existsByEmail(String email) throws Exception {
		return userDAO.existsByEmail(email);
	}

	public Collection<? extends GrantedAuthority> getAuthorities(Set<Roles> privileges) {

		return getGrantedAuthorities(privileges);
	}

	private List<GrantedAuthority> getGrantedAuthorities(Set<Roles> privileges) {
		List<GrantedAuthority> authorities = new ArrayList<>();
		for (Roles privilege : privileges) {
			authorities.add(new SimpleGrantedAuthority(privilege.getRolesName()));
		}
		return authorities;
	}

}
