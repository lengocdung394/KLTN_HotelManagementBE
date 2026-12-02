package iuh.fit.se.hotelmanagement_be.modular.auth.services.impl;

import iuh.fit.se.hotelmanagement_be.exception.AppException;
import iuh.fit.se.hotelmanagement_be.exception.ErrorCode;
import iuh.fit.se.hotelmanagement_be.modular.auth.entities.Account;
import iuh.fit.se.hotelmanagement_be.modular.auth.entities.Customer;
import iuh.fit.se.hotelmanagement_be.modular.auth.entities.enums.LoyaltyTier;
import iuh.fit.se.hotelmanagement_be.modular.auth.entities.OtpVerification;
import iuh.fit.se.hotelmanagement_be.modular.auth.entities.PasswordResetToken;
import iuh.fit.se.hotelmanagement_be.modular.auth.entities.Role;
import iuh.fit.se.hotelmanagement_be.modular.auth.repositories.*;
import iuh.fit.se.hotelmanagement_be.modular.auth.requests.CustomerCreateRequest;
import iuh.fit.se.hotelmanagement_be.modular.auth.requests.UserLoginRequest;
import iuh.fit.se.hotelmanagement_be.modular.auth.requests.VerifyOtpRequest;
import iuh.fit.se.hotelmanagement_be.modular.auth.requests.ResetPasswordLinkRequest;
import iuh.fit.se.hotelmanagement_be.modular.auth.responses.AuthenticationResponse;
import iuh.fit.se.hotelmanagement_be.modular.auth.responses.CustomerGetOneResponse;
import iuh.fit.se.hotelmanagement_be.modular.auth.responses.UserResponse;
import iuh.fit.se.hotelmanagement_be.modular.auth.services.AuthService;
import iuh.fit.se.hotelmanagement_be.modular.booking.entities.Booking;
import iuh.fit.se.hotelmanagement_be.modular.booking.entities.enums.BookingStatus;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.core.env.Environment;
import org.springframework.web.util.UriComponentsBuilder;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AuthServiceImpl implements AuthService {
    private static final SecureRandom PASSWORD_RESET_RANDOM = new SecureRandom();

    EmployeeRepository userRepository;
    CustomerRepository customerRepository;
    PasswordEncoder passwordEncoder;
    AccountRepository accountRepository;
    OtpRepository otpRepository;
    PasswordResetTokenRepository passwordResetTokenRepository;
    OtpService otpService;
    OtpAttemptService otpAttemptService;
    JwtService jwtService;
    EmailService emailService;
    Environment environment;

    final org.springframework.security.authentication.AuthenticationManager authenticationManager;
    RoleRepository roleRepository;

//    @Override
//    public void customerRegisterRequest(CustomerCreateRequest request) {
//        LocalDateTime now = LocalDateTime.now();
//        if (otpRepository.existsByPhoneAndExpiredAtAfter(request.getPhone(), now)) {
//            throw new AppException(ErrorCode.PHONE_OTP_PENDING);
//        }
//        if (accountRepository.existsByEmail(request.getEmail())) {
//            throw new AppException(ErrorCode.EMAIL_EXISTED);
//        }
//
//        if (customerRepository.existsByPhone(request.getPhone())) {
//            throw new AppException(ErrorCode.PHONE_EXISTED);
//        }
//
//        if (otpRepository.existsByEmailAndExpiredAtAfter(request.getEmail(), now)) {
//            throw new AppException(ErrorCode.EMAIL_OTP_PENDING);
//        }
//
//
//        if (request.getCccd() != null && customerRepository.existsByCccd(request.getCccd())) {
//            throw new AppException(ErrorCode.CCCD_EXISTED);
//        }
//
//        String otpCode = otpService.generateOtpCode();
//        otpService.saveOtp(request.getEmail(), otpCode, request);
//        emailService.sendOtpEmail(request.getEmail(), otpCode);
//    }
//
//
//    @Override
//    @Transactional
//    public UserResponse verifyOtpAndRegisterCustomer(VerifyOtpRequest request) {
//        boolean isValid = otpService.validateOtp(request.getEmail(), request.getOtp());
//        if (!isValid) {
//            throw new RuntimeException("Mã OTP không hợp lệ hoặc đã hết hạn");
//        }
//
//        OtpVerification pendingUser = otpService.getPendingRegistration(request.getEmail());
//
//        Role customerRole = roleRepository.findByName("ROLE_CUSTOMER")
//                .orElseThrow(() -> new RuntimeException("Lỗi hệ thống: Không tìm thấy cấu hình quyền ROLE_CUSTOMER"));
//
//        // 1. Tạo Account trước
//        Account account = Account.builder()
//                .email(pendingUser.getEmail())
//                .password(passwordEncoder.encode(pendingUser.getPassword()))
//                .roles(Set.of(customerRole))
//                .build();
//
//        // 2. Tạo Customer giữ khóa ngoại account
//        Customer customer = Customer.builder()
//                .fullName(pendingUser.getFullName())
//                .phone(pendingUser.getPhone())
//                .cccd(pendingUser.getCccd())
//                .email(pendingUser.getEmail())
//                .account(account) // Gán account vào Customer
//                .build();
//
//        // 3. Lưu Customer (sẽ tự động Cascade lưu Account)
//        Customer savedCustomer = customerRepository.save(customer);
//
//        otpService.clearOtp(request.getEmail());
//
//        return UserResponse.builder()
//                .id(savedCustomer.getId())
//                .fullName(savedCustomer.getFullName())
//                .email(savedCustomer.getAccount().getEmail())
//                .build();
//    }

    @Override
    public AuthenticationResponse login(UserLoginRequest request) {
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            request.getEmail(),
                            request.getPassword()
                    )
            );
        } catch (AuthenticationException e) {
            throw new AppException(ErrorCode.INVALID_CREDENTIALS); // Hoặc RuntimeException
        }

        Account account = accountRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new RuntimeException("Tài khoản không tồn tại"));

        String jwtToken = jwtService.generateToken(account);

        String fullName = "";
        String position = "";
        String id = null;

        if (account.getEmployee() != null) {
            fullName = account.getEmployee().getFullName();
            position = account.getEmployee().getPosition();
            id = account.getEmployee().getId();
        } else if (account.getCustomer() != null) {
            fullName = account.getCustomer().getFullName();
            id = account.getCustomer().getId();
            position = "Khách hàng";
        } else {
            // Trường hợp tài khoản là Admin thuần túy (không có Employee, không có Customer)
            fullName = account.getDisplayName() == null || account.getDisplayName().isBlank()
                    ? "Quản trị hệ thống"
                    : account.getDisplayName();
            position = "Admin";
            id = account.getId(); // Lấy ID của chính Account luôn
        }

        return AuthenticationResponse.builder()
                .id(id)
                .token(jwtToken)
                .email(account.getEmail())
                .fullName(fullName)
                .position(position)
                .build();
    }

    private Account getCurrentAccount() {
        String email = iuh.fit.se.hotelmanagement_be.config.SecurityUtils.getCurrentUserEmail();
        if (email == null) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }
        return accountRepository.findByEmail(email)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
    }

    private Customer getCurrentCustomer() {
        Account account = getCurrentAccount();
        if (account.getCustomer() == null) {
            throw new AppException(ErrorCode.CUSTOMER_NOT_FOUND);
        }
        return account.getCustomer();
    }

    private iuh.fit.se.hotelmanagement_be.modular.auth.responses.CustomerProfileResponse toCustomerProfileResponse(Customer customer) {
        BigDecimal totalSpent = completedBookingSpend(customer);
        return iuh.fit.se.hotelmanagement_be.modular.auth.responses.CustomerProfileResponse.builder()
                .id(customer.getId())
                .accountId(customer.getAccount() != null ? customer.getAccount().getId() : null)
                .fullName(customer.getFullName())
                .email(customer.getEmail())
                .phone(customer.getPhone())
                .cccd(customer.getCccd())
                .loyaltyTier(LoyaltyTier.fromTotalSpent(totalSpent.doubleValue()))
                .totalSpent(totalSpent.doubleValue())
                .totalBookings(customer.getTotalBookings())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public iuh.fit.se.hotelmanagement_be.modular.auth.responses.CustomerProfileResponse getMyCustomerProfile() {
        return toCustomerProfileResponse(getCurrentCustomer());
    }

    @Override
    @Transactional
    public iuh.fit.se.hotelmanagement_be.modular.auth.responses.CustomerProfileResponse updateMyCustomerProfile(
            iuh.fit.se.hotelmanagement_be.modular.auth.requests.CustomerUpdateProfileRequest request) {
        Customer customer = getCurrentCustomer();

        if (customer.getPhone() != null && !customer.getPhone().equals(request.getPhone())
                && customerRepository.existsByPhone(request.getPhone())) {
            throw new AppException(ErrorCode.PHONE_EXISTED);
        }

        if (request.getCccd() != null && !request.getCccd().isBlank()
                && (customer.getCccd() == null || !customer.getCccd().equals(request.getCccd()))
                && customerRepository.existsByCccd(request.getCccd())) {
            throw new AppException(ErrorCode.CCCD_EXISTED);
        }

        customer.setFullName(request.getFullName().trim());
        customer.setPhone(request.getPhone().trim());
        customer.setCccd(request.getCccd() != null ? request.getCccd().trim() : null);

        return toCustomerProfileResponse(customerRepository.save(customer));
    }

    @Override
    @Transactional
    public void changeCustomerPassword(iuh.fit.se.hotelmanagement_be.modular.auth.requests.ChangePasswordRequest request) {
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new AppException(ErrorCode.PASSWORD_NOT_MATCH);
        }

        Account account = getCurrentAccount();

        if (!passwordEncoder.matches(request.getCurrentPassword(), account.getPassword())) {
            throw new AppException(ErrorCode.CURRENT_PASSWORD_INCORRECT);
        }

        account.setPassword(passwordEncoder.encode(request.getNewPassword()));
        accountRepository.save(account);
    }

    @Override
    @Transactional
    public void forgotPasswordRequest(iuh.fit.se.hotelmanagement_be.modular.auth.requests.ForgotPasswordRequest request) {
        accountRepository.findByEmail(request.getEmail().trim())
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        String otpCode = otpService.generateOtpCode();

        otpRepository.deleteByEmail(request.getEmail().trim());
        OtpVerification otp = OtpVerification.builder()
                .email(request.getEmail().trim())
                .otpCode(otpCode)
                .failedAttempts(0)
                .verified(false)
                .expiredAt(LocalDateTime.now().plusMinutes(5))
                .build();
        otpRepository.save(otp);

        emailService.sendOtpEmail(request.getEmail().trim(), otpCode);
    }

    @Override
    @Transactional
    public void resetPassword(iuh.fit.se.hotelmanagement_be.modular.auth.requests.ResetPasswordRequest request) {
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new AppException(ErrorCode.PASSWORD_NOT_MATCH);
        }

        OtpVerification otp = otpRepository.findByEmail(request.getEmail().trim())
                .orElseThrow(() -> new AppException(ErrorCode.OTP_NOT_FOUND));

        if (otp.getExpiredAt().isBefore(LocalDateTime.now())) {
            throw new AppException(ErrorCode.OTP_EXPIRED);
        }

        if (otp.getFailedAttempts() >= 3) {
            throw new AppException(ErrorCode.OTP_LOCKED);
        }

        if (!otp.getOtpCode().equals(request.getOtp().trim())) {
            int failedAttempts = otp.getFailedAttempts() + 1;
            otpAttemptService.incrementFailedAttempt(request.getEmail().trim());

            if (failedAttempts >= 3) {
                throw new AppException(ErrorCode.OTP_LOCKED);
            }
            if (failedAttempts == 1) {
                throw new AppException(ErrorCode.OTP_INCORRECT_1_ATTEMPT);
            }
            throw new AppException(ErrorCode.OTP_INCORRECT_2_ATTEMPTS);
        }

        Account account = accountRepository.findByEmail(request.getEmail().trim())
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        account.setPassword(passwordEncoder.encode(request.getNewPassword()));
        accountRepository.save(account);

        otpRepository.deleteByEmail(request.getEmail().trim());
    }

    @Override
    @Transactional
    public void requestPasswordResetLink(iuh.fit.se.hotelmanagement_be.modular.auth.requests.ForgotPasswordRequest request) {
        String email = request.getEmail().trim();
        var account = accountRepository.findByEmailIgnoreCase(email);
        if (account.isEmpty()) {
            return;
        }

        byte[] tokenBytes = new byte[32];
        PASSWORD_RESET_RANDOM.nextBytes(tokenBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        passwordResetTokenRepository.deleteByEmailIgnoreCase(email);
        passwordResetTokenRepository.save(PasswordResetToken.builder()
                .email(account.get().getEmail())
                .tokenHash(hashPasswordResetToken(token))
                .expiresAt(LocalDateTime.now().plusMinutes(30))
                .build());

        String frontendUrl = environment.getRequiredProperty("app.frontend-url").replaceAll("/+$", "");
        String resetUrl = UriComponentsBuilder.fromUriString(frontendUrl)
                .path("/login")
                .queryParam("resetToken", token)
                .build()
                .toUriString();
        emailService.sendPasswordResetLinkEmail(account.get().getEmail(), resetUrl);
    }

    @Override
    @Transactional
    public void resetPasswordWithLink(ResetPasswordLinkRequest request) {
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new AppException(ErrorCode.PASSWORD_NOT_MATCH);
        }

        String tokenHash = hashPasswordResetToken(request.getToken().trim());
        PasswordResetToken resetToken = passwordResetTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new AppException(ErrorCode.PASSWORD_RESET_LINK_INVALID));
        if (resetToken.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new AppException(ErrorCode.PASSWORD_RESET_LINK_EXPIRED);
        }

        Account account = accountRepository.findByEmailIgnoreCase(resetToken.getEmail())
                .orElseThrow(() -> new AppException(ErrorCode.PASSWORD_RESET_LINK_INVALID));
        account.setPassword(passwordEncoder.encode(request.getNewPassword()));
        accountRepository.save(account);
        passwordResetTokenRepository.deleteByEmailIgnoreCase(resetToken.getEmail());
        otpRepository.deleteByEmailIgnoreCase(resetToken.getEmail());
    }

    private String hashPasswordResetToken(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable for password reset token hashing.", exception);
        }
    }

    @Override
    public List<CustomerGetOneResponse> getAllCustomers() {
        log.info("==> [API] Đang lấy danh sách tất cả khách hàng trong hệ thống...");
        List<Customer> customers = customerRepository.findAll();
        log.info("==> [SUCCESS] Tìm thấy tổng cộng {} khách hàng.", customers.size());

        return customers.stream()
                .map(customer -> mapToCustomerResponse(customer, customer.getBookings()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CustomerGetOneResponse> getCustomersByHotelId(Long hotelId) {
        log.info("==> [API] Đang lấy danh sách khách đã booking ở các chi nhánh, thống kê theo hotelId: {}...", hotelId);
        List<Customer> customers = customerRepository.findCustomersWithBookings();
        log.info("==> [SUCCESS] Tìm thấy {} khách đã booking ở các chi nhánh.", customers.size());

        return customers.stream()
                .map(customer -> mapToCustomerResponse(
                        customer,
                        bookingsForHotel(customer, hotelId)))
                .toList();
    }

    private List<Booking> bookingsForHotel(Customer customer, Long hotelId) {
        if (customer.getBookings() == null) {
            return List.of();
        }
        return customer.getBookings().stream()
                .filter(booking -> booking.getHotel() != null
                        && Objects.equals(booking.getHotel().getId(), hotelId))
                .toList();
    }

    private CustomerGetOneResponse mapToCustomerResponse(Customer customer, List<Booking> bookings) {
        log.debug("Đang map dữ liệu cho khách hàng ID: {}", customer.getId());

        int totalBookings = bookings == null ? 0 : bookings.size();
        int cancelledBookings = bookings == null
                ? 0
                : (int) bookings.stream()
                .filter(booking -> booking.getBookingStatus() != null
                        && booking.getBookingStatus().isCancelled())
                .count();
        LocalDateTime latestBookingAt = bookings == null
                ? null
                : bookings.stream()
                .map(Booking::getCreatedAt)
                .filter(createdAt -> createdAt != null)
                .max(LocalDateTime::compareTo)
                .orElse(null);
        BigDecimal totalSpent = BigDecimal.ZERO;
        BigDecimal totalRoomAmount = BigDecimal.ZERO;

        if (bookings != null) {
            for (Booking booking : bookings) {
                if (booking.getOrder() != null) {
                    if (booking.getOrder().getRoomTotalAmount() != null) {
                        totalRoomAmount = totalRoomAmount.add(booking.getOrder().getRoomTotalAmount());
                    }
                }
            }
        }
        totalSpent = completedBookingSpend(customer);

        return CustomerGetOneResponse.builder()
                .id(customer.getId())
                .fullName(customer.getFullName())
                .phone(customer.getPhone())
                .email(customer.getEmail())
                .cccd(customer.getCccd())
                .registered(customer.isRegistered())
                .loyaltyTier(LoyaltyTier.fromTotalSpent(totalSpent.doubleValue()))
                .totalSpent(totalSpent)
                .totalRoomAmount(totalRoomAmount)
                .totalBookings(totalBookings)
                .cancelledBookings(cancelledBookings)
                .latestBookingAt(latestBookingAt)
                .build();
    }

    private BigDecimal completedBookingSpend(Customer customer) {
        if (customer.getBookings() == null) {
            return BigDecimal.ZERO;
        }
        return customer.getBookings().stream()
                .filter(booking -> booking.getBookingStatus() == BookingStatus.COMPLETED)
                .map(booking -> booking.getOrder() == null ? null : booking.getOrder().getTotalAmount())
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
