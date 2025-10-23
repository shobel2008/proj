package com.cognicx.ivx.jwt;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;


import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class TokenBlacklistService {
    private Set<String> invalidatedTokens = new HashSet<String>();

    private final ConcurrentHashMap<String, HttpSession> activeSessions = new ConcurrentHashMap<>();

    public void invalidateToken(String token) {
        invalidatedTokens.add(token);
    }

    public boolean isTokenInvalid(String token) {
        return invalidatedTokens.contains(token);
    }

    public void removeSession(String user) {
        activeSessions.remove(user);
    }

    public boolean isexistingsession(String username) {
        return activeSessions.containsKey(username);
    }
    public HttpSession getSession(String username){
        return activeSessions.get(username);
    }

    public void addSession(String username, HttpSession session) {
        activeSessions.put(username,session);
    }
}
