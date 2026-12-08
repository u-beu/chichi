package com.example.chichi.domain.user.service;

import com.example.chichi.config.auth.CookieUtils;
import com.example.chichi.config.auth.TokenService;
import com.example.chichi.global.exception.ApiException;
import com.example.chichi.domain.user.entity.RoleType;
import com.example.chichi.domain.user.entity.User;
import com.example.chichi.domain.user.repository.UserRepository;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.example.chichi.global.exception.ExceptionType.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    public boolean isGuest(Authentication authentication) {
        return RoleType.toListRoleString(authentication.getAuthorities())
                .contains(RoleType.GUEST.getAuthority());
    }

    @Transactional
    public User register(long userId, String pin) {
        User user = userRepository.findById(userId).orElseThrow(() -> new ApiException(USER_NOT_FOUND));

        user.addRole(RoleType.USER);
        user.removeRole(RoleType.GUEST);

        user.updatePin(passwordEncoder.encode(pin));
        return user;
    }

    public void reissueTokensAfterUserRegister(User user, Map<String, Object> claims, String accessToken, HttpServletResponse response) {
        tokenService.saveTokenBlackList(accessToken);

        long discordId = Long.parseLong(String.valueOf(claims.get("discord_id")));
        String username = String.valueOf(claims.get("username"));
        String email = String.valueOf(claims.get("email"));
        List<String> roles = user.getRoleTypes().stream()
                .map(RoleType::getAuthority)
                .toList();

        String newAccessToken = tokenService.createAccessToken(discordId, email, username, roles);
        String refreshToken = tokenService.createRefreshToken(discordId, email, username, roles);
        tokenService.saveRefreshToken(String.valueOf(discordId), refreshToken);

        CookieUtils.addCookie(response, "accessToken", newAccessToken, RoleType.USER);
        CookieUtils.addCookie(response, "refreshToken", refreshToken, RoleType.USER);
    }

    @Transactional
    public void changePin(long userId, String currentPin, String newPin) {
        User user = userRepository.findById(userId).orElseThrow(() -> new ApiException(USER_NOT_FOUND));
        String savedPin = user.getPin();
        if (passwordEncoder.matches(currentPin, savedPin)) {
            user.updatePin(passwordEncoder.encode(newPin));
        } else {
            throw new ApiException(CURRENT_PIN_MISMATCH);
        }
    }

    public void logout(long discordId, String accessToken, HttpServletResponse response) {
        tokenService.saveTokenBlackList(accessToken);
        tokenService.deleteRefreshToken(String.valueOf(discordId));
        CookieUtils.deleteCookie(response, "refreshToken");
    }

    public long getUserByDiscordId(long discordId) {
        return userRepository.findByDiscordId(discordId)
                .orElseThrow(() -> new ApiException(USER_NOT_FOUND))
                .getId();
    }

    public Optional<Long> findUserIdByDiscordId(long discordId) {
        return userRepository.findByDiscordId(discordId)
                .map(User::getId);
    }
}
