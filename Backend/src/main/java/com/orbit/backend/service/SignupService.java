package com.orbit.backend.service;

import com.orbit.backend.dto.SignupRequest;
import com.orbit.backend.dto.SignupResponse;
import com.orbit.backend.entity.User;
import com.orbit.backend.exception.AccountAlreadyExistsException;
import com.orbit.backend.repository.UserRepository;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service
public class SignupService {

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;

	public SignupService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
	}

	/** Create an account with a hashed password and unique identifiers. */
	@Transactional
	public SignupResponse signup(SignupRequest request) {
		String email = request.email().toLowerCase(Locale.ROOT);
		String username = request.username();

		if (userRepository.existsByEmailIgnoreCase(email)
				|| userRepository.existsByUsernameIgnoreCase(username)) {
			throw new AccountAlreadyExistsException();
		}

		User user = new User(email, username, passwordEncoder.encode(request.password()));
		try {
			User savedUser = userRepository.saveAndFlush(user);
			return new SignupResponse(savedUser.getId(), savedUser.getEmail(), savedUser.getUsername(), savedUser.getCreatedAt());
		}
		catch (DataIntegrityViolationException exception) {
			// The database's unique indexes handle two simultaneous signups for the same identifier.
			throw new AccountAlreadyExistsException();
		}
	}
}
