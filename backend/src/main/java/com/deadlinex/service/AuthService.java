package com.deadlinex.service;

import com.deadlinex.config.JwtUtil;
import com.deadlinex.dto.*;
import com.deadlinex.exception.BadRequestException;
import com.deadlinex.exception.ResourceNotFoundException;
import com.deadlinex.model.EmailOtp;
import com.deadlinex.model.RefreshToken;
import com.deadlinex.model.StudyAvailability;
import com.deadlinex.model.User;
import com.deadlinex.repository.EmailOtpRepository;
import com.deadlinex.repository.RefreshTokenRepository;
import com.deadlinex.repository.StudyAvailabilityRepository;
import com.deadlinex.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final StudyAvailabilityRepository availabilityRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final EmailOtpRepository emailOtpRepository;
    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtUtil jwtUtil;
    private final long refreshExpirationMs;
    private final boolean requireEmailOtp;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthService(UserRepository userRepository,
                       StudyAvailabilityRepository availabilityRepository,
                       RefreshTokenRepository refreshTokenRepository,
                       EmailOtpRepository emailOtpRepository,
                       EmailService emailService,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       JwtUtil jwtUtil,
                       @Value("${app.jwt.refresh-expiration-ms:604800000}") long refreshExpirationMs,
                       @Value("${app.auth.require-email-otp:true}") boolean requireEmailOtp) {
        this.userRepository = userRepository;
        this.availabilityRepository = availabilityRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.emailOtpRepository = emailOtpRepository;
        this.emailService = emailService;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtUtil = jwtUtil;
        this.refreshExpirationMs = refreshExpirationMs;
        this.requireEmailOtp = requireEmailOtp;
    }

    @Transactional
    public AuthSessionResult register(RegisterRequest request) {
        if (!request.password().equals(request.confirmPassword())) {
            throw new BadRequestException("Password and confirm password do not match");
        }
        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new BadRequestException("An account with this email already exists");
        }

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setCollegeName(request.collegeName() != null ? request.collegeName().trim() : null);
        user.setDailyStudyHours(4.0);
        user.setThemePreference("dark");
        user.setWhatsappEnabled(false);

        User saved = userRepository.save(user);
        initializeDefaultAvailability(saved);

        return createSessionResult(saved);
    }

    @Transactional
    public AuthSessionResult login(LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(normalizedEmail, request.password())
        );

        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!requireEmailOtp) {
            return createSessionResult(user);
        }

        emailOtpRepository.invalidateActiveForUser(user.getId());
        String otpCode = String.format("%06d", secureRandom.nextInt(1_000_000));

        EmailOtp otpEntity = new EmailOtp();
        otpEntity.setUser(user);
        otpEntity.setCodeHash(sha256(otpCode));
        otpEntity.setExpiresAt(LocalDateTime.now().plusMinutes(10));
        otpEntity.setUsed(false);
        emailOtpRepository.save(otpEntity);

        emailService.sendLoginOtpEmail(user.getEmail(), user.getFullName(), otpCode);

        String devOtp = emailService.isMailEnabled() ? null : otpCode;
        String msg = emailService.isMailEnabled()
                ? "A 6-digit verification code has been sent to " + user.getEmail()
                : "SMTP is disabled in local mode. Use the verification code shown below (or configure SMTP in application.properties).";

        AuthResponse pendingResponse = new AuthResponse(null, null, true, msg, devOtp);
        return new AuthSessionResult(pendingResponse, null, null);
    }

    @Transactional
    public AuthSessionResult verifyLoginOtp(VerifyOtpRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new BadCredentialsException("Invalid verification request"));

        EmailOtp latest = emailOtpRepository.findTopByUserIdAndUsedFalseOrderByCreatedAtDesc(user.getId())
                .orElseThrow(() -> new BadRequestException("No active verification code found. Please log in again."));

        if (latest.getExpiresAt().isBefore(LocalDateTime.now())) {
            latest.setUsed(true);
            emailOtpRepository.save(latest);
            throw new BadRequestException("Verification code expired. Please log in again.");
        }

        if (!latest.getCodeHash().equals(sha256(request.otp().trim()))) {
            throw new BadRequestException("Invalid verification code. Please check your email and try again.");
        }

        latest.setUsed(true);
        emailOtpRepository.save(latest);

        return createSessionResult(user);
    }

    @Transactional
    public AuthSessionResult refreshSession(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new BadCredentialsException("Refresh token missing");
        }
        String hash = sha256(rawRefreshToken);
        RefreshToken existing = refreshTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new BadCredentialsException("Invalid refresh token"));

        if (Boolean.TRUE.equals(existing.getRevoked())) {
            refreshTokenRepository.revokeAllForUser(existing.getUser().getId());
            throw new BadCredentialsException("Refresh token has been revoked");
        }
        if (existing.getExpiresAt().isBefore(LocalDateTime.now())) {
            existing.setRevoked(true);
            refreshTokenRepository.save(existing);
            throw new BadCredentialsException("Refresh token expired");
        }

        existing.setRevoked(true);
        refreshTokenRepository.save(existing);

        return createSessionResult(existing.getUser());
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        refreshTokenRepository.findByTokenHash(sha256(rawRefreshToken)).ifPresent(rt -> {
            rt.setRevoked(true);
            refreshTokenRepository.save(rt);
        });
    }

    public User getAuthenticatedUser(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            throw new BadRequestException("No authenticated user found");
        }
        return userRepository.findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    public UserProfileDto getProfile(Authentication authentication) {
        return toProfileDto(getAuthenticatedUser(authentication));
    }

    @Transactional
    public UserProfileDto updateProfile(Authentication authentication, UpdateProfileRequest request) {
        User user = getAuthenticatedUser(authentication);
        user.setFullName(request.fullName().trim());
        user.setCollegeName(request.collegeName() != null ? request.collegeName().trim() : null);
        user.setDailyStudyHours(request.dailyStudyHours());
        if (request.themePreference() != null) {
            user.setThemePreference(request.themePreference());
        }
        if (request.whatsappNumber() != null) {
            String trimmed = request.whatsappNumber().trim();
            user.setWhatsappNumber(trimmed.isEmpty() ? null : trimmed);
        }
        if (request.whatsappEnabled() != null) {
            user.setWhatsappEnabled(request.whatsappEnabled());
        }
        User saved = userRepository.save(user);
        return toProfileDto(saved);
    }

    private AuthSessionResult createSessionResult(User user) {
        String accessToken = jwtUtil.generateToken(user.getId(), user.getEmail());
        String rawRefreshToken = issueRefreshToken(user);
        return new AuthSessionResult(new AuthResponse(accessToken, toProfileDto(user)), accessToken, rawRefreshToken);
    }

    private String issueRefreshToken(User user) {
        byte[] bytes = new byte[48];
        secureRandom.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        RefreshToken entity = new RefreshToken();
        entity.setUser(user);
        entity.setTokenHash(sha256(raw));
        entity.setExpiresAt(LocalDateTime.now().plusNanos(refreshExpirationMs * 1_000_000L));
        entity.setRevoked(false);
        refreshTokenRepository.save(entity);
        return raw;
    }

    private String sha256(String value) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private void initializeDefaultAvailability(User user) {
        for (DayOfWeek day : DayOfWeek.values()) {
            StudyAvailability availability = new StudyAvailability();
            availability.setUser(user);
            availability.setDayOfWeek(day);
            availability.setAvailableMinutes(240);
            availability.setPreferredStartTime(LocalTime.of(17, 0));
            availability.setPreferredEndTime(LocalTime.of(22, 0));
            availability.setActive(true);
            availabilityRepository.save(availability);
        }
    }

    public UserProfileDto toProfileDto(User user) {
        return new UserProfileDto(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getCollegeName(),
                user.getDailyStudyHours(),
                user.getThemePreference(),
                user.getWhatsappNumber(),
                Boolean.TRUE.equals(user.getWhatsappEnabled())
        );
    }

    public record AuthSessionResult(AuthResponse response, String accessToken, String refreshToken) {}
}
