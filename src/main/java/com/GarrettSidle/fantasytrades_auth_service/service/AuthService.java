package com.garrettsidle.fantasytrades_auth_service.service;

import com.garrettsidle.fantasytrades_auth_service.model.User;
import com.garrettsidle.fantasytrades_auth_service.repo.UserRepository;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.security.crypto.bcrypt.BCrypt;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

@Service
public class AuthService {
  private final UserRepository userRepository;
  private final StringRedisTemplate redisTemplate;
  private final BCryptPasswordEncoder bCryptPasswordEncoder = new BCryptPasswordEncoder();

  // session TTL
  private final Duration sessionTtl = Duration.ofHours(2);

  public AuthService(UserRepository userRepository, StringRedisTemplate redisTemplate) {
    this.userRepository = userRepository;
    this.redisTemplate = redisTemplate;
  }

    public User register(String username, String password, String firstName, String lastName) {
    if (userRepository.findByUsername(username).isPresent()) {
      throw new IllegalArgumentException("Username already exists");
    }

    User user = new User();
    user.setUsername(username);
    // Always hash passwords on the server side for security
    user.setPasswordHash(bCryptPasswordEncoder.encode(password));
      user.setFirstName(firstName);
      user.setLastName(lastName);
    return userRepository.save(user);
  }

  public Optional<String> authenticate(String username, String passwordOrHash, boolean clientHashed) {
    Optional<User> uOpt = userRepository.findByUsername(username);
    if (uOpt.isEmpty()) return Optional.empty();
    User user = uOpt.get();

    boolean ok;
    if (clientHashed) {
      // Only safe if client used exactly same hashing protocol/salt as stored — usually NOT recommended.
      ok = user.getPasswordHash().equals(passwordOrHash);
    } else {
      // treat passwordOrHash as plain password, verify against stored BCrypt hash
      ok = bCryptPasswordEncoder.matches(passwordOrHash, user.getPasswordHash());
    }

    if (!ok) return Optional.empty();

    String sessionId = UUID.randomUUID().toString();
    // Store minimal session data in Redis. Key: "session:{sessionId}" -> userId
    String key = "session:" + sessionId;
    redisTemplate.opsForValue().set(key, user.getId().toString(), sessionTtl);
    return Optional.of(sessionId);
  }

  public boolean logout(String sessionId) {
    String key = "session:" + sessionId;
    Boolean deleted = redisTemplate.delete(key);
    return Boolean.TRUE.equals(deleted);
  }

  public boolean validateSession(String sessionId) {
    String key = "session:" + sessionId;
    return Boolean.TRUE.equals(redisTemplate.hasKey(key));
  }

  public Optional<User> getUserProfileBySession(String sessionId) {
    String key = "session:" + sessionId;
    String userId = redisTemplate.opsForValue().get(key);
    if (userId == null) return Optional.empty();
    
    try {
      UUID userUuid = UUID.fromString(userId);
      return userRepository.findById(userUuid);
    } catch (IllegalArgumentException e) {
      return Optional.empty();
    }
  }

  public Optional<User> getUserProfileById(String userId) {
    try {
      UUID userUuid = UUID.fromString(userId);
      return userRepository.findById(userUuid);
    } catch (IllegalArgumentException e) {
      return Optional.empty();
    }
  }

  // optional helper to verify session quickly
  public Optional<String> getUserIdForSession(String sessionId) {
    String key = "session:" + sessionId;
    String userId = redisTemplate.opsForValue().get(key);
    return Optional.ofNullable(userId);
  }
}
