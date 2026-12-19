package com.orbit.backend.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.util.Base64;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
@Configuration
public class JwtConfiguration {

	@Bean
	SecretKey jwtSecretKey(@Value("${orbit.security.jwt.secret:}") String encodedSecret) {
		if (encodedSecret.isBlank()) {
			throw new IllegalStateException("Set ORBIT_JWT_SECRET to a base64-encoded secret of at least 32 random bytes.");
		}

		byte[] secret;
		try {
			secret = Base64.getDecoder().decode(encodedSecret);
		}
		catch (IllegalArgumentException exception) {
			throw new IllegalStateException("ORBIT_JWT_SECRET must be valid base64.", exception);
		}
		if (secret.length < 32) {
			throw new IllegalStateException("ORBIT_JWT_SECRET must decode to at least 32 bytes.");
		}
		return new SecretKeySpec(secret, "HmacSHA256");
	}

	@Bean
	JwtEncoder jwtEncoder(SecretKey jwtSecretKey) {
		return new NimbusJwtEncoder(new ImmutableSecret<>(jwtSecretKey));
	}

	@Bean
	JwtDecoder jwtDecoder(
			SecretKey jwtSecretKey,
			@Value("${orbit.security.jwt.issuer}") String issuer,
			@Value("${orbit.security.jwt.audience}") String audience) {
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtSecretKey)
				.macAlgorithm(MacAlgorithm.HS256)
				.build();
		OAuth2TokenValidator<Jwt> defaults = JwtValidators.createDefaultWithIssuer(issuer);
		OAuth2TokenValidator<Jwt> audienceValidator = jwt -> jwt.getAudience().contains(audience)
				? OAuth2TokenValidatorResult.success()
				: OAuth2TokenValidatorResult.failure(new org.springframework.security.oauth2.core.OAuth2Error(
						"invalid_token", "Required audience is missing.", null));
		decoder.setJwtValidator(jwt -> {
			OAuth2TokenValidatorResult defaultResult = defaults.validate(jwt);
			return defaultResult.hasErrors() ? defaultResult : audienceValidator.validate(jwt);
		});
		return decoder;
	}
}
