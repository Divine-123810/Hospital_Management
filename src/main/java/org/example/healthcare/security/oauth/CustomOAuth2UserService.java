package org.example.healthcare.security.oauth;

import lombok.RequiredArgsConstructor;
import org.example.healthcare.security.AuthenticatedUser;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.example.healthcare.security.oauth.OAuth2AccountService.GoogleUserInfo;

@Service
@RequiredArgsConstructor
public class CustomOAuth2UserService extends DefaultOAuth2UserService {

    private final OAuth2AccountService accountService;

    @Override
    public OAuth2User loadUser(OAuth2UserRequest userRequest) throws OAuth2AuthenticationException {
        String registrationId = userRequest.getClientRegistration().getRegistrationId();
        if (!"google".equalsIgnoreCase(registrationId)) {
            String message = "Login provider '" + registrationId + "' is not supported";
            throw new OAuth2AuthenticationException(new OAuth2Error("unsupported_provider", message, null), message);
        }
        OAuth2User googleUser = super.loadUser(userRequest);
        AuthenticatedUser user = accountService.loginWithGoogle(GoogleUserInfo.from(googleUser.getAttributes()));
        return user.withAttributes(googleUser.getAttributes());
    }
}
