package com.chatnest.chat.service;

import com.chatnest.chat.config.AuthProperties;
import com.chatnest.chat.exception.TooManyAttemptsException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class LoginAttemptLimiter {

    private record State(int fails, Instant lastAt, Instant lockedUntil){}

    private final Map<String, State> states = new ConcurrentHashMap<>();
    private final AuthProperties authProperties;

    public LoginAttemptLimiter(AuthProperties authProperties) {
        this.authProperties = authProperties;
    }

    // đang bị khóa
    public void check(String key){
        State state = states.get(key);
        if(state != null && state.lockedUntil() != null &&Instant.now().isBefore(state.lockedUntil())){
            throw new TooManyAttemptsException();
        }
    }

    public void recordFailure(String key){
        Instant now = Instant.now();
        states.compute(key, (k, s)-> {
            int fails = (s == null ? 0 : s.fails())+1;
            if(fails >= authProperties.maxFailedAttempts()){
                return new State(0, now, now.plus((Duration.ofMinutes(authProperties.lockMinutes()))));
            }
            return new State(fails, now, null);
        });
    }

    public void recordSuccess(String key){
        states.remove(key);
    }

    // Dọn bản ghi cũ
    @Scheduled(fixedDelay = 600_000)
    public void cleanup() {
        Instant limit = Instant.now().minus(Duration.ofMinutes(authProperties.lockMinutes()*2L));
        states.values().removeIf(s-> s.lastAt().isBefore(limit));
    }
}
