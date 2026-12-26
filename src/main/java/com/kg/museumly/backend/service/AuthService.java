package com.kg.museumly.backend.service;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.kg.museumly.backend.dtos.LoginResult;
import com.kg.museumly.backend.dtos.RefreshResponse;
import com.kg.museumly.backend.entity.User;
import com.kg.museumly.backend.exception.ApiException;
import com.kg.museumly.backend.security.google.GoogleTokenVerifier;
import com.kg.museumly.backend.security.jwt.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class AuthService {

    private final GoogleTokenVerifier googleTokenVerifier;
    private final UserService userService;
    private final JwtService jwtService;
    private final SessionService sessionService;
    public AuthService(GoogleTokenVerifier googleTokenVerifier, UserService userService, JwtService jwtService, SessionService sessionService) {
        this.googleTokenVerifier = googleTokenVerifier;
        this.userService = userService;
        this.jwtService = jwtService;
        this.sessionService = sessionService;
    }

    public LoginResult loginWithGoogle(String idToken)
    {
        GoogleIdToken.Payload payload = googleTokenVerifier.verify(idToken);
        String googleSub = payload.getSubject();
        String email = payload.getEmail();
        // Optional Google claims: null when the account doesn't share them.
        String displayName = (String) payload.get("name");
        String pictureUrl = (String) payload.get("picture");
        User user = userService.findOrCreateByGoogleSub(googleSub, email, displayName, pictureUrl);
        SessionService.NewRefreshToken refresh = sessionService.openSession(user.getId(), displayName, pictureUrl);
        String accessToken = jwtService.issueToken(user.getId());

        return new LoginResult(
            accessToken,
                refresh.rawToken(),
                refresh.expiresAt(),
                googleSub
        );
    }

    // Not @Transactional: rotate() must commit before we throw or issue the JWT.
    public RefreshResponse refresh(String refreshToken)
    {
        Optional<SessionService.RotatedSession> rotatedSession = sessionService.rotate(refreshToken);
        if(rotatedSession.isEmpty())
        {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_REFRESH_TOKEN", "Sign in again");
        }
        SessionService.RotatedSession session = rotatedSession.get();
        String accessToken = jwtService.issueToken(session.userId());
        return new RefreshResponse(
                accessToken,
                session.newRefreshToken().rawToken(),
                session.newRefreshToken().expiresAt()
        );
    }

    public void logout(String refreshToken)
    {
        sessionService.endSession(refreshToken);
    }
}
