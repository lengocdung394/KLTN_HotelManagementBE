package iuh.fit.se.hotelmanagement_be.config;

import iuh.fit.se.hotelmanagement_be.modular.auth.entities.Account;
import iuh.fit.se.hotelmanagement_be.modular.auth.repositories.AccountRepository;
import iuh.fit.se.hotelmanagement_be.modular.auth.services.impl.JwtService;
import iuh.fit.se.hotelmanagement_be.modular.chat.services.LiveChatService;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

class JwtSecretConfigurationTest {

    @Test
    void socketDecoderAcceptsTokensSignedWithConfiguredSecret() {
        String secret = "test-jwt-secret-with-at-least-32-bytes";
        JwtService jwtService = new JwtService(secret, 60_000);
        SocketIOConfig socketIOConfig = new SocketIOConfig(
                mock(AccountRepository.class),
                mock(LiveChatService.class),
                secret
        );
        Account account = Account.builder()
                .email("admin@example.test")
                .build();

        JwtDecoder decoder = socketIOConfig.jwtDecoder();
        String token = jwtService.generateToken(account);

        assertEquals(account.getEmail(), decoder.decode(token).getSubject());
    }
}
