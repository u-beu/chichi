package com.example.chichi.config.auth;

import com.example.chichi.domain.song.service.SongService;
import com.example.chichi.domain.user.entity.RoleType;
import com.example.chichi.domain.user.entity.User;
import com.example.chichi.domain.user.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;

import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
public class CustomOAuth2UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private SongService songService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private OAuth2UserService<OAuth2UserRequest, OAuth2User> delegate;

    @InjectMocks
    private CustomOAuth2UserService customOAuth2UserService;

    /**
     * [목적] Discord OAuth2 사용자 정보를 기반으로 PrincipalDetails가 생성되는지 확인한다.
     *
     * [검증]
     * 1. 결과가 PrincipalDetails 타입이다.
     * 2. discord_id, email, username 속성이 Discord 응답 및 DB 사용자와 일치한다.
     */
    @Test
    @DisplayName("Discord 로그인 시 사용자 정보로 PrincipalDetails를 생성한다.")
    void loadUser() {
        long discordId = 1L;
        String email = "test@gmail.com";
        String username = "test-username";
        String pin = "saved-pin";
        User user = User.builder()
                .discordId(discordId)
                .pin(pin)
                .roleTypes(new HashSet<>(Set.of(RoleType.USER)))
                .build();

        // 디스코드가 제공해준 데이터
        Map<String, Object> mockOAuth2Attributes = Map.of(
                "id", discordId,
                "email", email,
                "username", username
        );

        OAuth2User mockOAuth2User = new DefaultOAuth2User(
                null,
                mockOAuth2Attributes,
                "id"
        );

        OAuth2AccessToken accessToken = new OAuth2AccessToken(
                OAuth2AccessToken.TokenType.BEARER,
                "test-access-token",
                Instant.now(),
                Instant.now().plusSeconds(3600)
        );

        ClientRegistration clientRegistration = ClientRegistration.withRegistrationId("discord")
                .clientId("test-client-id")
                .clientSecret("test-client-secret")
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("http://localhost/login/oauth2/code/discord")
                .scope("identify", "email")
                .authorizationUri("https://discord.com/api/oauth2/authorize")
                .tokenUri("https://discord.com/api/oauth2/token")
                .userInfoUri("https://discord.com/api/users/@me")
                .userNameAttributeName("id")
                .clientName("Discord")
                .build();

        OAuth2UserRequest userRequest = new OAuth2UserRequest(clientRegistration, accessToken);

        given(delegate.loadUser(eq(userRequest))).willReturn(mockOAuth2User);
        given(userRepository.findByDiscordId(eq(discordId))).willReturn(Optional.of(user));

        OAuth2User result = customOAuth2UserService.loadUser(userRequest);

        assertThat(result).isInstanceOf(PrincipalDetails.class);
        assertThat(Optional.ofNullable(result.getAttribute("discord_id")).get()).isEqualTo(discordId);
        assertThat(Optional.ofNullable(result.getAttribute("email")).get()).isEqualTo(email);
        assertThat(Optional.ofNullable(result.getAttribute("username")).get()).isEqualTo(username);
    }

    /**
     * [목적] 신규 가입 시 같은 discordId의 비회원 임시 재생 기록 이전이 요청되고, 이전에 실패해도 로그인은 계속되는지 확인한다.
     *
     * [검증]
     * 1. 신규 회원 저장 후 migrateGuestRecentPlayedSongs가 discordId, 신규 userId로 호출된다.
     * 2. 이전 중 예외가 발생해도 PrincipalDetails가 반환된다.
     */
    @Test
    @DisplayName("신규 가입 시 비회원 재생 기록을 이전하며, 이전 실패해도 로그인은 계속된다.")
    void loadUser_newUser_migrateGuestHistory() {
        long discordId = 1L;
        Map<String, Object> attrs = Map.of("id", discordId, "email", "a@b.c", "username", "name");
        OAuth2User mockOAuth2User = new DefaultOAuth2User(null, attrs, "id");
        OAuth2AccessToken accessToken = new OAuth2AccessToken(
                OAuth2AccessToken.TokenType.BEARER, "t", Instant.now(), Instant.now().plusSeconds(3600));
        ClientRegistration clientRegistration = ClientRegistration.withRegistrationId("discord")
                .clientId("id")
                .clientSecret("secret")
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("http://localhost/login/oauth2/code/discord")
                .scope("identify", "email")
                .authorizationUri("https://discord.com/api/oauth2/authorize")
                .tokenUri("https://discord.com/api/oauth2/token")
                .userInfoUri("https://discord.com/api/users/@me")
                .userNameAttributeName("id")
                .clientName("Discord")
                .build();
        OAuth2UserRequest userRequest = new OAuth2UserRequest(clientRegistration, accessToken);

        User savedUser = User.builder()
                .discordId(discordId)
                .pin("pin")
                .roleTypes(new HashSet<>(Set.of(RoleType.GUEST)))
                .build();
        ReflectionTestUtils.setField(savedUser, "id", 10L);

        given(delegate.loadUser(eq(userRequest))).willReturn(mockOAuth2User);
        given(userRepository.findByDiscordId(eq(discordId))).willReturn(Optional.empty());
        given(passwordEncoder.encode(any())).willReturn("encoded");
        given(userRepository.save(any(User.class))).willReturn(savedUser);
        willThrow(new RuntimeException("redis down"))
                .given(songService).migrateGuestRecentPlayedSongs(eq(discordId), eq(10L));

        OAuth2User result = customOAuth2UserService.loadUser(userRequest);

        verify(songService).migrateGuestRecentPlayedSongs(eq(discordId), eq(10L));
        assertThat(result).isInstanceOf(PrincipalDetails.class);
    }
}
