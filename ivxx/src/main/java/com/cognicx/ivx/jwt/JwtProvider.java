package com.cognicx.ivx.jwt;

import com.cognicx.ivx.Dto.UserDto;
import com.cognicx.ivx.service.impl.UserPrinciple;
import com.cognicx.ivx.util.UserInfo;
import com.cognicx.ivx.websocket.MyEventListener;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;

@Component
public class JwtProvider {

	private static final Logger logger = LogManager.getLogger(JwtProvider.class);

	@Value("${app.jwtSecret}")
	private String jwtSecret;

	@Value("${app.jwtExpiration}")
	private int jwtExpiration;


	@Autowired
	private TokenBlacklistService tokenBlacklistService;

	@Autowired
	private MyEventListener eventListener;

	@Autowired
	private UserInfo userInfo;

	private Key getSigningKey() {
		byte[] keyBytes = jwtSecret.getBytes(StandardCharsets.UTF_8);
		return Keys.hmacShaKeyFor(keyBytes);  // Ensures correct size
	}

	public String generateJwtToken(Authentication authentication) {

		UserPrinciple userPrincipal = (UserPrinciple) authentication.getPrincipal();

		return Jwts.builder().setId(String.valueOf(userPrincipal.getAutogenUsersId()))
				.setSubject(userPrincipal.getEmployeeId()).claim("UserDetails", userPrincipal).setIssuedAt(new Date())
				.setExpiration(new Date((new Date()).getTime() + jwtExpiration))
				.signWith(getSigningKey(), SignatureAlgorithm.HS512)
				.compact();
	}

	public String getUserNameFromJwtToken(String token) {
		return Jwts.parserBuilder().setSigningKey(getSigningKey()).build().parseClaimsJws(token).getBody().getSubject();

	}

	public UserDetails getUserDetailsFromJwtToken(String token) {
		Claims claims = Jwts.parserBuilder().setSigningKey(getSigningKey()).build().parseClaimsJws(token).getBody();
		LinkedHashMap<?, ?> claimMap = (LinkedHashMap<?, ?>) claims.get("UserDetails");
		UserDto userDto = new UserDto();
		userDto.setAutogenUsersId(new BigInteger(String.valueOf(claimMap.get("autogenUsersId"))));
		userDto.setEmployeeId((String) claimMap.get("employeeId"));
		userDto.setFirstName((String) claimMap.get("firstName"));
		userDto.setLastName((String) claimMap.get("lastName"));
		userDto.setStatus((String) claimMap.get("status"));
		userDto.setEmail((String) claimMap.get("email"));
		userDto.setMobileNumber((String) claimMap.get("mobileNumber"));

		List<GrantedAuthority> authorities1 = new ArrayList<>();
		List<LinkedHashMap<?, ?>> authoritiesMap = (List<LinkedHashMap<?, ?>>) claimMap.get("authorities");
		for (LinkedHashMap<?, ?> string : authoritiesMap) {
			authorities1.add(new SimpleGrantedAuthority((String) string.get("authority")));
		}
		userDto.setAuthorities(authorities1);

		userInfo.setEmployeeId(userDto.getEmployeeId());
		userInfo.setAutogenUsersId(userDto.getAutogenUsersId());
		userInfo.setFirstName(userDto.getFirstName());
		userInfo.setLastName(userDto.getLastName());
		userInfo.setRolesName(userDto.getAuthorities().toString());

		UserDetails userDetails = UserPrinciple.build(new UserDto(userDto));
		return userDetails;
	}

	public boolean validateJwtToken(String authToken) {
		try {
			Jwts.parserBuilder().setSigningKey(getSigningKey()).build().parseClaimsJws(authToken);
			return true;
		} catch (SignatureException e) {
			logger.error("Invalid JWT signature -> Message: {} ", e);
		} catch (MalformedJwtException e) {
			logger.error("Invalid JWT token -> Message: {}", e);
		} catch (ExpiredJwtException e) {
			logger.error("Expired JWT token -> Message: {}", e);
		} catch (UnsupportedJwtException e) {
			logger.error("Unsupported JWT token -> Message: {}", e);
		} catch (IllegalArgumentException e) {
			logger.error("JWT claims string is empty -> Message: {}", e);
		}

		return false;
	}
	public Object[] validateJwtTokenObj(String authToken, HttpServletResponse response) throws IOException {
		Object[] jwtTokenResult = new Object[2];
		String message = "";
		jwtTokenResult[1] = response;
		try {
			Jwts.parserBuilder().setSigningKey(getSigningKey()).build().parseClaimsJws(authToken);
			jwtTokenResult[0] = true;
		} catch (SignatureException e) {
			logger.error("Invalid JWT signature -> Message: {} ", e.getMessage());
			message = "Invalid JWT signature -> Message: {}";
			throw new SignatureException(message);
		} catch (MalformedJwtException e) {
			logger.error("Invalid JWT token -> Message: {}", e.getMessage());
			message = "Invalid JWT token -> Message: {}";
			throw new MalformedJwtException(message);
		} catch (ExpiredJwtException e) {
			logger.error("Expired JWT token -> Message: {}", e.getMessage());
			message = "Expired JWT token -> Message: {}";
			throw new ExpiredJwtException(null, null, message);
		} catch (UnsupportedJwtException e) {
			logger.error("Unsupported JWT token -> Message: {}", e.getMessage());
			message = "Unsupported JWT token -> Message: {}";
			throw new UnsupportedJwtException(message);
		} catch (IllegalArgumentException e) {
			logger.error("JWT claims string is empty -> Message: {}", e.getMessage());
			message = "JWT claims string is empty -> Message: {}";
			throw new IllegalArgumentException(message);
		} catch (AccessDeniedException e) {
			jwtTokenResult[0] = false;
			((HttpServletResponse) response).sendError(HttpServletResponse.SC_FORBIDDEN,
					"Expired JWT token -> Message: {}");
			jwtTokenResult[1] = response;
			logger.error("Expired JWT token -> Message: {}", e.getMessage());
			message = "Expired JWT token -> Message: {}";
			throw new AccessDeniedException(message);
		}

		return jwtTokenResult;
	}

	public void invalidateToken(String authToken) {
		tokenBlacklistService.invalidateToken(authToken);
	}




	public boolean isTokenInvalid(String authToken) {
		return tokenBlacklistService.isTokenInvalid(authToken);
	}
	
	public void alertLoggedMessage(String sessionId) {
		logger.info("In Alert Logged Out Node");
		logger.info("In alertLoggedMessage Session Id : "+sessionId);
		 eventListener.sendTokenExpiryMessage("Token Invalidated / Expired",sessionId);
	}

	public void alertLoggedMessagebyTenantId(String sessionId,String tenantId) {
		logger.info("In Alert Logged Out Node");
		logger.info("In alertLoggedMessage Session Id : "+sessionId +" and TenantId : "+tenantId);
		eventListener.sendTokenExpiryMessage("Token Invalidated / Expired",sessionId,tenantId);
	}

    public String generateRefreshJwtToken(UserPrinciple userPrincipal) {
		logger.info("generateRefreshJwtToken");

		return Jwts.builder().setId(String.valueOf(userPrincipal.getAutogenUsersId()))
				.setSubject(userPrincipal.getEmployeeId()).claim("UserDetails", userPrincipal).setIssuedAt(new Date())
				.setExpiration(new Date((new Date()).getTime() + jwtExpiration))
				.signWith(getSigningKey(), SignatureAlgorithm.HS512)
				.compact();


//		UserDto userDto=new UserDto();
//		userDto.setEmployeeId(userPrinciple.getEmployeeId());
//		return Jwts.builder()
//				//.setId(String.valueOf(userPrincipal.getUserId()))
//				.setSubject(userPrinciple.getEmployeeId()).claim("UserDetails", userDto)
//				.setIssuedAt(new Date())
//				.setExpiration(new Date((new Date()).getTime() + jwtExpiration))
//				.signWith(SignatureAlgorithm.HS512, jwtSecret)
//				.compact();
    }

    public void testQueue() {
		logger.error("Test Queue");
    }

	public void addSession(String username, HttpSession session) {
		tokenBlacklistService.addSession(username,session);
	}

	public void removeSession(String employeeId) {
		tokenBlacklistService.removeSession(employeeId);
	}


	public boolean isexistingsession(String user) {
	 return 	tokenBlacklistService.isexistingsession(user);
	}

	public HttpSession getSession(String username) {
		return tokenBlacklistService.getSession(username);
	}
}